const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_admin";
const BOB_UID = "bob_other";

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

function nowPast() {
  return new Date(Date.now() - 2000);
}

test("Unauthenticated users cannot read or write any Master Printers collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("orders").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("expenses").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("inventory").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("orders").doc("ord_1").set({
      userId: ALICE_UID,
      customerName: "Bad Actor",
      orderDate: "2026-12-13",
      workDetails: "Flex Banner",
      quantity: 2,
      totalAmount: 100,
      amountReceived: 50,
      remainingBalance: 50,
      paymentMethod: "CASH",
      orderStatus: "PENDING",
      createdAt: nowPast(),
      updatedAt: nowPast(),
    })
  );
});

test("Owner can CRUD valid orders and rejects cross-user, ghost fields, future timestamps, and immutable mutations", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = nowPast();

  // Create valid order (no @DocumentId `id` field)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("orders").doc("ord_1").set({
      userId: ALICE_UID,
      customerId: "cust_1",
      customerName: "Tariq Studio",
      customerPhone: "+923001234567",
      orderDate: "2026-12-13",
      workDetails: "10x5 Flex Banner Printing",
      quantity: 2,
      unit: "pcs",
      totalAmount: 5000,
      amountReceived: 3000,
      remainingBalance: 2000,
      paymentMethod: "BANK",
      orderStatus: "IN_PROGRESS",
      notes: "Urgent delivery",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // List succeeds for owner
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("orders").get());

  // Cross-user read & write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("orders").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("orders").doc("ord_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("orders").doc("ord_1").update({ orderStatus: "DELIVERED", updatedAt: nowPast() }));

  // Valid partial update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("orders").doc("ord_1").update({
      amountReceived: 5000,
      remainingBalance: 0,
      orderStatus: "COMPLETED",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Immutable createdAt mutation fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("orders").doc("ord_1").update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Shadow/ghost field & `id` field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("orders").doc("ord_2").set({
      id: "ord_2",
      userId: ALICE_UID,
      customerName: "Ghost",
      orderDate: "2026-12-13",
      workDetails: "Flyers",
      quantity: 100,
      totalAmount: 1000,
      amountReceived: 1000,
      remainingBalance: 0,
      paymentMethod: "CASH",
      orderStatus: "DELIVERED",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("orders").doc("ord_3").set({
      userId: ALICE_UID,
      customerName: "Future",
      orderDate: "2026-12-13",
      workDetails: "Cards",
      quantity: 500,
      totalAmount: 1500,
      amountReceived: 1500,
      remainingBalance: 0,
      paymentMethod: "ONLINE",
      orderStatus: "PENDING",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Owner can CRUD expenses, purchases, inventory, purchase_requests, customers, daily_closings, and settings", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = nowPast();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("expenses").doc("exp_1").set({
      userId: ALICE_UID,
      category: "ELECTRICITY",
      amount: 12500,
      expenseDate: "2026-12-13",
      description: "Shop electricity bill",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("purchases").doc("pur_1").set({
      userId: ALICE_UID,
      productName: "Star Flex Roll 10ft",
      category: "FLEX",
      quantity: 5,
      unitPrice: 8000,
      totalAmount: 40000,
      supplierName: "City Flex Traders",
      purchaseDate: "2026-12-13",
      paymentStatus: "PAID",
      notes: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("inventory").doc("inv_1").set({
      userId: ALICE_UID,
      productName: "Star Flex Roll 10ft",
      category: "FLEX",
      availableStock: 5,
      minStockLevel: 2,
      unit: "rolls",
      purchasePrice: 8000,
      supplierName: "City Flex Traders",
      lastPurchaseDate: "2026-12-13",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("purchase_requests").doc("req_1").set({
      userId: ALICE_UID,
      itemName: "Cyan Eco-Solvent Ink",
      category: "INK",
      requiredQuantity: 4,
      unit: "bottles",
      estimatedPrice: 4500,
      priority: "URGENT",
      purchaseStatus: "NEEDED",
      supplierName: "PrintTech Supplies",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("customers").doc("cust_1").set({
      userId: ALICE_UID,
      name: "Apex Events",
      phone: "+923009998888",
      email: "info@apex.com",
      address: "Main Boulevard",
      notes: "VIP corporate client",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("daily_closings").doc("closing_2026-12-13").set({
      userId: ALICE_UID,
      closingDate: "2026-12-13",
      totalCustomers: 3,
      totalOrders: 5,
      totalSales: 25000,
      totalReceived: 20000,
      totalRemaining: 5000,
      totalExpenses: 4000,
      totalPurchases: 8000,
      netProfit: 13000,
      lowStockCount: 1,
      outOfStockCount: 0,
      pendingPurchaseCount: 2,
      notes: "Smooth day",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("profile").set({
      userId: ALICE_UID,
      businessName: "MASTER ADVERTISERS & PRINTERS",
      ownerName: "Admin",
      phone: "+923001112222",
      address: "Print Market Road",
      currencySymbol: "PKR",
      taxRatePercent: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Invalid negative stock fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("inventory").doc("inv_1").update({
      availableStock: -1,
      updatedAt: nowPast(),
    })
  );

  // Invalid enum fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("expenses").doc("exp_2").set({
      userId: ALICE_UID,
      category: "INVALID_CATEGORY",
      amount: 100,
      expenseDate: "2026-12-13",
      description: "Test",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});
