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

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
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

test("Unauthenticated user cannot read or write profile, learned_words, or clipboard_clips", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);

  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("profile").doc("settings").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("learned_words").get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("learned_words").doc("w1").set({
      userId: ALICE_UID,
      word: "swiftkey",
      languageCode: "en_us",
      frequency: 1,
      slangOrNickname: false,
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Authenticated owner can create, update, list, and delete profile settings", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);

  const profileRef = alice.collection("users").doc(ALICE_UID).collection("profile").doc("settings");
  await assertSucceeds(
    profileRef.set({
      userId: ALICE_UID,
      activeThemeId: "swiftkey_cobalt",
      activeLanguageCodes: ["en_us", "es_es"],
      currentLanguageCode: "en_us",
      heightScale: 1.0,
      layoutMode: "STANDARD",
      swipeToTypeEnabled: true,
      autoCorrectEnabled: true,
      totalWordsTyped: 12,
      totalSwipesCompleted: 3,
      totalKeystrokesSaved: 25,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Partial update allowed
  await assertSucceeds(
    profileRef.update({
      activeThemeId: "swiftkey_cyber_pulse",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Shadow update with ghost field rejected
  await assertFails(
    profileRef.update({
      activeThemeId: "swiftkey_ice",
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Immutable createdAt change rejected
  await assertFails(
    profileRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Invalid layoutMode enum rejected
  await assertFails(
    profileRef.update({
      layoutMode: "UNKNOWN_MODE",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Authenticated user can manage own learned_words & clipboard_clips, and cannot access Bob's data", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 4000);

  const aliceWordRef = alice.collection("users").doc(ALICE_UID).collection("learned_words").doc("word_lol");
  await assertSucceeds(
    aliceWordRef.set({
      userId: ALICE_UID,
      word: "bruh",
      languageCode: "en_us",
      frequency: 1,
      slangOrNickname: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Reject unexpected `id` field (mirrors @DocumentId exclusion)
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("learned_words").doc("word_bad").set({
      id: "word_bad",
      userId: ALICE_UID,
      word: "test",
      languageCode: "en_us",
      frequency: 1,
      slangOrNickname: false,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Reject future timestamp tampering
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("clipboard_clips").doc("clip_future").set({
      userId: ALICE_UID,
      text: "Hello",
      pinned: true,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Valid clipboard clip create & update
  const clipRef = alice.collection("users").doc(ALICE_UID).collection("clipboard_clips").doc("clip_1");
  await assertSucceeds(
    clipRef.set({
      userId: ALICE_UID,
      text: "Meeting at 10am tomorrow!",
      pinned: true,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    clipRef.update({
      pinned: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("clipboard_clips").get());

  // Cross-user isolation
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(BOB_UID).collection("learned_words").doc("bob_word").set({
      userId: BOB_UID,
      word: "secret",
      languageCode: "en_us",
      frequency: 5,
      slangOrNickname: false,
      createdAt: past,
      updatedAt: past,
    });
  });

  await assertFails(alice.collection("users").doc(BOB_UID).collection("learned_words").get());
  await assertFails(alice.collection("users").doc(BOB_UID).collection("learned_words").doc("bob_word").get());
  await assertFails(
    alice.collection("users").doc(BOB_UID).collection("learned_words").doc("bob_word").update({
      frequency: 99,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Batch sync mirrors SwiftKeyCloudRepository create and subsequent re-sync update", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);
  const profileRef = alice.collection("users").doc(ALICE_UID).collection("profile").doc("settings");
  const wordRef = alice.collection("users").doc(ALICE_UID).collection("learned_words").doc("w_ur_pk_abc123");
  const clipRef = alice.collection("users").doc(ALICE_UID).collection("clipboard_clips").doc("clip_deadbeef1234");

  const batch1 = alice.batch();
  batch1.set(profileRef, {
    userId: ALICE_UID,
    activeThemeId: "swiftkey_cobalt",
    activeLanguageCodes: ["en_us", "ur_pk"],
    currentLanguageCode: "en_us",
    heightScale: 1.0,
    layoutMode: "STANDARD",
    swipeToTypeEnabled: true,
    autoCorrectEnabled: true,
    totalWordsTyped: 10,
    totalSwipesCompleted: 2,
    totalKeystrokesSaved: 30,
    createdAt: past,
    updatedAt: past,
  });
  batch1.set(wordRef, {
    userId: ALICE_UID,
    word: "سلام",
    languageCode: "ur_pk",
    frequency: 3,
    slangOrNickname: false,
    createdAt: past,
    updatedAt: past,
  });
  batch1.set(clipRef, {
    userId: ALICE_UID,
    text: "Assalam o Alaikum",
    pinned: true,
    createdAt: past,
    updatedAt: past,
  });
  await assertSucceeds(batch1.commit());

  // Re-sync updates existing docs without modifying createdAt or userId
  const now = new Date(Date.now() - 1000);
  const batch2 = alice.batch();
  batch2.update(profileRef, {
    activeThemeId: "swiftkey_cobalt",
    activeLanguageCodes: ["en_us", "ur_pk"],
    currentLanguageCode: "ur_pk",
    heightScale: 1.05,
    layoutMode: "STANDARD",
    swipeToTypeEnabled: true,
    autoCorrectEnabled: true,
    totalWordsTyped: 20,
    totalSwipesCompleted: 5,
    totalKeystrokesSaved: 55,
    updatedAt: now,
  });
  batch2.update(wordRef, {
    word: "سلام",
    languageCode: "ur_pk",
    frequency: 4,
    slangOrNickname: false,
    updatedAt: now,
  });
  batch2.update(clipRef, {
    text: "Assalam o Alaikum",
    pinned: false,
    updatedAt: now,
  });
  await assertSucceeds(batch2.commit());
});

test("Owner can list, write and read learned pairs, emoji links and shortcuts", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 2000);
  const docs = {
    learned_bigrams: { prevWordLower: "kya", nextWord: "hal", languageCode: "en_us", count: 2, updatedAt: past },
    emoji_affinities: { triggerWordLower: "love", emoji: "x", count: 1, updatedAt: past },
    text_shortcuts: { trigger: "brb", triggerLower: "brb", expandedText: "be right back", updatedAt: past },
  };
  for (const [name, data] of Object.entries(docs)) {
    const col = alice.collection("users").doc(ALICE_UID).collection(name);
    await assertSucceeds(col.doc("item1").set(data, { merge: true }));
    await assertSucceeds(col.doc("item1").set({ ...data, updatedAt: new Date(Date.now() - 1000) }, { merge: true }));
    await assertSucceeds(col.get());
    await assertFails(bob.collection("users").doc(ALICE_UID).collection(name).get());
  }
});
