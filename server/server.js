"use strict";

const http = require("http");
const https = require("https");
const fs = require("fs");
const crypto = require("crypto");
const config = require("./config");
const {
  hashPassword,
  verifyPassword,
  signJwt,
  verifyJwt,
  createRefreshToken,
  sha256Hex,
  encryptSensitive,
  maskEmail,
} = require("./crypto");
const { SlidingWindowRateLimiter } = require("./rate-limiter");
const { SecurityMonitor } = require("./security-logger");
const { AuthoritativeRoom } = require("./authority");
const { attachWebSocketServer } = require("./ws");

function getClientIp(req) {
  const fwd = req.headers["x-forwarded-for"];
  if (process.env.TRUST_PROXY === "true" && typeof fwd === "string" && fwd.trim()) {
    return fwd.split(",")[0].trim();
  }
  return req.socket?.remoteAddress || "unknown";
}

function isRequestSecure(req) {
  if (req.socket && req.socket.encrypted) return true;
  if (process.env.TRUST_PROXY === "true" && req.headers["x-forwarded-proto"] === "https") return true;
  return false;
}

function setSecurityHeaders(res, req) {
  res.setHeader("Strict-Transport-Security", "max-age=63072000; includeSubDomains; preload");
  res.setHeader("X-Content-Type-Options", "nosniff");
  res.setHeader("Referrer-Policy", "no-referrer");
  res.setHeader("Cache-Control", "no-store");
  res.setHeader("Content-Security-Policy", "default-src 'none'; frame-ancestors 'none'");

  // Strict origin allowlist; never emit wildcard CORS on authenticated API endpoints.
  const origin = req.headers.origin;
  if (origin && config.ALLOWED_ORIGINS.has(origin)) {
    res.setHeader("Access-Control-Allow-Origin", origin);
    res.setHeader("Vary", "Origin");
    res.setHeader("Access-Control-Allow-Headers", "Authorization, Content-Type");
    res.setHeader("Access-Control-Allow-Methods", "GET, POST, DELETE, OPTIONS");
  }
}

function sendJson(res, status, body) {
  const payload = JSON.stringify(body);
  res.statusCode = status;
  res.setHeader("Content-Type", "application/json; charset=utf-8");
  res.setHeader("Content-Length", Buffer.byteLength(payload));
  res.end(payload);
}

function readJsonBody(req) {
  return new Promise((resolve, reject) => {
    let size = 0;
    const chunks = [];
    req.on("data", (chunk) => {
      size += chunk.length;
      if (size > config.MAX_HTTP_BODY_BYTES) {
        reject(new Error("BODY_TOO_LARGE"));
        req.destroy();
        return;
      }
      chunks.push(chunk);
    });
    req.on("end", () => {
      if (chunks.length === 0) return resolve({});
      try {
        const parsed = JSON.parse(Buffer.concat(chunks).toString("utf8"));
        if (!parsed || typeof parsed !== "object" || Array.isArray(parsed)) {
          return reject(new Error("INVALID_JSON"));
        }
        resolve(parsed);
      } catch {
        reject(new Error("INVALID_JSON"));
      }
    });
    req.on("error", reject);
  });
}

function createPolyClashServer({
  requireHttps = config.REQUIRE_HTTPS,
  onSecurityEvent = null,
} = {}) {
  const securityMonitor = new SecurityMonitor({ onOutput: onSecurityEvent });
  const room = new AuthoritativeRoom({ roomCode: "MAIN01", securityMonitor });

  // Server-side encrypted account & hashed refresh-token stores (swap for Postgres/Firestore Admin in prod).
  const usersByEmailHash = new Map(); // sha256(email) -> userRecord
  const usersById = new Map();
  const refreshTokens = new Map(); // sha256(refreshToken) -> { uid, familyId, revoked, expiresAt }

  const authLimiter = new SlidingWindowRateLimiter({
    maxRequests: config.RATE_LIMITS.authPerMinutePerIp,
    windowMs: 60 * 1000,
  });
  const apiIpLimiter = new SlidingWindowRateLimiter({
    maxRequests: config.RATE_LIMITS.apiPerMinutePerIp,
    windowMs: 60 * 1000,
  });
  const apiUserLimiter = new SlidingWindowRateLimiter({
    maxRequests: config.RATE_LIMITS.apiPerMinutePerUser,
    windowMs: 60 * 1000,
  });

  function issueSessionTokens(user) {
    const accessToken = signJwt({
      sub: user.uid,
      name: user.displayName,
      role: user.role,
    });
    const refreshToken = createRefreshToken();
    const familyId = crypto.randomBytes(12).toString("hex");
    refreshTokens.set(sha256Hex(refreshToken), {
      uid: user.uid,
      familyId,
      revoked: false,
      expiresAt: Date.now() + config.REFRESH_TOKEN_TTL_SEC * 1000,
    });
    return { accessToken, refreshToken, expiresIn: config.ACCESS_TOKEN_TTL_SEC };
  }

  function authenticateRequest(req, ip) {
    const auth = req.headers.authorization || "";
    if (!auth.startsWith("Bearer ")) return null;
    const claims = verifyJwt(auth.slice(7).trim());
    if (!claims) return null;
    if (securityMonitor.isBanned(claims.sub, ip)) return "BANNED";
    return claims;
  }

  async function handler(req, res) {
    setSecurityHeaders(res, req);
    const ip = getClientIp(req);
    const url = new URL(req.url || "/", "https://localhost");

    if (requireHttps && !isRequestSecure(req)) {
      return sendJson(res, 426, { error: "HTTPS is required for all traffic." });
    }
    if (req.method === "OPTIONS") {
      res.statusCode = 204;
      return res.end();
    }

    if (!apiIpLimiter.consume(ip).allowed) {
      securityMonitor.logEvent({
        type: "RATE_LIMIT_HIT",
        severity: "MEDIUM",
        ip,
        details: { path: url.pathname },
      });
      return sendJson(res, 429, { error: "Too many requests." });
    }

    if (req.method === "GET" && url.pathname === "/health") {
      return sendJson(res, 200, {
        status: "ok",
        tick: room.tick,
        players: room.players.size,
      });
    }

    // --- Authentication Routes ---
    if (req.method === "POST" && url.pathname === "/api/auth/register") {
      if (!authLimiter.consume(ip).allowed) {
        securityMonitor.logEvent({ type: "AUTH_BRUTE_FORCE", severity: "HIGH", ip, details: { path: "register" } });
        return sendJson(res, 429, { error: "Too many authentication attempts." });
      }
      let body;
      try {
        body = await readJsonBody(req);
      } catch {
        return sendJson(res, 400, { error: "Invalid JSON payload." });
      }
      const email = typeof body.email === "string" ? body.email.trim().toLowerCase() : "";
      const password = typeof body.password === "string" ? body.password : "";
      const displayName = typeof body.displayName === "string" ? body.displayName.trim().slice(0, 16) : "Commander";

      if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email) || email.length > 120) {
        return sendJson(res, 400, { error: "Enter a valid email address." });
      }
      if (password.length < 8 || password.length > 128) {
        return sendJson(res, 400, { error: "Password must be 8-128 characters." });
      }

      const emailHash = sha256Hex(email);
      if (usersByEmailHash.has(emailHash)) {
        return sendJson(res, 409, { error: "Account already exists." });
      }

      const adminEmail = (process.env.ADMIN_EMAIL || "").trim().toLowerCase();
      const user = {
        uid: `usr_${crypto.randomUUID()}`,
        displayName: displayName.replace(/[^\w \-]/g, "") || "Commander",
        emailHash,
        // Encrypt PII at rest using AES-256-GCM.
        encryptedEmail: encryptSensitive(email),
        passwordHash: hashPassword(password),
        role: adminEmail && email === adminEmail ? "admin" : "player",
        createdAt: new Date().toISOString(),
      };
      usersByEmailHash.set(emailHash, user);
      usersById.set(user.uid, user);

      const tokens = issueSessionTokens(user);
      return sendJson(res, 201, {
        user: { uid: user.uid, displayName: user.displayName, role: user.role, emailMasked: maskEmail(email) },
        ...tokens,
      });
    }

    if (req.method === "POST" && url.pathname === "/api/auth/login") {
      if (!authLimiter.consume(ip).allowed) {
        securityMonitor.logEvent({ type: "AUTH_BRUTE_FORCE", severity: "HIGH", ip, details: { path: "login" } });
        return sendJson(res, 429, { error: "Too many authentication attempts." });
      }
      let body;
      try {
        body = await readJsonBody(req);
      } catch {
        return sendJson(res, 400, { error: "Invalid JSON payload." });
      }
      const email = typeof body.email === "string" ? body.email.trim().toLowerCase() : "";
      const password = typeof body.password === "string" ? body.password : "";
      const user = usersByEmailHash.get(sha256Hex(email));

      if (!user || !verifyPassword(password, user.passwordHash)) {
        securityMonitor.logEvent({ type: "AUTH_BRUTE_FORCE", severity: "MEDIUM", ip, details: { path: "login_fail" } });
        return sendJson(res, 401, { error: "Invalid email or password." });
      }
      if (securityMonitor.isBanned(user.uid, ip)) {
        return sendJson(res, 403, { error: "Account suspended." });
      }

      const tokens = issueSessionTokens(user);
      return sendJson(res, 200, {
        user: { uid: user.uid, displayName: user.displayName, role: user.role },
        ...tokens,
      });
    }

    if (req.method === "POST" && url.pathname === "/api/auth/refresh") {
      if (!authLimiter.consume(ip).allowed) {
        return sendJson(res, 429, { error: "Too many requests." });
      }
      let body;
      try {
        body = await readJsonBody(req);
      } catch {
        return sendJson(res, 400, { error: "Invalid JSON payload." });
      }
      const tokenHash = typeof body.refreshToken === "string" ? sha256Hex(body.refreshToken) : "";
      const record = refreshTokens.get(tokenHash);
      if (!record || record.expiresAt <= Date.now()) {
        return sendJson(res, 401, { error: "Invalid or expired refresh token." });
      }
      // Single-use refresh rotation with reuse detection (revoke entire token family on replay).
      if (record.revoked) {
        for (const r of refreshTokens.values()) {
          if (r.familyId === record.familyId) r.revoked = true;
        }
        securityMonitor.logEvent({
          type: "AUTH_BRUTE_FORCE",
          severity: "CRITICAL",
          uid: record.uid,
          ip,
          details: { reason: "refresh_token_reuse_detected" },
        });
        return sendJson(res, 401, { error: "Session revoked due to token reuse." });
      }
      record.revoked = true;

      const user = usersById.get(record.uid);
      if (!user || securityMonitor.isBanned(user.uid, ip)) {
        return sendJson(res, 403, { error: "Account unavailable." });
      }
      const newRefresh = createRefreshToken();
      refreshTokens.set(sha256Hex(newRefresh), {
        uid: user.uid,
        familyId: record.familyId,
        revoked: false,
        expiresAt: Date.now() + config.REFRESH_TOKEN_TTL_SEC * 1000,
      });
      const accessToken = signJwt({ sub: user.uid, name: user.displayName, role: user.role });
      return sendJson(res, 200, {
        accessToken,
        refreshToken: newRefresh,
        expiresIn: config.ACCESS_TOKEN_TTL_SEC,
      });
    }

    // --- Authenticated Routes ---
    const claims = authenticateRequest(req, ip);
    if (claims === "BANNED") {
      return sendJson(res, 403, { error: "Account suspended." });
    }
    if (!claims) {
      return sendJson(res, 401, { error: "Authentication required." });
    }
    if (!apiUserLimiter.consume(claims.sub).allowed) {
      securityMonitor.logEvent({
        type: "RATE_LIMIT_HIT",
        severity: "MEDIUM",
        uid: claims.sub,
        ip,
        details: { path: url.pathname },
      });
      return sendJson(res, 429, { error: "User rate limit exceeded." });
    }

    if (req.method === "GET" && url.pathname === "/api/me") {
      const user = usersById.get(claims.sub);
      if (!user) return sendJson(res, 404, { error: "User not found." });
      return sendJson(res, 200, { uid: user.uid, displayName: user.displayName, role: user.role });
    }

    // --- Admin Security Review & Ban Controls ---
    if (url.pathname.startsWith("/api/admin/")) {
      if (claims.role !== "admin") {
        securityMonitor.logEvent({
          type: "AUTH_BRUTE_FORCE",
          severity: "HIGH",
          uid: claims.sub,
          ip,
          details: { reason: "non_admin_access_attempt", path: url.pathname },
        });
        return sendJson(res, 403, { error: "Admin role required." });
      }
      if (req.method === "GET" && url.pathname === "/api/admin/security/events") {
        return sendJson(res, 200, {
          events: securityMonitor.listEvents({
            limit: url.searchParams.get("limit"),
            severity: url.searchParams.get("severity"),
          }),
          bans: securityMonitor.listBans(),
        });
      }
      if (req.method === "POST" && url.pathname === "/api/admin/bans") {
        let body;
        try {
          body = await readJsonBody(req);
        } catch {
          return sendJson(res, 400, { error: "Invalid JSON payload." });
        }
        const targetUid = typeof body.uid === "string" ? body.uid.trim() : "";
        if (!targetUid) return sendJson(res, 400, { error: "Target uid is required." });
        securityMonitor.ban(targetUid, body.reason || "Manual admin ban", body.permanent === true, claims.sub);
        room.removePlayer(targetUid);
        return sendJson(res, 200, { banned: true, uid: targetUid });
      }
      if (req.method === "DELETE" && url.pathname.startsWith("/api/admin/bans/")) {
        const targetUid = decodeURIComponent(url.pathname.slice("/api/admin/bans/".length));
        securityMonitor.unban(targetUid);
        return sendJson(res, 200, { unbanned: true, uid: targetUid });
      }
    }

    return sendJson(res, 404, { error: "Not found." });
  }

  const useNativeTls = Boolean(config.TLS_CERT_PATH && config.TLS_KEY_PATH);
  const server = useNativeTls
    ? https.createServer(
        {
          cert: fs.readFileSync(config.TLS_CERT_PATH),
          key: fs.readFileSync(config.TLS_KEY_PATH),
          minVersion: "TLSv1.2",
        },
        handler
      )
    : http.createServer(handler);

  const wsServer = attachWebSocketServer({ server, room, securityMonitor, getClientIp });

  const tickTimer = setInterval(() => {
    room.step(config.FIXED_DT);
    wsServer.broadcastSnapshots();
  }, Math.round(1000 / config.TICK_RATE_HZ));
  if (typeof tickTimer.unref === "function") tickTimer.unref();

  function shutdown() {
    clearInterval(tickTimer);
    authLimiter.destroy();
    apiIpLimiter.destroy();
    apiUserLimiter.destroy();
    wsServer.close();
    server.close();
  }

  return { server, room, securityMonitor, shutdown };
}

if (require.main === module) {
  const { server } = createPolyClashServer({
    onSecurityEvent: (ev) => process.stdout.write(`${JSON.stringify(ev)}\n`),
  });
  server.listen(config.PORT, config.HOST, () => {
    process.stdout.write(
      JSON.stringify({
        event: "server_started",
        host: config.HOST,
        port: config.PORT,
        requireHttps: config.REQUIRE_HTTPS,
        ephemeralJwtSecret: config.usingEphemeralJwtSecret,
        ephemeralEncKey: config.usingEphemeralEncKey,
      }) + "\n"
    );
  });
}

module.exports = { createPolyClashServer };
