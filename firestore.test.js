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

test("Quotation rules: direct client creation is denied (backend-only); owner can read, edit, convert to INVOICED, and delete server-created quotations", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const updated = new Date(Date.now() - 1000);

  const sampleQuote = {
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
    entitlementType: "FREE_MONTHLY",
    entitlementPeriodId: "2026-12",
    createdAt: created,
    updatedAt: created,
  };

  const quoteRef = aliceDb.collection("users").doc(ALICE_UID).collection("quotations").doc("quote_1");

  // Direct client creation MUST FAIL so clients cannot bypass monthly free quota / credits
  await assertFails(quoteRef.set(sampleQuote));

  // Backend (Admin SDK) creates the authorized quotation
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("users")
      .doc(ALICE_UID)
      .collection("quotations")
      .doc("quote_1")
      .set(sampleQuote);
  });

  // Owner can read and list
  await assertSucceeds(quoteRef.get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("quotations").get());

  // Cross-user read denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("quotations").doc("quote_1").get());

  // Convert quotation to invoice succeeds without consuming new quota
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

  // Client cannot tamper with server-stamped entitlement metadata on update
  await assertFails(
    quoteRef.update({
      entitlementType: "PREMIUM_MEMBERSHIP",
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

  // Owner can delete quotation (Dashboard count drops, while server usage subcollections stay untouched)
  await assertSucceeds(quoteRef.delete());
});

test("Razorpay Payments & Subscription Entitlements: owner can read own server-written records; client writes, profile deletion & entitlement forgery are denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const updated = new Date(Date.now() - 1000);

  // Seed server-written payment, monthly_usage, credit_grants, and usage_history docs
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    const userDoc = adminDb.collection("users").doc(ALICE_UID);
    await userDoc.collection("payments").doc("order_Test001").set({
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
      entitlementGrantStatus: "GRANTED",
      providerStatus: "captured",
      createdAt: created,
      updatedAt: updated,
    });
    await userDoc.collection("monthly_usage").doc("2026-12").set({
      userId: ALICE_UID,
      periodId: "2026-12",
      timezone: "Asia/Kolkata",
      freeAllowance: 10,
      freeUsed: 10,
      freeRemaining: 0,
      totalCreatedInPeriod: 10,
      createdAt: created,
      updatedAt: updated,
    });
    await userDoc.collection("credit_grants").doc("order_Cred001").set({
      userId: ALICE_UID,
      orderId: "order_Cred001",
      creditsPurchased: 5,
      creditsConsumed: 1,
      creditsRemaining: 4,
      expiresAtMillis: 0,
      createdAt: created,
      updatedAt: updated,
    });
    await userDoc.collection("usage_history").doc("usage_001").set({
      userId: ALICE_UID,
      quotationId: "quote_1",
      entitlementType: "FREE_MONTHLY",
      periodId: "2026-12",
      consumedAtMillis: Date.now(),
      createdAt: created,
    });
  });

  // Owner can read/list own payments, monthly_usage, credit_grants, and usage_history
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("payments").doc("order_Test001").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("payments").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("monthly_usage").doc("2026-12").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("credit_grants").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("usage_history").get());

  // Cross-user reads fail across all server-managed subcollections
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("payments").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("monthly_usage").doc("2026-12").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("credit_grants").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("usage_history").get());

  // Client CANNOT write, reset, or delete payments, monthly_usage, credit_grants, or usage_history
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("monthly_usage").doc("2026-12").update({
      freeUsed: 0,
      freeRemaining: 10,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("monthly_usage").doc("2026-12").delete()
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("credit_grants").doc("order_Forged").set({
      userId: ALICE_UID,
      creditsPurchased: 100,
      creditsRemaining: 100,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("usage_history").doc("usage_001").delete()
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("payments").doc("order_Test001").delete()
  );

  // Client CANNOT self-escalate subscriptionPlan or purchasedCredits on profile create or update
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      businessName: "Forged Pro Biz",
      subscriptionPlan: "MONTHLY_PREMIUM",
      paidQuotationCredits: 99,
      purchasedCreditsTotal: 99,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      businessName: "Apex Studio",
      subscriptionPlan: "FREE",
      subscriptionStartedAtMillis: 0,
      subscriptionExpiresAtMillis: 0,
      paidQuotationCredits: 0,
      purchasedCreditsTotal: 0,
      purchasedCreditsConsumed: 0,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      subscriptionPlan: "MONTHLY_PREMIUM",
      paidQuotationCredits: 10,
      purchasedCreditsTotal: 10,
      updatedAt: updated,
    })
  );
  // Client CANNOT delete /users/{uid} to wipe server-managed entitlements
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).delete());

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

test("Currency standardization rules: INR currency succeeds on profile & products while non-INR and string prices fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const updated = new Date(Date.now() - 1000);

  // Profile with currency: "INR" succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      businessName: "Bharat Precision Works",
      currency: "INR",
      currencySymbol: "₹",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Profile update attempting non-INR currency fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      currency: "USD",
      updatedAt: updated,
    })
  );

  // Product with numeric rate + currency: "INR" succeeds
  const prodRef = aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_inr_1");
  await assertSucceeds(
    prodRef.set({
      userId: ALICE_UID,
      name: "Steel Flange",
      unit: "pcs",
      rate: 249.5,
      taxPercent: 18,
      currency: "INR",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Product with non-INR currency fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_usd_1").set({
      userId: ALICE_UID,
      name: "Foreign Item",
      unit: "pcs",
      rate: 10,
      taxPercent: 0,
      currency: "USD",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Product with string-encoded rate fails (strictly numeric)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_str_1").set({
      userId: ALICE_UID,
      name: "Bad Price Item",
      unit: "pcs",
      rate: "249.50",
      taxPercent: 18,
      currency: "INR",
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Warranty rules: warranty_terms owner CRUD allowed; warranties & warranty usage collections block direct client create/update", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const updated = new Date(Date.now() - 1000);

  // 1. Separate warranty_terms: owner CRUD succeeds, cross-user fails
  const wTermRef = aliceDb.collection("users").doc(ALICE_UID).collection("warranty_terms").doc("wterm_1");
  await assertSucceeds(
    wTermRef.set({
      userId: ALICE_UID,
      title: "Manufacturing Defects",
      content: "Covers hardware defects under normal usage.",
      defaultSelected: true,
      isActive: true,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    wTermRef.update({
      isActive: false,
      updatedAt: updated,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("warranty_terms").get());
  await assertSucceeds(wTermRef.delete());

  // 2. Direct client creation of warranties MUST FAIL (server-enforced quota)
  const warrantyRef = aliceDb.collection("users").doc(ALICE_UID).collection("warranties").doc("wc_1");
  const sampleWarranty = {
    userId: ALICE_UID,
    certificateNumber: "WC-2026-001",
    issueDate: "2026-12-10",
    customerId: "cust_1",
    customerNameSnapshot: "Rahul Sharma",
    customerAddressSnapshot: "MG Road, Bengaluru",
    productId: "prod_1",
    productNameSnapshot: "Solar Inverter 3kVA",
    durationYears: 3,
    startDate: "2026-12-10",
    expiryDate: "2029-12-10",
    selectedWarrantyTerms: [{ title: "Standard", content: "3-year parts coverage." }],
    entitlementType: "FREE_MONTHLY",
    entitlementPeriodId: "2026-12",
    createdAt: created,
    updatedAt: created,
  };
  await assertFails(warrantyRef.set(sampleWarranty));

  // Seed server-written warranty + usage docs via Admin SDK
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    const userDoc = adminDb.collection("users").doc(ALICE_UID);
    await userDoc.collection("warranties").doc("wc_1").set(sampleWarranty);
    await userDoc.collection("warranty_monthly_usage").doc("2026-12").set({
      userId: ALICE_UID,
      periodId: "2026-12",
      timezone: "Asia/Kolkata",
      freeAllowance: 5,
      freeUsed: 5,
      freeRemaining: 0,
      totalCreatedInPeriod: 5,
      createdAt: created,
      updatedAt: updated,
    });
    await userDoc.collection("warranty_usage_history").doc("wc_hist_1").set({
      userId: ALICE_UID,
      warrantyId: "wc_1",
      certificateNumber: "WC-2026-001",
      entitlementType: "FREE_MONTHLY",
      periodId: "2026-12",
      consumedAtMillis: Date.now(),
      createdAt: created,
    });
  });

  // Owner can read/list own warranties and usage; cannot mutate issued warranty snapshot or reset usage
  await assertSucceeds(warrantyRef.get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("warranties").get());
  await assertFails(warrantyRef.update({ durationYears: 10, updatedAt: updated }));
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("warranty_monthly_usage").doc("2026-12").get()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("warranty_usage_history").get()
  );

  // Cross-user access denied across all warranty collections
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("warranties").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("warranty_monthly_usage").doc("2026-12").get()
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("warranty_usage_history").get());

  // Client cannot reset/delete warranty usage or audit history
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("warranty_monthly_usage").doc("2026-12").update({
      freeUsed: 0,
      freeRemaining: 5,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("warranty_monthly_usage").doc("2026-12").delete()
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("warranty_usage_history").doc("wc_hist_1").delete()
  );

  // Owner can delete issued certificate document (usage counter remains immutable)
  await assertSucceeds(warrantyRef.delete());
});




