const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_001";
const ADMIN_EMAIL = "jackakoue95@gmail.com";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function adminContext() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  });
}

function spoofedAdminContext() {
  return testEnv.authenticatedContext("spoof_999", {
    email: ADMIN_EMAIL,
    email_verified: false,
  });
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

test("Unauthenticated user: denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("catalog").where("published", "==", true).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("favorites").get());
  await assertFails(unauthDb.collection("watch_stats").get());
  await assertFails(unauthDb.collection("collections").where("published", "==", true).get());
});

test("User profile: owner CRUD, role escalation blocked, PII isolated", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      avatarUrl: "",
      bio: "Cinéphile",
      favoriteGenres: ["Action", "Science-fiction"],
      preferredQuality: "AUTO",
      autoPlayNext: true,
      autoResume: true,
      role: "USER",
      totalWatchMinutes: 0,
      accountActive: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Self-assigned admin role blocked
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      role: "ADMIN",
      accountActive: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Partial update allowed
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice M.",
      bio: "Fan de sci-fi",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Role escalation on update blocked
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "ADMIN",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user PII read blocked
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());

  // Spoofed unverified admin email blocked
  await assertFails(spoofedAdminContext().firestore().collection("users").get());

  // Verified admin can list users and update role
  await assertSucceeds(adminContext().firestore().collection("users").get());
  await assertSucceeds(
    adminContext().firestore().collection("users").doc(ALICE_UID).update({
      accountActive: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Catalog & Episodes: admin manages, signed-in user reads published & increments viewCount", async () => {
  const adminDb = adminContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 10000);

  const moviePayload = {
    title: "Sintel",
    mediaType: "MOVIE",
    synopsis: "Une jeune guerrière parcourt des terres hostiles.",
    genres: ["Animation", "Action"],
    releaseYear: 2010,
    durationMinutes: 15,
    rating: 8.4,
    ageRating: "12+",
    posterUrl: "drawable://img_hero_nebula",
    backdropUrl: "drawable://img_hero_nebula",
    cast: ["Halina Reijn"],
    director: "Colin Levy",
    language: "FR / EN",
    videoSources: [
      {
        label: "MP4 HD (Blender)",
        url: "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4",
        sourceType: "DIRECT_URL",
        quality: "720p",
        format: "MP4",
        primary: true,
      },
    ],
    featured: true,
    trending: true,
    recent: false,
    published: true,
    viewCount: 0,
    likeCount: 0,
    ownerId: ADMIN_UID,
    createdAt: now,
    updatedAt: now,
  };

  // Non-admin cannot create catalog item
  await assertFails(aliceDb.collection("catalog").doc("sintel").set({ ...moviePayload, ownerId: ALICE_UID }));

  // Spoofed email cannot create catalog item
  await assertFails(spoofedAdminContext().firestore().collection("catalog").doc("sintel").set(moviePayload));

  // Admin creates published movie
  await assertSucceeds(adminDb.collection("catalog").doc("sintel").set(moviePayload));

  // Admin creates draft movie
  await assertSucceeds(
    adminDb.collection("catalog").doc("draft_1").set({
      ...moviePayload,
      title: "Brouillon",
      published: false,
    })
  );

  // Regular user filtered query succeeds, unfiltered query fails (drafts protected)
  await assertSucceeds(aliceDb.collection("catalog").where("published", "==", true).get());
  await assertFails(aliceDb.collection("catalog").get());
  await assertFails(aliceDb.collection("catalog").doc("draft_1").get());

  // Regular user increments viewCount by +1 only
  await assertSucceeds(
    aliceDb.collection("catalog").doc("sintel").update({
      viewCount: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Regular user cannot jump viewCount or edit title
  await assertFails(
    aliceDb.collection("catalog").doc("sintel").update({
      viewCount: 99,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("catalog").doc("sintel").update({
      title: "Hacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Admin adds episode
  await assertSucceeds(
    adminDb.collection("catalog").doc("sintel").collection("episodes").doc("s1e1").set({
      seriesId: "sintel",
      seasonNumber: 1,
      episodeNumber: 1,
      title: "Prologue",
      description: "Le commencement.",
      durationMinutes: 15,
      thumbnailUrl: "drawable://img_hero_nebula",
      videoSources: moviePayload.videoSources,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection("catalog").doc("sintel").collection("episodes").get());
  await assertFails(aliceDb.collection("catalog").doc("sintel").collection("episodes").doc("s1e1").delete());
});

test("Favorites, History & WatchStats: strict ownership", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = adminContext().firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("favorites").doc("sintel").set({
      mediaId: "sintel",
      title: "Sintel",
      mediaType: "MOVIE",
      posterUrl: "drawable://img_hero_nebula",
      genres: ["Animation"],
      releaseYear: 2010,
      rating: 8.4,
      createdAt: now,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("favorites").get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("history").doc("sintel").set({
      mediaId: "sintel",
      title: "Sintel",
      mediaType: "MOVIE",
      posterUrl: "drawable://img_hero_nebula",
      genres: ["Animation"],
      positionMs: 120000,
      durationMs: 900000,
      completed: false,
      lastSourceUrl: "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4",
      lastQuality: "AUTO",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("history").doc("sintel").update({
      positionMs: 240000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("history").get());

  await assertSucceeds(
    aliceDb.collection("watch_stats").doc("stat_1").set({
      userId: ALICE_UID,
      mediaId: "sintel",
      mediaTitle: "Sintel",
      genre: "Animation",
      mediaType: "MOVIE",
      minutesWatched: 12,
      createdAt: now,
    })
  );
  await assertFails(aliceDb.collection("watch_stats").get());
  await assertSucceeds(adminDb.collection("watch_stats").get());
});

test("Collections: admin manages, signed-in user reads published only", async () => {
  const adminDb = adminContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  const payload = {
    title: "Soirée Action",
    description: "Sélection explosive pour le week-end.",
    mediaIds: ["film_1", "serie_2"],
    published: true,
    sortOrder: 1,
    ownerId: ADMIN_UID,
    createdAt: now,
    updatedAt: now,
  };

  // Non-admin & spoofed admin cannot create
  await assertFails(aliceDb.collection("collections").doc("action_night").set({ ...payload, ownerId: ALICE_UID }));
  await assertFails(spoofedAdminContext().firestore().collection("collections").doc("action_night").set(payload));

  // Invalid payloads rejected (blank title, future timestamp)
  await assertFails(adminDb.collection("collections").doc("bad_title").set({ ...payload, title: "" }));
  await assertFails(adminDb.collection("collections").doc("bad_ts").set({ ...payload, updatedAt: new Date(Date.now() + 60000) }));

  // Admin creates published and draft collections
  await assertSucceeds(adminDb.collection("collections").doc("action_night").set(payload));
  await assertSucceeds(adminDb.collection("collections").doc("draft_col").set({ ...payload, title: "Brouillon", published: false }));

  // Signed-in user can list published only, cannot read draft or unfiltered list
  await assertSucceeds(aliceDb.collection("collections").where("published", "==", true).get());
  await assertFails(aliceDb.collection("collections").get());
  await assertFails(aliceDb.collection("collections").doc("draft_col").get());

  // Admin partial update allowed, immutable ownerId mutation blocked
  await assertSucceeds(
    adminDb.collection("collections").doc("action_night").update({
      title: "Soirée Action & Sci-Fi",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    adminDb.collection("collections").doc("action_night").update({
      ownerId: ALICE_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Regular user cannot update or delete; admin can delete
  await assertFails(aliceDb.collection("collections").doc("action_night").update({ title: "Nope", updatedAt: new Date(Date.now() - 1000) }));
  await assertFails(aliceDb.collection("collections").doc("action_night").delete());
  await assertSucceeds(adminDb.collection("collections").doc("draft_col").delete());
});
