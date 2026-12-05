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

test("Unauthenticated users cannot read or write any BizQuote collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      businessName: "Acme Studio",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("customers").get()
  );
});

test("BusinessProfile: owner can create and partial-update; cross-user and shadow updates fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const updated = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      businessName: "Apex Solutions Ltd",
      tagline: "Precision Engineering & Consulting",
      email: "hello@apexsolutions.com",
      phone: "+1555019283",
      address: "100 Market St, Suite 400",
      taxId: "GSTIN29ABCDE1234F1Z5",
      quotePrefix: "QT-",
      currencySymbol: "₹",
      passwordPin: "8842",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update of passwordPin, currencySymbol, onlyShowHeaderFooter and branding fields
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      passwordPin: "9911",
      currencySymbol: "₹",
      onlyShowHeaderFooter: true,
      logoBase64: "data:image/png;base64,iVBORw0KGgoAAAANSUhEUg==",
      updatedAt: updated,
    })
  );

  // Cross-user read & write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      businessName: "Hijacked",
      updatedAt: updated,
    })
  );

  // Shadow update with unexpected field fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: updated,
    })
  );
});

test("Customer, Product, and TermCondition CRUD: owner operations succeed (including optional contact details), invalid payloads fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const updated = new Date(Date.now() - 1000);

  // 1. Customer create, list, update, delete (with contact details and with blank/optional contact details)
  const custRef = aliceDb.collection("users").doc(ALICE_UID).collection("customers").doc("cust_1");
  await assertSucceeds(
    custRef.set({
      userId: ALICE_UID,
      name: "Rahul Sharma",
      companyName: "Horizon Retail",
      phone: "+919876543210",
      email: "rahul@horizon.in",
      address: "MG Road, Bengaluru",
      createdAt: created,
      updatedAt: created,
    })
  );
  // Customer with non-compulsory (empty/omitted) contact details succeeds
  const custOptionalRef = aliceDb.collection("users").doc(ALICE_UID).collection("customers").doc("cust_2");
  await assertSucceeds(
    custOptionalRef.set({
      userId: ALICE_UID,
      name: "Walk-in Client",
      phone: "",
      email: "",
      address: "",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("customers").get()
  );
  await assertSucceeds(
    custRef.update({
      phone: "",
      updatedAt: updated,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("customers").get()
  );

  // 2. Product create & update
  const prodRef = aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_1");
  await assertSucceeds(
    prodRef.set({
      userId: ALICE_UID,
      name: "Cloud ERP Implementation",
      description: "Full module deployment & training",
      unit: "service",
      rate: 45000,
      taxPercent: 18,
      sku: "ERP-01",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    prodRef.update({
      rate: 48000,
      updatedAt: updated,
    })
  );
  // Negative rate rejected
  await assertFails(
    prodRef.update({
      rate: -100,
      updatedAt: updated,
    })
  );

  // 3. TermCondition create & update (including termType, fontStyle and fontColor)
  const termRef = aliceDb.collection("users").doc(ALICE_UID).collection("terms").doc("term_1");
  await assertSucceeds(
    termRef.set({
      userId: ALICE_UID,
      title: "Payment Schedule",
      content: "50% advance with purchase order, 50% upon delivery.",
      defaultSelected: true,
      termType: "QUOTATION",
      fontStyle: "BOLD",
      fontColor: "#1E3A8A",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    termRef.update({
      defaultSelected: false,
      termType: "INVOICE",
      fontStyle: "ITALIC",
      fontColor: "#B91C1C",
      updatedAt: updated,
    })
  );
});

test("Quotation CRUD: valid quotation, conversion to INVOICED, and 30-day REJECTED status succeed; invalid status fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const updated = new Date(Date.now() - 1000);

  const quoteRef = aliceDb.collection("users").doc(ALICE_UID).collection("quotations").doc("quote_1");
  await assertSucceeds(
    quoteRef.set({
      userId: ALICE_UID,
      quoteNumber: "QT-2026-001",
      customerId: "cust_1",
      customerName: "Rahul Sharma",
      customerPhone: "+919876543210",
      customerEmail: "rahul@horizon.in",
      customerAddress: "MG Road, Bengaluru",
      status: "SENT",
      validUntil: "2026-12-15",
      items: [
        {
          productId: "prod_1",
          productName: "Cloud ERP Implementation",
          description: "Full module deployment",
          unit: "service",
          quantity: 1,
          rate: 45000,
          taxPercent: 18,
          amount: 53100,
        },
      ],
      selectedTerms: [
        "50% advance with purchase order, 50% upon delivery.",
        "Quotation valid for 15 days from issue date.",
      ],
      subtotal: 45000,
      taxAmount: 8100,
      discountAmount: 0,
      grandTotal: 53100,
      notes: "Thank you for your business!",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Convert quotation to invoice succeeds
  await assertSucceeds(
    quoteRef.update({
      status: "INVOICED",
      invoiceNumber: "INV-2026-001",
      invoiceDate: "28 Nov 2026",
      invoiceTerms: [
        "[STYLE:BOLD|#1E3A8A]Invoice Payment Due: 100% due within 7 days.",
      ],
      updatedAt: updated,
    })
  );

  // Auto-rejection after 30 days status update succeeds
  await assertSucceeds(
    quoteRef.update({
      status: "REJECTED",
      updatedAt: updated,
    })
  );

  // Invalid status enum rejected
  await assertFails(
    quoteRef.update({
      status: "UNKNOWN_STATUS",
      updatedAt: updated,
    })
  );
});

test("Razorpay Payments & Subscription Entitlements: owner can read own server-written payments; client writes & entitlement forgery are denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const updated = new Date(Date.now() - 1000);

  // Seed a server-created Razorpay payment record using rules-bypassed admin context
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    await adminDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("payments")
      .doc("order_Test001")
      .set({
        userId: ALICE_UID,
        razorpayOrderId: "order_Test001",
        razorpayPaymentId: "pay_Test001",
        receipt: "bq_alice_001",
        planType: "MONTHLY_PREMIUM",
        planTitle: "Monthly Premium Subscription (₹100 / Month)",
        quantity: 1,
        amountPaise: 10000,
        amountInr: 100,
        currency: "INR",
        creditsAdded: 0,
        mode: "TEST",
        status: "VERIFIED",
        providerStatus: "captured",
        createdAt: created,
        updatedAt: updated,
      });
  });

  // Owner can read and list their own verified payment history
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("payments").doc("order_Test001").get()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("payments").get()
  );

  // Cross-user read fails
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("payments").get()
  );

  // Client CANNOT directly create, update, or delete Razorpay payment records (server Admin SDK only)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("payments").doc("order_Forged").set({
      userId: ALICE_UID,
      razorpayOrderId: "order_Forged",
      razorpayPaymentId: "pay_Forged",
      planType: "MONTHLY_PREMIUM",
      amountPaise: 10000,
      amountInr: 100,
      currency: "INR",
      creditsAdded: 0,
      mode: "TEST",
      status: "VERIFIED",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("payments").doc("order_Test001").update({
      status: "VERIFIED",
      updatedAt: updated,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("payments").doc("order_Test001").delete()
  );

  // Client CANNOT self-escalate subscriptionPlan or paidQuotationCredits on profile create or update
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      businessName: "Forged Pro Biz",
      subscriptionPlan: "MONTHLY_PREMIUM",
      paidQuotationCredits: 99,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      businessName: "Apex Studio",
      subscriptionPlan: "FREE",
      subscriptionExpiresAtMillis: 0,
      paidQuotationCredits: 0,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      subscriptionPlan: "MONTHLY_PREMIUM",
      paidQuotationCredits: 10,
      updatedAt: updated,
    })
  );

  // Server-only lookup & webhook collections are strictly blocked from clients
  await assertFails(aliceDb.collection("payment_orders").doc("order_Test001").get());
  await assertFails(aliceDb.collection("razorpay_webhook_events").doc("evt_1").get());
});

test("CloudBackupSnapshot CRUD: owner can create, list, and delete full cloud backups; cross-user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  const backupRef = aliceDb.collection("users").doc(ALICE_UID).collection("backups").doc("backup_1");
  await assertSucceeds(
    backupRef.set({
      userId: ALICE_UID,
      backupLabel: "Cloud Backup • 29 Nov 2026",
      customersCount: 2,
      productsCount: 3,
      termsCount: 4,
      quotationsCount: 1,
      backupJson: JSON.stringify({ app: "BizQuote", backupVersion: 1 }),
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("backups").get()
  );

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("backups").get()
  );

  await assertSucceeds(backupRef.delete());
});


