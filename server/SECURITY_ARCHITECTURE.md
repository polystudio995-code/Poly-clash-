# Poly Clash — Authoritative Server-Side Security Architecture

This standalone Node.js package (`server/`) implements a zero-dependency authoritative multiplayer backend for **Poly Clash** where the server is the sole source of truth for game state, authentication, rate limiting, encryption, match-rule validation, and automated anti-cheat enforcement.

> **Scope Note:** This backend package runs independently of the static companion build in `web-release/` and the native Android app's client-coordinated Firestore rules (`firestore.rules`). Connect the web/mobile multiplayer clients to `wss://<your-domain>/ws` and `https://<your-domain>/api/*` when deploying dedicated authoritative game servers.

## Security Layers Implemented

1. **Server-Side Authority & Input Validation (`server/authority.js`)**
   - Fixed **20 Hz** authoritative simulation loop (`FIXED_DT` owned exclusively by the server).
   - Accepts input intents only (`moveX`, `moveY`, `aimAngle`, `firing`, `dash`, `upgradeStat`, `evolve`).
   - Explicitly rejects and logs any client-sent authority fields (`x`, `y`, `hp`, `score`, `xp`, `level`, `kills`, `dmg`, `speed`, `ammo`, `cooldown`, `stats`, `role`, etc.) and prototype keys (`__proto__`, `constructor`, `prototype`).
   - Enforces monotonic packet `seq` numbers to stop replay packets.

2. **Authentication & Session Management (`server/crypto.js`, `server/server.js`)**
   - Per-user salted **scrypt** password hashing with constant-time verification (`crypto.timingSafeEqual`).
   - Short-lived **HS256 JWT** access tokens (15 min) with `iss`, `aud`, `iat`, `exp`, and `jti` checks.
   - Single-use rotating opaque **refresh tokens** stored as SHA-256 hashes; reusing an old token revokes the entire token family immediately.
   - Bearer tokens are sent via `Authorization: Bearer <jwt>` (REST) or `Sec-WebSocket-Protocol: poly-clash-v1, bearer.<jwt>` (WebSocket upgrade) so credentials never leak into URL query logs.

3. **Rate Limiting & Anti-Spam (`server/rate-limiter.js`, `server/ws.js`)**
   - Memory-bounded sliding-window limiters per IP (auth routes: 15/min, general API: 120/min) and per authenticated user (90/min).
   - WebSocket upgrade limits: 20 connects/min/IP, max 4 concurrent sockets/IP, strict Origin allowlist, RFC 6455 client frame masking requirement, 4 KB max payload, 30 messages/sec/user, and max 6 malformed/invalid packets before disconnect.

4. **Secure Transmission & Encryption at Rest (`server/server.js`, `server/crypto.js`)**
   - Native TLS 1.2+ support via `TLS_CERT_PATH`/`TLS_KEY_PATH` (or HTTPS enforced behind a trusted reverse proxy with `TRUST_PROXY=true`).
   - Rejects plaintext HTTP traffic with `426 Upgrade Required` in production mode and sends `Strict-Transport-Security`, `X-Content-Type-Options: nosniff`, `Referrer-Policy: no-referrer`, `Cache-Control: no-store`, and strict `Content-Security-Policy`.
   - Field-level **AES-256-GCM** authenticated encryption at rest (`encryptSensitive` / `decryptSensitive`, fresh 12-byte random IV per record) for sensitive player fields such as email addresses.
   - Strict origin allowlist (`ALLOWED_ORIGINS`) — never emits wildcard `*` CORS headers on authenticated endpoints.

5. **Match Rule Validation (`server/config.js`, `server/authority.js`)**
   - Server computes movement speed from tank class + move-speed stat + dash timer and normalizes oversized input vectors.
   - Server enforces reload cooldowns, projectile speed/damage/penetration/lifetime, collision resolution, XP leveling, stat-point budgets (max 7/stat), valid evolution tree edges, and score-per-second anomaly ceilings.

6. **Logging, Anomaly Scoring & Automated Banning (`server/security-logger.js`)**
   - Redacted structured JSON audit logs (omits passwords, tokens, secrets, raw emails; stores salted IP hashes).
   - Risk score tracker with gradual clean-play decay and automatic escalation: `LOG` → `KICK` (60+) → `TEMP_BAN` (100+, 30 min) → `PERM_BAN` (180+).
   - Admin-only review endpoints: `GET /api/admin/security/events`, `POST /api/admin/bans`, `DELETE /api/admin/bans/:uid`.

## Environment Variables (`server/.env.example`)
Set secrets in your hosting platform's secrets manager (never commit real keys):
- `NODE_ENV=production`
- `REQUIRE_HTTPS=true`
- `TRUST_PROXY=true` (only when behind a trusted TLS-terminating proxy)
- `ALLOWED_ORIGINS=https://your-game-domain.com`
- `JWT_SECRET` (random 32+ char secret supplied via runtime environment; ephemeral in-memory fallback is used only for local tests/dev)
- `DATA_ENCRYPTION_KEY` (64-hex-char 32-byte AES-256 key)
- `ADMIN_EMAIL` (optional initial admin email for manual review APIs)
- `TLS_CERT_PATH` / `TLS_KEY_PATH` (for direct Node TLS termination)

## Running Tests
```bash
node --test server/security.test.js
```

## Production Integration Checklist
- Replace the in-memory `usersByEmailHash`, `usersById`, and `refreshTokens` maps in `server/server.js` with your managed encrypted database (PostgreSQL with TLS + TDE or Firestore via the Admin SDK).
- Keep `firestore.rules` locked down so only the backend Admin SDK writes authoritative match results, scores, and bans once multiplayer traffic moves through this server.
- Run behind a DDoS-protected TLS terminator/load balancer (Cloudflare / Cloud Load Balancing / Nginx) and forward logs to your SIEM/alerting pipeline.
