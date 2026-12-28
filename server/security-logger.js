"use strict";

const { hashIp } = require("./crypto");

const RISK_POINTS = Object.freeze({
  FORBIDDEN_CLIENT_FIELD: 30,
  SPEED_VIOLATION: 25,
  FIRE_RATE_VIOLATION: 15,
  INVALID_UPGRADE: 20,
  SCORE_JUMP_ANOMALY: 50,
  RATE_LIMIT_HIT: 12,
  WS_SPAM: 20,
  WS_INVALID_FRAME: 25,
  REPLAY_PACKET: 15,
  AUTH_BRUTE_FORCE: 18,
  RAPID_RECONNECT: 14,
});

const KICK_THRESHOLD = 60;
const TEMP_BAN_THRESHOLD = 100;
const PERM_BAN_THRESHOLD = 180;
const TEMP_BAN_MS = 30 * 60 * 1000;
const MAX_STORED_EVENTS = 1000;

/**
 * Structured audit logger, anomaly risk scorer, and automated enforcement engine.
 * Never logs raw passwords, JWTs, refresh tokens, or raw IP addresses.
 */
class SecurityMonitor {
  constructor({ onOutput = null } = {}) {
    this.onOutput = onOutput;
    this.events = [];
    this.riskByKey = new Map(); // uid or ipHash -> { score, lastAt }
    this.bans = new Map(); // uid or ipHash -> { reason, permanent, expiresAt, createdAt, createdBy }
  }

  _decayRisk(record) {
    const now = Date.now();
    const elapsedMin = Math.max(0, (now - record.lastAt) / 60000);
    // Decay 10 risk points per minute of clean play
    record.score = Math.max(0, record.score - elapsedMin * 10);
    record.lastAt = now;
  }

  logEvent({ type, severity = "MEDIUM", uid = null, ip = null, details = {} }) {
    const ipHash = ip ? hashIp(ip) : null;
    const riskKey = uid || ipHash || "anonymous";
    const weight = RISK_POINTS[type] || 10;

    let risk = this.riskByKey.get(riskKey);
    if (!risk) {
      risk = { score: 0, lastAt: Date.now() };
      this.riskByKey.set(riskKey, risk);
    }
    this._decayRisk(risk);
    risk.score += weight;

    let action = "LOG";
    if (risk.score >= PERM_BAN_THRESHOLD) {
      action = "PERM_BAN";
      this.ban(riskKey, `Automated permanent ban: ${type} (risk=${Math.round(risk.score)})`, true, "system");
    } else if (risk.score >= TEMP_BAN_THRESHOLD) {
      action = "TEMP_BAN";
      this.ban(riskKey, `Automated temp ban: ${type} (risk=${Math.round(risk.score)})`, false, "system");
    } else if (risk.score >= KICK_THRESHOLD) {
      action = "KICK";
    }

    const sanitizedDetails = {};
    for (const [k, v] of Object.entries(details)) {
      if (/password|token|secret|authorization|cookie|email/i.test(k)) continue;
      sanitizedDetails[k] = typeof v === "string" ? v.slice(0, 120) : v;
    }

    const record = {
      id: `${Date.now().toString(36)}-${this.events.length}`,
      ts: new Date().toISOString(),
      type,
      severity,
      uid: uid || null,
      ipHash,
      riskScore: Math.round(risk.score),
      action,
      details: sanitizedDetails,
    };

    this.events.push(record);
    if (this.events.length > MAX_STORED_EVENTS) {
      this.events.shift();
    }
    if (typeof this.onOutput === "function") {
      this.onOutput(record);
    }
    return record;
  }

  ban(key, reason, permanent = false, createdBy = "system") {
    this.bans.set(key, {
      key,
      reason: String(reason).slice(0, 160),
      permanent: Boolean(permanent),
      createdAt: new Date().toISOString(),
      expiresAt: permanent ? null : Date.now() + TEMP_BAN_MS,
      createdBy,
    });
  }

  unban(key) {
    return this.bans.delete(key);
  }

  isBanned(uid, ip = null) {
    const keys = [];
    if (uid) keys.push(uid);
    if (ip) keys.push(hashIp(ip));
    const now = Date.now();
    for (const key of keys) {
      const entry = this.bans.get(key);
      if (!entry) continue;
      if (!entry.permanent && entry.expiresAt && entry.expiresAt <= now) {
        this.bans.delete(key);
        continue;
      }
      return entry;
    }
    return null;
  }

  listEvents({ limit = 100, severity = null } = {}) {
    const safeLimit = Math.min(Math.max(1, Number(limit) || 100), 500);
    const filtered = severity ? this.events.filter((e) => e.severity === severity) : this.events;
    return filtered.slice(-safeLimit).reverse();
  }

  listBans() {
    const now = Date.now();
    const out = [];
    for (const [key, entry] of this.bans.entries()) {
      if (!entry.permanent && entry.expiresAt && entry.expiresAt <= now) {
        this.bans.delete(key);
        continue;
      }
      out.push(entry);
    }
    return out;
  }
}

module.exports = {
  SecurityMonitor,
  RISK_POINTS,
  KICK_THRESHOLD,
  TEMP_BAN_THRESHOLD,
  PERM_BAN_THRESHOLD,
};
