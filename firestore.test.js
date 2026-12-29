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
const DOC_ID = "current";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validCreatePayload(uid, nowMs = Date.now()) {
  const ts = new Date(nowMs - 10000);
  return {
    userId: uid,
    schemaVersion: 2,
    displayName: "Jimi",
    dailyGoalMinutes: 10,
    reminderEnabled: false,
    totalXp: 45,
    streak: 3,
    studyDates: ["2026-12-25", "2026-12-26", "2026-12-27"],
    completedLessons: {
      L01: { stars: 3, bestScore: 5, completedAtIso: "2026-12-27" },
    },
    startedLessonIds: ["L01", "L02"],
    completedGrammarIds: ["shi_identity"],
    bookmarkedWordIds: [1, 2, 5],
    mistakeWordIds: [3],
    masteredWritingWordIds: [1],
    practicedHanziChars: ["你", "好"],
    srsMap: {
      1: {
        repetitions: 2,
        intervalDays: 6,
        easeFactor: 2.5,
        dueEpochDay: 20820,
        lastReviewedEpochDay: 20814,
      },
    },
    history: [
      {
        id: "evt_1",
        dateIso: "2026-12-27",
        title: "Greetings",
        mode: "Lesson Quiz",
        scoreText: "5/5",
        xpEarned: 25,
      },
    ],
    createdAt: ts,
    updatedAt: ts,
  };
}

function validUpdatePayload(nowMs = Date.now()) {
  return {
    schemaVersion: 2,
    displayName: "Jimi Learner",
    dailyGoalMinutes: 20,
    reminderEnabled: true,
    totalXp: 70,
    streak: 4,
    studyDates: ["2026-12-25", "2026-12-26", "2026-12-27"],
    completedLessons: {
      L01: { stars: 3, bestScore: 5, completedAtIso: "2026-12-27" },
      L02: { stars: 2, bestScore: 4, completedAtIso: "2026-12-27" },
    },
    startedLessonIds: ["L01", "L02"],
    completedGrammarIds: ["shi_identity", "ma_questions"],
    bookmarkedWordIds: [1, 2, 5, 6],
    mistakeWordIds: [],
    masteredWritingWordIds: [1, 2],
    practicedHanziChars: ["你", "好", "我"],
    srsMap: {},
    history: [],
    updatedAt: new Date(nowMs - 1000),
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

test("Unauthenticated user: cannot read or write any progress doc", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ref = unauthDb.collection("users").doc(ALICE_UID).collection("progress").doc(DOC_ID);
  await assertFails(ref.get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("progress").get());
  await assertFails(ref.set(validCreatePayload(ALICE_UID)));
});

test("Authenticated owner: valid create, update, list, get, and delete succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("progress");
  const ref = col.doc(DOC_ID);

  await assertSucceeds(ref.set(validCreatePayload(ALICE_UID)));
  await assertSucceeds(ref.get());
  await assertSucceeds(col.get());
  await assertSucceeds(ref.update(validUpdatePayload()));
  await assertSucceeds(ref.delete());
});

test("Cross-user access: Bob cannot read, list, write, or delete Alice's progress", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context
      .firestore()
      .collection("users")
      .doc(ALICE_UID)
      .collection("progress")
      .doc(DOC_ID)
      .set(validCreatePayload(ALICE_UID));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceCol = bobDb.collection("users").doc(ALICE_UID).collection("progress");
  const aliceRef = aliceCol.doc(DOC_ID);

  await assertFails(aliceRef.get());
  await assertFails(aliceCol.get());
  await assertFails(aliceRef.update(validUpdatePayload()));
  await assertFails(aliceRef.delete());
});

test("Security bounds: rejects spoofing, shadow fields, invalid values, future timestamps, and immutable mutations", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("progress");

  // Spoofed userId
  await assertFails(col.doc(DOC_ID).set(validCreatePayload(BOB_UID)));

  // Shadow/ghost field
  await assertFails(
    col.doc(DOC_ID).set({
      ...validCreatePayload(ALICE_UID),
      isAdmin: true,
    })
  );

  // Invalid dailyGoalMinutes
  await assertFails(
    col.doc(DOC_ID).set({
      ...validCreatePayload(ALICE_UID),
      dailyGoalMinutes: 99,
    })
  );

  // Oversized displayName
  await assertFails(
    col.doc(DOC_ID).set({
      ...validCreatePayload(ALICE_UID),
      displayName: "x".repeat(25),
    })
  );

  // Tampered future timestamp
  await assertFails(
    col.doc(DOC_ID).set({
      ...validCreatePayload(ALICE_UID),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Invalid docId characters
  await assertFails(col.doc("bad doc!").set(validCreatePayload(ALICE_UID)));

  // Create valid doc, then attempt mutating createdAt or userId
  await assertSucceeds(col.doc(DOC_ID).set(validCreatePayload(ALICE_UID)));
  await assertFails(
    col.doc(DOC_ID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    col.doc(DOC_ID).update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    col.doc(DOC_ID).update({
      totalXp: "not_an_int",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Global default-deny blocks undeclared collections", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("admins").doc(ALICE_UID).set({ role: "admin" }));
  await assertFails(aliceDb.collection("public_scores").get());
});

test("Current document enforces every vocabulary ID and rejects alternate progress docs", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("progress");
  await assertFails(col.doc("alternate").set(validCreatePayload(ALICE_UID)));
  await assertFails(col.doc(DOC_ID).set({
    ...validCreatePayload(ALICE_UID), bookmarkedWordIds: [1, "bad"]
  }));
  await assertFails(col.doc(DOC_ID).set({
    ...validCreatePayload(ALICE_UID), mistakeWordIds: [301]
  }));
  await assertFails(col.doc(DOC_ID).set({
    ...validCreatePayload(ALICE_UID), startedLessonIds: ["L01", "L99"]
  }));
  await assertFails(col.doc(DOC_ID).set({
    ...validCreatePayload(ALICE_UID), srsMap: { 301: {} }
  }));
  await assertFails(col.doc(DOC_ID).set({
    ...validCreatePayload(ALICE_UID), srsMap: { "1,2": {} }
  }));
  const ref = col.doc(DOC_ID);
  await assertSucceeds(ref.set({
    ...validCreatePayload(ALICE_UID), studySecondsByDate: {"2026-12-27": 45},
    resetId: "", resetClearBookmarks: false, appliedOperations: {"device": "operation"}
  }));
  await assertSucceeds(ref.update({
    resetId: "reset-example", resetClearBookmarks: true,
    appliedOperations: {"device": "operation2"},
    hasCustomName: true,
    firstName: "Amjad",
    lastName: "Khan",
    email: "amjad@example.com",
    photoUrl: "https://example.com/avatar.png",
    updatedAt: new Date(Date.now() - 1000)
  }));
  await assertFails(ref.update({
    firstName: "x".repeat(65),
    updatedAt: new Date(Date.now() - 500)
  }));
  await assertFails(ref.update({
    hasCustomName: "yes",
    updatedAt: new Date(Date.now() - 500)
  }));
  await assertFails(ref.update({
    email: "e".repeat(129),
    updatedAt: new Date(Date.now() - 500)
  }));
  await assertFails(ref.update({
    photoUrl: "https://example.com/" + "a".repeat(500),
    updatedAt: new Date(Date.now() - 500)
  }));
});
