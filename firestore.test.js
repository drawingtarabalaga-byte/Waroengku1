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

  // Valid Kotlin create payload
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

  // Owner read succeeds
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  // Cross-user PII read/list/write blocked
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("users").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      businessName: "Hacked Warung",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Partial update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      languageCode: "en",
      darkTheme: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field / role escalation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject tampered future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      username: "future_test",
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject invalid language code
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      languageCode: "xx",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Products: owner CRUD, alphabetical list query, validation bounds, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Create valid product matching Kotlin repository map (no `id` field)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_1").set({
      userId: ALICE_UID,
      name: "Beras Ramos 5kg",
      nameLower: "beras ramos 5kg",
      price: 72000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject extra `id` field (@DocumentId guard)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_2").set({
      id: "prod_2",
      userId: ALICE_UID,
      name: "Gula Pasir 1kg",
      nameLower: "gula pasir 1kg",
      price: 18000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject negative price
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_3").set({
      userId: ALICE_UID,
      name: "Negative Item",
      nameLower: "negative item",
      price: -500,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject partial update with wrong type
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_1").update({
      price: "75000",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Valid partial update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_1").update({
      name: "Beras Ramos Super 5kg",
      nameLower: "beras ramos super 5kg",
      price: 75000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // List query matching Kotlin repository (.orderBy("nameLower"))
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").orderBy("nameLower").get()
  );

  // Cross-user isolation
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("products").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_1").delete());

  // Owner delete succeeds
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_1").delete());
});

test("CartItems: owner add/update/check/delete, quantity bounds, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Create cart item matching Kotlin repository map
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("cartItems").doc("prod_1").set({
      userId: ALICE_UID,
      productId: "prod_1",
      productName: "Minyak Goreng 1L",
      unitPrice: 17500,
      quantity: 2,
      checked: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject quantity < 1
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("cartItems").doc("prod_1").update({
      quantity: 0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Valid check toggle & quantity update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("cartItems").doc("prod_1").update({
      quantity: 5,
      checked: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable productId mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("cartItems").doc("prod_1").update({
      productId: "prod_other",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Owner list query succeeds even when empty or populated
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("cartItems").get()
  );

  // Cross-user blocked
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("cartItems").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("cartItems").doc("prod_1").delete());

  // Owner delete succeeds
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("cartItems").doc("prod_1").delete());
});
