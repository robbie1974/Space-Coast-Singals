const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");
const assert = require("node:assert");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_brevard_1";
const BOB_UID = "bob_cocoa_2";
const CHARLIE_UID = "charlie_melbourne_3";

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

function validProfilePayload(uid, name = "Maya", city = "Cocoa Beach") {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    displayName: name,
    age: 27,
    city,
    bio: "Catching sunrise waves and rocket launches along A1A.",
    occupation: "Marine Biologist",
    lookingFor: "Long-term",
    interests: ["Beaches", "Surfing", "Space Coast activities"],
    customInterests: ["Bioluminescent kayaking"],
    avatarPreset: "cocoa_surf",
    discoveryActive: true,
    createdAt: now,
    updatedAt: now,
  };
}

function validPrefsPayload(uid) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    selectedFilterInterests: ["Beaches", "Live Music"],
    customInterests: ["Paddleboard yoga"],
    selectedCities: ["Cocoa Beach", "Melbourne"],
    filterMatchAll: false,
    minAge: 21,
    maxAge: 38,
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated users cannot read or write profiles, preferences, likes, or matches", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("profiles").where("discoveryActive", "==", true).get()
  );
  await assertFails(
    unauthDb.collection("profiles").doc(ALICE_UID).set(validProfilePayload(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).get()
  );
  await assertFails(
    unauthDb.collection("matches").where("memberUids", "array-contains", ALICE_UID).get()
  );
});

test("Profile CRUD: owner creates & updates; cross-user mutation, underage, ghost fields, and unfiltered list fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("profiles").doc(ALICE_UID).set(validProfilePayload(ALICE_UID))
  );

  // Partial update succeeds while preserving createdAt
  await assertSucceeds(
    aliceDb.collection("profiles").doc(ALICE_UID).update({
      bio: "Updated bio for Space Coast weekends!",
      interests: ["Beaches", "Live Music"],
      customInterests: ["Sunrise coffee"],
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field on update
  await assertFails(
    aliceDb.collection("profiles").doc(ALICE_UID).update({
      isVerified: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject underage (<18)
  await assertFails(
    aliceDb.collection("profiles").doc(ALICE_UID).update({
      age: 17,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    aliceDb.collection("profiles").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user cannot overwrite Alice's profile
  await assertFails(
    bobDb.collection("profiles").doc(ALICE_UID).update({
      bio: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Unfiltered list query on profiles fails; filtered discoveryActive == true succeeds
  await assertFails(bobDb.collection("profiles").get());
  await assertSucceeds(
    bobDb.collection("profiles").where("discoveryActive", "==", true).limit(50).get()
  );
});

test("Private user preferences & swipes: strictly isolated to owner", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validPrefsPayload(ALICE_UID))
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      selectedFilterInterests: ["Surfing", "Paddleboard yoga"],
      customInterests: ["Paddleboard yoga", "Rocket photography"],
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob cannot read or write Alice's private preferences
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      minAge: 25,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Swipes subcollection
  const now = new Date(Date.now() - 1000);
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("swipes").doc(BOB_UID).set({
      targetId: BOB_UID,
      decision: "LIKE",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("swipes").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("swipes").get()
  );
});

test("Likes, mutual matches, and denormalized chat messages enforce membership", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("profiles").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, "Alice", "Cocoa Beach"))
  );
  await assertSucceeds(
    bobDb.collection("profiles").doc(BOB_UID).set(validProfilePayload(BOB_UID, "Bob", "Melbourne"))
  );

  const now = new Date(Date.now() - 1500);
  const matchId = `${ALICE_UID}_${BOB_UID}`;

  // Alice cannot forge a match before Bob likes Alice
  await assertFails(
    aliceDb.collection("matches").doc(matchId).set({
      memberUids: [ALICE_UID, BOB_UID],
      uidA: ALICE_UID,
      uidB: BOB_UID,
      userAName: "Alice",
      userBName: "Bob",
      userACity: "Cocoa Beach",
      userBCity: "Melbourne",
      userAAvatar: "cocoa_surf",
      userBAvatar: "eau_gallie",
      sharedInterests: ["Beaches"],
      lastMessage: "Hey!",
      lastMessageAt: now,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob sends Like to Alice
  await assertSucceeds(
    bobDb.collection("likes").doc(`${BOB_UID}_${ALICE_UID}`).set({
      fromUid: BOB_UID,
      toUid: ALICE_UID,
      type: "LIKE",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice likes Bob and creates the mutual match
  await assertSucceeds(
    aliceDb.collection("likes").doc(`${ALICE_UID}_${BOB_UID}`).set({
      fromUid: ALICE_UID,
      toUid: BOB_UID,
      type: "LIKE",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("matches").doc(matchId).set({
      memberUids: [ALICE_UID, BOB_UID],
      uidA: ALICE_UID,
      uidB: BOB_UID,
      userAName: "Alice",
      userBName: "Bob",
      userACity: "Cocoa Beach",
      userBCity: "Melbourne",
      userAAvatar: "cocoa_surf",
      userBAvatar: "eau_gallie",
      sharedInterests: ["Beaches", "Surfing"],
      lastMessage: "It's a Space Coast match!",
      lastMessageAt: now,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Scoped match queries succeed; unfiltered fails; Charlie cannot access
  await assertSucceeds(
    aliceDb.collection("matches").where("memberUids", "array-contains", ALICE_UID).get()
  );
  await assertFails(charlieDb.collection("matches").doc(matchId).get());
  await assertFails(aliceDb.collection("matches").get());

  // Chat messages: members send & list with memberUids filter; Charlie denied
  await assertSucceeds(
    bobDb.collection("matches").doc(matchId).collection("messages").doc("msg_1").set({
      senderId: BOB_UID,
      memberUids: [ALICE_UID, BOB_UID],
      text: "Want to watch the launch from Jetty Park?",
      createdAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    aliceDb
      .collection("matches")
      .doc(matchId)
      .collection("messages")
      .where("memberUids", "array-contains", ALICE_UID)
      .get()
  );
  // Non-member Charlie cannot read match, direct message, unfiltered messages, or write a message
  await assertFails(
    charlieDb.collection("matches").doc(matchId).collection("messages").doc("msg_1").get()
  );
  await assertFails(
    charlieDb.collection("matches").doc(matchId).collection("messages").get()
  );
  await assertFails(
    charlieDb.collection("matches").doc(matchId).collection("messages").doc("msg_2").set({
      senderId: CHARLIE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      text: "Intruder message",
      createdAt: new Date(Date.now() - 500),
    })
  );
  const charlieFiltered = await assertSucceeds(
    charlieDb
      .collection("matches")
      .doc(matchId)
      .collection("messages")
      .where("memberUids", "array-contains", CHARLIE_UID)
      .get()
  );
  assert.strictEqual(charlieFiltered.size, 0);
});

test("Safety reports: reporter can create and read own report; cannot spoof reporterId", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("reports").doc("rep_1").set({
      reporterId: ALICE_UID,
      reportedUserId: BOB_UID,
      reason: "Spam",
      details: "Promotional links in bio.",
      createdAt: now,
    })
  );
  await assertFails(
    bobDb.collection("reports").doc("rep_2").set({
      reporterId: ALICE_UID,
      reportedUserId: CHARLIE_UID,
      reason: "Spam",
      details: "Spoofed reporter.",
      createdAt: now,
    })
  );
  await assertFails(bobDb.collection("reports").doc("rep_1").get());
});

test("Account deletion: owner can delete own profile, preferences, swipes, blocked, likes, and matches; non-owner cannot", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("profiles").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, "Alice", "Cocoa Beach"))
  );
  await assertSucceeds(
    bobDb.collection("profiles").doc(BOB_UID).set(validProfilePayload(BOB_UID, "Bob", "Melbourne"))
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validPrefsPayload(ALICE_UID)));
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("swipes").doc(BOB_UID).set({
      targetId: BOB_UID,
      decision: "LIKE",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("blocked").doc(CHARLIE_UID).set({
      targetId: CHARLIE_UID,
      reason: "Spam",
      createdAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("likes").doc(`${BOB_UID}_${ALICE_UID}`).set({
      fromUid: BOB_UID,
      toUid: ALICE_UID,
      type: "LIKE",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("likes").doc(`${ALICE_UID}_${BOB_UID}`).set({
      fromUid: ALICE_UID,
      toUid: BOB_UID,
      type: "LIKE",
      createdAt: now,
      updatedAt: now,
    })
  );
  const matchId = `${ALICE_UID}_${BOB_UID}`;
  await assertSucceeds(
    aliceDb.collection("matches").doc(matchId).set({
      memberUids: [ALICE_UID, BOB_UID],
      uidA: ALICE_UID,
      uidB: BOB_UID,
      userAName: "Alice",
      userBName: "Bob",
      userACity: "Cocoa Beach",
      userBCity: "Melbourne",
      userAAvatar: "cocoa_surf",
      userBAvatar: "eau_gallie",
      sharedInterests: ["Beaches"],
      lastMessage: "Matched!",
      lastMessageAt: now,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Non-owner Charlie cannot delete Alice's docs or match
  await assertFails(charlieDb.collection("profiles").doc(ALICE_UID).delete());
  await assertFails(charlieDb.collection("users").doc(ALICE_UID).delete());
  await assertFails(charlieDb.collection("matches").doc(matchId).delete());

  // Alice deletes all of her account data
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("swipes").doc(BOB_UID).delete());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("blocked").doc(CHARLIE_UID).delete());
  await assertSucceeds(aliceDb.collection("likes").doc(`${ALICE_UID}_${BOB_UID}`).delete());
  await assertSucceeds(aliceDb.collection("matches").doc(matchId).delete());
  await assertSucceeds(aliceDb.collection("profiles").doc(ALICE_UID).delete());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).delete());
});

