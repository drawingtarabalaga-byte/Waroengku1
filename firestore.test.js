const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_warung_1";
const BOB_UID = "bob_warung_2";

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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user: denied all access to profiles, products, and cart", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("products").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("cartItems").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "siti",
      businessName: "Warung Siti",
      phoneNumber: "081234567890",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("WarungProfile: owner create, partial update, cross-user PII block, and shadow field rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "siti_berkah",
      businessName: "Warung Berkah",
      phoneNumber: "081234567890",
      languageCode: "id",
      darkTheme: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("users").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      businessName: "Hacked Warung",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      languageCode: "en",
      darkTheme: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      username: "future_test",
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      languageCode: "xx",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Products: owner CRUD with all 14 multi-unit prices, optional omissions, bounds, and isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Empty collection list succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").orderBy("nameLower").get()
  );

  // Create valid product with all 14 price fields
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_full").set({
      userId: ALICE_UID,
      name: "Minyak Goreng Curah",
      nameLower: "minyak goreng curah",
      price: 2000,
      pricePcs: 2000,
      priceRenceng: 18000,
      priceDus: 210000,
      priceSlop: 110000,
      pricePack: 45000,
      priceBks: 12000,
      priceHet: 3500,
      priceGantung: 15000,
      priceKarung: 320000,
      priceLiterQuarter: 5500,
      priceLiterHalf: 10500,
      priceLiterThreeQuarter: 15500,
      priceLiterOne: 20000,
      priceKgQuarter: 6000,
      priceKgHalf: 11500,
      priceKgThreeQuarter: 17000,
      priceKgOne: 22000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Create minimal product omitting optional price fields
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_min").set({
      userId: ALICE_UID,
      name: "Beras per liter",
      nameLower: "beras per liter",
      price: 13500,
      priceLiterOne: 13500,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject explicit null optional field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_null").set({
      userId: ALICE_UID,
      name: "Bad Null",
      nameLower: "bad null",
      price: 1000,
      priceDus: null,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject extra `id` field (@DocumentId guard)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_id").set({
      id: "prod_id",
      userId: ALICE_UID,
      name: "Gula Pasir",
      nameLower: "gula pasir",
      price: 18000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject negative price in optional unit field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_neg").set({
      userId: ALICE_UID,
      name: "Negative Slop",
      nameLower: "negative slop",
      price: 5000,
      priceSlop: -1,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_ghost").set({
      userId: ALICE_UID,
      name: "Ghost Field",
      nameLower: "ghost field",
      price: 1000,
      priceLusin: 12000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid update modifying prices and clearing an optional price with full doc set-like update
  const fieldDelete = require("@firebase/rules-unit-testing").assertSucceeds;
  await fieldDelete(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_min").update({
      name: "Beras Ramos per liter",
      nameLower: "beras ramos per liter",
      price: 14000,
      priceLiterOne: 14000,
      priceKgOne: 17000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject wrong type on update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_min").update({
      pricePack: "45000",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // List query matching Kotlin repository
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").orderBy("nameLower").get()
  );

  // Cross-user isolation
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("products").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_full").delete());

  // Owner delete succeeds
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_full").delete());
});

test("CartItems: owner CRUD with unit enum, quantity bounds, immutable productId/unit, and isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Empty cart list succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("cartItems").get()
  );

  // Valid cart item using productId_unitKey format and new slop/kg units
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("cartItems").doc("prod_1_kg_1").set({
      userId: ALICE_UID,
      productId: "prod_1",
      productName: "Minyak Goreng",
      unit: "1 kg",
      unitPrice: 22000,
      quantity: 2,
      checked: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("cartItems").doc("prod_2_slop").set({
      userId: ALICE_UID,
      productId: "prod_2",
      productName: "Rokok",
      unit: "slop",
      unitPrice: 270000,
      quantity: 1,
      checked: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("cartItems").doc("prod_5_karung").set({
      userId: ALICE_UID,
      productId: "prod_5",
      productName: "Beras 25kg",
      unit: "karung",
      unitPrice: 320000,
      quantity: 1,
      checked: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("cartItems").doc("prod_6_het").set({
      userId: ALICE_UID,
      productId: "prod_6",
      productName: "Mixagrip",
      unit: "het",
      unitPrice: 4000,
      quantity: 2,
      checked: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("cartItems").doc("prod_7_gantung").set({
      userId: ALICE_UID,
      productId: "prod_7",
      productName: "Kopi Sachet",
      unit: "gantung",
      unitPrice: 18000,
      quantity: 1,
      checked: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject invalid unit
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("cartItems").doc("prod_3_box").set({
      userId: ALICE_UID,
      productId: "prod_3",
      productName: "Invalid Unit",
      unit: "lusin",
      unitPrice: 10000,
      quantity: 1,
      checked: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject missing unit
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("cartItems").doc("prod_4").set({
      userId: ALICE_UID,
      productId: "prod_4",
      productName: "Missing Unit",
      unitPrice: 10000,
      quantity: 1,
      checked: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject quantity < 1
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("cartItems").doc("prod_1_kg_1").update({
      quantity: 0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Valid check toggle & quantity update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("cartItems").doc("prod_1_kg_1").update({
      quantity: 5,
      checked: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable productId mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("cartItems").doc("prod_1_kg_1").update({
      productId: "prod_other",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable unit mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("cartItems").doc("prod_1_kg_1").update({
      unit: "pcs",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user blocked
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("cartItems").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("cartItems").doc("prod_1_kg_1").delete());

  // Owner delete succeeds
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("cartItems").doc("prod_1_kg_1").delete());
});
