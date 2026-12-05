const { initializeTestEnvironment, assertFails, assertSucceeds } = require("@firebase/rules-unit-testing");
const fs = require("node:fs");
const test = require("node:test");

const PROJECT_ID = "demo-no-project";
const DATABASE_ID = "ai-studio-android-anikanex-1905fcab-16a1-4cb9-8175-662dabd4d3b6";
const ALICE_UID = "alice_google_uid_123";
const BOB_UID = "bob_google_uid_456";

let testEnv;

test.before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules: fs.readFileSync("firestore.rules", "utf8"),
      host: "127.0.0.1",
      port: 8085
    }
  });
});

test.after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

test.beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated client cannot read or write anything", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set({
    userId: ALICE_UID,
    createdAt: new Date()
  }));
});

test("Alice can create and read her own UserProfile", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const validProfile = {
    userId: ALICE_UID,
    displayName: "Leonard Garcia",
    email: "leonardggarcia47@gmail.com",
    cashAppTag: "$leonardgg100",
    walletAddress: "0x94f1A95D6F2C29a4A1Ac98e5Fe25fFd70e8A64bF",
    createdAt: new Date(Date.now() - 1000)
  };
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validProfile));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
});

test("Bob cannot read or overwrite Alice's UserProfile", async () => {
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).set({
    userId: BOB_UID,
    createdAt: new Date(Date.now() - 1000)
  }));
});

test("Alice can create, list, and update VaultAsset in her subcollection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const assetRef = aliceDb.collection("users").doc(ALICE_UID).collection("vault_assets").doc("asset_song_1");
  const assetPayload = {
    userId: ALICE_UID,
    title: "them dirty rymes",
    artist: "@anikainc",
    category: "Master Sound Recording",
    valuationUsd: 150000.0,
    tokenSupply: 100000.0,
    tokenUnitPriceUSD: 1.5,
    tokenSymbol: "TDR",
    qualityRating: "AAA",
    syncLicensingUpsideUsd: 45000.0,
    status: "CAPITALIZED",
    txHash: "0xffd6b5834e4a850f3496bdebf64e99634d437027ea645a5b8975addce5a48896",
    createdAt: new Date(Date.now() - 1000)
  };

  await assertSucceeds(assetRef.set(assetPayload));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("vault_assets").get());

  // Allowed partial update
  await assertSucceeds(assetRef.update({
    status: "VERIFIED_ON_CHAIN",
    updatedAt: new Date(Date.now() - 500)
  }));

  // Disallowed update with ghost key
  await assertFails(assetRef.update({
    ghostKey: "illegal"
  }));
});

test("Bob cannot access Alice's VaultAsset", async () => {
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("vault_assets").doc("asset_song_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("vault_assets").get());
});

test("Transaction records are append-only (immutable)", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const txRef = aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_base_1");
  const txPayload = {
    userId: ALICE_UID,
    txHash: "0xffd6b5834e4a850f3496bdebf64e99634d437027ea645a5b8975addce5a48896",
    status: "CONFIRMED",
    assetId: "asset_song_1",
    network: "Base Mainnet (8453)",
    amountUsd: 500.0,
    memo: "Capitalization allocation to $leonardgg100",
    createdAt: new Date(Date.now() - 1000)
  };

  await assertSucceeds(txRef.set(txPayload));
  await assertFails(txRef.update({ status: "REVERTED" }));
  await assertFails(txRef.delete());
});

test("Workspace projects are owner-only and reject unallowed keys", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const projRef = aliceDb.collection("users").doc(ALICE_UID).collection("workspace_projects").doc("proj_1");

  await assertSucceeds(projRef.set({
    userId: ALICE_UID,
    name: "Garcia Sounds WAV Studio",
    moduleType: "Garcia Sounds",
    targetNetwork: "Base Sepolia (84532)",
    notes: "Local 48kHz PCM WAV pipeline",
    createdAt: new Date(Date.now() - 1000)
  }));

  await assertSucceeds(projRef.update({
    notes: "Updated release milestone",
    updatedAt: new Date(Date.now() - 500)
  }));

  await assertFails(projRef.update({
    privateKey: "0xdeadbeef"
  }));

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("workspace_projects").doc("proj_1").get());
});

test("Audit logs are append-only and isolated per user", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const logRef = aliceDb.collection("users").doc(ALICE_UID).collection("audit_logs").doc("audit_1");

  await assertSucceeds(logRef.set({
    userId: ALICE_UID,
    category: "BASE_DEV",
    action: "PREPARE_DEPLOY",
    detail: "Human approval verified for Base Sepolia 84532",
    severity: "INFO",
    createdAt: new Date(Date.now() - 1000)
  }));

  await assertFails(logRef.update({ severity: "WARN" }));
  await assertFails(logRef.delete());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("audit_logs").get());
});

