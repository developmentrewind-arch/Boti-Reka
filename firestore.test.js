const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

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

function validConfig(uid, now) {
  return {
    userId: uid,
    botName: "Bot Toko Berkah",
    nomorBot: "6281234567890",
    ownerNumber: "6289876543210",
    adminWa: "6289876543210",
    welcome: "Halo! Ketik *menu* untuk melihat daftar perintah.",
    helpText: "Hubungi admin jika butuh bantuan.",
    tombol: true,
    teksCadangan: true,
    autoReplyEnabled: true,
    replyInGroups: false,
    cooldownSeconds: 3,
    createdAt: now,
    updatedAt: now,
  };
}

function validRule(uid, now) {
  return {
    userId: uid,
    trigger: "info",
    buttonLabel: "Info Toko",
    replyText: "Buka setiap hari pukul 08.00 - 21.00 WIB.",
    matchType: "menu",
    enabled: true,
    sortOrder: 0,
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated user cannot read or write bot config or rules", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("users").doc(ALICE_UID).set(validConfig(ALICE_UID, now)));
  await assertFails(db.collection("users").doc(ALICE_UID).collection("rules").get());
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("rules").doc("rule_1").set(validRule(ALICE_UID, now))
  );
});

test("Owner can create, read, and partially update BotConfig; rejects invalid/shadow writes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validConfig(ALICE_UID, created))
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  // Partial update allowed fields
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      botName: "Botku Baru",
      autoReplyEnabled: false,
      cooldownSeconds: 10,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject listing users collection (PII protection)
  await assertFails(aliceDb.collection("users").get());

  // Reject shadow/ghost field injection
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject mutating immutable createdAt
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject out-of-range cooldown
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      cooldownSeconds: 120,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      botName: "Masa Depan",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Cross-user access to config and rules is strictly denied", async () => {
  const created = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("users").doc(BOB_UID).set(validConfig(BOB_UID, created));
    await db.collection("users").doc(BOB_UID).collection("rules").doc("r1").set(validRule(BOB_UID, created));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).update({
      botName: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("rules").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("rules").doc("r1").delete());
});

test("Owner can CRUD rules subcollection with strict schema & no @DocumentId id field", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("rules").doc("rule_1").set(validRule(ALICE_UID, created))
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("rules").get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("rules").doc("rule_1").update({
      trigger: "harga",
      buttonLabel: "Daftar Harga",
      enabled: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject extra `id` field matching @DocumentId trap
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("rules").doc("rule_2").set({
      id: "rule_2",
      ...validRule(ALICE_UID, created),
    })
  );

  // Reject invalid enum matchType
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("rules").doc("rule_3").set({
      ...validRule(ALICE_UID, created),
      matchType: "regex_invalid",
    })
  );

  // Delete succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("rules").doc("rule_1").delete()
  );
});
