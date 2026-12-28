"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const http = require("node:http");

const {
  hashPassword,
  verifyPassword,
  signJwt,
  verifyJwt,
  encryptSensitive,
  decryptSensitive,
} = require("./crypto");
const { SlidingWindowRateLimiter } = require("./rate-limiter");
const { SecurityMonitor } = require("./security-logger");
const { AuthoritativeRoom } = require("./authority");
const { createPolyClashServer } = require("./server");

function httpReq({ port, method = "GET", path = "/", headers = {}, body = null }) {
  return new Promise((resolve, reject) => {
    const req = http.request({ hostname: "127.0.0.1", port, method, path, headers }, (res) => {
      const chunks = [];
      res.on("data", (c) => chunks.push(c));
      res.on("end", () => {
        const text = Buffer.concat(chunks).toString("utf8");
        let json = null;
        try {
          json = JSON.parse(text);
        } catch {
          // leave null
        }
        resolve({ status: res.statusCode, headers: res.headers, text, json });
      });
    });
    req.on("error", reject);
    if (body !== null) {
      req.write(typeof body === "string" ? body : JSON.stringify(body));
    }
    req.end();
  });
}

test("scrypt password hashing verifies valid password and rejects wrong password", () => {
  const hash = hashPassword("StrongPass!987");
  assert.ok(hash.startsWith("scrypt$"));
  assert.equal(verifyPassword("StrongPass!987", hash), true);
  assert.equal(verifyPassword("WrongPass!987", hash), false);
});

test("JWT signs, verifies, and rejects tampered tokens", () => {
  const token = signJwt({ sub: "usr_1", name: "Nova", role: "player" }, 60);
  const claims = verifyJwt(token);
  assert.equal(claims.sub, "usr_1");
  assert.equal(claims.role, "player");

  const parts = token.split(".");
  const tamperedPayload = Buffer.from(JSON.stringify({ sub: "usr_1", role: "admin", iss: claims.iss, aud: claims.aud, exp: claims.exp })).toString("base64url");
  assert.equal(verifyJwt(`${parts[0]}.${tamperedPayload}.${parts[2]}`), null);
});

test("AES-256-GCM encryption round-trips and detects tampering", () => {
  const encrypted = encryptSensitive("player@example.com");
  assert.notEqual(encrypted, "player@example.com");
  assert.equal(decryptSensitive(encrypted), "player@example.com");
  assert.equal(decryptSensitive(encrypted.slice(0, -2) + "AA"), null);
});

test("Authoritative room rejects client-sent coordinates, stats, and illegal evolutions", () => {
  const monitor = new SecurityMonitor();
  const room = new AuthoritativeRoom({ roomCode: "TEST01", securityMonitor: monitor });
  const { player } = room.addPlayer({ uid: "p1", displayName: "Alpha", ip: "127.0.0.1" });
  const startX = player.x;

  // Attempt to spoof coordinates & score
  const spoofRes = room.applyClientInput("p1", { seq: 1, type: "input", x: 9999, score: 999999, moveX: 1 });
  assert.equal(spoofRes.ok, false);
  assert.equal(spoofRes.reason, "CLIENT_STATE_FORBIDDEN");
  assert.equal(player.x, startX);
  assert.equal(player.score, 0);

  // Valid move input clamps oversized magnitude (speedhack attempt)
  const moveRes = room.applyClientInput("p1", { seq: 1, type: "input", moveX: 10, moveY: 0, firing: true });
  assert.equal(moveRes.ok, true);
  room.step(0.05);
  assert.ok(player.x - startX <= 240 * 0.05 + 0.5, "Movement must not exceed server speed cap");
  assert.equal(room.projectiles.length, 1, "First shot spawns 1 projectile");

  // Rapid fire on immediate next tick must be blocked by server reload timer
  room.step(0.05);
  assert.equal(room.projectiles.length, 1, "Cooldown must prevent rapid-fire spam");

  // Replayed sequence number rejected
  const replayRes = room.applyClientInput("p1", { seq: 1, type: "input", moveX: 0, moveY: 0 });
  assert.equal(replayRes.ok, false);
  assert.equal(replayRes.reason, "STALE_OR_INVALID_SEQ");

  // Illegal upgrade without stat points rejected
  const upgradeRes = room.applyClientInput("p1", { seq: 2, type: "upgradeStat", statIndex: 5 });
  assert.equal(upgradeRes.ok, false);
  assert.equal(upgradeRes.reason, "UPGRADE_NOT_ALLOWED");

  // Illegal evolution to Citadel at Lv 0 rejected
  const evolveRes = room.applyClientInput("p1", { seq: 3, type: "evolve", targetClass: "citadel" });
  assert.equal(evolveRes.ok, false);
  assert.equal(evolveRes.reason, "EVOLUTION_NOT_ALLOWED");
});

test("Sliding-window rate limiter blocks floods", () => {
  const limiter = new SlidingWindowRateLimiter({ maxRequests: 3, windowMs: 1000 });
  assert.equal(limiter.consume("ip1").allowed, true);
  assert.equal(limiter.consume("ip1").allowed, true);
  assert.equal(limiter.consume("ip1").allowed, true);
  assert.equal(limiter.consume("ip1").allowed, false);
  limiter.destroy();
});

test("Security monitor auto-escalates repeat offenders to temp and permanent bans", () => {
  const monitor = new SecurityMonitor();
  for (let i = 0; i < 4; i++) {
    monitor.logEvent({ type: "FORBIDDEN_CLIENT_FIELD", severity: "HIGH", uid: "cheater", ip: "10.0.0.9" });
  }
  const tempBan = monitor.isBanned("cheater");
  assert.ok(tempBan && tempBan.permanent === false);

  for (let i = 0; i < 3; i++) {
    monitor.logEvent({ type: "FORBIDDEN_CLIENT_FIELD", severity: "HIGH", uid: "cheater", ip: "10.0.0.9" });
  }
  const permBan = monitor.isBanned("cheater");
  assert.ok(permBan && permBan.permanent === true);
});

test("HTTPS enforcement, auth, refresh rotation with reuse detection, and admin RBAC", async () => {
  const { server, shutdown } = createPolyClashServer({ requireHttps: true });
  await new Promise((resolve) => server.listen(0, "127.0.0.1", resolve));
  const { port } = server.address();

  try {
    // Plain HTTP request rejected with 426 + HSTS header
    const insecure = await httpReq({ port, path: "/health" });
    assert.equal(insecure.status, 426);
    assert.ok(insecure.headers["strict-transport-security"]);

    // With TRUST_PROXY=true + X-Forwarded-Proto: https -> allowed
    const prevTrust = process.env.TRUST_PROXY;
    process.env.TRUST_PROXY = "true";
    const httpsHeaders = { "x-forwarded-proto": "https", "content-type": "application/json" };

    const health = await httpReq({ port, path: "/health", headers: httpsHeaders });
    assert.equal(health.status, 200);

    // Register player
    const reg = await httpReq({
      port,
      method: "POST",
      path: "/api/auth/register",
      headers: httpsHeaders,
      body: { email: "pilot@example.com", password: "ValidPassword123!", displayName: "PilotOne" },
    });
    assert.equal(reg.status, 201);
    assert.ok(reg.json.accessToken);
    assert.ok(reg.json.refreshToken);

    // Non-admin blocked from admin security events endpoint
    const adminDenied = await httpReq({
      port,
      path: "/api/admin/security/events",
      headers: { ...httpsHeaders, authorization: `Bearer ${reg.json.accessToken}` },
    });
    assert.equal(adminDenied.status, 403);

    // Refresh token rotation succeeds once
    const rot1 = await httpReq({
      port,
      method: "POST",
      path: "/api/auth/refresh",
      headers: httpsHeaders,
      body: { refreshToken: reg.json.refreshToken },
    });
    assert.equal(rot1.status, 200);
    assert.ok(rot1.json.refreshToken);

    // Reusing old refresh token triggers revocation
    const reuse = await httpReq({
      port,
      method: "POST",
      path: "/api/auth/refresh",
      headers: httpsHeaders,
      body: { refreshToken: reg.json.refreshToken },
    });
    assert.equal(reuse.status, 401);

    // New token from the same compromised family is also revoked
    const revokedFamily = await httpReq({
      port,
      method: "POST",
      path: "/api/auth/refresh",
      headers: httpsHeaders,
      body: { refreshToken: rot1.json.refreshToken },
    });
    assert.equal(revokedFamily.status, 401);

    process.env.TRUST_PROXY = prevTrust;
  } finally {
    shutdown();
  }
});
