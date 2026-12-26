const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const DATABASE_ID = "ai-studio-android-kask-43b670cd-a7d8-4386-a6fe-9445b3822a74";
const ALICE_UID = "alice_kasku_01";
const BOB_UID = "bob_kasku_02";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function getDb(context) {
  return context.firestore({ databaseId: DATABASE_ID });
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write any KasKu collection", async () => {
  const unauthDb = getDb(testEnv.unauthenticatedContext());
  const now = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("transactions").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("wallets").doc("w1").set({
      name: "Tunai",
      type: "CASH",
      initialBalance: 0,
      colorHex: "#0F5C4A",
      iconKey: "payments",
      archived: false,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("User profile lifecycle, privacy isolation, and immutable fields", async () => {
  const aliceDb = getDb(testEnv.authenticatedContext(ALICE_UID));
  const bobDb = getDb(testEnv.authenticatedContext(BOB_UID));
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      displayName: "Irfan",
      email: "irfan@example.com",
      currency: "IDR",
      themeMode: "LIGHT",
      balanceHidden: false,
      seededDefaults: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // List on /users is strictly forbidden
  await assertFails(aliceDb.collection("users").get());
  // Cross-user PII read/write rejected
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ balanceHidden: true, updatedAt: new Date(Date.now() - 1000) }));

  // Valid partial preference update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      balanceHidden: true,
      themeMode: "DARK",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject mutating immutable currency or createdAt
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      currency: "USD",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Wallets & categories CRUD, empty list allowed, @DocumentId id rejected", async () => {
  const aliceDb = getDb(testEnv.authenticatedContext(ALICE_UID));
  const bobDb = getDb(testEnv.authenticatedContext(BOB_UID));
  const created = new Date(Date.now() - 5000);

  // Empty subcollection list must succeed
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("wallets").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("categories").get());

  // Cross-user list must fail
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("wallets").get());

  // Create valid wallet
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("wallets").doc("wallet_tunai").set({
      name: "Dompet Tunai",
      type: "CASH",
      initialBalance: 500000,
      colorHex: "#0F5C4A",
      iconKey: "payments",
      archived: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject @DocumentId 'id' inside write body
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("wallets").doc("wallet_bad").set({
      id: "wallet_bad",
      name: "Bad",
      type: "CASH",
      initialBalance: 0,
      colorHex: "#0F5C4A",
      iconKey: "payments",
      archived: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject negative initial balance and invalid color
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("wallets").doc("wallet_neg").set({
      name: "Neg",
      type: "BANK",
      initialBalance: -100,
      colorHex: "#0F5C4A",
      iconKey: "account_balance",
      archived: false,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("wallets").doc("wallet_color").set({
      name: "Color",
      type: "BANK",
      initialBalance: 0,
      colorHex: "green",
      iconKey: "account_balance",
      archived: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid category create and update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("categories").doc("cat_makan").set({
      name: "Makanan & Minuman",
      type: "EXPENSE",
      iconKey: "restaurant",
      colorHex: "#C14338",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("categories").doc("cat_makan").update({
      name: "Kuliner",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Transactions: income, expense, transfer validation, and future timestamp rejection", async () => {
  const aliceDb = getDb(testEnv.authenticatedContext(ALICE_UID));
  const bobDb = getDb(testEnv.authenticatedContext(BOB_UID));
  const created = new Date(Date.now() - 5000);
  const nowMillis = Date.now() - 5000;

  // Valid expense
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_1").set({
      type: "EXPENSE",
      amount: 45000,
      walletId: "wallet_tunai",
      walletName: "Dompet Tunai",
      categoryId: "cat_makan",
      categoryName: "Makanan & Minuman",
      note: "Makan siang nasi padang",
      transactionDateMillis: nowMillis,
      yearMonth: "2026-12",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid transfer between two distinct wallets
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_transfer").set({
      type: "TRANSFER",
      amount: 200000,
      walletId: "wallet_bca",
      toWalletId: "wallet_tunai",
      walletName: "Bank BCA",
      toWalletName: "Dompet Tunai",
      categoryName: "Transfer",
      note: "Tarik tunai ATM",
      transactionDateMillis: nowMillis,
      yearMonth: "2026-12",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject transfer to same wallet
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_same").set({
      type: "TRANSFER",
      amount: 100000,
      walletId: "wallet_bca",
      toWalletId: "wallet_bca",
      walletName: "Bank BCA",
      toWalletName: "Bank BCA",
      categoryName: "Transfer",
      note: "Invalid",
      transactionDateMillis: nowMillis,
      yearMonth: "2026-12",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject zero amount & invalid yearMonth & ghost field & future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_zero").set({
      type: "EXPENSE",
      amount: 0,
      walletId: "wallet_tunai",
      walletName: "Dompet Tunai",
      categoryName: "Makanan",
      note: "",
      transactionDateMillis: nowMillis,
      yearMonth: "2026-12",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_future").set({
      type: "INCOME",
      amount: 100000,
      walletId: "wallet_tunai",
      walletName: "Dompet Tunai",
      categoryName: "Gaji",
      note: "",
      transactionDateMillis: nowMillis,
      yearMonth: "2026-12",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_ghost").set({
      type: "INCOME",
      amount: 100000,
      walletId: "wallet_tunai",
      walletName: "Dompet Tunai",
      categoryName: "Gaji",
      note: "",
      transactionDateMillis: nowMillis,
      yearMonth: "2026-12",
      isAdmin: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid partial update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_1").update({
      amount: 50000,
      note: "Makan siang + es teh",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user read/delete blocked
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_1").delete());
});

test("Budgets CRUD and validation", async () => {
  const aliceDb = getDb(testEnv.authenticatedContext(ALICE_UID));
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("budgets").doc("b_makan_2026_12").set({
      categoryId: "cat_makan",
      categoryName: "Makanan & Minuman",
      yearMonth: "2026-12",
      limitAmount: 1500000,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("budgets").doc("b_makan_2026_12").update({
      limitAmount: 2000000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("budgets").doc("b_bad").set({
      categoryId: "cat_makan",
      categoryName: "Makanan",
      yearMonth: "2026-13",
      limitAmount: 1000000,
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Spreadsheet import payloads with custom IDs, recordedBy, and spreadsheetUrl succeed", async () => {
  const aliceDb = getDb(testEnv.authenticatedContext(ALICE_UID));
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      displayName: "Irfan",
      email: "darisirfan87@gmail.com",
      currency: "IDR",
      themeMode: "SYSTEM",
      balanceHidden: false,
      seededDefaults: true,
      spreadsheetUrl: "https://docs.google.com/spreadsheets/d/abc123/edit",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("wallets").doc("wal-1798008080788-jfxr").set({
      name: "Bank Utama",
      type: "BANK",
      initialBalance: 0,
      colorHex: "#26658C",
      iconKey: "account_balance",
      archived: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("categories").doc("cat-1798093927614-fyt7").set({
      name: "Kebutuhan & Motor",
      type: "EXPENSE",
      iconKey: "shopping_bag",
      colorHex: "#2D6B73",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx-1798012310301-t3qz1").set({
      type: "EXPENSE",
      amount: 2500000,
      walletId: "wal-1798008080788-jfxr",
      walletName: "Bank Utama",
      categoryId: "cat-hunian",
      categoryName: "Hunian",
      note: "Cicilan Rumah",
      recordedBy: "daristresna08@gmail.com",
      transactionDateMillis: Date.now() - 5000,
      yearMonth: "2026-12",
      createdAt: created,
      updatedAt: created,
    })
  );
});
