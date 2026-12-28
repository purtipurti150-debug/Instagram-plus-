const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_001";
const BOB_UID = "bob_uid_002";
const EVE_UID = "eve_uid_003";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msAgo = 2000) {
  return new Date(Date.now() - msAgo);
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules, host: emulatorHost, port: emulatorPort },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Counter tampering and oversized Base64 media are blocked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "alisha_ji",
      displayName: "आलिशा",
      followersCount: 0,
      followingCount: 0,
      postsCount: 0,
      visibility: "PUBLIC",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject jump from 0 to 99 postsCount
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      postsCount: 99,
      updatedAt: pastDate(1000),
    })
  );

  // Reject Base64 media larger than 650,000 bytes
  await assertFails(
    aliceDb.collection("post_media").doc("oversized").set({
      ownerId: ALICE_UID,
      imageBase64: "A".repeat(650001),
      aspectRatio: 1.0,
      visibility: "PUBLIC",
      createdAt: ts,
    })
  );

  // Reject non-HTTPS videoUrl on Reels
  await assertFails(
    aliceDb.collection("posts").doc("reel_bad").set({
      authorId: ALICE_UID,
      authorUsername: "alisha_ji",
      authorName: "आलिशा",
      postType: "REEL",
      caption: "bad url",
      category: "यात्रा",
      hashtags: [],
      videoUrl: "http://insecure.example/video.mp4",
      visibility: "PUBLIC",
      likesCount: 0,
      commentsCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Accept valid HTTPS videoUrl reel without Base64 mediaId
  await assertSucceeds(
    aliceDb.collection("posts").doc("reel_ok").set({
      authorId: ALICE_UID,
      authorUsername: "alisha_ji",
      authorName: "आलिशा",
      postType: "REEL",
      caption: "हिमालय रील",
      category: "यात्रा",
      hashtags: ["यात्रा"],
      videoUrl: "https://cdn.example.com/reel.mp4",
      visibility: "PUBLIC",
      likesCount: 0,
      commentsCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Notifications, blocks, reports, and direct message isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();
  const ts = pastDate(4000);

  // Notification: Alice notifies Bob, Eve cannot read Bob's notifications
  await assertSucceeds(
    aliceDb.collection("users").doc(BOB_UID).collection("notifications").doc("n_1").set({
      actorId: ALICE_UID,
      actorName: "आलिशा",
      actorUsername: "alisha_ji",
      type: "FOLLOW",
      message: "ने आपको फॉलो किया",
      read: false,
      createdAt: ts,
    })
  );
  await assertFails(eveDb.collection("users").doc(BOB_UID).collection("notifications").get());
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("notifications").doc("n_1").update({ read: true })
  );

  // Block: Alice blocks Bob
  await assertSucceeds(
    aliceDb.collection("blocks").doc(`${ALICE_UID}_${BOB_UID}`).set({
      blockerId: ALICE_UID,
      blockedId: BOB_UID,
      createdAt: ts,
    })
  );
  await assertFails(bobDb.collection("blocks").doc(`${ALICE_UID}_${BOB_UID}`).get());

  // Report: Alice reports a post; Eve cannot read Alice's report
  await assertSucceeds(
    aliceDb.collection("reports").doc("rep_1").set({
      reporterId: ALICE_UID,
      targetType: "POST",
      targetId: "post_123",
      reason: "स्पैम",
      createdAt: ts,
    })
  );
  await assertFails(eveDb.collection("reports").doc("rep_1").get());

  // DM Conversation: Alice & Bob only; Eve blocked
  const convId = [ALICE_UID, BOB_UID].sort().join("_");
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).set({
      participantUids: [ALICE_UID, BOB_UID].sort(),
      initiatedBy: ALICE_UID,
      status: "REQUEST",
      lastMessageText: "नमस्ते!",
      lastSenderId: ALICE_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("m_1").set({
      conversationId: convId,
      participantUids: [ALICE_UID, BOB_UID].sort(),
      senderId: ALICE_UID,
      text: "नमस्ते रोहन!",
      createdAt: ts,
    })
  );
  await assertFails(eveDb.collection("conversations").doc(convId).get());
  await assertFails(
    eveDb.collection("conversations").doc(convId).collection("messages")
      .where("participantUids", "array-contains", EVE_UID).get()
  );
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).update({
      status: "ACTIVE",
      updatedAt: pastDate(1000),
    })
  );
});
