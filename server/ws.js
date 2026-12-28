"use strict";

const crypto = require("crypto");
const { MAX_WS_PAYLOAD_BYTES, RATE_LIMITS, ALLOWED_ORIGINS, isProduction } = require("./config");
const { verifyJwt } = require("./crypto");
const { SlidingWindowRateLimiter, ConnectionTracker } = require("./rate-limiter");

const WS_MAGIC_GUID = "258EAFA5-E914-47DA-9571-C5AB0DC85B11";

function encodeTextFrame(text) {
  const payload = Buffer.from(text, "utf8");
  let header;
  if (payload.length < 126) {
    header = Buffer.alloc(2);
    header[0] = 0x81;
    header[1] = payload.length;
  } else if (payload.length < 65536) {
    header = Buffer.alloc(4);
    header[0] = 0x81;
    header[1] = 126;
    header.writeUInt16BE(payload.length, 2);
  } else {
    header = Buffer.alloc(10);
    header[0] = 0x81;
    header[1] = 127;
    header.writeBigUInt64BE(BigInt(payload.length), 2);
  }
  return Buffer.concat([header, payload]);
}

function encodeControlFrame(opcode) {
  return Buffer.from([0x80 | opcode, 0x00]);
}

/**
 * Extracts bearer token from Authorization header or Sec-WebSocket-Protocol subprotocol
 * (e.g., "poly-clash-v1, bearer.<jwt>") so credentials never leak into URL query logs.
 */
function extractUpgradeToken(req) {
  const auth = req.headers.authorization || "";
  if (auth.startsWith("Bearer ")) {
    return { token: auth.slice(7).trim(), protocol: null };
  }
  const protoHeader = req.headers["sec-websocket-protocol"] || "";
  const parts = String(protoHeader)
    .split(",")
    .map((p) => p.trim())
    .filter(Boolean);
  for (const part of parts) {
    if (part.startsWith("bearer.")) {
      return { token: part.slice("bearer.".length), protocol: "poly-clash-v1" };
    }
  }
  return { token: null, protocol: null };
}

function isOriginAllowed(req) {
  const origin = req.headers.origin;
  if (!origin) return !isProduction;
  if (ALLOWED_ORIGINS.size === 0) return !isProduction;
  return ALLOWED_ORIGINS.has(origin);
}

/**
 * Zero-dependency RFC 6455 WebSocket handler with JWT auth, Origin validation,
 * per-IP concurrency limits, frame masking enforcement, max payload size, and spam protection.
 */
function attachWebSocketServer({ server, room, securityMonitor, getClientIp }) {
  const connectLimiter = new SlidingWindowRateLimiter({
    maxRequests: RATE_LIMITS.wsConnectPerMinutePerIp,
    windowMs: 60 * 1000,
  });
  const connTracker = new ConnectionTracker(RATE_LIMITS.wsMaxConcurrentPerIp);
  const clients = new Map(); // socket -> { uid, ip, msgLimiter, invalidCount }

  function rejectUpgrade(socket, code, reason) {
    socket.write(`HTTP/1.1 ${code} ${reason}\r\nConnection: close\r\nContent-Length: 0\r\n\r\n`);
    socket.destroy();
  }

  server.on("upgrade", (req, socket) => {
    const ip = getClientIp(req);

    let reqPath;
    try {
      reqPath = new URL(req.url || "/", "https://localhost").pathname;
    } catch {
      return rejectUpgrade(socket, 400, "Bad Request");
    }
    if (reqPath !== "/ws") {
      return rejectUpgrade(socket, 404, "Not Found");
    }
    if (!isOriginAllowed(req)) {
      securityMonitor.logEvent({
        type: "AUTH_BRUTE_FORCE",
        severity: "MEDIUM",
        ip,
        details: { reason: "disallowed_ws_origin" },
      });
      return rejectUpgrade(socket, 403, "Forbidden");
    }
    if (!connectLimiter.consume(ip).allowed) {
      securityMonitor.logEvent({
        type: "RAPID_RECONNECT",
        severity: "HIGH",
        ip,
        details: { reason: "ws_connect_rate_limit" },
      });
      return rejectUpgrade(socket, 429, "Too Many Requests");
    }
    if (!connTracker.tryAcquire(ip)) {
      securityMonitor.logEvent({
        type: "RAPID_RECONNECT",
        severity: "HIGH",
        ip,
        details: { reason: "ws_max_concurrent_ip" },
      });
      return rejectUpgrade(socket, 429, "Too Many Connections");
    }

    const { token, protocol } = extractUpgradeToken(req);
    const claims = verifyJwt(token);
    if (!claims) {
      connTracker.release(ip);
      securityMonitor.logEvent({
        type: "AUTH_BRUTE_FORCE",
        severity: "MEDIUM",
        ip,
        details: { reason: "invalid_ws_jwt" },
      });
      return rejectUpgrade(socket, 401, "Unauthorized");
    }

    const activeBan = securityMonitor.isBanned(claims.sub, ip);
    if (activeBan) {
      connTracker.release(ip);
      return rejectUpgrade(socket, 403, "Account Suspended");
    }

    const wsKey = req.headers["sec-websocket-key"];
    if (typeof wsKey !== "string" || !wsKey) {
      connTracker.release(ip);
      return rejectUpgrade(socket, 400, "Bad Request");
    }

    const accept = crypto
      .createHash("sha1")
      .update(wsKey + WS_MAGIC_GUID)
      .digest("base64");

    const responseHeaders = [
      "HTTP/1.1 101 Switching Protocols",
      "Upgrade: websocket",
      "Connection: Upgrade",
      `Sec-WebSocket-Accept: ${accept}`,
    ];
    if (protocol) {
      responseHeaders.push(`Sec-WebSocket-Protocol: ${protocol}`);
    }
    socket.write(`${responseHeaders.join("\r\n")}\r\n\r\n`);

    const added = room.addPlayer({ uid: claims.sub, displayName: claims.name || "Commander", ip });
    if (!added.ok) {
      socket.write(encodeControlFrame(0x8));
      socket.end();
      connTracker.release(ip);
      return;
    }

    const msgLimiter = new SlidingWindowRateLimiter({
      maxRequests: RATE_LIMITS.wsMaxMessagesPerSecond,
      windowMs: 1000,
    });
    const clientState = { uid: claims.sub, ip, msgLimiter, invalidCount: 0, buffer: Buffer.alloc(0) };
    clients.set(socket, clientState);

    let cleaned = false;
    function cleanup() {
      if (cleaned) return;
      cleaned = true;
      msgLimiter.destroy();
      room.removePlayer(clientState.uid);
      clients.delete(socket);
      connTracker.release(ip);
    }

    socket.on("close", cleanup);
    socket.on("error", cleanup);

    socket.on("data", (chunk) => {
      if (clientState.buffer.length + chunk.length > MAX_WS_PAYLOAD_BYTES * 2) {
        securityMonitor.logEvent({
          type: "WS_SPAM",
          severity: "HIGH",
          uid: clientState.uid,
          ip: clientState.ip,
          details: { reason: "buffer_overflow_attempt" },
        });
        socket.destroy();
        return;
      }
      clientState.buffer = Buffer.concat([clientState.buffer, chunk]);

      while (clientState.buffer.length >= 2) {
        const b0 = clientState.buffer[0];
        const b1 = clientState.buffer[1];
        const opcode = b0 & 0x0f;
        const masked = (b1 & 0x80) !== 0;
        let payloadLen = b1 & 0x7f;
        let offset = 2;

        // RFC 6455 requires all client-to-server frames to be masked.
        if (!masked) {
          securityMonitor.logEvent({
            type: "WS_INVALID_FRAME",
            severity: "HIGH",
            uid: clientState.uid,
            ip: clientState.ip,
            details: { reason: "unmasked_client_frame" },
          });
          socket.destroy();
          return;
        }

        if (payloadLen === 126) {
          if (clientState.buffer.length < 4) return;
          payloadLen = clientState.buffer.readUInt16BE(2);
          offset = 4;
        } else if (payloadLen === 127) {
          securityMonitor.logEvent({
            type: "WS_INVALID_FRAME",
            severity: "HIGH",
            uid: clientState.uid,
            ip: clientState.ip,
            details: { reason: "oversized_64bit_frame" },
          });
          socket.destroy();
          return;
        }

        if (payloadLen > MAX_WS_PAYLOAD_BYTES) {
          securityMonitor.logEvent({
            type: "WS_SPAM",
            severity: "HIGH",
            uid: clientState.uid,
            ip: clientState.ip,
            details: { reason: "payload_exceeds_limit", payloadLen },
          });
          socket.destroy();
          return;
        }

        if (clientState.buffer.length < offset + 4 + payloadLen) return;

        const mask = clientState.buffer.subarray(offset, offset + 4);
        const payload = Buffer.from(clientState.buffer.subarray(offset + 4, offset + 4 + payloadLen));
        clientState.buffer = clientState.buffer.subarray(offset + 4 + payloadLen);

        for (let i = 0; i < payload.length; i++) {
          payload[i] ^= mask[i & 3];
        }

        if (opcode === 0x8) {
          socket.write(encodeControlFrame(0x8));
          socket.end();
          return;
        }
        if (opcode === 0x9) {
          socket.write(encodeControlFrame(0xa)); // Pong
          continue;
        }
        if (opcode !== 0x1) continue;

        if (!msgLimiter.consume(clientState.uid).allowed) {
          const ev = securityMonitor.logEvent({
            type: "WS_SPAM",
            severity: "HIGH",
            uid: clientState.uid,
            ip: clientState.ip,
            details: { reason: "message_rate_exceeded" },
          });
          if (ev.action !== "LOG") {
            socket.destroy();
            return;
          }
          continue;
        }

        let parsed;
        try {
          parsed = JSON.parse(payload.toString("utf8"));
        } catch {
          clientState.invalidCount += 1;
          securityMonitor.logEvent({
            type: "WS_INVALID_FRAME",
            severity: "MEDIUM",
            uid: clientState.uid,
            ip: clientState.ip,
            details: { reason: "malformed_json" },
          });
          if (clientState.invalidCount >= RATE_LIMITS.wsMaxInvalidMessages) {
            socket.destroy();
            return;
          }
          continue;
        }

        const result = room.applyClientInput(clientState.uid, parsed);
        if (!result.ok) {
          clientState.invalidCount += 1;
          if (securityMonitor.isBanned(clientState.uid, clientState.ip) ||
              clientState.invalidCount >= RATE_LIMITS.wsMaxInvalidMessages) {
            socket.write(encodeTextFrame(JSON.stringify({ type: "error", reason: "DISCONNECTED_POLICY" })));
            socket.destroy();
            return;
          }
        }
      }
    });
  });

  function broadcastSnapshots() {
    for (const [socket, state] of clients.entries()) {
      if (socket.destroyed) continue;
      if (securityMonitor.isBanned(state.uid, state.ip)) {
        socket.write(encodeTextFrame(JSON.stringify({ type: "error", reason: "SUSPENDED" })));
        socket.destroy();
        continue;
      }
      const snap = room.getSnapshotFor(state.uid);
      socket.write(encodeTextFrame(JSON.stringify(snap)));
    }
  }

  function close() {
    connectLimiter.destroy();
    for (const socket of clients.keys()) {
      socket.destroy();
    }
    clients.clear();
  }

  return { broadcastSnapshots, close, activeCount: () => clients.size };
}

module.exports = {
  attachWebSocketServer,
  encodeTextFrame,
};
