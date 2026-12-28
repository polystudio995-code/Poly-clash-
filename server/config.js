"use strict";

const crypto = require("crypto");

// Never hardcode secrets. In production, supply these via server environment / secrets manager.
const isProduction = process.env.NODE_ENV === "production";

const JWT_SECRET =
  process.env.JWT_SECRET && process.env.JWT_SECRET.length >= 32
    ? process.env.JWT_SECRET
    : crypto.randomBytes(32).toString("hex");

const DATA_ENCRYPTION_KEY_RAW = process.env.DATA_ENCRYPTION_KEY || "";
const DATA_ENCRYPTION_KEY = /^[0-9a-fA-F]{64}$/.test(DATA_ENCRYPTION_KEY_RAW)
  ? Buffer.from(DATA_ENCRYPTION_KEY_RAW, "hex")
  : crypto.randomBytes(32);

const ALLOWED_ORIGINS = new Set(
  (process.env.ALLOWED_ORIGINS || "")
    .split(",")
    .map((s) => s.trim())
    .filter(Boolean)
);

const PORT = Number.parseInt(process.env.PORT || "8443", 10);
const HOST = process.env.HOST || "0.0.0.0";
const REQUIRE_HTTPS =
  isProduction || process.env.REQUIRE_HTTPS === "true";

// Authoritative game rules (single source of truth on the server).
const WORLD_WIDTH = 2800;
const WORLD_HEIGHT = 2800;
const TICK_RATE_HZ = 20;
const FIXED_DT = 1 / TICK_RATE_HZ;
const MAX_PLAYERS_PER_ROOM = 16;
const MAX_STAT_LEVEL = 7;
const MAX_LEVEL = 60;
const MAX_INPUT_BYTES = 2048;
const MAX_HTTP_BODY_BYTES = 16 * 1024;
const MAX_WS_PAYLOAD_BYTES = 4 * 1024;

const BASE_TANK_SPEED = 240; // px/sec at move-speed stat 0
const SPEED_PER_STAT = 28;
const DASH_SPEED_MULT = 2.6;
const DASH_DURATION_SEC = 0.22;
const DASH_COOLDOWN_SEC = 4.0;
const BASE_RELOAD_SEC = 0.48;
const RELOAD_REDUCTION_PER_STAT = 0.042;
const MIN_RELOAD_SEC = 0.08;
const BASE_BULLET_SPEED = 440;
const BULLET_SPEED_PER_STAT = 48;
const BASE_BULLET_DMG = 11;
const BULLET_DMG_PER_STAT = 4.5;
const BASE_BULLET_HP = 12;
const BULLET_HP_PER_STAT = 7;
const BASE_MAX_HP = 100;
const HP_PER_STAT = 25;
const MAX_SCORE_PER_SECOND_SOFT = 18000;

const STAT_INDEX = Object.freeze({
  REGEN: 0,
  MAX_HP: 1,
  BODY_DMG: 2,
  BULLET_SPEED: 3,
  BULLET_PEN: 4,
  BULLET_DMG: 5,
  RELOAD: 6,
  MOVE_SPEED: 7,
});

const TANK_CLASSES = Object.freeze({
  tank: Object.freeze({ minLevel: 0, next: ["twin", "sniper", "machine", "flank"], speedMult: 1.0, reloadMult: 1.0, dmgMult: 1.0, barrels: 1, trap: false }),
  twin: Object.freeze({ minLevel: 15, next: ["triple", "quad"], speedMult: 1.0, reloadMult: 0.95, dmgMult: 0.72, barrels: 2, trap: false }),
  sniper: Object.freeze({ minLevel: 15, next: ["trapper", "assault"], speedMult: 1.0, reloadMult: 1.45, dmgMult: 1.45, barrels: 1, trap: false }),
  machine: Object.freeze({ minLevel: 15, next: ["sprayer"], speedMult: 1.02, reloadMult: 0.65, dmgMult: 0.72, barrels: 1, trap: false }),
  flank: Object.freeze({ minLevel: 15, next: ["quad", "booster"], speedMult: 1.04, reloadMult: 1.0, dmgMult: 0.92, barrels: 2, trap: false }),
  triple: Object.freeze({ minLevel: 30, next: ["penta"], speedMult: 0.98, reloadMult: 1.05, dmgMult: 0.78, barrels: 3, trap: false }),
  quad: Object.freeze({ minLevel: 30, next: ["octo"], speedMult: 0.98, reloadMult: 1.02, dmgMult: 0.75, barrels: 4, trap: false }),
  trapper: Object.freeze({ minLevel: 30, next: ["mega_trapper"], speedMult: 0.96, reloadMult: 1.35, dmgMult: 1.3, barrels: 1, trap: true }),
  assault: Object.freeze({ minLevel: 30, next: ["ranger"], speedMult: 1.02, reloadMult: 1.35, dmgMult: 1.65, barrels: 1, trap: false }),
  sprayer: Object.freeze({ minLevel: 30, next: ["bullet_storm"], speedMult: 1.0, reloadMult: 0.55, dmgMult: 0.68, barrels: 1, trap: false }),
  booster: Object.freeze({ minLevel: 30, next: ["citadel"], speedMult: 1.18, reloadMult: 0.9, dmgMult: 0.85, barrels: 5, trap: false }),
  penta: Object.freeze({ minLevel: 45, next: ["citadel"], speedMult: 0.96, reloadMult: 1.0, dmgMult: 0.75, barrels: 5, trap: false }),
  octo: Object.freeze({ minLevel: 45, next: ["citadel"], speedMult: 0.95, reloadMult: 1.0, dmgMult: 0.72, barrels: 8, trap: false }),
  mega_trapper: Object.freeze({ minLevel: 45, next: ["citadel"], speedMult: 0.94, reloadMult: 1.5, dmgMult: 1.9, barrels: 1, trap: true }),
  ranger: Object.freeze({ minLevel: 45, next: ["citadel"], speedMult: 1.0, reloadMult: 1.4, dmgMult: 1.95, barrels: 1, trap: false }),
  bullet_storm: Object.freeze({ minLevel: 45, next: ["citadel"], speedMult: 0.98, reloadMult: 0.45, dmgMult: 0.62, barrels: 3, trap: false }),
  citadel: Object.freeze({ minLevel: 60, next: [], speedMult: 0.94, reloadMult: 0.95, dmgMult: 1.25, barrels: 4, trap: true }),
});

const FORBIDDEN_CLIENT_FIELDS = Object.freeze([
  "x", "y", "vx", "vy", "hp", "maxHp", "score", "xp", "level",
  "kills", "deaths", "dmg", "damage", "speed", "ammo", "cooldown",
  "reload", "stats", "statPoints", "tankClass", "isAdmin", "role",
  "banned", "coins", "team",
]);

module.exports = {
  isProduction,
  usingEphemeralJwtSecret: !(process.env.JWT_SECRET && process.env.JWT_SECRET.length >= 32),
  usingEphemeralEncKey: !/^[0-9a-fA-F]{64}$/.test(DATA_ENCRYPTION_KEY_RAW),
  JWT_SECRET,
  JWT_ISSUER: "poly-clash-authority",
  JWT_AUDIENCE: "poly-clash-client",
  ACCESS_TOKEN_TTL_SEC: 15 * 60,
  REFRESH_TOKEN_TTL_SEC: 7 * 24 * 60 * 60,
  DATA_ENCRYPTION_KEY,
  ALLOWED_ORIGINS,
  PORT,
  HOST,
  REQUIRE_HTTPS,
  TLS_CERT_PATH: process.env.TLS_CERT_PATH || "",
  TLS_KEY_PATH: process.env.TLS_KEY_PATH || "",
  WORLD_WIDTH,
  WORLD_HEIGHT,
  TICK_RATE_HZ,
  FIXED_DT,
  MAX_PLAYERS_PER_ROOM,
  MAX_STAT_LEVEL,
  MAX_LEVEL,
  MAX_INPUT_BYTES,
  MAX_HTTP_BODY_BYTES,
  MAX_WS_PAYLOAD_BYTES,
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
  RATE_LIMITS: Object.freeze({
    authPerMinutePerIp: 15,
    apiPerMinutePerIp: 120,
    apiPerMinutePerUser: 90,
    wsConnectPerMinutePerIp: 20,
    wsMaxConcurrentPerIp: 4,
    wsMaxMessagesPerSecond: 30,
    wsMaxInvalidMessages: 6,
  }),
};
