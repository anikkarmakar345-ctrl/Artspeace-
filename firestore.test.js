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
const CHARLIE_UID = "charlie_789";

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

// --- USER PROFILE & ISOLATION ---

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauth.collection("artworks").where("moderationStatus", "==", "approved").get()
  );
  await assertFails(unauth.collection("artwork_media").doc("art_1").get());
  await assertFails(unauth.collection("reports").doc("rep_1").get());
});

test("User profile: owner create, partial update, cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "AliceArt",
      bio: "Watercolor and botanical sketches.",
      avatarUrl: "",
      privateAccount: false,
      hideActivity: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid partial profile update preserving createdAt and userId
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      username: "AliceStudio",
      bio: "Minimalist cream & brown illustrations.",
      privateAccount: true,
      updatedAt: pastDate(1000),
    })
  );

  // Cross-user read & write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      bio: "Hijacked",
      updatedAt: pastDate(500),
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      bio: "Future tamper",
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Extra ghost field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );
});

// --- ARTWORKS & MEDIA ---

test("Artwork: create, approved feed query, creator edit/delete, cross-user protection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(5000);

  // Valid artwork create mirroring Kotlin ArtworkRepository (no `id` key)
  await assertSucceeds(
    aliceDb.collection("artworks").doc("art_1").set({
      creatorId: ALICE_UID,
      creatorUsername: "AliceArt",
      title: "Warm Terrace Study",
      description: "Digital painting inspired by morning plaster shadows.",
      category: "Digital Paintings",
      imageUrl: "",
      hasInlineMedia: true,
      thumbnailBase64: "AAAA1234BBBB5678",
      aspectRatio: 0.75,
      moderationStatus: "approved",
      likeCount: 0,
      saveCount: 0,
      reportCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Separate media payload doc
  await assertSucceeds(
    aliceDb.collection("artwork_media").doc("art_1").set({
      creatorId: ALICE_UID,
      mimeType: "image/jpeg",
      imageBase64: "ABCDEF0123456789ABCDEF0123456789",
      widthPx: 800,
      heightPx: 1066,
      createdAt: ts,
    })
  );

  // Aligned list query succeeds
  await assertSucceeds(
    bobDb.collection("artworks").where("moderationStatus", "==", "approved").get()
  );

  // Creator's own uploads query succeeds
  await assertSucceeds(
    aliceDb.collection("artworks").where("creatorId", "==", ALICE_UID).get()
  );

  // Unfiltered artwork list query fails
  await assertFails(bobDb.collection("artworks").get());

  // Listing artwork_media directly is forbidden
  await assertFails(bobDb.collection("artwork_media").get());

  // Non-owner cannot edit or delete artwork or media
  await assertFails(
    bobDb.collection("artworks").doc("art_1").update({
      title: "Stolen Title",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(bobDb.collection("artworks").doc("art_1").delete());
  await assertFails(bobDb.collection("artwork_media").doc("art_1").delete());

  // Non-owner CAN increment likeCount by +1
  await assertSucceeds(
    bobDb.collection("artworks").doc("art_1").update({
      likeCount: 1,
      updatedAt: pastDate(1000),
    })
  );

  // Cannot jump likeCount by +50
  await assertFails(
    bobDb.collection("artworks").doc("art_1").update({
      likeCount: 51,
      updatedAt: pastDate(900),
    })
  );

  // Non-owner CAN increment saveCount by +1
  await assertSucceeds(
    bobDb.collection("artworks").doc("art_1").update({
      saveCount: 1,
      updatedAt: pastDate(800),
    })
  );

  // Invalid category or non-http imageUrl rejected on create
  await assertFails(
    aliceDb.collection("artworks").doc("art_bad").set({
      creatorId: ALICE_UID,
      creatorUsername: "AliceArt",
      title: "Bad Category",
      description: "",
      category: "CryptoArt",
      imageUrl: "javascript:alert(1)",
      hasInlineMedia: false,
      aspectRatio: 1.0,
      moderationStatus: "approved",
      likeCount: 0,
      saveCount: 0,
      reportCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Owner can edit title/description/category
  await assertSucceeds(
    aliceDb.collection("artworks").doc("art_1").update({
      title: "Warm Terrace Study II",
      description: "Updated color notes.",
      category: "Illustrations",
      updatedAt: pastDate(500),
    })
  );

  // Owner can delete their own artwork & media
  await assertSucceeds(aliceDb.collection("artworks").doc("art_1").delete());
  await assertSucceeds(aliceDb.collection("artwork_media").doc("art_1").delete());
});

// --- LIKES, SAVED & BLOCKED SUBCOLLECTIONS ---

test("Subcollections: likes, saved, and blocked are strictly owner-only", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("likes").doc("art_1").set({
      userId: ALICE_UID,
      artworkId: "art_1",
      createdAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("likes").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("likes").get()
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("saved").doc("showcase_arch").set({
      userId: ALICE_UID,
      artworkId: "showcase_arch",
      title: "Sunlit Terracotta Arch",
      creatorUsername: "ArtspaceCurated",
      creatorId: "artspace_curated",
      category: "Digital Paintings",
      imageUrl: "",
      hasInlineMedia: false,
      aspectRatio: 0.75,
      showcase: true,
      showcaseKey: "terracotta_arch",
      createdAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("saved").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("saved").get()
  );

  // Blocking self is denied; blocking another user succeeds
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("blocked").doc(ALICE_UID).set({
      userId: ALICE_UID,
      blockedUserId: ALICE_UID,
      blockedUsername: "AliceArt",
      createdAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("blocked").doc(BOB_UID).set({
      userId: ALICE_UID,
      blockedUserId: BOB_UID,
      blockedUsername: "BobArtist",
      createdAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("blocked").doc(BOB_UID).delete()
  );
});

// --- REPORTS & MODERATION AUTO-FLAGGING ---

test("Reports: immutable audit creation, reporter-only read, auto-flag at 3 reports", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const ts = pastDate(3000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("artworks").doc("art_flag").set({
      creatorId: ALICE_UID,
      creatorUsername: "AliceArt",
      title: "Questionable Piece",
      description: "",
      category: "Other",
      imageUrl: "https://example.com/art.jpg",
      hasInlineMedia: false,
      aspectRatio: 1.0,
      moderationStatus: "approved",
      likeCount: 0,
      saveCount: 0,
      reportCount: 2,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  await assertSucceeds(
    bobDb.collection("reports").doc("rep_1").set({
      reporterId: BOB_UID,
      artworkId: "art_flag",
      artworkTitle: "Questionable Piece",
      creatorId: ALICE_UID,
      reason: "Copyright Infringement",
      details: "Re-uploaded without creator credit.",
      status: "pending",
      createdAt: pastDate(1000),
    })
  );

  // Reporter can read their own report; another user cannot
  await assertSucceeds(bobDb.collection("reports").where("reporterId", "==", BOB_UID).get());
  await assertFails(charlieDb.collection("reports").doc("rep_1").get());
  await assertFails(bobDb.collection("reports").doc("rep_1").delete());

  // 3rd report can auto-flag moderationStatus to 'flagged'
  await assertSucceeds(
    bobDb.collection("artworks").doc("art_flag").update({
      reportCount: 3,
      moderationStatus: "flagged",
      updatedAt: pastDate(500),
    })
  );
});

// --- COMMENTS ---

test("Comments: create, aligned list query, owner edit/delete, cross-user and unauth denial", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(3000);

  await assertFails(
    unauth.collection("comments")
      .where("artworkId", "==", "showcase_terracotta_arch")
      .where("moderationStatus", "==", "approved")
      .get()
  );

  // Alice creates a valid comment
  await assertSucceeds(
    aliceDb.collection("comments").doc("c_1").set({
      artworkId: "showcase_terracotta_arch",
      authorId: ALICE_UID,
      authorUsername: "AliceArt",
      text: "The warm shadows feel so peaceful!",
      moderationStatus: "approved",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Spoofed authorId denied
  await assertFails(
    bobDb.collection("comments").doc("c_spoof").set({
      artworkId: "showcase_terracotta_arch",
      authorId: ALICE_UID,
      authorUsername: "FakeAlice",
      text: "Spoofed!",
      moderationStatus: "approved",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Aligned list query succeeds
  await assertSucceeds(
    bobDb.collection("comments")
      .where("artworkId", "==", "showcase_terracotta_arch")
      .where("moderationStatus", "==", "approved")
      .get()
  );

  // Unfiltered list query fails
  await assertFails(bobDb.collection("comments").get());

  // Cross-user edit & delete denied
  await assertFails(
    bobDb.collection("comments").doc("c_1").update({
      text: "Tampered",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(bobDb.collection("comments").doc("c_1").delete());

  // Empty comment rejected
  await assertFails(
    aliceDb.collection("comments").doc("c_1").update({
      text: "",
      updatedAt: pastDate(1000),
    })
  );

  // Owner can edit text & delete own comment
  await assertSucceeds(
    aliceDb.collection("comments").doc("c_1").update({
      text: "The warm plaster shadows feel so peaceful!",
      updatedAt: pastDate(500),
    })
  );
  await assertSucceeds(aliceDb.collection("comments").doc("c_1").delete());
});

// --- VIDEO ARTWORKS ---

test("Video artwork: inline video/mp4 and HTTPS videoUrl create with validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = pastDate(2000);

  await assertSucceeds(
    aliceDb.collection("artworks").doc("vid_1").set({
      creatorId: ALICE_UID,
      creatorUsername: "AliceArt",
      title: "Studio Time-Lapse",
      description: "Short ink drawing timelapse.",
      category: "Sketches",
      imageUrl: "",
      videoUrl: "",
      mediaType: "video",
      durationSec: 12,
      hasInlineMedia: true,
      thumbnailBase64: "POSTER1234567890",
      aspectRatio: 0.75,
      moderationStatus: "approved",
      likeCount: 0,
      saveCount: 0,
      reportCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("artwork_media").doc("vid_1").set({
      creatorId: ALICE_UID,
      mimeType: "video/mp4",
      imageBase64: "AAAAFFFF0000111122223333",
      widthPx: 720,
      heightPx: 960,
      createdAt: ts,
    })
  );

  // Invalid mediaType rejected
  await assertFails(
    aliceDb.collection("artworks").doc("vid_bad").set({
      creatorId: ALICE_UID,
      creatorUsername: "AliceArt",
      title: "Bad Media",
      description: "",
      category: "Other",
      imageUrl: "",
      videoUrl: "https://example.com/clip.mp4",
      mediaType: "flash",
      durationSec: 10,
      hasInlineMedia: false,
      aspectRatio: 1.0,
      moderationStatus: "approved",
      likeCount: 0,
      saveCount: 0,
      reportCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Categories: new video & motion categories accepted, unknown category denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = pastDate(1500);
  const newCategories = [
    "Gaming Video",
    "Anime Video",
    "Edited Video",
    "Nature Videos",
    "3D & Motion",
    "Art Time-Lapse",
    "Short Films",
    "Cinematic Reels",
  ];

  for (let i = 0; i < newCategories.length; i++) {
    await assertSucceeds(
      aliceDb.collection("artworks").doc(`cat_ok_${i}`).set({
        creatorId: ALICE_UID,
        creatorUsername: "AliceArt",
        title: `Post ${newCategories[i]}`,
        description: "",
        category: newCategories[i],
        imageUrl: "",
        videoUrl: "https://example.com/clip.mp4",
        mediaType: "video",
        durationSec: 15,
        hasInlineMedia: false,
        aspectRatio: 1.33,
        moderationStatus: "approved",
        likeCount: 0,
        saveCount: 0,
        reportCount: 0,
        createdAt: ts,
        updatedAt: ts,
      })
    );
  }

  await assertFails(
    aliceDb.collection("artworks").doc("cat_bad").set({
      creatorId: ALICE_UID,
      creatorUsername: "AliceArt",
      title: "Unknown Category",
      description: "",
      category: "NotARealCategory",
      imageUrl: "",
      videoUrl: "https://example.com/clip.mp4",
      mediaType: "video",
      durationSec: 15,
      hasInlineMedia: false,
      aspectRatio: 1.33,
      moderationStatus: "approved",
      likeCount: 0,
      saveCount: 0,
      reportCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

// --- WEEKLY LEADERBOARD ---

test("Weekly Leaderboard: join at 0 likes, peer vote +1/-1, self-vote and spoofed create denied", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(2000);
  const weekId = "2026-W53";
  const aliceEntryId = `${weekId}_${ALICE_UID}`;

  await assertFails(unauth.collection("leaderboard_entries").where("weekId", "==", weekId).get());

  // Cannot create with non-zero initial likeCount
  await assertFails(
    aliceDb.collection("leaderboard_entries").doc(aliceEntryId).set({
      weekId,
      userId: ALICE_UID,
      username: "AliceArt",
      avatarUrl: "",
      tagline: "Trying to cheat",
      likeCount: 50,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid participation entry
  await assertSucceeds(
    aliceDb.collection("leaderboard_entries").doc(aliceEntryId).set({
      weekId,
      userId: ALICE_UID,
      username: "AliceArt",
      avatarUrl: "",
      tagline: "Warm plaster sketches every week!",
      likeCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Aligned weekly query succeeds
  await assertSucceeds(
    bobDb.collection("leaderboard_entries").where("weekId", "==", weekId).get()
  );

  // Self-voting denied
  await assertFails(
    aliceDb.collection("leaderboard_entries").doc(aliceEntryId).update({
      likeCount: 1,
      updatedAt: pastDate(1000),
    })
  );

  // Bob records vote and increments Alice's likeCount by +1
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("leaderboard_votes").doc(aliceEntryId).set({
      userId: BOB_UID,
      entryId: aliceEntryId,
      weekId,
      createdAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    bobDb.collection("leaderboard_entries").doc(aliceEntryId).update({
      likeCount: 1,
      updatedAt: pastDate(1000),
    })
  );

  // Jump by +5 denied
  await assertFails(
    bobDb.collection("leaderboard_entries").doc(aliceEntryId).update({
      likeCount: 6,
      updatedAt: pastDate(500),
    })
  );

  // Owner updates tagline; cross-user delete denied
  await assertSucceeds(
    aliceDb.collection("leaderboard_entries").doc(aliceEntryId).update({
      tagline: "Updated weekly goal!",
      updatedAt: pastDate(400),
    })
  );
  await assertFails(bobDb.collection("leaderboard_entries").doc(aliceEntryId).delete());
  await assertSucceeds(aliceDb.collection("leaderboard_entries").doc(aliceEntryId).delete());
});

// --- AI DISCLOSURE & HASHTAGS ---

test("Artworks & Saved: madeWithAi boolean and <= 10 hashtags validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = pastDate(2000);

  await assertSucceeds(
    aliceDb.collection("artworks").doc("ai_art_1").set({
      creatorId: ALICE_UID,
      creatorUsername: "AliceArt",
      title: "Neon Dusk Study",
      description: "Concept piece with hashtags.",
      category: "Digital Paintings",
      imageUrl: "https://example.com/neon.jpg",
      hasInlineMedia: false,
      aspectRatio: 0.75,
      madeWithAi: true,
      hashtags: ["neon", "sunset", "conceptart"],
      moderationStatus: "approved",
      likeCount: 0,
      saveCount: 0,
      reportCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Owner updates madeWithAi and hashtags
  await assertSucceeds(
    aliceDb.collection("artworks").doc("ai_art_1").update({
      madeWithAi: false,
      hashtags: ["neon", "dusk"],
      updatedAt: pastDate(500),
    })
  );

  // Non-boolean madeWithAi rejected
  await assertFails(
    aliceDb.collection("artworks").doc("ai_art_1").update({
      madeWithAi: "yes",
      updatedAt: pastDate(300),
    })
  );

  // More than 10 hashtags rejected
  await assertFails(
    aliceDb.collection("artworks").doc("ai_art_bad").set({
      creatorId: ALICE_UID,
      creatorUsername: "AliceArt",
      title: "Too Many Tags",
      description: "",
      category: "Other",
      imageUrl: "https://example.com/tags.jpg",
      hasInlineMedia: false,
      aspectRatio: 1.0,
      madeWithAi: false,
      hashtags: ["t1", "t2", "t3", "t4", "t5", "t6", "t7", "t8", "t9", "t10", "t11"],
      moderationStatus: "approved",
      likeCount: 0,
      saveCount: 0,
      reportCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Saved item accepts madeWithAi and hashtags
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("saved").doc("ai_art_1").set({
      userId: ALICE_UID,
      artworkId: "ai_art_1",
      title: "Neon Dusk Study",
      creatorUsername: "AliceArt",
      creatorId: ALICE_UID,
      category: "Digital Paintings",
      imageUrl: "https://example.com/neon.jpg",
      hasInlineMedia: false,
      aspectRatio: 0.75,
      madeWithAi: true,
      hashtags: ["neon", "dusk"],
      showcase: false,
      createdAt: ts,
    })
  );
});

// --- COPYRIGHT STRIKES & MEDIA FINGERPRINTS ---

test("Copyright system: monotonic strike increments, reset denied, media hashes validated", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = pastDate(3000);

  // Create profile with 0 strikes
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "AliceArt",
      bio: "Testing copyright rules.",
      avatarUrl: "",
      privateAccount: false,
      hideActivity: false,
      copyrightStrikes: 0,
      lastCopyrightMatchTitle: "",
      lastCopyrightMatchCreator: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Cannot create profile with pre-set non-zero strikes
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      username: "BobArt",
      bio: "",
      privateAccount: false,
      hideActivity: false,
      copyrightStrikes: 2,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid strike increments 0 -> 1 -> 2
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      copyrightStrikes: 1,
      lastCopyrightMatchTitle: "Golden Sand Dunes",
      lastCopyrightMatchCreator: "Nora Halvorsen",
      updatedAt: pastDate(2000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      copyrightStrikes: 2,
      updatedAt: pastDate(1500),
    })
  );

  // Resetting or decrementing strikes MUST fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      copyrightStrikes: 0,
      updatedAt: pastDate(1000),
    })
  );

  // Jumping strikes by +2 MUST fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      copyrightStrikes: 4,
      updatedAt: pastDate(900),
    })
  );

  // Artwork accepts SHA-256 mediaHash and 16-char perceptualHash
  await assertSucceeds(
    aliceDb.collection("artworks").doc("fp_art_1").set({
      creatorId: ALICE_UID,
      creatorUsername: "AliceArt",
      title: "Original Sketch",
      description: "Fingerprinted original.",
      category: "Sketches",
      imageUrl: "https://example.com/original.jpg",
      hasInlineMedia: false,
      aspectRatio: 0.75,
      mediaHash: "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
      perceptualHash: "0123456789abcdef",
      moderationStatus: "approved",
      likeCount: 0,
      saveCount: 0,
      reportCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Oversized perceptualHash rejected
  await assertFails(
    aliceDb.collection("artworks").doc("fp_art_bad").set({
      creatorId: ALICE_UID,
      creatorUsername: "AliceArt",
      title: "Bad Hash",
      description: "",
      category: "Sketches",
      imageUrl: "https://example.com/bad.jpg",
      hasInlineMedia: false,
      aspectRatio: 0.75,
      perceptualHash: "0123456789abcdef_extra",
      moderationStatus: "approved",
      likeCount: 0,
      saveCount: 0,
      reportCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

// --- AGE VERIFICATION, FAMILY MODE & 18+ RESTRICTIONS ---

test("Age & Family Mode: under-18 cannot disable Family Mode or upload 18+ artwork", async () => {
  const minorDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adultDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unsetDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const ts = pastDate(5000);
  const currentYear = new Date().getUTCFullYear();
  const minorBirthYear = currentYear - 15;
  const adultBirthYear = currentYear - 25;

  // Minor profile with Family Mode ON succeeds
  await assertSucceeds(
    minorDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "YoungArtist",
      bio: "Sketching daily.",
      avatarUrl: "",
      privateAccount: false,
      hideActivity: false,
      birthYear: minorBirthYear,
      familyMode: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Minor CANNOT turn Family Mode OFF
  await assertFails(
    minorDb.collection("users").doc(ALICE_UID).update({
      familyMode: false,
      updatedAt: pastDate(1000),
    })
  );

  // Minor CANNOT upload 18+ mature artwork
  await assertFails(
    minorDb.collection("artworks").doc("minor_mature_art").set({
      creatorId: ALICE_UID,
      creatorUsername: "YoungArtist",
      title: "Restricted Piece",
      description: "",
      category: "Illustrations",
      imageUrl: "https://example.com/art.jpg",
      hasInlineMedia: false,
      aspectRatio: 0.75,
      matureContent: true,
      moderationStatus: "approved",
      likeCount: 0,
      saveCount: 0,
      reportCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Minor CAN upload All Ages artwork
  await assertSucceeds(
    minorDb.collection("artworks").doc("minor_safe_art").set({
      creatorId: ALICE_UID,
      creatorUsername: "YoungArtist",
      title: "Safe Botanical Sketch",
      description: "Leaves in ink.",
      category: "Sketches",
      imageUrl: "https://example.com/leaves.jpg",
      hasInlineMedia: false,
      aspectRatio: 0.75,
      matureContent: false,
      moderationStatus: "approved",
      likeCount: 0,
      saveCount: 0,
      reportCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Minor CANNOT edit an existing safe artwork to 18+
  await assertFails(
    minorDb.collection("artworks").doc("minor_safe_art").update({
      matureContent: true,
      updatedAt: pastDate(500),
    })
  );

  // Unset-age user CANNOT disable Family Mode or upload 18+ artwork
  await assertSucceeds(
    unsetDb.collection("users").doc(CHARLIE_UID).set({
      userId: CHARLIE_UID,
      username: "NewCreator",
      bio: "",
      avatarUrl: "",
      privateAccount: false,
      hideActivity: false,
      birthYear: 0,
      familyMode: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    unsetDb.collection("users").doc(CHARLIE_UID).update({
      familyMode: false,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    unsetDb.collection("artworks").doc("unset_mature_art").set({
      creatorId: CHARLIE_UID,
      creatorUsername: "NewCreator",
      title: "Unverified Mature",
      description: "",
      category: "Other",
      imageUrl: "https://example.com/u.jpg",
      hasInlineMedia: false,
      aspectRatio: 1.0,
      matureContent: true,
      moderationStatus: "approved",
      likeCount: 0,
      saveCount: 0,
      reportCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Verified 18+ adult CAN turn Family Mode OFF and publish 18+ artwork
  await assertSucceeds(
    adultDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      username: "AdultArtist",
      bio: "Fine art studio.",
      avatarUrl: "",
      privateAccount: false,
      hideActivity: false,
      birthYear: adultBirthYear,
      familyMode: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    adultDb.collection("users").doc(BOB_UID).update({
      familyMode: false,
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    adultDb.collection("artworks").doc("adult_mature_art").set({
      creatorId: BOB_UID,
      creatorUsername: "AdultArtist",
      title: "Mature Figure Study",
      description: "Classical charcoal study.",
      category: "Sketches",
      imageUrl: "https://example.com/study.jpg",
      hasInlineMedia: false,
      aspectRatio: 0.75,
      matureContent: true,
      moderationStatus: "approved",
      likeCount: 0,
      saveCount: 0,
      reportCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Saved mature artwork flag is accepted
  await assertSucceeds(
    adultDb.collection("users").doc(BOB_UID).collection("saved").doc("adult_mature_art").set({
      userId: BOB_UID,
      artworkId: "adult_mature_art",
      title: "Mature Figure Study",
      creatorUsername: "AdultArtist",
      creatorId: BOB_UID,
      category: "Sketches",
      imageUrl: "https://example.com/study.jpg",
      hasInlineMedia: false,
      aspectRatio: 0.75,
      matureContent: true,
      showcase: false,
      createdAt: ts,
    })
  );
});

// --- PUBLIC PROFILES & TRAK / TRAKER / TRAKING ---

test("Public profile exposes only minimal fields and enforces Trak rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(5000);

  // Alice creates her minimal public profile
  await assertSucceeds(
    aliceDb.collection("public_profiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "AliceArt",
      avatarUrl: "",
      trakerCount: 0,
      trakingCount: 0,
      updatedAt: ts,
    })
  );

  // Extra private fields (e.g., bio / birthYear) are strictly rejected on public_profiles
  await assertFails(
    bobDb.collection("public_profiles").doc(BOB_UID).set({
      userId: BOB_UID,
      username: "BobArt",
      bio: "Secret bio should be denied",
      avatarUrl: "",
      trakerCount: 0,
      trakingCount: 0,
      updatedAt: ts,
    })
  );

  // Bob can read Alice's public profile
  await assertSucceeds(bobDb.collection("public_profiles").doc(ALICE_UID).get());

  // Cannot Trak yourself
  await assertFails(
    aliceDb
      .collection("public_profiles")
      .doc(ALICE_UID)
      .collection("trakers")
      .doc(ALICE_UID)
      .set({
        targetUserId: ALICE_UID,
        followerUserId: ALICE_UID,
        followerUsername: "AliceArt",
        followerAvatarUrl: "",
        createdAt: ts,
      })
  );

  // Bob can Trak Alice and increment trakerCount by +1 only
  await assertSucceeds(
    bobDb
      .collection("public_profiles")
      .doc(ALICE_UID)
      .collection("trakers")
      .doc(BOB_UID)
      .set({
        targetUserId: ALICE_UID,
        followerUserId: BOB_UID,
        followerUsername: "BobArt",
        followerAvatarUrl: "",
        createdAt: ts,
      })
  );
  await assertSucceeds(
    bobDb.collection("public_profiles").doc(ALICE_UID).update({
      trakerCount: 1,
      updatedAt: pastDate(1000),
    })
  );

  // Bob CANNOT jump trakerCount by +5 or alter Alice's username
  await assertFails(
    bobDb.collection("public_profiles").doc(ALICE_UID).update({
      trakerCount: 6,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    bobDb.collection("public_profiles").doc(ALICE_UID).update({
      username: "Hijacked",
      updatedAt: pastDate(500),
    })
  );

  // Bob's traking list is strictly owner-only
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("traking").doc(ALICE_UID).set({
      userId: BOB_UID,
      targetUserId: ALICE_UID,
      targetUsername: "AliceArt",
      targetAvatarUrl: "",
      createdAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("traking").doc(ALICE_UID).get()
  );
});

// --- USER NOTIFICATIONS INBOX ---

test("Notifications inbox: owner create, mark read, delete, and strict validation/isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const nowMs = Date.now() - 2000;
  const threeDaysMs = 3 * 24 * 60 * 60 * 1000;
  const ts = pastDate(2000);

  // Valid following_post notification owned by Alice
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("post_art_1").set({
      userId: ALICE_UID,
      type: "following_post",
      title: "BobArtist shared a new post",
      body: "Morning Light Sketch",
      creatorId: BOB_UID,
      creatorUsername: "BobArtist",
      creatorAvatarUrl: "",
      artworkId: "art_1",
      artworkTitle: "Morning Light Sketch",
      artworkImageUrl: "https://example.com/art1.jpg",
      read: false,
      createdAtMs: nowMs,
      expiresAtMs: nowMs + threeDaysMs,
      createdAt: ts,
    })
  );

  // Owner can list notifications
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").get()
  );

  // Cross-user read & write denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("notifications").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("notifications").doc("post_art_2").set({
      userId: ALICE_UID,
      type: "following_post",
      title: "Spam",
      body: "Cross user write",
      read: false,
      createdAtMs: nowMs,
      expiresAtMs: nowMs + threeDaysMs,
      createdAt: ts,
    })
  );

  // Owner can mark notification read
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("post_art_1").update({
      read: true,
    })
  );

  // Owner cannot mutate expiresAtMs or title after creation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("post_art_1").update({
      expiresAtMs: nowMs + threeDaysMs * 2,
    })
  );

  // Invalid type or invalid expiresAtMs rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("bad_notif").set({
      userId: ALICE_UID,
      type: "promo_spam",
      title: "Invalid",
      body: "Invalid type",
      read: false,
      createdAtMs: nowMs,
      expiresAtMs: nowMs + threeDaysMs,
      createdAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("bad_ttl").set({
      userId: ALICE_UID,
      type: "reminder",
      title: "Bad TTL",
      body: "Expires before creation",
      read: false,
      createdAtMs: nowMs,
      expiresAtMs: nowMs - 1000,
      createdAt: ts,
    })
  );

  // Owner can delete expired or dismissed notification
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("post_art_1").delete()
  );
});



