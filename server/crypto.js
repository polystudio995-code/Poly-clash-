"use strict";

const crypto = require("crypto");
const {
  JWT_SECRET,
  JWT_ISSUER,
  JWT_AUDIENCE,
  ACCESS_TOKEN_TTL_SEC,
  DATA_ENCRYPTION_KEY,
} = require("./config");

function b64urlEncode(buf) {
  return Buffer.from(buf)
    .toString("base64")
    .replace(/\+/g, "-")
    .replace(/\//g, "_")
    .replace(/=+$/g, "");
}

function b64urlDecode(str) {
  if (typeof str !== "string" || !/^[A-Za-z0-9\-_]+$/.test(str)) {
    return null;
  }
  const padded = str.replace(/-/g, "+").replace(/_/g, "/") + "===".slice((str.length + 3) % 4);
  return Buffer.from(padded, "base64");
}

function safeEqualString(a, b) {
  if (typeof a !== "string" || typeof b !== "string") return false;
  const bufA = Buffer.from(a, "utf8");
  const bufB = Buffer.from(b, "utf8");
  if (bufA.length !== bufB.length) return false;
  return crypto.timingSafeEqual(bufA, bufB);
}

// Per-user salted scrypt password hashing.
function hashPassword(password) {
  if (typeof password !== "string" || password.length < 8 || password.length > 128) {
    throw new Error("Password must be 8-128 characters.");
  }
  const salt = crypto.randomBytes(16).toString("hex");
  const derived = crypto.scryptSync(password, salt, 64, { N: 16384, r: 8, p: 1 }).toString("hex");
  return `scrypt$${salt}$${derived}`;
}

function verifyPassword(password, storedHash) {
  if (typeof password !== "string" || typeof storedHash !== "string") return false;
  const parts = storedHash.split("$");
  if (parts.length !== 3 || parts[0] !== "scrypt") return false;
  const [, salt, expectedHex] = parts;
  if (!salt || !expectedHex || !/^[0-9a-f]+$/.test(expectedHex)) return false;
  const derived = crypto.scryptSync(password, salt, expectedHex.length / 2, { N: 16384, r: 8, p: 1 });
  const expected = Buffer.from(expectedHex, "hex");
  if (derived.length !== expected.length) return false;
  return crypto.timingSafeEqual(derived, expected);
}

// HS256 JWT signing & strict verification.
function signJwt(payload, ttlSec = ACCESS_TOKEN_TTL_SEC) {
  const nowSec = Math.floor(Date.now() / 1000);
  const header = b64urlEncode(JSON.stringify({ alg: "HS256", typ: "JWT" }));
  const body = b64urlEncode(
    JSON.stringify({
      ...payload,
      iss: JWT_ISSUER,
      aud: JWT_AUDIENCE,
      iat: nowSec,
      exp: nowSec + ttlSec,
      jti: crypto.randomBytes(12).toString("hex"),
    })
  );
  const sig = crypto
    .createHmac("sha256", JWT_SECRET)
    .update(`${header}.${body}`)
    .digest();
  return `${header}.${body}.${b64urlEncode(sig)}`;
}

function verifyJwt(token) {
  if (typeof token !== "string") return null;
  const parts = token.split(".");
  if (parts.length !== 3) return null;
  const [headerB64, bodyB64, sigB64] = parts;
  const headerBuf = b64urlDecode(headerB64);
  const bodyBuf = b64urlDecode(bodyB64);
  const sigBuf = b64urlDecode(sigB64);
  if (!headerBuf || !bodyBuf || !sigBuf) return null;

  let header;
  let payload;
  try {
    header = JSON.parse(headerBuf.toString("utf8"));
    payload = JSON.parse(bodyBuf.toString("utf8"));
  } catch {
    return null;
  }
  if (!header || header.alg !== "HS256" || header.typ !== "JWT") return null;

  const expectedSig = crypto
    .createHmac("sha256", JWT_SECRET)
    .update(`${headerB64}.${bodyB64}`)
    .digest();
  if (expectedSig.length !== sigBuf.length || !crypto.timingSafeEqual(expectedSig, sigBuf)) {
    return null;
  }

  const nowSec = Math.floor(Date.now() / 1000);
  if (
    !payload ||
    typeof payload.sub !== "string" ||
    payload.iss !== JWT_ISSUER ||
    payload.aud !== JWT_AUDIENCE ||
    typeof payload.exp !== "number" ||
    payload.exp <= nowSec
  ) {
    return null;
  }
  return payload;
}

function createRefreshToken() {
  return crypto.randomBytes(32).toString("base64url");
}

function sha256Hex(value) {
  return crypto.createHash("sha256").update(String(value)).digest("hex");
}

// AES-256-GCM authenticated encryption at rest for sensitive player records.
function encryptSensitive(plaintext) {
  const iv = crypto.randomBytes(12);
  const cipher = crypto.createCipheriv("aes-256-gcm", DATA_ENCRYPTION_KEY, iv);
  const encrypted = Buffer.concat([cipher.update(String(plaintext), "utf8"), cipher.final()]);
  const tag = cipher.getAuthTag();
  return `${iv.toString("base64")}.${tag.toString("base64")}.${encrypted.toString("base64")}`;
}

function decryptSensitive(envelope) {
  if (typeof envelope !== "string") return null;
  const parts = envelope.split(".");
  if (parts.length !== 3) return null;
  try {
    const iv = Buffer.from(parts[0], "base64");
    const tag = Buffer.from(parts[1], "base64");
    const ciphertext = Buffer.from(parts[2], "base64");
    if (iv.length !== 12 || tag.length !== 16) return null;
    const decipher = crypto.createDecipheriv("aes-256-gcm", DATA_ENCRYPTION_KEY, iv);
    decipher.setAuthTag(tag);
    return Buffer.concat([decipher.update(ciphertext), decipher.final()]).toString("utf8");
  } catch {
    return null;
  }
}

function maskEmail(email) {
  if (typeof email !== "string" || !email.includes("@")) return "[redacted]";
  const [local, domain] = email.split("@");
  return `${local.slice(0, 1)}***@${domain}`;
}

function hashIp(ip) {
  return sha256Hex(`${ip || "unknown"}:${JWT_SECRET.slice(0, 16)}`).slice(0, 16);
}

module.exports = {
  safeEqualString,
  hashPassword,
  verifyPassword,
  signJwt,
  verifyJwt,
  createRefreshToken,
  sha256Hex,
  encryptSensitive,
  decryptSensitive,
  maskEmail,
  hashIp,
};
