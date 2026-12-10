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
const ADMIN_UID = "admin_789";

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

function pastDate(msOffset = 5000) {
  return new Date(Date.now() - msOffset);
}

test("Unauthenticated user: denied all reads and writes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("songs").where("availabilityStatus", "==", "available").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Hacker",
      preferredQuality: "HIGH",
      streamOnWifiOnly: false,
      downloadOnWifiOnly: true,
      themeMode: "DARK",
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("UserProfile: owner create/read/partial update succeed; cross-user & ghost fields & future timestamp fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      preferredQuality: "HIGH",
      streamOnWifiOnly: false,
      downloadOnWifiOnly: true,
      themeMode: "DARK",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  // Partial update preserving createdAt (including LIGHT themeMode)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      preferredQuality: "STANDARD",
      streamOnWifiOnly: true,
      themeMode: "LIGHT",
      updatedAt: pastDate(1000),
    })
  );

  // Invalid themeMode rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      themeMode: "NEON_INVALID",
      updatedAt: pastDate(1000),
    })
  );

  // Cross-user PII read/write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(bobDb.collection("users").get());

  // Shadow update (ghost field / role escalation) denied
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(1000),
    })
  );

  // Tampered future timestamp denied
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice2",
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Immutable createdAt mutation denied
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );
});

test("LikedSongs & Playlists & PlaylistTracks & RecentlyPlayed & SearchHistory: owner scoped & Parent Gate enforced", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(5000);

  // Liked song create + list
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("likedSongs").doc("song_1").set({
      userId: ALICE_UID,
      songId: "song_1",
      title: "Midnight Raga",
      artist: "Aarav Sen",
      album: "Nocturne",
      durationMs: 215000,
      sourceType: "CLOUD",
      likedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("likedSongs").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("likedSongs").get()
  );

  // Track without parent playlist fails (Parent Gate)
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("playlists")
      .doc("pl_missing")
      .collection("tracks")
      .doc("trk_1")
      .set({
        userId: ALICE_UID,
        playlistId: "pl_missing",
        songId: "song_1",
        title: "Midnight Raga",
        artist: "Aarav Sen",
        album: "Nocturne",
        durationMs: 215000,
        sourceType: "CLOUD",
        orderIndex: 0,
        addedAt: now,
      })
  );

  // Create playlist then add track
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("playlists").doc("pl_1").set({
      userId: ALICE_UID,
      name: "Late Night Drive",
      songCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("playlists")
      .doc("pl_1")
      .collection("tracks")
      .doc("trk_1")
      .set({
        userId: ALICE_UID,
        playlistId: "pl_1",
        songId: "song_1",
        title: "Midnight Raga",
        artist: "Aarav Sen",
        album: "Nocturne",
        durationMs: 215000,
        sourceType: "CLOUD",
        orderIndex: 0,
        addedAt: now,
      })
  );

  // Recently played & search history
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("recentlyPlayed").doc("song_1").set({
      userId: ALICE_UID,
      songId: "song_1",
      title: "Midnight Raga",
      artist: "Aarav Sen",
      album: "Nocturne",
      durationMs: 215000,
      sourceType: "CLOUD",
      playedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("searchHistory").doc("q_1").set({
      userId: ALICE_UID,
      query: "midnight",
      searchedAt: now,
    })
  );
});

test("Central Catalog & Admins: customers read only available songs; only admins can write; self-admin escalation denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("admins").doc(ADMIN_UID).set({ role: "catalog_admin" });
    await db.collection("songs").doc("song_pub").set({
      driveFileId: "drive_abc_1",
      title: "Sufi Dawn",
      artist: "Kabir Ensemble",
      album: "Horizons",
      genre: "Sufi",
      language: "Hindi",
      durationMs: 240000,
      fileFormat: "mp3",
      fileSizeBytes: 5242880,
      releaseYear: 2025,
      availabilityStatus: "available",
      metadataStatus: "verified",
      playCount: 12,
      trendingScore: 40,
      downloadAllowed: true,
      createdAt: pastDate(10000),
      updatedAt: pastDate(10000),
    });
    await db.collection("songs").doc("song_hidden").set({
      driveFileId: "drive_abc_2",
      title: "Draft Track",
      artist: "Studio",
      album: "Unreleased",
      genre: "Pop",
      language: "English",
      durationMs: 180000,
      fileFormat: "flac",
      fileSizeBytes: 25000000,
      releaseYear: 2026,
      availabilityStatus: "processing",
      metadataStatus: "auto",
      playCount: 0,
      trendingScore: 0,
      downloadAllowed: false,
      createdAt: pastDate(10000),
      updatedAt: pastDate(10000),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();

  // Filtered query matching rule succeeds
  await assertSucceeds(
    aliceDb.collection("songs").where("availabilityStatus", "==", "available").get()
  );

  // Unfiltered query or reading unavailable song fails for regular customer
  await assertFails(aliceDb.collection("songs").get());
  await assertFails(aliceDb.collection("songs").doc("song_hidden").get());

  // Regular user cannot write catalog or grant themselves admin
  await assertFails(
    aliceDb.collection("songs").doc("song_pub").update({
      title: "Hacked",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(aliceDb.collection("admins").doc(ALICE_UID).set({ role: "admin" }));

  // Admin can list all and update metadata
  await assertSucceeds(adminDb.collection("songs").get());
  await assertSucceeds(
    adminDb.collection("songs").doc("song_hidden").update({
      availabilityStatus: "available",
      metadataStatus: "verified",
      updatedAt: pastDate(1000),
    })
  );
});
