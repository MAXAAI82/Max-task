const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_001";
const ADMIN_EMAIL = "prithwirajb211@gmail.com";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msOffset = 2000) {
  return new Date(Date.now() - msOffset);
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

function adminDb() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
}

function unverifiedAdminSpoofDb() {
  return testEnv.authenticatedContext("spoof_999", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
}

function userDb(uid, email = `${uid}@example.com`) {
  return testEnv.authenticatedContext(uid, {
    email,
    email_verified: true,
  }).firestore();
}

function validUserPayload(uid, code = "MXALICE1") {
  const ts = pastDate(5000);
  return {
    userId: uid,
    displayName: "Alice",
    email: `${uid}@example.com`,
    referralCode: code,
    availableBalance: 0,
    totalEarned: 0,
    totalReferralEarnings: 0,
    adsCompletedTotal: 0,
    accountBlocked: false,
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated user: denied across all collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("tasks").where("active", "==", true).get());
  await assertFails(unauth.collection("app_settings").doc("global").get());
  await assertFails(unauth.collection("admin_security").doc("config").get());
});

test("Email spoofing: unverified admin email is rejected", async () => {
  const spoof = unverifiedAdminSpoofDb();
  await assertFails(spoof.collection("admin_security").doc("config").get());
  await assertFails(spoof.collection("users").get());
});

test("User profile: zero-balance creation succeeds, self-minting balance and cross-user reads fail", async () => {
  const alice = userDb(ALICE_UID);
  const bob = userDb(BOB_UID);

  // Valid create
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID)));

  // Reject self-minting balance on create
  await assertFails(
    bob.collection("users").doc(BOB_UID).set({
      ...validUserPayload(BOB_UID, "MXBOB123"),
      availableBalance: 5000,
    })
  );

  // Reject user directly modifying their wallet balance
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      availableBalance: 9999,
      updatedAt: pastDate(1000),
    })
  );

  // Reject ghost field shadow update
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      displayName: "Alice New",
      isVerified: true,
      updatedAt: pastDate(1000),
    })
  );

  // Valid profile name update
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Nova",
      updatedAt: pastDate(1000),
    })
  );

  // Cross-user PII read denied
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(bob.collection("users").get());

  // Admin can list and update user balance
  const admin = adminDb();
  await assertSucceeds(admin.collection("users").get());
  await assertSucceeds(
    admin.collection("users").doc(ALICE_UID).update({
      availableBalance: 250,
      totalEarned: 250,
      updatedAt: pastDate(500),
    })
  );
});

test("Admin security config: only verified admin can read/write", async () => {
  const alice = userDb(ALICE_UID);
  const admin = adminDb();
  const payload = {
    passwordHash: "a".repeat(64),
    passwordSalt: "b".repeat(32),
    iterations: 120000,
    mustChangePassword: true,
    updatedBy: ADMIN_UID,
    updatedAt: pastDate(1000),
  };

  await assertFails(alice.collection("admin_security").doc("config").set(payload));
  await assertSucceeds(admin.collection("admin_security").doc("config").set(payload));
  await assertFails(alice.collection("admin_security").doc("config").get());
  await assertSucceeds(admin.collection("admin_security").doc("config").get());
});

test("Tasks & Submissions: deterministic ID, reward integrity, query alignment, terminal lock", async () => {
  const admin = adminDb();
  const alice = userDb(ALICE_UID);
  const bob = userDb(BOB_UID);
  const ts = pastDate(5000);

  await assertSucceeds(alice.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID)));

  // Only admin can create tasks
  const taskPayload = {
    title: "Follow Official Channel",
    description: "Join our verified announcements channel.",
    instructions: "Open link, tap Follow, and submit your handle.",
    category: "SOCIAL",
    rewardCoins: 150,
    maxCompletions: 500,
    currentCompletions: 0,
    actionUrl: "https://example.com",
    active: true,
    createdAt: ts,
    updatedAt: ts,
  };
  await assertFails(alice.collection("tasks").doc("task_1").set(taskPayload));
  await assertSucceeds(admin.collection("tasks").doc("task_1").set(taskPayload));

  // Query alignment: active == true succeeds for user, unfiltered fails
  await assertSucceeds(alice.collection("tasks").where("active", "==", true).get());
  await assertFails(alice.collection("tasks").get());
  await assertSucceeds(admin.collection("tasks").get());

  // Tampered reward submission fails
  const subId = `task_1_${ALICE_UID}`;
  const validSub = {
    userId: ALICE_UID,
    userEmail: `${ALICE_UID}@example.com`,
    userName: "Alice",
    taskId: "task_1",
    taskTitle: "Follow Official Channel",
    rewardCoins: 150,
    proofText: "Followed with @alice_nova",
    proofHash: "c".repeat(64),
    status: "PENDING",
    createdAt: ts,
    updatedAt: ts,
  };
  await assertFails(
    alice.collection("task_submissions").doc(subId).set({ ...validSub, rewardCoins: 9999 })
  );
  // Self-approved status fails
  await assertFails(
    alice.collection("task_submissions").doc(subId).set({ ...validSub, status: "APPROVED" })
  );
  // Valid submission succeeds
  await assertSucceeds(alice.collection("task_submissions").doc(subId).set(validSub));

  // Filtered user list succeeds; cross-user read and unfiltered list fail
  await assertSucceeds(alice.collection("task_submissions").where("userId", "==", ALICE_UID).get());
  await assertFails(alice.collection("task_submissions").get());
  await assertFails(bob.collection("task_submissions").doc(subId).get());

  // Admin approves once; second update fails due to terminal state lock
  await assertSucceeds(
    admin.collection("task_submissions").doc(subId).update({
      status: "APPROVED",
      adminNote: "Verified proof",
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    admin.collection("task_submissions").doc(subId).update({
      status: "REJECTED",
      updatedAt: pastDate(200),
    })
  );
});

test("Daily Ad Claims: deterministic slot ID and admin daily limit enforcement", async () => {
  const admin = adminDb();
  const alice = userDb(ALICE_UID);
  const ts = pastDate(5000);

  await assertSucceeds(alice.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID)));
  await assertSucceeds(
    admin.collection("app_settings").doc("global").set({
      adsEnabled: true,
      dailyAdLimit: 2,
      rewardPerAd: 25,
      adPlacement: "DAILY_ADS_HUB",
      adFrequencyMinutes: 1,
      rewardedAdUnitId: "ca-app-pub-3940256099942544/5224354917",
      referralsEnabled: true,
      referralBonusCoins: 100,
      referralConditionText: "Friend completes first verified task",
      maxReferralRewards: 50,
      minWithdrawalCoins: 100,
      tasksEnabled: true,
      withdrawalsEnabled: true,
      maintenanceMode: false,
      updatedAt: ts,
    })
  );

  // Valid claim slot 1
  const claimId = `${ALICE_UID}_2026-12-09_1`;
  await assertSucceeds(
    alice.collection("ad_claims").doc(claimId).set({
      userId: ALICE_UID,
      dateKey: "2026-12-09",
      adIndex: 1,
      rewardCoins: 25,
      adUnitId: "ca-app-pub-3940256099942544/5224354917",
      verificationSource: "ADMOB_REWARDED_SDK",
      status: "PENDING_VERIFICATION",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Exceeding dailyAdLimit (adIndex 3 > 2) fails
  await assertFails(
    alice.collection("ad_claims").doc(`${ALICE_UID}_2026-12-09_3`).set({
      userId: ALICE_UID,
      dateKey: "2026-12-09",
      adIndex: 3,
      rewardCoins: 25,
      adUnitId: "ca-app-pub-3940256099942544/5224354917",
      verificationSource: "ADMOB_REWARDED_SDK",
      status: "PENDING_VERIFICATION",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Tampered reward fails
  await assertFails(
    alice.collection("ad_claims").doc(`${ALICE_UID}_2026-12-09_2`).set({
      userId: ALICE_UID,
      dateKey: "2026-12-09",
      adIndex: 2,
      rewardCoins: 999,
      adUnitId: "ca-app-pub-3940256099942544/5224354917",
      verificationSource: "ADMOB_REWARDED_SDK",
      status: "PENDING_VERIFICATION",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Referrals & Withdrawals: prevent self-referral and overdraft withdrawals", async () => {
  const admin = adminDb();
  const alice = userDb(ALICE_UID);
  const bob = userDb(BOB_UID);
  const ts = pastDate(5000);

  await assertSucceeds(alice.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID, "MXALICE1")));
  await assertSucceeds(bob.collection("users").doc(BOB_UID).set(validUserPayload(BOB_UID, "MXBOB123")));
  await assertSucceeds(
    alice.collection("referral_codes").doc("MXALICE1").set({
      code: "MXALICE1",
      ownerUid: ALICE_UID,
      ownerName: "Alice",
      createdAt: ts,
    })
  );

  // Self-referral fails
  await assertFails(
    alice.collection("referrals").doc(ALICE_UID).set({
      referrerUid: ALICE_UID,
      referredUserId: ALICE_UID,
      referredUserName: "Alice",
      referralCode: "MXALICE1",
      bonusCoins: 100,
      status: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid referral from Bob using Alice's code succeeds
  await assertSucceeds(
    bob.collection("referrals").doc(BOB_UID).set({
      referrerUid: ALICE_UID,
      referredUserId: BOB_UID,
      referredUserName: "Bob",
      referralCode: "MXALICE1",
      bonusCoins: 100,
      status: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Overdraft withdrawal fails (Alice has 0 balance)
  await assertFails(
    alice.collection("withdrawals").doc("wd_1").set({
      userId: ALICE_UID,
      userEmail: `${ALICE_UID}@example.com`,
      userName: "Alice",
      upiId: "alice@okaxis",
      amountCoins: 100,
      status: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Admin credits Alice 500 coins, then Alice withdrawal succeeds
  await assertSucceeds(
    admin.collection("users").doc(ALICE_UID).update({
      availableBalance: 500,
      totalEarned: 500,
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    alice.collection("withdrawals").doc("wd_1").set({
      userId: ALICE_UID,
      userEmail: `${ALICE_UID}@example.com`,
      userName: "Alice",
      upiId: "alice@okaxis",
      amountCoins: 200,
      status: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Transactions, Banners, Announcements & User Notifications isolation", async () => {
  const admin = adminDb();
  const alice = userDb(ALICE_UID);
  const bob = userDb(BOB_UID);
  const ts = pastDate(3000);

  // Only admin can write ledger transactions
  const tx = {
    userId: ALICE_UID,
    type: "TASK_REWARD",
    direction: "CREDIT",
    amountCoins: 150,
    title: "Task Approved",
    referenceId: "task_1_alice",
    createdAt: ts,
  };
  await assertFails(alice.collection("transactions").doc("tx_1").set(tx));
  await assertSucceeds(admin.collection("transactions").doc("tx_1").set(tx));
  await assertSucceeds(alice.collection("transactions").where("userId", "==", ALICE_UID).get());
  await assertFails(bob.collection("transactions").doc("tx_1").get());

  // User notifications: admin writes, owner reads & marks read, Bob denied
  await assertSucceeds(
    admin.collection("users").doc(ALICE_UID).collection("notifications").doc("n1").set({
      title: "Reward Credited",
      body: "+150 coins added to your wallet",
      category: "TASK",
      read: false,
      createdAt: ts,
    })
  );
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("notifications").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("notifications").get());
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("notifications").doc("n1").update({ read: true })
  );
});
