const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_uid_001";
const ADMIN_EMAIL = "mdmonowarhossen007@gmail.com";
const ALICE_UID = "alice_uid_123";
const ALICE_EMAIL = "alice@example.com";
const BOB_UID = "bob_uid_456";
const BOB_EMAIL = "bob@example.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate() {
  return new Date(Date.now() - 5000);
}

function validMemberPayload(overrides = {}) {
  const ts = pastDate();
  return {
    memberCode: "JSS-1001",
    name: "রহিম উদ্দিন",
    fatherName: "করিম উদ্দিন",
    motherName: "জাহানারা বেগম",
    phone: "01711000001",
    email: ALICE_EMAIL,
    address: "মিরপুর-১০, ঢাকা",
    joinDate: "30-11-2026",
    initialDeposit: 1000,
    photoBase64: "",
    status: "ACTIVE",
    authUid: "",
    totalSavings: 1000,
    totalWithdrawals: 0,
    savingsBalance: 1000,
    totalLoanTaken: 0,
    totalLoanPaid: 0,
    outstandingLoanBalance: 0,
    createdByUid: ADMIN_UID,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function validTransactionPayload(overrides = {}) {
  const ts = pastDate();
  return {
    transactionCode: "TXN-20261130-1001",
    receiptNumber: "RCP-1001",
    memberId: "mem_alice",
    memberCode: "JSS-1001",
    memberName: "রহিম উদ্দিন",
    memberAuthUid: ALICE_UID,
    memberEmail: ALICE_EMAIL,
    type: "DEPOSIT",
    amount: 500,
    previousBalance: 1000,
    newBalance: 1500,
    loanId: "",
    installmentNumber: 0,
    dateStr: "30-11-2026",
    monthKey: "2026-11",
    yearKey: "2026",
    note: "মাসিক সঞ্চয় জমা",
    reversed: false,
    reversedByTxId: "",
    createdByUid: ADMIN_UID,
    createdByEmail: ADMIN_EMAIL,
    createdAt: ts,
    ...overrides,
  };
}

function validLoanPayload(overrides = {}) {
  const ts = pastDate();
  return {
    loanCode: "LN-1001",
    memberId: "mem_alice",
    memberCode: "JSS-1001",
    memberName: "রহিম উদ্দিন",
    memberAuthUid: ALICE_UID,
    memberEmail: ALICE_EMAIL,
    principalAmount: 10000,
    interestRatePercent: 10,
    repaymentMethod: "FLAT",
    durationMonths: 10,
    totalInterest: 1000,
    totalPayable: 11000,
    installmentAmount: 1100,
    totalPaid: 0,
    remainingBalance: 11000,
    paidInstallments: 0,
    status: "PENDING",
    applicationDate: "30-11-2026",
    approvalDate: "",
    disbursementDate: "",
    purpose: "ব্যবসায়িক মূলধন",
    createdByUid: ALICE_UID,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("members").get());
  await assertFails(unauth.collection("transactions").get());
  await assertFails(unauth.collection("loans").get());
  await assertFails(unauth.collection("installments").get());
  await assertFails(unauth.collection("audit_logs").get());
  await assertFails(unauth.collection("settings").doc("society_config").get());
  await assertFails(unauth.collection("members").doc("mem_1").set(validMemberPayload()));
});

test("Email spoofing attack with unverified email is rejected for Admin access", async () => {
  const spoofedAdmin = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();

  await assertFails(spoofedAdmin.collection("members").get());
  await assertFails(
    spoofedAdmin.collection("members").doc("mem_alice").set(validMemberPayload({ createdByUid: "spoof_uid" }))
  );
});

test("Verified Admin can manage members, transactions, loans, installments, settings, and audit logs", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    adminDb.collection("settings").doc("society_config").set({
      societyName: "জান্নাত সমবায় সমিতি",
      englishName: "Jannat Cooperative Society",
      address: "ঢাকা, বাংলাদেশ",
      phone: "01700000000",
      defaultInterestRate: 10,
      defaultRepaymentMethod: "FLAT",
      defaultDurationMonths: 12,
      memberSequence: 1001,
      receiptSequence: 1001,
      loanSequence: 1001,
      updatedByUid: ADMIN_UID,
      updatedAt: pastDate(),
    })
  );

  await assertSucceeds(
    adminDb.collection("members").doc("mem_alice").set(validMemberPayload())
  );

  await assertSucceeds(
    adminDb.collection("transactions").doc("tx_1").set(validTransactionPayload())
  );

  await assertSucceeds(
    adminDb.collection("audit_logs").doc("log_1").set({
      action: "DEPOSIT_RECORDED",
      entityType: "TRANSACTION",
      entityId: "tx_1",
      actorUid: ADMIN_UID,
      actorEmail: ADMIN_EMAIL,
      summary: "সঞ্চয় জমা ৫০০ টাকা",
      amount: 500,
      createdAt: pastDate(),
    })
  );

  // Admin cannot delete financial transactions or audit logs
  await assertFails(adminDb.collection("transactions").doc("tx_1").delete());
  await assertFails(adminDb.collection("audit_logs").doc("log_1").delete());
});

test("Member data privacy: Alice can read only her own data and cannot read Bob's or modify balances", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("members").doc("mem_alice").set(validMemberPayload({ authUid: ALICE_UID, email: ALICE_EMAIL }));
    await db.collection("members").doc("mem_bob").set(
      validMemberPayload({
        memberCode: "JSS-1002",
        name: "বব ইসলাম",
        phone: "01711000002",
        authUid: BOB_UID,
        email: BOB_EMAIL,
      })
    );
    await db.collection("transactions").doc("tx_alice").set(validTransactionPayload());
    await db.collection("transactions").doc("tx_bob").set(
      validTransactionPayload({
        transactionCode: "TXN-20261130-1002",
        receiptNumber: "RCP-1002",
        memberId: "mem_bob",
        memberCode: "JSS-1002",
        memberName: "বব ইসলাম",
        memberAuthUid: BOB_UID,
        memberEmail: BOB_EMAIL,
      })
    );
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: ALICE_EMAIL,
    email_verified: true,
  }).firestore();

  // Filtered queries matching Kotlin repository succeed
  await assertSucceeds(aliceDb.collection("members").where("authUid", "==", ALICE_UID).get());
  await assertSucceeds(aliceDb.collection("transactions").where("memberAuthUid", "==", ALICE_UID).get());

  // Unfiltered list queries fail
  await assertFails(aliceDb.collection("members").get());
  await assertFails(aliceDb.collection("transactions").get());

  // Cross-member document reads fail
  await assertFails(aliceDb.collection("members").doc("mem_bob").get());
  await assertFails(aliceDb.collection("transactions").doc("tx_bob").get());

  // Member cannot alter own financial balances
  await assertFails(
    aliceDb.collection("members").doc("mem_alice").update({
      savingsBalance: 999999,
      updatedAt: pastDate(),
    })
  );

  // Member cannot write transactions directly
  await assertFails(
    aliceDb.collection("transactions").doc("tx_fake").set(
      validTransactionPayload({ createdByUid: ALICE_UID })
    )
  );
});

test("Member can bind authUid once via verified email and apply for own PENDING loan", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("members").doc("mem_alice").set(validMemberPayload({ authUid: "", email: ALICE_EMAIL }));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: ALICE_EMAIL,
    email_verified: true,
  }).firestore();

  // Bind authUid on first login
  await assertSucceeds(
    aliceDb.collection("members").doc("mem_alice").update({
      authUid: ALICE_UID,
      updatedAt: pastDate(),
    })
  );

  // Apply for own PENDING loan
  await assertSucceeds(
    aliceDb.collection("loans").doc("loan_alice_1").set(validLoanPayload())
  );

  // Cannot apply for an APPROVED/ACTIVE loan directly
  await assertFails(
    aliceDb.collection("loans").doc("loan_alice_2").set(validLoanPayload({ status: "ACTIVE" }))
  );

  // Cannot write audit log other than LOAN_APPLIED
  await assertFails(
    aliceDb.collection("audit_logs").doc("log_bad").set({
      action: "DEPOSIT_RECORDED",
      entityType: "TRANSACTION",
      entityId: "tx_1",
      actorUid: ALICE_UID,
      actorEmail: ALICE_EMAIL,
      summary: "Tampered",
      amount: 500,
      createdAt: pastDate(),
    })
  );
});

test("Shadow updates, ghost fields, and tampered future timestamps are rejected", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  // Ghost field rejected
  await assertFails(
    adminDb.collection("members").doc("mem_ghost").set(
      validMemberPayload({ ghostField: true })
    )
  );

  // Future timestamp rejected
  await assertFails(
    adminDb.collection("members").doc("mem_future").set(
      validMemberPayload({ createdAt: new Date(Date.now() + 60000) })
    )
  );

  // Reversing a transaction allows only reversed and reversedByTxId
  await assertSucceeds(
    adminDb.collection("transactions").doc("tx_1").set(validTransactionPayload())
  );
  await assertSucceeds(
    adminDb.collection("transactions").doc("tx_1").update({
      reversed: true,
      reversedByTxId: "tx_rev_1",
    })
  );
  await assertFails(
    adminDb.collection("transactions").doc("tx_1").update({
      reversed: true,
      reversedByTxId: "tx_rev_2",
      amount: 9999,
    })
  );
});
