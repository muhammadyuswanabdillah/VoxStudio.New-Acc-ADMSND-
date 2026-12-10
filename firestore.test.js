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

function validVoiceProfile(uid, now = new Date(Date.now() - 2000)) {
  return {
    userId: uid,
    name: "Podcast Andi Clone",
    sourceType: "CLONED",
    baseVoiceId: "Charon",
    vocalCharacter: "Warm baritone, crisp articulation, calm pacing",
    accentStyle: "Indonesian Natural",
    directionPrompt: "Speak with a warm, grounded baritone tone and steady broadcast pacing.",
    sampleFileName: "andi_sample.wav",
    pitch: 0.96,
    speed: 1.02,
    createdAt: now,
    updatedAt: now,
  };
}

function validVoiceoverTake(uid, now = new Date(Date.now() - 2000)) {
  return {
    userId: uid,
    title: "Intro Episode 01",
    scriptText: "Selamat datang di podcast kami. Hari ini kita bahas masa depan teknologi suara.",
    voiceName: "Podcast Andi Clone",
    voiceSourceType: "CLONED",
    baseVoiceId: "Charon",
    emotionPreset: "Natural",
    pitch: 0.96,
    speed: 1.02,
    durationMs: 6420,
    audioFileName: "take_001.wav",
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated users cannot read or write voiceProfiles or voiceoverTakes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("voiceProfiles").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("voiceProfiles")
      .doc("prof_1")
      .set(validVoiceProfile(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("voiceoverTakes").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("voiceoverTakes")
      .doc("take_1")
      .set(validVoiceoverTake(ALICE_UID))
  );
});

test("Owner can create, list, update allowed fields, and delete voiceProfiles", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const profileRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("voiceProfiles")
    .doc("prof_1");

  await assertSucceeds(profileRef.set(validVoiceProfile(ALICE_UID)));
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("voiceProfiles").get()
  );
  await assertSucceeds(
    profileRef.update({
      name: "Andi Studio Pro",
      pitch: 1.0,
      speed: 1.05,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field & immutable createdAt / userId tampering
  await assertFails(
    profileRef.update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("voiceProfiles")
      .doc("prof_ghost")
      .set({
        ...validVoiceProfile(ALICE_UID),
        id: "prof_ghost",
      })
  );

  await assertSucceeds(profileRef.delete());
});

test("Owner can create, list, update allowed fields, and delete voiceoverTakes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const takeRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("voiceoverTakes")
    .doc("take_1");

  await assertSucceeds(takeRef.set(validVoiceoverTake(ALICE_UID)));
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("voiceoverTakes").get()
  );
  await assertSucceeds(
    takeRef.update({
      title: "Intro Episode 01 Final",
      pitch: 1.04,
      speed: 0.98,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject invalid bounds and future timestamps
  await assertFails(
    takeRef.update({
      pitch: 2.5,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("voiceoverTakes")
      .doc("take_future")
      .set(validVoiceoverTake(ALICE_UID, new Date(Date.now() + 60000)))
  );

  await assertSucceeds(takeRef.delete());
});

test("Cross-user isolation blocks Bob from accessing or mutating Alice data", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db
      .collection("users")
      .doc(ALICE_UID)
      .collection("voiceProfiles")
      .doc("alice_prof")
      .set(validVoiceProfile(ALICE_UID));
    await db
      .collection("users")
      .doc(ALICE_UID)
      .collection("voiceoverTakes")
      .doc("alice_take")
      .set(validVoiceoverTake(ALICE_UID));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("voiceProfiles").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("voiceProfiles")
      .doc("alice_prof")
      .get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("voiceProfiles")
      .doc("bob_spoof")
      .set(validVoiceProfile(BOB_UID))
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("voiceoverTakes")
      .doc("alice_take")
      .delete()
  );
});
