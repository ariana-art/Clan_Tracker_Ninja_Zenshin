const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_zenshin";
const BOB_UID = "bob_rival";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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

function pastTime(msAgo = 2000) {
  return new Date(Date.now() - msAgo);
}

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = pastTime();

  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("hourly_logs").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("hourly_logs")
      .doc("2026-12-28_10")
      .set({
        dateKey: "2026-12-28",
        hourSlot: 10,
        reputation: 50000,
        delta: 1200,
        activeMembers: 18,
        eventTag: "NORMAL",
        createdAt: ts,
        updatedAt: ts,
      })
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("clan_config").doc("main").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("members").get()
  );
});

test("Owner can create, list, update, and delete hourly_logs matching Kotlin schema", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastTime(10000);
  const logsRef = aliceDb.collection("users").doc(ALICE_UID).collection("hourly_logs");

  // Empty list query succeeds without undefined property error
  await assertSucceeds(logsRef.get());

  // Valid Kotlin create payload (no `id` key)
  await assertSucceeds(
    logsRef.doc("2026-12-28_14").set({
      dateKey: "2026-12-28",
      hourSlot: 14,
      reputation: 125400,
      delta: 1850,
      activeMembers: 22,
      eventTag: "WAR",
      note: "Clan war ronde 2",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid partial update (preserves createdAt, dateKey, hourSlot)
  await assertSucceeds(
    logsRef.doc("2026-12-28_14").update({
      reputation: 126000,
      delta: 2450,
      activeMembers: 24,
      eventTag: "RUSH",
      note: "Push akhir jam 14",
      updatedAt: pastTime(500),
    })
  );

  // Reject ghost field on create
  await assertFails(
    logsRef.doc("2026-12-28_15").set({
      id: "2026-12-28_15",
      dateKey: "2026-12-28",
      hourSlot: 15,
      reputation: 127000,
      delta: 1000,
      activeMembers: 20,
      eventTag: "NORMAL",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject invalid eventTag enum & out-of-range hourSlot
  await assertFails(
    logsRef.doc("2026-12-28_24").set({
      dateKey: "2026-12-28",
      hourSlot: 24,
      reputation: 127000,
      delta: 1000,
      activeMembers: 20,
      eventTag: "NORMAL",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    logsRef.doc("2026-12-28_16").set({
      dateKey: "2026-12-28",
      hourSlot: 16,
      reputation: 127000,
      delta: 1000,
      activeMembers: 20,
      eventTag: "war", // lowercase forbidden
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp
  await assertFails(
    logsRef.doc("2026-12-28_17").set({
      dateKey: "2026-12-28",
      hourSlot: 17,
      reputation: 127000,
      delta: 1000,
      activeMembers: 20,
      eventTag: "NORMAL",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: created,
    })
  );

  // Reject immutable createdAt or dateKey mutation
  await assertFails(
    logsRef.doc("2026-12-28_14").update({
      createdAt: pastTime(200),
      updatedAt: pastTime(100),
    })
  );
  await assertFails(
    logsRef.doc("2026-12-28_14").update({
      dateKey: "2026-12-29",
      updatedAt: pastTime(100),
    })
  );

  await assertSucceeds(logsRef.doc("2026-12-28_14").delete());
});

test("Cross-user access to logs, config, and members is denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const ts = pastTime(5000);
    await db.collection("users").doc(BOB_UID).collection("hourly_logs").doc("2026-12-28_12").set({
      dateKey: "2026-12-28",
      hourSlot: 12,
      reputation: 90000,
      delta: 500,
      activeMembers: 10,
      eventTag: "BOSS",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(BOB_UID).collection("clan_config").doc("main").set({
      clanName: "Rival Clan",
      clanTag: "RVL",
      seasonName: "S1",
      hourlyTarget: 500,
      dailyTarget: 12000,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(BOB_UID).collection("members").doc("m1").set({
      nickname: "ShadowBob",
      role: "LEADER",
      lastReputation: 5000,
      hourlyGain: 200,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("hourly_logs").get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("hourly_logs")
      .doc("2026-12-28_12")
      .update({ reputation: 0, updatedAt: pastTime(100) })
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("clan_config").doc("main").get()
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("members").doc("m1").delete()
  );
});

test("Owner can manage clan_config and members with valid schema and bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = pastTime(8000);
  const configRef = aliceDb.collection("users").doc(ALICE_UID).collection("clan_config").doc("main");
  const membersRef = aliceDb.collection("users").doc(ALICE_UID).collection("members");

  await assertSucceeds(
    configRef.set({
      clanName: "Darkness Of Abyss",
      clanTag: "DOA",
      seasonName: "Season 5",
      hourlyTarget: 1500,
      dailyTarget: 36000,
      rankLabel: "Rank #2",
      trackedClanId: "6",
      timeZoneId: "Asia/Jakarta",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    configRef.update({
      hourlyTarget: 2000,
      dailyTarget: 48000,
      trackedClanId: "6",
      timeZoneId: "Asia/Singapore",
      updatedAt: pastTime(400),
    })
  );

  // Reject invalid timezone
  await assertFails(
    configRef.update({
      timeZoneId: "Europe/London",
      updatedAt: pastTime(200),
    })
  );

  await assertSucceeds(
    membersRef.doc("member_1").set({
      nickname: "KuroKaze",
      role: "OFFICER",
      lastReputation: 18400,
      hourlyGain: 420,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    membersRef.doc("member_1").update({
      lastReputation: 18900,
      hourlyGain: 500,
      active: false,
      updatedAt: pastTime(400),
    })
  );

  // Reject invalid role & ghost field on members
  await assertFails(
    membersRef.doc("member_2").set({
      nickname: "Rogue",
      role: "ADMIN",
      lastReputation: 100,
      hourlyGain: 10,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertFails(
    membersRef.doc("member_1").update({
      nickname: "X".repeat(60),
      updatedAt: pastTime(200),
    })
  );
});

test("Owner can create, list, and delete member_snapshots; unauth & updates denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastTime(5000);
  const snapsRef = aliceDb.collection("users").doc(ALICE_UID).collection("member_snapshots");

  await assertSucceeds(snapsRef.get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("member_snapshots").get());

  await assertSucceeds(
    snapsRef.doc("6_1798450000000").set({
      clanId: "6",
      clanName: "Darkness Of Abyss",
      capturedAtMs: 1798450000000,
      totalRep: 582079,
      todayRep: 11544,
      members: [
        { name: "DOA • Girubato", level: 100, rep: 85450, todayRep: 0, todayWins: 0 },
      ],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Immutable snapshot: updates must fail
  await assertFails(
    snapsRef.doc("6_1798450000000").update({ totalRep: 999999 })
  );
  // Cross-user access denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("member_snapshots").get()
  );
  await assertSucceeds(snapsRef.doc("6_1798450000000").delete());
});
