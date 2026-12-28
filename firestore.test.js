const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const DATABASE_ID = "ai-studio-android-wildclas-0096dd50-d26b-4893-a5ea-f524e58696d4";
const HOST_UID = "alice_host";
const FRIEND_UID = "bob_friend";
const OUTSIDER_UID = "eve_outsider";
const ROOM_CODE = "AB12CD";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function baseRoom(overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    hostUid: HOST_UID,
    hostName: "Alice",
    roomCode: ROOM_CODE,
    gameMode: "TEAMS_4",
    status: "LOBBY",
    matchSeed: 424242,
    maxPlayers: 4,
    memberUids: [HOST_UID],
    privateRoom: true,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function basePlayer(uid, visibleTo = [HOST_UID], overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    uid,
    hostUid: HOST_UID,
    displayName: uid === HOST_UID ? "Alice" : "Bob",
    team: uid === HOST_UID ? "BLUE" : "RED",
    squadRole: "DPS",
    ready: false,
    tankClass: "TANK",
    chassis: "STANDARD",
    turret: "CLASSIC",
    x: 1000.0,
    y: 1000.0,
    angle: 0.0,
    hp: 100.0,
    maxHp: 100.0,
    score: 0,
    level: 1,
    kills: 0,
    firing: false,
    alive: true,
    visibleTo,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated users cannot read, list, or create rooms", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore(DATABASE_ID);
  await assertFails(unauthDb.collection("rooms").doc(ROOM_CODE).get());
  await assertFails(unauthDb.collection("rooms").get());
  await assertFails(unauthDb.collection("rooms").doc(ROOM_CODE).set(baseRoom()));
});

test("Host can atomically create room + player doc and reject invalid/shadow fields", async () => {
  const hostDb = testEnv.authenticatedContext(HOST_UID).firestore(DATABASE_ID);
  const batch = hostDb.batch();
  const roomRef = hostDb.collection("rooms").doc(ROOM_CODE);
  const playerRef = roomRef.collection("players").doc(HOST_UID);
  batch.set(roomRef, baseRoom());
  batch.set(playerRef, basePlayer(HOST_UID, [HOST_UID]));
  await assertSucceeds(batch.commit());

  // Reject ghost field / shadow update
  await assertFails(
    hostDb.collection("rooms").doc("XY98ZW").set(baseRoom({ roomCode: "XY98ZW", isAdmin: true }))
  );

  // Reject extra @DocumentId 'id' field
  await assertFails(
    hostDb.collection("rooms").doc("ZZ11YY").set(baseRoom({ roomCode: "ZZ11YY", id: "ZZ11YY" }))
  );

  // Reject future timestamp
  await assertFails(
    hostDb.collection("rooms").doc("FF11GG").set(baseRoom({
      roomCode: "FF11GG",
      createdAt: new Date(Date.now() + 120000),
      updatedAt: new Date(Date.now() + 120000),
    }))
  );

  // Confirm WORLD_MATCH and TEAMS_3 room modes are allowed
  await assertSucceeds(
    hostDb.collection("rooms").doc("WM1122").set(baseRoom({
      roomCode: "WM1122",
      gameMode: "WORLD_MATCH",
    }))
  );
  await assertSucceeds(
    hostDb.collection("rooms").doc("T31122").set(baseRoom({
      roomCode: "T31122",
      gameMode: "TEAMS_3",
    }))
  );
});

test("Friend can look up room by invite code, atomically join, and sync live tank state", async () => {
  const hostDb = testEnv.authenticatedContext(HOST_UID).firestore(DATABASE_ID);
  const friendDb = testEnv.authenticatedContext(FRIEND_UID).firestore(DATABASE_ID);

  // Host creates room
  const createBatch = hostDb.batch();
  createBatch.set(hostDb.collection("rooms").doc(ROOM_CODE), baseRoom());
  createBatch.set(hostDb.collection("rooms").doc(ROOM_CODE).collection("players").doc(HOST_UID), basePlayer(HOST_UID, [HOST_UID]));
  await assertSucceeds(createBatch.commit());

  // Friend fetches room by invite code
  await assertSucceeds(friendDb.collection("rooms").doc(ROOM_CODE).get());

  // Friend atomically joins room + writes own player doc
  const joinBatch = friendDb.batch();
  const now = new Date(Date.now() - 500);
  joinBatch.update(friendDb.collection("rooms").doc(ROOM_CODE), {
    memberUids: [HOST_UID, FRIEND_UID],
    updatedAt: now,
  });
  joinBatch.set(
    friendDb.collection("rooms").doc(ROOM_CODE).collection("players").doc(FRIEND_UID),
    basePlayer(FRIEND_UID, [HOST_UID, FRIEND_UID])
  );
  await assertSucceeds(joinBatch.commit());

  // Host syncs visibleTo onto existing host player doc
  await assertSucceeds(
    hostDb.collection("rooms").doc(ROOM_CODE).collection("players").doc(HOST_UID).update({
      visibleTo: [HOST_UID, FRIEND_UID],
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Scoped list queries succeed; unfiltered list queries fail
  await assertSucceeds(
    friendDb.collection("rooms").where("memberUids", "array-contains", FRIEND_UID).get()
  );
  await assertFails(friendDb.collection("rooms").get());
  await assertSucceeds(
    friendDb.collection("rooms").doc(ROOM_CODE).collection("players").where("visibleTo", "array-contains", FRIEND_UID).get()
  );
  await assertFails(
    friendDb.collection("rooms").doc(ROOM_CODE).collection("players").get()
  );

  // Friend updates own live state starting at level 0 and progressing to level 10
  await assertSucceeds(
    friendDb.collection("rooms").doc(ROOM_CODE).collection("players").doc(FRIEND_UID).update({
      x: 1500.0,
      y: 960.0,
      angle: 0.5,
      firing: false,
      score: 0,
      level: 0,
      updatedAt: new Date(Date.now() - 150),
    })
  );
  await assertSucceeds(
    friendDb.collection("rooms").doc(ROOM_CODE).collection("players").doc(FRIEND_UID).update({
      x: 1520.5,
      y: 980.25,
      angle: 1.25,
      firing: true,
      score: 1200,
      level: 10,
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertSucceeds(
    friendDb.collection("rooms").doc(ROOM_CODE).collection("players").doc(FRIEND_UID).update({
      x: 22500.0,
      y: 19800.0,
      angle: 1.5,
      firing: false,
      score: 1450,
      level: 12,
      updatedAt: new Date(Date.now() - 80),
    })
  );
  await assertFails(
    friendDb.collection("rooms").doc(ROOM_CODE).collection("players").doc(FRIEND_UID).update({
      x: 25000.0,
      y: 19800.0,
      updatedAt: new Date(Date.now() - 60),
    })
  );
  await assertFails(
    friendDb.collection("rooms").doc(ROOM_CODE).collection("players").doc(HOST_UID).update({
      hp: 0,
      alive: false,
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Terminal state locking and outsider denial", async () => {
  const hostDb = testEnv.authenticatedContext(HOST_UID).firestore(DATABASE_ID);
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore(DATABASE_ID);

  const createBatch = hostDb.batch();
  createBatch.set(hostDb.collection("rooms").doc(ROOM_CODE), baseRoom());
  createBatch.set(hostDb.collection("rooms").doc(ROOM_CODE).collection("players").doc(HOST_UID), basePlayer(HOST_UID, [HOST_UID]));
  await assertSucceeds(createBatch.commit());

  // Outsider cannot read host player doc or change room settings
  await assertFails(
    outsiderDb.collection("rooms").doc(ROOM_CODE).collection("players").doc(HOST_UID).get()
  );
  await assertFails(
    outsiderDb.collection("rooms").doc(ROOM_CODE).update({ status: "PLAYING", updatedAt: new Date(Date.now() - 100) })
  );

  // Host transitions LOBBY -> PLAYING -> FINISHED
  await assertSucceeds(
    hostDb.collection("rooms").doc(ROOM_CODE).update({ status: "PLAYING", updatedAt: new Date(Date.now() - 100) })
  );
  // New player cannot join once match started
  await assertFails(
    outsiderDb.collection("rooms").doc(ROOM_CODE).update({
      memberUids: [HOST_UID, OUTSIDER_UID],
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertSucceeds(
    hostDb.collection("rooms").doc(ROOM_CODE).update({ status: "FINISHED", updatedAt: new Date(Date.now() - 100) })
  );
  // Cannot reopen a finished room
  await assertFails(
    hostDb.collection("rooms").doc(ROOM_CODE).update({ status: "LOBBY", updatedAt: new Date(Date.now() - 100) })
  );
});

test("Host cannot mutate immutable fields like hostUid or createdAt", async () => {
  const hostDb = testEnv.authenticatedContext(HOST_UID).firestore(DATABASE_ID);
  const createBatch = hostDb.batch();
  createBatch.set(hostDb.collection("rooms").doc(ROOM_CODE), baseRoom());
  createBatch.set(hostDb.collection("rooms").doc(ROOM_CODE).collection("players").doc(HOST_UID), basePlayer(HOST_UID, [HOST_UID]));
  await assertSucceeds(createBatch.commit());

  await assertFails(
    hostDb.collection("rooms").doc(ROOM_CODE).update({
      hostUid: FRIEND_UID,
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(
    hostDb.collection("rooms").doc(ROOM_CODE).update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Team chat messages enforce membership, team visibility, immutability, and validation", async () => {
  const hostDb = testEnv.authenticatedContext(HOST_UID).firestore(DATABASE_ID);
  const friendDb = testEnv.authenticatedContext(FRIEND_UID).firestore(DATABASE_ID);
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore(DATABASE_ID);
  const unauthDb = testEnv.unauthenticatedContext().firestore(DATABASE_ID);

  // Create room with host only (enforced by rules), then friend joins atomically
  const createBatch = hostDb.batch();
  createBatch.set(hostDb.collection("rooms").doc(ROOM_CODE), baseRoom({ memberUids: [HOST_UID] }));
  createBatch.set(hostDb.collection("rooms").doc(ROOM_CODE).collection("players").doc(HOST_UID), basePlayer(HOST_UID, [HOST_UID]));
  await assertSucceeds(createBatch.commit());

  const joinBatch = friendDb.batch();
  joinBatch.update(friendDb.collection("rooms").doc(ROOM_CODE), {
    memberUids: [HOST_UID, FRIEND_UID],
    updatedAt: new Date(Date.now() - 800),
  });
  joinBatch.set(
    friendDb.collection("rooms").doc(ROOM_CODE).collection("players").doc(FRIEND_UID),
    basePlayer(FRIEND_UID, [HOST_UID, FRIEND_UID])
  );
  await assertSucceeds(joinBatch.commit());

  const now = new Date(Date.now() - 1000);
  const validMsg = {
    senderUid: HOST_UID,
    senderName: "Alice",
    team: "BLUE",
    text: "Defend our base!",
    channel: "TEAM",
    visibleTo: [HOST_UID],
    createdAt: now,
  };

  // Host sends TEAM message visible only to Blue team (host only)
  const msgRef = hostDb.collection("rooms").doc(ROOM_CODE).collection("messages").doc("msg_001");
  await assertSucceeds(msgRef.set(validMsg));

  // Unauthenticated and outsider cannot read or create
  await assertFails(unauthDb.collection("rooms").doc(ROOM_CODE).collection("messages").doc("msg_001").get());
  await assertFails(outsiderDb.collection("rooms").doc(ROOM_CODE).collection("messages").doc("msg_001").get());
  await assertFails(outsiderDb.collection("rooms").doc(ROOM_CODE).collection("messages").doc("msg_out").set({
    ...validMsg,
    senderUid: OUTSIDER_UID,
    visibleTo: [OUTSIDER_UID],
  }));

  // Enemy team member (friend on RED) cannot read BLUE-only message
  await assertFails(friendDb.collection("rooms").doc(ROOM_CODE).collection("messages").doc("msg_001").get());

  // Scoped list query succeeds; unfiltered list fails
  await assertSucceeds(
    hostDb.collection("rooms").doc(ROOM_CODE).collection("messages").where("visibleTo", "array-contains", HOST_UID).get()
  );
  await assertFails(
    hostDb.collection("rooms").doc(ROOM_CODE).collection("messages").get()
  );

  // Friend cannot spoof host senderUid
  await assertFails(
    friendDb.collection("rooms").doc(ROOM_CODE).collection("messages").doc("msg_spoof").set({
      ...validMsg,
      senderUid: HOST_UID,
      visibleTo: [HOST_UID, FRIEND_UID],
    })
  );

  // Reject oversized text (> 140 chars) and future timestamp
  await assertFails(
    hostDb.collection("rooms").doc(ROOM_CODE).collection("messages").doc("msg_long").set({
      ...validMsg,
      text: "x".repeat(141),
    })
  );
  await assertFails(
    hostDb.collection("rooms").doc(ROOM_CODE).collection("messages").doc("msg_future").set({
      ...validMsg,
      createdAt: new Date(Date.now() + 60000),
    })
  );

  // Messages are immutable (update denied)
  await assertFails(msgRef.update({ text: "Edited message" }));

  // ALL-channel message visible to both host and friend succeeds
  await assertSucceeds(
    friendDb.collection("rooms").doc(ROOM_CODE).collection("messages").doc("msg_002").set({
      senderUid: FRIEND_UID,
      senderName: "Bob",
      team: "RED",
      text: "GG!",
      channel: "ALL",
      visibleTo: [HOST_UID, FRIEND_UID],
      createdAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(hostDb.collection("rooms").doc(ROOM_CODE).collection("messages").doc("msg_002").get());
});

test("Owner-only security reports, server-enforced hacker bans, and anti-cheat bounds", async () => {
  const OWNER_UID = "owner_admin_uid";
  const ownerDb = testEnv
    .authenticatedContext(OWNER_UID, {
      email: "sureshsumi0382@gmail.com",
      email_verified: true,
    })
    .firestore(DATABASE_ID);
  const hostDb = testEnv.authenticatedContext(HOST_UID).firestore(DATABASE_ID);
  const hackerDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore(DATABASE_ID);

  // Host creates room
  const createBatch = hostDb.batch();
  createBatch.set(hostDb.collection("rooms").doc(ROOM_CODE), baseRoom());
  createBatch.set(hostDb.collection("rooms").doc(ROOM_CODE).collection("players").doc(HOST_UID), basePlayer(HOST_UID, [HOST_UID]));
  await assertSucceeds(createBatch.commit());

  // Anti-cheat blocks tampered stats (impossible HP / level)
  await assertFails(
    hostDb.collection("rooms").doc(ROOM_CODE).collection("players").doc(HOST_UID).update({
      maxHp: 20000,
      hp: 20000,
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(
    hostDb.collection("rooms").doc(ROOM_CODE).collection("players").doc(HOST_UID).update({
      level: 99,
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(
    hostDb.collection("rooms").doc(ROOM_CODE).collection("players").doc(HOST_UID).update({
      hp: 500,
      maxHp: 100,
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Player submits an OPEN anti-cheat report
  const reportRef = hostDb.collection("securityReports").doc("rep_test_1");
  await assertSucceeds(
    reportRef.set({
      reportedUid: OUTSIDER_UID,
      reportedName: "HackerX",
      reporterUid: HOST_UID,
      roomCode: ROOM_CODE,
      reason: "LEVEL_JUMP_HACK",
      severity: "CRITICAL",
      details: "Jumped Lv 0 -> 45 in 0.2s",
      status: "OPEN",
      createdAt: new Date(Date.now() - 500),
    })
  );

  // Non-owners CANNOT read, list, update, or delete security reports or ban list
  await assertFails(hostDb.collection("securityReports").doc("rep_test_1").get());
  await assertFails(hostDb.collection("securityReports").get());
  await assertFails(hostDb.collection("bannedPlayers").get());
  await assertFails(
    hostDb.collection("bannedPlayers").doc(OUTSIDER_UID).set({
      uid: OUTSIDER_UID,
      displayName: "HackerX",
      reason: "Hack",
      bannedBy: HOST_UID,
      createdAt: new Date(Date.now() - 200),
    })
  );

  // Verified owner CAN read reports, ban hacker, and mark report BANNED
  await assertSucceeds(ownerDb.collection("securityReports").get());
  await assertSucceeds(ownerDb.collection("securityReports").doc("rep_test_1").get());
  const banBatch = ownerDb.batch();
  banBatch.set(ownerDb.collection("bannedPlayers").doc(OUTSIDER_UID), {
    uid: OUTSIDER_UID,
    displayName: "HackerX",
    reason: "LEVEL_JUMP_HACK",
    bannedBy: OWNER_UID,
    createdAt: new Date(Date.now() - 100),
  });
  banBatch.update(ownerDb.collection("securityReports").doc("rep_test_1"), {
    status: "BANNED",
  });
  await assertSucceeds(banBatch.commit());

  // Banned hacker can check only their OWN ban doc, and is blocked from creating rooms or joining
  await assertSucceeds(hackerDb.collection("bannedPlayers").doc(OUTSIDER_UID).get());
  await assertFails(hackerDb.collection("bannedPlayers").get());
  await assertFails(hackerDb.collection("rooms").doc("BAN123").set(baseRoom({ roomCode: "BAN123", hostUid: OUTSIDER_UID, memberUids: [OUTSIDER_UID] })));
  await assertFails(hackerDb.collection("rooms").doc(ROOM_CODE).get());

  // Owner can unban later
  await assertSucceeds(ownerDb.collection("bannedPlayers").doc(OUTSIDER_UID).delete());
});

test("cloudSaves enforces strict owner-only access and schema validation", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(HOST_UID).firestore();
  const bobDb = testEnv.authenticatedContext(FRIEND_UID).firestore();

  const validSave = {
    uid: HOST_UID,
    playerName: "Alice",
    bestScore: 12450,
    scrap: 320,
    trophies: 140,
    dailyKills: 9,
    dailyKey: 2026355,
    selectedClan: "NOVA",
    equippedChassis: "STANDARD",
    equippedTurret: "CLASSIC",
    equippedGadget: "THRUSTER",
    unlockedParts: ["FAST_CHASSIS"],
    achievements: ["FIRST_KO"],
    equippedPetIds: ["spark_pup", "twin_cub", "heal_fairy"],
    ownedPetExpiryEntries: [`spark_pup:${Date.now() + 86400000}:BUY`],
    updatedAt: new Date(Date.now() - 1000),
  };

  // Unauthenticated cannot read or write
  await assertFails(unauthDb.collection("cloudSaves").doc(HOST_UID).get());
  await assertFails(unauthDb.collection("cloudSaves").doc(HOST_UID).set(validSave));

  // Owner can write and read their own cloud save (legacy doc without optional pass fields)
  await assertSucceeds(aliceDb.collection("cloudSaves").doc(HOST_UID).set(validSave));
  await assertSucceeds(aliceDb.collection("cloudSaves").doc(HOST_UID).get());

  // Owner can write and read cloud save with active pass / combo fields
  const validSaveWithPass = {
    ...validSave,
    activePassPlan: "C12",
    activePassExpiresAt: Date.now() + 30 * 86400000,
  };
  await assertSucceeds(aliceDb.collection("cloudSaves").doc(HOST_UID).set(validSaveWithPass));
  await assertSucceeds(aliceDb.collection("cloudSaves").doc(HOST_UID).get());

  // Reject invalid pass plan token or negative expiry
  await assertFails(
    aliceDb.collection("cloudSaves").doc(HOST_UID).set({
      ...validSave,
      activePassPlan: "bad plan!",
      activePassExpiresAt: Date.now() + 86400000,
    })
  );
  await assertFails(
    aliceDb.collection("cloudSaves").doc(HOST_UID).set({
      ...validSave,
      activePassPlan: "P15",
      activePassExpiresAt: -100,
    })
  );

  // Other user cannot read, overwrite, list, or delete Alice's cloud save
  await assertFails(bobDb.collection("cloudSaves").doc(HOST_UID).get());
  await assertFails(bobDb.collection("cloudSaves").doc(HOST_UID).set({ ...validSave, uid: FRIEND_UID }));
  await assertFails(bobDb.collection("cloudSaves").get());
  await assertFails(bobDb.collection("cloudSaves").doc(HOST_UID).delete());

  // Even Alice herself cannot delete her cloudSaves backup from client code
  await assertFails(aliceDb.collection("cloudSaves").doc(HOST_UID).delete());

  // Cannot exceed 3 equipped pets in cloud save
  await assertFails(
    aliceDb.collection("cloudSaves").doc(HOST_UID).set({
      ...validSave,
      equippedPetIds: ["spark_pup", "twin_cub", "heal_fairy", "king_dragon"],
    })
  );
});

test("users collection enforces strict owner-only access, immutability, and schema validation", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore(DATABASE_ID);
  const aliceDb = testEnv.authenticatedContext(HOST_UID).firestore(DATABASE_ID);
  const bobDb = testEnv.authenticatedContext(FRIEND_UID).firestore(DATABASE_ID);
  const ownerDb = testEnv
    .authenticatedContext("owner_admin_uid", {
      email: "sureshsumi0382@gmail.com",
      email_verified: true,
    })
    .firestore(DATABASE_ID);

  const now = new Date(Date.now() - 2000);
  const validUser = {
    uid: HOST_UID,
    displayName: "Alice",
    bestScore: 24500,
    level: 45,
    selectedTankClass: "GRAVITY_WELL",
    scrap: 520,
    trophies: 190,
    dailyKills: 12,
    selectedClan: "NOVA",
    createdAt: now,
    updatedAt: now,
  };

  // Unauthenticated denied get, list, create
  await assertFails(unauthDb.collection("users").doc(HOST_UID).get());
  await assertFails(unauthDb.collection("users").get());
  await assertFails(unauthDb.collection("users").doc(HOST_UID).set(validUser));

  // Owner can create and read own profile doc
  await assertSucceeds(aliceDb.collection("users").doc(HOST_UID).set(validUser));
  await assertSucceeds(aliceDb.collection("users").doc(HOST_UID).get());

  // Cross-user read, overwrite, list, and delete denied
  await assertFails(bobDb.collection("users").doc(HOST_UID).get());
  await assertFails(bobDb.collection("users").get());
  await assertFails(bobDb.collection("users").doc(HOST_UID).update({ bestScore: 99999, updatedAt: new Date(Date.now() - 500) }));
  await assertFails(bobDb.collection("users").doc(HOST_UID).delete());

  // Partial update preserves immutable createdAt and uid
  await assertSucceeds(
    aliceDb.collection("users").doc(HOST_UID).update({
      bestScore: 30000,
      level: 60,
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Reject mutating immutable uid or createdAt
  await assertFails(
    aliceDb.collection("users").doc(HOST_UID).update({
      uid: FRIEND_UID,
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(HOST_UID).update({
      createdAt: new Date(Date.now() - 200),
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Reject unexpected extra field, out-of-bounds level, and future timestamp
  await assertFails(
    aliceDb.collection("users").doc(HOST_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(HOST_UID).update({
      level: 99,
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(HOST_UID).update({
      bestScore: 31000,
      updatedAt: new Date(Date.now() + 120000),
    })
  );

  // Verified app owner can inspect list; banned user cannot write
  await assertSucceeds(ownerDb.collection("users").get());
  await assertSucceeds(
    ownerDb.collection("bannedPlayers").doc(HOST_UID).set({
      uid: HOST_UID,
      displayName: "Alice",
      reason: "Test ban",
      bannedBy: "owner_admin_uid",
      createdAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(HOST_UID).update({
      bestScore: 32000,
      updatedAt: new Date(Date.now() - 50),
    })
  );
});

test("playerFeedback is strictly write-only for players and read/update/delete for verified owner", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore(DATABASE_ID);
  const playerDb = testEnv.authenticatedContext(HOST_UID).firestore(DATABASE_ID);
  const otherDb = testEnv.authenticatedContext(FRIEND_UID).firestore(DATABASE_ID);
  const ownerDb = testEnv
    .authenticatedContext("owner_admin_uid", {
      email: "sureshsumi0382@gmail.com",
      email_verified: true,
    })
    .firestore(DATABASE_ID);

  const validFeedback = {
    submitterUid: HOST_UID,
    playerName: "Alice",
    language: "ta",
    category: "NEW_TANK_IDEA",
    rawMessage: "Add a dual plasma trapper tank that pulls shapes",
    summary: "Dual plasma trapper tank idea",
    reviewed: false,
    createdAt: new Date(Date.now() - 1000),
  };

  const docRefPlayer = playerDb.collection("playerFeedback").doc("fb_001");
  const docRefOther = otherDb.collection("playerFeedback").doc("fb_001");
  const docRefOwner = ownerDb.collection("playerFeedback").doc("fb_001");

  // Unauthenticated cannot create, read, or list
  await assertFails(unauthDb.collection("playerFeedback").doc("fb_unauth").set(validFeedback));
  await assertFails(unauthDb.collection("playerFeedback").get());

  // Regular player can CREATE their own unreviewed feedback
  await assertSucceeds(docRefPlayer.set(validFeedback));

  // Regular player CANNOT spoof submitterUid, pre-mark reviewed, or inject extra fields
  await assertFails(
    playerDb.collection("playerFeedback").doc("fb_spoof").set({
      ...validFeedback,
      submitterUid: FRIEND_UID,
    })
  );
  await assertFails(
    playerDb.collection("playerFeedback").doc("fb_rev").set({
      ...validFeedback,
      reviewed: true,
    })
  );
  await assertFails(
    playerDb.collection("playerFeedback").doc("fb_extra").set({
      ...validFeedback,
      isAdmin: true,
    })
  );

  // Regular players CANNOT read, list, update, or delete feedback (even their own!)
  await assertFails(docRefPlayer.get());
  await assertFails(playerDb.collection("playerFeedback").get());
  await assertFails(docRefOther.get());
  await assertFails(otherDb.collection("playerFeedback").get());
  await assertFails(docRefPlayer.update({ reviewed: true }));
  await assertFails(docRefPlayer.delete());

  // Verified owner CAN read, list, mark reviewed (without mutating message), and delete
  await assertSucceeds(docRefOwner.get());
  await assertSucceeds(ownerDb.collection("playerFeedback").get());
  await assertSucceeds(docRefOwner.update({ reviewed: true }));
  await assertFails(docRefOwner.update({ rawMessage: "Tampered" }));
  await assertSucceeds(docRefOwner.delete());
});


