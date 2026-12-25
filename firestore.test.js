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

test("Unauthenticated users cannot read or write any user collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 5000);

  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("preferences").doc("settings").get()
  );
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("custom_feeds").get()
  );
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("custom_channels").get()
  );
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("read_articles").doc("art1").set({
      userId: ALICE_UID,
      articleUrl: "https://elpais.com/noticia",
      sourceName: "El Pais",
      readDate: "2026-12-23",
      createdAt: past,
    })
  );
});

test("Owner can create, read, and partially update preferences; cross-user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  const prefsRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("preferences")
    .doc("settings");

  await assertSucceeds(
    prefsRef.set({
      userId: ALICE_UID,
      cityName: "Madrid",
      cityRegion: "Comunidad de Madrid, España",
      latitude: 40.4168,
      longitude: -3.7038,
      dailyLimit: 15,
      favoriteRadioIds: ["rne_1"],
      favoriteTvIds: ["rtve_la1"],
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(prefsRef.get());
  await assertSucceeds(
    prefsRef.update({
      dailyLimit: 20,
      favoriteRadioIds: ["rne_1", "cadena_ser"],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field & future timestamp & immutable createdAt overwrite
  await assertFails(
    prefsRef.update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    prefsRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    prefsRef.update({
      dailyLimit: 10,
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Cross-user read & write rejected
  const bobPrefsRef = bobDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("preferences")
    .doc("settings");
  await assertFails(bobPrefsRef.get());
  await assertFails(bobPrefsRef.update({ dailyLimit: 5, updatedAt: new Date(Date.now() - 500) }));
});

test("Custom feeds enforce URL scheme, enum type, ownership, and no @DocumentId field", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const feedsCol = aliceDb.collection("users").doc(ALICE_UID).collection("custom_feeds");

  await assertSucceeds(
    feedsCol.doc("feed_1").set({
      userId: ALICE_UID,
      name: "Xataka",
      url: "https://www.xataka.com/feedburner.xml",
      feedType: "rss_news",
      category: "Tecnología",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(feedsCol.get());

  await assertFails(
    feedsCol.doc("feed_bad_url").set({
      userId: ALICE_UID,
      name: "Bad Feed",
      url: "ftp://example.com/rss.xml",
      feedType: "rss_news",
      category: "General",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    feedsCol.doc("feed_bad_enum").set({
      userId: ALICE_UID,
      name: "Bad Enum",
      url: "https://example.com/rss.xml",
      feedType: "tiktok",
      category: "Social",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    feedsCol.doc("feed_with_id").set({
      id: "feed_with_id",
      userId: ALICE_UID,
      name: "Has ID",
      url: "https://example.com/rss.xml",
      feedType: "rss_news",
      category: "General",
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Custom channels and read articles enforce ownership and valid schemas", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  const channelsCol = aliceDb.collection("users").doc(ALICE_UID).collection("custom_channels");
  await assertSucceeds(
    channelsCol.doc("chan_1").set({
      userId: ALICE_UID,
      name: "Mi Radio Local",
      streamUrl: "https://example.com/stream.m3u8",
      channelType: "radio",
      category: "Local",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(channelsCol.get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("custom_channels").get());

  const readRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("read_articles")
    .doc("abc123def456");
  await assertSucceeds(
    readRef.set({
      userId: ALICE_UID,
      articleUrl: "https://elpais.com/ejemplo",
      sourceName: "El País",
      readDate: "2026-12-23",
      createdAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("read_articles").get()
  );
  await assertSucceeds(readRef.delete());
});
