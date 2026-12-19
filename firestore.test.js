const { test, before, after, beforeEach } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require("@firebase/rules-unit-testing");

const HOST = "127.0.0.1";
const PORT = 8085;
const PROJECT_ID = "demo-no-project";
const DATABASE_ID = "ai-studio-android-mudanopa-d5aeb3d4-f73d-412f-927b-6fefe89ae6d2";

let testEnv;

function nowTimestamp() {
  return new Date();
}

function futureTimestamp() {
  return new Date(Date.now() + 24 * 60 * 60 * 1000);
}

function validUser(uid = "alice", overrides = {}) {
  return {
    userId: uid,
    displayName: "Alice Watcher",
    email: "alice@example.com",
    photoUrl: "https://example.com/alice.jpg",
    referralCode: "MUDANO-AL12",
    createdAt: nowTimestamp(),
    updatedAt: nowTimestamp(),
    ...overrides,
  };
}

function validWallet(overrides = {}) {
  return {
    coinsBalance: 12500,
    lifetimeCoinsEarned: 12500,
    cashBalancePhp: 0.0,
    checkInStreak: 0,
    lastCheckInDayKey: "",
    watchSecondsToday: 0,
    lastWatchDayKey: "2026-12-19",
    claimedMilestoneIds: [],
    claimedTaskIds: [],
    myReferralCode: "MUDANO-AL12",
    boundReferralCode: "",
    inviteCount: 0,
    switchedSubtitlesOnce: false,
    createdAt: nowTimestamp(),
    updatedAt: nowTimestamp(),
    ...overrides,
  };
}

function validSeriesState(seriesId = "midnight_umbrella", overrides = {}) {
  return {
    seriesId,
    saved: true,
    lastEpisodeNumber: 1,
    lastProgress: 0.35,
    createdAt: nowTimestamp(),
    updatedAt: nowTimestamp(),
    ...overrides,
  };
}

function validEpisodeState(episodeId = "mu_ep1", seriesId = "midnight_umbrella", overrides = {}) {
  return {
    episodeId,
    seriesId,
    liked: true,
    offlineSaved: false,
    progress: 0.5,
    completed: false,
    createdAt: nowTimestamp(),
    updatedAt: nowTimestamp(),
    ...overrides,
  };
}

function validTransaction(overrides = {}) {
  return {
    type: "EARNED",
    title: "New viewer welcome bonus",
    coinsDelta: 12500,
    cashDeltaPhp: 0.0,
    statusLabel: "Credited",
    createdAt: nowTimestamp(),
    ...overrides,
  };
}

function validComment(episodeId = "mu_ep1", authorId = "alice", overrides = {}) {
  return {
    episodeId,
    authorId,
    authorName: "Alice Watcher",
    text: "That rooftop reveal gave me chills!",
    likesCount: 0,
    createdAt: nowTimestamp(),
    ...overrides,
  };
}

before(async () => {
  const rules = fs.readFileSync("firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      host: HOST,
      port: PORT,
      rules,
    },
  });
});

beforeEach(async () => {
  await testEnv.clearFirestore();
});

after(async () => {
  await testEnv.cleanup();
});

test("User profile: owner CRUD, no list, no cross-user read, no PII leak", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const alice = testEnv.authenticatedContext("alice").firestore();
  const bob = testEnv.authenticatedContext("bob").firestore();

  // Unauthenticated denied
  await assertFails(unauth.collection("users").doc("alice").set(validUser("alice")));
  await assertFails(unauth.collection("users").doc("alice").get());

  // Owner create succeeds
  await assertSucceeds(alice.collection("users").doc("alice").set(validUser("alice")));
  await assertSucceeds(alice.collection("users").doc("alice").get());

  // List all users denied
  await assertFails(alice.collection("users").get());
  await assertFails(bob.collection("users").get());

  // Cross-user read/write denied
  await assertFails(bob.collection("users").doc("alice").get());
  await assertFails(bob.collection("users").doc("alice").update({ displayName: "Hacked", updatedAt: nowTimestamp() }));
  await assertFails(bob.collection("users").doc("alice").delete());

  // Ghost field / id poisoning / future timestamp denied
  await assertFails(alice.collection("users").doc("alice").set(validUser("alice", { id: "alice" })));
  await assertFails(alice.collection("users").doc("alice").set(validUser("alice", { extra: "nope" })));
  await assertFails(alice.collection("users").doc("alice").update({ referralCode: "CHANGED", updatedAt: nowTimestamp() }));
  await assertFails(alice.collection("users").doc("alice").update({ displayName: "Alice 2", updatedAt: futureTimestamp() }));
  await assertFails(alice.collection("users").doc("alice").update({ createdAt: nowTimestamp(), updatedAt: nowTimestamp() }));

  // Valid owner update succeeds
  await assertSucceeds(alice.collection("users").doc("alice").update({ displayName: "Alice M.", updatedAt: nowTimestamp() }));
});

test("Wallet: owner get/create/update main only, bounds enforced", async () => {
  const alice = testEnv.authenticatedContext("alice").firestore();
  const bob = testEnv.authenticatedContext("bob").firestore();

  // Wrong wallet doc id denied
  await assertFails(alice.collection("users").doc("alice").collection("wallet").doc("alt").set(validWallet()));

  // Negative coins or out-of-bounds rejected
  await assertFails(alice.collection("users").doc("alice").collection("wallet").doc("main").set(validWallet({ coinsBalance: -1 })));
  await assertFails(alice.collection("users").doc("alice").collection("wallet").doc("main").set(validWallet({ checkInStreak: 8 })));
  await assertFails(alice.collection("users").doc("alice").collection("wallet").doc("main").set(validWallet({ cashBalancePhp: -5 })));

  // Valid create and update
  const ref = alice.collection("users").doc("alice").collection("wallet").doc("main");
  await assertSucceeds(ref.set(validWallet()));
  await assertSucceeds(ref.get());
  await assertSucceeds(ref.update({
    coinsBalance: 13000,
    lifetimeCoinsEarned: 13000,
    checkInStreak: 1,
    lastCheckInDayKey: "2026-12-19",
    updatedAt: nowTimestamp(),
  }));

  // Immutable createdAt cannot change
  await assertFails(ref.update({ createdAt: nowTimestamp(), updatedAt: nowTimestamp() }));

  // Cannot list wallet collection or cross-user read
  await assertFails(alice.collection("users").doc("alice").collection("wallet").get());
  await assertFails(bob.collection("users").doc("alice").collection("wallet").doc("main").get());
});

test("SeriesStates & EpisodeStates: owner list/CRUD, seriesId/episodeId match, progress bounds", async () => {
  const alice = testEnv.authenticatedContext("alice").firestore();
  const bob = testEnv.authenticatedContext("bob").firestore();

  // Mismatched seriesId rejected
  await assertFails(
    alice.collection("users").doc("alice").collection("seriesStates").doc("midnight_umbrella")
      .set(validSeriesState("other_series"))
  );
  // Progress > 1 rejected
  await assertFails(
    alice.collection("users").doc("alice").collection("seriesStates").doc("midnight_umbrella")
      .set(validSeriesState("midnight_umbrella", { lastProgress: 1.5 }))
  );

  // Valid series state create/list/update/delete
  const sRef = alice.collection("users").doc("alice").collection("seriesStates").doc("midnight_umbrella");
  await assertSucceeds(sRef.set(validSeriesState("midnight_umbrella")));
  await assertSucceeds(alice.collection("users").doc("alice").collection("seriesStates").get());
  await assertSucceeds(sRef.update({ saved: false, lastProgress: 0.75, updatedAt: nowTimestamp() }));
  await assertFails(bob.collection("users").doc("alice").collection("seriesStates").get());

  // Episode state
  const eRef = alice.collection("users").doc("alice").collection("episodeStates").doc("mu_ep1");
  await assertFails(eRef.set(validEpisodeState("wrong_id", "midnight_umbrella")));
  await assertSucceeds(eRef.set(validEpisodeState("mu_ep1", "midnight_umbrella")));
  await assertSucceeds(alice.collection("users").doc("alice").collection("episodeStates").get());
  await assertSucceeds(eRef.update({ liked: false, offlineSaved: true, progress: 0.96, completed: true, updatedAt: nowTimestamp() }));
  await assertFails(eRef.update({ seriesId: "hijack", updatedAt: nowTimestamp() }));
  await assertFails(bob.collection("users").doc("alice").collection("episodeStates").doc("mu_ep1").get());
});

test("Transactions: owner create/list/delete, immutable (no update), valid enum", async () => {
  const alice = testEnv.authenticatedContext("alice").firestore();
  const bob = testEnv.authenticatedContext("bob").firestore();

  const txRef = alice.collection("users").doc("alice").collection("transactions").doc("tx_001");
  await assertFails(txRef.set(validTransaction({ type: "MAGIC" })));
  await assertSucceeds(txRef.set(validTransaction()));
  await assertSucceeds(alice.collection("users").doc("alice").collection("transactions").orderBy("createdAt", "desc").get());
  await assertFails(txRef.update({ coinsDelta: 999999 }));
  await assertFails(bob.collection("users").doc("alice").collection("transactions").get());
  await assertSucceeds(txRef.delete());
});

test("Episode comments: signed-in read, owner-only create/delete, no spoofing, no update", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const alice = testEnv.authenticatedContext("alice").firestore();
  const bob = testEnv.authenticatedContext("bob").firestore();

  const cRef = alice.collection("episodes").doc("mu_ep1").collection("comments").doc("c_001");

  // Unauth cannot read or write
  await assertFails(unauth.collection("episodes").doc("mu_ep1").collection("comments").get());
  await assertFails(unauth.collection("episodes").doc("mu_ep1").collection("comments").doc("c_001").set(validComment("mu_ep1", "alice")));

  // Spoofed authorId or non-zero likesCount denied
  await assertFails(cRef.set(validComment("mu_ep1", "bob")));
  await assertFails(cRef.set(validComment("mu_ep1", "alice", { likesCount: 500 })));
  await assertFails(cRef.set(validComment("mu_ep1", "alice", { email: "alice@example.com" })));
  await assertFails(cRef.set(validComment("mu_ep1", "alice", { text: "" })));

  // Valid create succeeds
  await assertSucceeds(cRef.set(validComment("mu_ep1", "alice")));

  // Bob (signed in) can read comments
  await assertSucceeds(bob.collection("episodes").doc("mu_ep1").collection("comments").orderBy("createdAt", "desc").get());

  // Neither Alice nor Bob can update comments
  await assertFails(cRef.update({ text: "edited" }));
  await assertFails(bob.collection("episodes").doc("mu_ep1").collection("comments").doc("c_001").update({ likesCount: 99 }));

  // Bob cannot delete Alice's comment; Alice can delete her own
  await assertFails(bob.collection("episodes").doc("mu_ep1").collection("comments").doc("c_001").delete());
  await assertSucceeds(cRef.delete());
});

test("Drama submissions & published dramas: creator submit, owner-only read, verified admin review/publish", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const alice = testEnv.authenticatedContext("alice", {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const bob = testEnv.authenticatedContext("bob", {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();
  const unverifiedAdmin = testEnv.authenticatedContext("fakeAdmin", {
    email: "dstevenjean@gmail.com",
    email_verified: false,
  }).firestore();
  const admin = testEnv.authenticatedContext("ownerUid", {
    email: "dstevenjean@gmail.com",
    email_verified: true,
  }).firestore();

  const validSub = (creatorId = "alice", overrides = {}) => ({
    title: "Neon Promise",
    tagline: "One night in Makati changes two destinies.",
    synopsis: "A rising architect discovers her rival owns the studio she must save.",
    genre: "ROMANCE",
    audioBadge: "Original · EN",
    cast: ["Maya Cruz", "Liam Tan"],
    episodeNumber: 1,
    episodeTitle: "Glass Elevator",
    durationSec: 95,
    videoUrl: "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4",
    posterUrl: "",
    rightsConfirmed: true,
    creatorId,
    creatorName: "Alice Studio",
    status: "pending",
    reviewNote: "",
    publishedDramaId: "",
    createdAt: nowTimestamp(),
    updatedAt: nowTimestamp(),
    ...overrides,
  });

  const validPublished = (overrides = {}) => ({
    title: "Neon Promise",
    tagline: "One night in Makati changes two destinies.",
    synopsis: "A rising architect discovers her rival owns the studio she must save.",
    genre: "ROMANCE",
    audioBadge: "Original · EN",
    cast: ["Maya Cruz", "Liam Tan"],
    episodeNumber: 1,
    episodeTitle: "Glass Elevator",
    durationSec: 95,
    videoUrl: "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4",
    posterUrl: "",
    creatorId: "alice",
    creatorName: "Alice Studio",
    sourceType: "PARTNER",
    submissionId: "sub_001",
    createdAt: nowTimestamp(),
    updatedAt: nowTimestamp(),
    ...overrides,
  });

  const subRef = alice.collection("dramaSubmissions").doc("sub_001");

  // Unauth rejected
  await assertFails(unauth.collection("dramaSubmissions").doc("sub_001").set(validSub("alice")));
  await assertFails(unauth.collection("publishedDramas").get());

  // Creators cannot self-approve, spoof creatorId, omit rights confirmation, or use http:// URLs
  await assertFails(subRef.set(validSub("alice", { status: "approved" })));
  await assertFails(subRef.set(validSub("bob")));
  await assertFails(subRef.set(validSub("alice", { rightsConfirmed: false })));
  await assertFails(subRef.set(validSub("alice", { videoUrl: "http://insecure.example.com/a.mp4" })));

  // Valid creator submission succeeds
  await assertSucceeds(subRef.set(validSub("alice")));

  // Creator can query own submissions with filter, NOT all submissions
  await assertSucceeds(alice.collection("dramaSubmissions").where("creatorId", "==", "alice").get());
  await assertFails(alice.collection("dramaSubmissions").get());
  await assertFails(bob.collection("dramaSubmissions").doc("sub_001").get());
  await assertFails(bob.collection("dramaSubmissions").where("creatorId", "==", "alice").get());

  // Creator and unverified admin CANNOT approve or publish
  await assertFails(subRef.update({ status: "approved", updatedAt: nowTimestamp() }));
  await assertFails(unverifiedAdmin.collection("dramaSubmissions").doc("sub_001").update({ status: "approved", updatedAt: nowTimestamp() }));
  await assertFails(alice.collection("publishedDramas").doc("pub_001").set(validPublished()));
  await assertFails(unverifiedAdmin.collection("publishedDramas").doc("pub_001").set(validPublished()));

  // Verified admin CAN list all submissions, approve, and publish
  await assertSucceeds(admin.collection("dramaSubmissions").get());
  await assertSucceeds(admin.collection("dramaSubmissions").doc("sub_001").update({
    status: "approved",
    reviewNote: "Approved for launch!",
    publishedDramaId: "pub_001",
    updatedAt: nowTimestamp(),
  }));
  await assertSucceeds(admin.collection("publishedDramas").doc("pub_001").set(validPublished()));

  // Approved submission cannot be deleted by creator or re-updated
  await assertFails(subRef.delete());
  await assertFails(admin.collection("dramaSubmissions").doc("sub_001").update({
    status: "rejected",
    reviewNote: "changed",
    updatedAt: nowTimestamp(),
  }));

  // Any signed-in watcher can read published dramas; only admin can delete
  await assertSucceeds(bob.collection("publishedDramas").get());
  await assertFails(bob.collection("publishedDramas").doc("pub_001").delete());
  await assertSucceeds(admin.collection("publishedDramas").doc("pub_001").delete());
});

test("Default deny on undeclared collections", async () => {
  const alice = testEnv.authenticatedContext("alice").firestore();
  await assertFails(alice.collection("adminSecrets").doc("x").get());
  await assertFails(alice.collection("adminSecrets").doc("x").set({ key: "bad" }));
});
