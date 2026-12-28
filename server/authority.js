"use strict";

const {
  WORLD_WIDTH,
  WORLD_HEIGHT,
  FIXED_DT,
  MAX_PLAYERS_PER_ROOM,
  MAX_STAT_LEVEL,
  MAX_LEVEL,
  BASE_TANK_SPEED,
  SPEED_PER_STAT,
  DASH_SPEED_MULT,
  DASH_DURATION_SEC,
  DASH_COOLDOWN_SEC,
  BASE_RELOAD_SEC,
  RELOAD_REDUCTION_PER_STAT,
  MIN_RELOAD_SEC,
  BASE_BULLET_SPEED,
  BULLET_SPEED_PER_STAT,
  BASE_BULLET_DMG,
  BULLET_DMG_PER_STAT,
  BASE_BULLET_HP,
  BULLET_HP_PER_STAT,
  BASE_MAX_HP,
  HP_PER_STAT,
  MAX_SCORE_PER_SECOND_SOFT,
  STAT_INDEX,
  TANK_CLASSES,
  FORBIDDEN_CLIENT_FIELDS,
} = require("./config");

const FORBIDDEN_FIELD_SET = new Set(FORBIDDEN_CLIENT_FIELDS);

function isFiniteNum(v) {
  return typeof v === "number" && Number.isFinite(v);
}

function clamp(v, lo, hi) {
  return v < lo ? lo : v > hi ? hi : v;
}

function xpForLevel(level) {
  return Math.floor(40 + level * level * 14);
}

function statPointsEarnedForLevel(level) {
  // Levels 1..28 grant 1 point each, plus bonus at 30/33/36/39/42/45/50/55/60 (cap 37).
  const base = Math.min(level, 28);
  const bonus = level >= 30 ? Math.min(9, Math.floor((level - 27) / 3)) : 0;
  return base + bonus;
}

/**
 * Sole authoritative game room for Poly Clash.
 * Clients ONLY transmit input intents; the server owns position, velocity, HP,
 * ammo cooldowns, projectiles, collisions, XP, upgrades, level, and scores.
 */
class AuthoritativeRoom {
  constructor({ roomCode, securityMonitor }) {
    this.roomCode = roomCode;
    this.securityMonitor = securityMonitor;
    this.players = new Map(); // uid -> server-owned player state
    this.projectiles = [];
    this.shapes = [];
    this.nextProjId = 1;
    this.nextShapeId = 1;
    this.tick = 0;
    this._seedShapes(36);
  }

  _seedShapes(count) {
    while (this.shapes.length < count) {
      const roll = Math.random();
      const kind = roll < 0.55 ? "square" : roll < 0.85 ? "triangle" : "pentagon";
      const spec =
        kind === "square"
          ? { r: 16, hp: 18, xp: 12, score: 25 }
          : kind === "triangle"
          ? { r: 19, hp: 36, xp: 28, score: 55 }
          : { r: 26, hp: 110, xp: 130, score: 220 };
      this.shapes.push({
        id: this.nextShapeId++,
        kind,
        x: 100 + Math.random() * (WORLD_WIDTH - 200),
        y: 100 + Math.random() * (WORLD_HEIGHT - 200),
        r: spec.r,
        hp: spec.hp,
        maxHp: spec.hp,
        xp: spec.xp,
        score: spec.score,
      });
    }
  }

  addPlayer({ uid, displayName, ip = null }) {
    if (this.players.size >= MAX_PLAYERS_PER_ROOM) {
      return { ok: false, reason: "ROOM_FULL" };
    }
    const safeName = String(displayName || "Commander")
      .replace(/[^\w \-]/g, "")
      .trim()
      .slice(0, 16) || "Commander";
    const spawnX = 200 + Math.random() * (WORLD_WIDTH - 400);
    const spawnY = 200 + Math.random() * (WORLD_HEIGHT - 400);

    const player = {
      uid,
      ip,
      displayName: safeName,
      x: spawnX,
      y: spawnY,
      vx: 0,
      vy: 0,
      angle: 0,
      r: 22,
      hp: BASE_MAX_HP,
      maxHp: BASE_MAX_HP,
      alive: true,
      tankClass: "tank",
      level: 0,
      xp: 0,
      score: 0,
      kills: 0,
      scoreWindowStartMs: Date.now(),
      scoreInWindow: 0,
      stats: [0, 0, 0, 0, 0, 0, 0, 0], // regen, maxHp, bodyDmg, bSpd, bPen, bDmg, reload, moveSpd
      reloadTimer: 0,
      dashTimer: 0,
      dashCooldown: 0,
      lastSeq: 0,
      input: { moveX: 0, moveY: 0, aimAngle: 0, firing: false, dashRequested: false },
    };
    this.players.set(uid, player);
    return { ok: true, player };
  }

  removePlayer(uid) {
    this.players.delete(uid);
  }

  getAvailableStatPoints(player) {
    const spent = player.stats.reduce((sum, v) => sum + v, 0);
    return Math.max(0, statPointsEarnedForLevel(player.level) - spent);
  }

  /**
   * Validates a raw client packet strictly.
   * Rejects prototype keys, strips/flags forbidden authority fields (x, y, score, hp, etc.),
   * enforces monotonic sequence numbers, and validates move/aim/firing/upgrade intents.
   */
  applyClientInput(uid, rawPacket) {
    const player = this.players.get(uid);
    if (!player) return { ok: false, reason: "UNKNOWN_PLAYER" };
    if (!rawPacket || typeof rawPacket !== "object" || Array.isArray(rawPacket)) {
      this.securityMonitor.logEvent({
        type: "WS_INVALID_FRAME",
        severity: "MEDIUM",
        uid,
        ip: player.ip,
        details: { reason: "non-object input" },
      });
      return { ok: false, reason: "INVALID_PACKET" };
    }

    const keys = Object.keys(rawPacket);
    const tampered = [];
    for (const k of keys) {
      if (k === "__proto__" || k === "constructor" || k === "prototype") {
        this.securityMonitor.logEvent({
          type: "FORBIDDEN_CLIENT_FIELD",
          severity: "HIGH",
          uid,
          ip: player.ip,
          details: { field: "prototype_key" },
        });
        return { ok: false, reason: "FORBIDDEN_KEY" };
      }
      if (FORBIDDEN_FIELD_SET.has(k)) {
        tampered.push(k);
      }
    }

    if (tampered.length > 0) {
      // Do NOT accept client-sent state; log tampering attempt for review / auto-ban.
      this.securityMonitor.logEvent({
        type: "FORBIDDEN_CLIENT_FIELD",
        severity: "HIGH",
        uid,
        ip: player.ip,
        details: { fields: tampered.slice(0, 6).join(",") },
      });
      return { ok: false, reason: "CLIENT_STATE_FORBIDDEN" };
    }

    // Monotonic sequence enforcement prevents replay attacks.
    if (!Number.isInteger(rawPacket.seq) || rawPacket.seq <= player.lastSeq) {
      this.securityMonitor.logEvent({
        type: "REPLAY_PACKET",
        severity: "LOW",
        uid,
        ip: player.ip,
        details: { seq: rawPacket.seq, lastSeq: player.lastSeq },
      });
      return { ok: false, reason: "STALE_OR_INVALID_SEQ" };
    }
    player.lastSeq = rawPacket.seq;

    if (rawPacket.type === "input") {
      let mx = isFiniteNum(rawPacket.moveX) ? rawPacket.moveX : 0;
      let my = isFiniteNum(rawPacket.moveY) ? rawPacket.moveY : 0;
      const mag = Math.hypot(mx, my);
      if (mag > 1.05) {
        this.securityMonitor.logEvent({
          type: "SPEED_VIOLATION",
          severity: "MEDIUM",
          uid,
          ip: player.ip,
          details: { inputMagnitude: Number(mag.toFixed(2)) },
        });
      }
      if (mag > 1) {
        mx /= mag;
        my /= mag;
      }

      player.input.moveX = mx;
      player.input.moveY = my;
      if (isFiniteNum(rawPacket.aimAngle)) {
        player.input.aimAngle = Math.atan2(Math.sin(rawPacket.aimAngle), Math.cos(rawPacket.aimAngle));
      }
      player.input.firing = rawPacket.firing === true;
      if (rawPacket.dash === true) {
        player.input.dashRequested = true;
      }
      return { ok: true };
    }

    if (rawPacket.type === "upgradeStat") {
      const idx = rawPacket.statIndex;
      if (!Number.isInteger(idx) || idx < 0 || idx > 7) {
        this.securityMonitor.logEvent({
          type: "INVALID_UPGRADE",
          severity: "MEDIUM",
          uid,
          ip: player.ip,
          details: { reason: "stat_index_out_of_range", idx },
        });
        return { ok: false, reason: "INVALID_STAT_INDEX" };
      }
      if (this.getAvailableStatPoints(player) <= 0 || player.stats[idx] >= MAX_STAT_LEVEL) {
        this.securityMonitor.logEvent({
          type: "INVALID_UPGRADE",
          severity: "MEDIUM",
          uid,
          ip: player.ip,
          details: { reason: "insufficient_points_or_maxed", idx, level: player.level },
        });
        return { ok: false, reason: "UPGRADE_NOT_ALLOWED" };
      }
      player.stats[idx] += 1;
      const newMaxHp = BASE_MAX_HP + player.stats[STAT_INDEX.MAX_HP] * HP_PER_STAT;
      if (newMaxHp > player.maxHp) {
        player.hp = Math.min(newMaxHp, player.hp + (newMaxHp - player.maxHp));
        player.maxHp = newMaxHp;
      }
      return { ok: true };
    }

    if (rawPacket.type === "evolve") {
      const target = rawPacket.targetClass;
      const currentSpec = TANK_CLASSES[player.tankClass];
      const nextSpec = typeof target === "string" ? TANK_CLASSES[target] : null;
      if (!nextSpec || !currentSpec || !currentSpec.next.includes(target) || player.level < nextSpec.minLevel) {
        this.securityMonitor.logEvent({
          type: "INVALID_UPGRADE",
          severity: "HIGH",
          uid,
          ip: player.ip,
          details: { reason: "illegal_evolution", from: player.tankClass, to: String(target) },
        });
        return { ok: false, reason: "EVOLUTION_NOT_ALLOWED" };
      }
      player.tankClass = target;
      return { ok: true };
    }

    return { ok: false, reason: "UNKNOWN_ACTION" };
  }

  _awardScoreAndXp(player, scoreDelta, xpDelta) {
    if (scoreDelta <= 0 && xpDelta <= 0) return;
    const now = Date.now();
    if (now - player.scoreWindowStartMs >= 1000) {
      player.scoreWindowStartMs = now;
      player.scoreInWindow = 0;
    }
    player.scoreInWindow += scoreDelta;
    if (player.scoreInWindow > MAX_SCORE_PER_SECOND_SOFT) {
      this.securityMonitor.logEvent({
        type: "SCORE_JUMP_ANOMALY",
        severity: "CRITICAL",
        uid: player.uid,
        ip: player.ip,
        details: { scorePerSec: player.scoreInWindow },
      });
      return;
    }

    player.score += scoreDelta;
    player.xp += xpDelta;
    while (player.level < MAX_LEVEL && player.xp >= xpForLevel(player.level + 1)) {
      player.xp -= xpForLevel(player.level + 1);
      player.level += 1;
    }
  }

  step(dt = FIXED_DT) {
    const safeDt = clamp(dt, 0.001, FIXED_DT * 1.5);
    this.tick += 1;

    // 1. Update players strictly from server-owned state & validated intents.
    for (const p of this.players.values()) {
      if (!p.alive) continue;
      const spec = TANK_CLASSES[p.tankClass] || TANK_CLASSES.tank;

      p.reloadTimer = Math.max(0, p.reloadTimer - safeDt);
      p.dashCooldown = Math.max(0, p.dashCooldown - safeDt);
      p.dashTimer = Math.max(0, p.dashTimer - safeDt);

      if (p.input.dashRequested && p.dashCooldown <= 0) {
        p.dashTimer = DASH_DURATION_SEC;
        p.dashCooldown = DASH_COOLDOWN_SEC;
      }
      p.input.dashRequested = false;

      const maxSpeed =
        (BASE_TANK_SPEED + p.stats[STAT_INDEX.MOVE_SPEED] * SPEED_PER_STAT) *
        spec.speedMult *
        (p.dashTimer > 0 ? DASH_SPEED_MULT : 1.0);

      p.vx = p.input.moveX * maxSpeed;
      p.vy = p.input.moveY * maxSpeed;
      p.x = clamp(p.x + p.vx * safeDt, p.r, WORLD_WIDTH - p.r);
      p.y = clamp(p.y + p.vy * safeDt, p.r, WORLD_HEIGHT - p.r);
      p.angle = p.input.aimAngle;

      // Passive HP regen
      p.hp = Math.min(p.maxHp, p.hp + (1.4 + p.stats[STAT_INDEX.REGEN] * 1.6) * safeDt);

      // Authoritative firing cooldown & projectile creation
      if (p.input.firing && p.reloadTimer <= 0) {
        const reloadSec =
          Math.max(MIN_RELOAD_SEC, BASE_RELOAD_SEC - p.stats[STAT_INDEX.RELOAD] * RELOAD_REDUCTION_PER_STAT) *
          spec.reloadMult;
        p.reloadTimer = reloadSec;

        const projSpeed = BASE_BULLET_SPEED + p.stats[STAT_INDEX.BULLET_SPEED] * BULLET_SPEED_PER_STAT;
        const projDmg = (BASE_BULLET_DMG + p.stats[STAT_INDEX.BULLET_DMG] * BULLET_DMG_PER_STAT) * spec.dmgMult;
        const projHp = BASE_BULLET_HP + p.stats[STAT_INDEX.BULLET_PEN] * BULLET_HP_PER_STAT;

        const barrels = spec.barrels;
        for (let b = 0; b < barrels; b++) {
          const offset = barrels === 1 ? 0 : ((b / (barrels - 1)) - 0.5) * 0.45;
          const ang = p.angle + offset;
          this.projectiles.push({
            id: this.nextProjId++,
            ownerUid: p.uid,
            isTrap: spec.trap,
            x: p.x + Math.cos(ang) * (p.r + 12),
            y: p.y + Math.sin(ang) * (p.r + 12),
            vx: Math.cos(ang) * projSpeed,
            vy: Math.sin(ang) * projSpeed,
            r: spec.trap ? 16 : 9,
            dmg: projDmg,
            hp: projHp,
            life: spec.trap ? 8.0 : 2.2,
          });
        }
      }
    }

    // 2. Advance projectiles & run authoritative hit checks against shapes and enemy players.
    for (let i = this.projectiles.length - 1; i >= 0; i--) {
      const pr = this.projectiles[i];
      pr.x += pr.vx * safeDt;
      pr.y += pr.vy * safeDt;
      if (pr.isTrap) {
        pr.vx *= 0.9;
        pr.vy *= 0.9;
      }
      pr.life -= safeDt;

      let expired =
        pr.life <= 0 ||
        pr.hp <= 0 ||
        pr.x < 0 ||
        pr.x > WORLD_WIDTH ||
        pr.y < 0 ||
        pr.y > WORLD_HEIGHT;

      if (!expired) {
        for (let s = this.shapes.length - 1; s >= 0; s--) {
          const sh = this.shapes[s];
          const dx = pr.x - sh.x;
          const dy = pr.y - sh.y;
          const hitR = pr.r + sh.r;
          if (dx * dx + dy * dy <= hitR * hitR) {
            sh.hp -= pr.dmg;
            pr.hp -= 8;
            if (sh.hp <= 0) {
              const owner = this.players.get(pr.ownerUid);
              if (owner) this._awardScoreAndXp(owner, sh.score, sh.xp);
              this.shapes.splice(s, 1);
            }
            if (pr.hp <= 0) {
              expired = true;
              break;
            }
          }
        }
      }

      if (!expired) {
        for (const target of this.players.values()) {
          if (!target.alive || target.uid === pr.ownerUid) continue;
          const dx = pr.x - target.x;
          const dy = pr.y - target.y;
          const hitR = pr.r + target.r;
          if (dx * dx + dy * dy <= hitR * hitR) {
            target.hp -= pr.dmg;
            pr.hp -= 12;
            if (target.hp <= 0) {
              target.hp = 0;
              target.alive = false;
              const attacker = this.players.get(pr.ownerUid);
              if (attacker) {
                attacker.kills += 1;
                this._awardScoreAndXp(attacker, 500 + target.level * 120, 220);
              }
            }
            if (pr.hp <= 0) {
              expired = true;
              break;
            }
          }
        }
      }

      if (expired) {
        this.projectiles.splice(i, 1);
      }
    }

    if (this.shapes.length < 30) {
      this._seedShapes(36);
    }
  }

  getSnapshotFor(viewerUid) {
    const players = [];
    for (const p of this.players.values()) {
      players.push({
        uid: p.uid,
        name: p.displayName,
        x: Math.round(p.x * 10) / 10,
        y: Math.round(p.y * 10) / 10,
        angle: Math.round(p.angle * 1000) / 1000,
        hp: Math.round(p.hp),
        maxHp: p.maxHp,
        alive: p.alive,
        tankClass: p.tankClass,
        level: p.level,
        score: p.score,
        kills: p.kills,
        availableStatPoints: p.uid === viewerUid ? this.getAvailableStatPoints(p) : undefined,
      });
    }
    return {
      type: "snapshot",
      tick: this.tick,
      roomCode: this.roomCode,
      players,
      shapes: this.shapes.map((s) => ({
        id: s.id,
        kind: s.kind,
        x: Math.round(s.x),
        y: Math.round(s.y),
        r: s.r,
        hp: Math.round(s.hp),
        maxHp: s.maxHp,
      })),
      projectiles: this.projectiles.map((pr) => ({
        id: pr.id,
        x: Math.round(pr.x),
        y: Math.round(pr.y),
        r: pr.r,
        isTrap: pr.isTrap,
      })),
    };
  }
}

module.exports = {
  AuthoritativeRoom,
  xpForLevel,
  statPointsEarnedForLevel,
};
