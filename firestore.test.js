const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_hh3d";
const BOB_UID = "bob_hh3d";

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write any collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);
  await assertFails(db.collection("users").doc(ALICE_UID).collection("bookmarks").get());
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("bookmarks").doc("the-gioi-hoan-my").set({
      slug: "the-gioi-hoan-my",
      title: "Thế Giới Hoàn Mỹ",
      posterUrl: "https://hoathinh3d.si/poster.jpg",
      detailUrl: "https://hoathinh3d.si/the-gioi-hoan-my",
      latestEpisode: "Tập 200",
      audioType: "Vietsub",
      sourceDomain: "https://hoathinh3d.si",
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Owner can CRUD bookmarks and reject ghost/tampered fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const updated = new Date(Date.now() - 1000);
  const ref = aliceDb.collection("users").doc(ALICE_UID).collection("bookmarks").doc("the-gioi-hoan-my");

  await assertSucceeds(
    ref.set({
      slug: "the-gioi-hoan-my",
      title: "Thế Giới Hoàn Mỹ",
      posterUrl: "https://hoathinh3d.si/poster.jpg",
      detailUrl: "https://hoathinh3d.si/the-gioi-hoan-my",
      latestEpisode: "Tập 200",
      audioType: "Vietsub",
      sourceDomain: "https://hoathinh3d.si",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    ref.update({
      latestEpisode: "Tập 201",
      updatedAt: updated,
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("bookmarks").doc("tien-nghich").set({
      id: "tien-nghich",
      slug: "tien-nghich",
      title: "Tiên Nghịch",
      posterUrl: "",
      detailUrl: "",
      latestEpisode: "Tập 100",
      audioType: "Vietsub",
      sourceDomain: "https://hoathinh3d.si",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp
  await assertFails(
    ref.update({
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    ref.update({
      createdAt: updated,
      updatedAt: updated,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("bookmarks").get());
  await assertSucceeds(ref.delete());
});

test("Cross-user isolation blocks Bob from reading or modifying Alice's data", async () => {
  const created = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE_UID).collection("history").doc("pham-nhan-tu-tien").set({
      slug: "pham-nhan-tu-tien",
      title: "Phàm Nhân Tu Tiên",
      posterUrl: "https://hoathinh3d.si/poster.jpg",
      detailUrl: "https://hoathinh3d.si/pham-nhan-tu-tien",
      episodeSlug: "tap-120",
      episodeLabel: "Tập 120",
      episodeUrl: "https://hoathinh3d.si/xem-phim/pham-nhan-tu-tien/tap-120",
      episodeIndex: 120,
      positionMs: 125000,
      durationMs: 1200000,
      serverName: "VIP #1",
      completed: false,
      createdAt: created,
      updatedAt: created,
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("history").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("history").doc("pham-nhan-tu-tien").update({
      positionMs: 999999,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can manage domains (including bit.ly/hh3d resolver) and preferences", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const updated = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("domains").doc("bitly_hh3d").set({
      name: "Link tự động (bit.ly/hh3d)",
      baseUrl: "https://bit.ly/hh3d",
      resolverLink: true,
      enabled: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("preferences").set({
      activeDomainUrl: "https://hoathinh3d.si",
      resolverUrl: "https://bit.ly/hh3d",
      autoResolveDomain: true,
      adBlockEnabled: true,
      autoNextEpisode: true,
      preferDubbed: false,
      playerMode: "AUTO",
      recentSearches: ["Thế Giới Hoàn Mỹ", "Tiên Nghịch"],
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("preferences").update({
      activeDomainUrl: "https://hoathinh3d.ee",
      updatedAt: updated,
    })
  );

  // Reject invalid playerMode
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("preferences").update({
      playerMode: "HACKED_MODE",
      updatedAt: updated,
    })
  );

  // Reject invalid domain scheme
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("domains").doc("bad_dom").set({
      name: "Bad",
      baseUrl: "javascript:alert(1)",
      resolverLink: false,
      enabled: true,
      createdAt: created,
      updatedAt: created,
    })
  );
});
