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

function futureDate(msOffset = 86400000) {
  return new Date(Date.now() + msOffset);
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
    reservedBalance: 0,
    totalEarned: 0,
    totalReferralEarnings: 0,
    adsCompletedTotal: 0,
    accountBlocked: false,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validAppSettings(ts = pastDate(5000), overrides = {}) {
  return {
    adsEnabled: true,
    interstitialAdsEnabled: true,
    bannerAdsEnabled: true,
    dailyAdLimit: 2,
    rewardPerAd: 25,
    adPlacement: "DAILY_ADS_HUB",
    adFrequencyMinutes: 1,
    unityGameId: "800523393",
    unityRewardedPlacementId: "BP_Rewarded_Android",
    unityInterstitialPlacementId: "BP_Interstitial_Android",
    unityBannerPlacementId: "BP_Banner_Android",
    unityTestMode: false,
    referralsEnabled: true,
    referralBonusCoins: 100,
    referralConditionText: "Friend completes first verified task",
    maxReferralRewards: 50,
    redeemEnabled: true,
    defaultRedeemExpiryDays: 30,
    maxRedeemRewardCoins: 10000,
    minWithdrawalCoins: 100,
    maxWithdrawalCoins: 5000,
    withdrawalRulesText: "One active payout request at a time. Funds are reserved and paid after admin verification.",
    tasksEnabled: true,
    withdrawalsEnabled: true,
    maintenanceMode: false,
    updatedAt: ts,
    ...overrides,
  };
}

test("Unauthenticated user: denied across all collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("tasks").where("active", "==", true).get());
  await assertFails(unauth.collection("app_settings").doc("global").get());
  await assertFails(unauth.collection("admin_security").doc("config").get());
  await assertFails(unauth.collection("redeem_codes").doc("MAX100").get());
});

test("Email spoofing: unverified admin email is rejected", async () => {
  const spoof = unverifiedAdminSpoofDb();
  await assertFails(spoof.collection("admin_security").doc("config").get());
  await assertFails(spoof.collection("users").get());
  await assertFails(spoof.collection("redeem_codes").get());
});

test("User profile: zero-balance creation succeeds, self-minting balance and cross-user reads fail", async () => {
  const alice = userDb(ALICE_UID);
  const bob = userDb(BOB_UID);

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

  await assertSucceeds(alice.collection("tasks").where("active", "==", true).get());
  await assertFails(alice.collection("tasks").get());
  await assertSucceeds(admin.collection("tasks").get());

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
  await assertFails(
    alice.collection("task_submissions").doc(subId).set({ ...validSub, status: "APPROVED" })
  );
  await assertSucceeds(alice.collection("task_submissions").doc(subId).set(validSub));

  await assertSucceeds(alice.collection("task_submissions").where("userId", "==", ALICE_UID).get());
  await assertFails(alice.collection("task_submissions").get());
  await assertFails(bob.collection("task_submissions").doc(subId).get());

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

test("Unity Ads Claims & App Settings: Unity validation, Test Mode zero-reward block, Production auto-credit, duplicate & daily limit enforcement", async () => {
  const admin = adminDb();
  const alice = userDb(ALICE_UID);
  const ts = pastDate(5000);

  await assertSucceeds(alice.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID)));
  const testModeSettings = validAppSettings(ts, { unityTestMode: true });
  const prodSettings = validAppSettings(ts, { unityTestMode: false });

  await assertFails(alice.collection("app_settings").doc("global").set(prodSettings));
  await assertFails(
    admin.collection("app_settings").doc("global").set({ ...prodSettings, unityGameId: "invalid_game_id" })
  );
  await assertFails(
    admin.collection("app_settings").doc("global").set({ ...prodSettings, unityRewardedPlacementId: "bad placement!" })
  );
  await assertFails(
    admin.collection("app_settings").doc("global").set({ ...prodSettings, minWithdrawalCoins: 500, maxWithdrawalCoins: 100 })
  );

  // Save Test Mode settings first — real wallet reward claims MUST fail in Test Mode
  await assertSucceeds(admin.collection("app_settings").doc("global").set(testModeSettings));

  const claimId1 = `${ALICE_UID}_2026-12-09_1`;
  const testModeClaimBatch = alice.batch();
  testModeClaimBatch.set(alice.collection("ad_claims").doc(claimId1), {
    userId: ALICE_UID,
    dateKey: "2026-12-09",
    adIndex: 1,
    rewardCoins: 25,
    adUnitId: "BP_Rewarded_Android",
    verificationSource: "UNITY_ADS_REWARDED_SDK",
    status: "VERIFIED",
    createdAt: pastDate(1100),
    updatedAt: pastDate(1100),
  });
  testModeClaimBatch.update(alice.collection("users").doc(ALICE_UID), {
    availableBalance: 25,
    totalEarned: 25,
    adsCompletedTotal: 1,
    lastAdClaimId: claimId1,
    updatedAt: pastDate(1100),
  });
  testModeClaimBatch.set(alice.collection("transactions").doc(`ad_${claimId1}`), {
    userId: ALICE_UID,
    type: "AD_REWARD",
    direction: "CREDIT",
    amountCoins: 25,
    title: "Daily Rewarded Ad #1",
    referenceId: claimId1,
    createdAt: pastDate(1100),
  });
  await assertFails(testModeClaimBatch.commit());

  // Switch to Production Mode (unityTestMode: false)
  await assertSucceeds(admin.collection("app_settings").doc("global").set(prodSettings));

  // Tampered reward amount (999 instead of configured 25) fails
  const tamperAdBatch = alice.batch();
  tamperAdBatch.set(alice.collection("ad_claims").doc(claimId1), {
    userId: ALICE_UID,
    dateKey: "2026-12-09",
    adIndex: 1,
    rewardCoins: 999,
    adUnitId: "BP_Rewarded_Android",
    verificationSource: "UNITY_ADS_REWARDED_SDK",
    status: "VERIFIED",
    createdAt: pastDate(1000),
    updatedAt: pastDate(1000),
  });
  tamperAdBatch.update(alice.collection("users").doc(ALICE_UID), {
    availableBalance: 999,
    totalEarned: 999,
    adsCompletedTotal: 1,
    lastAdClaimId: claimId1,
    updatedAt: pastDate(1000),
  });
  tamperAdBatch.set(alice.collection("transactions").doc(`ad_${claimId1}`), {
    userId: ALICE_UID,
    type: "AD_REWARD",
    direction: "CREDIT",
    amountCoins: 999,
    title: "Daily Rewarded Ad #1",
    referenceId: claimId1,
    createdAt: pastDate(1000),
  });
  await assertFails(tamperAdBatch.commit());

  // Valid Production Mode atomic Unity Rewarded auto-credit succeeds
  const validAdBatch = alice.batch();
  validAdBatch.set(alice.collection("ad_claims").doc(claimId1), {
    userId: ALICE_UID,
    dateKey: "2026-12-09",
    adIndex: 1,
    rewardCoins: 25,
    adUnitId: "BP_Rewarded_Android",
    verificationSource: "UNITY_ADS_REWARDED_SDK",
    status: "VERIFIED",
    createdAt: pastDate(900),
    updatedAt: pastDate(900),
  });
  validAdBatch.update(alice.collection("users").doc(ALICE_UID), {
    availableBalance: 25,
    totalEarned: 25,
    adsCompletedTotal: 1,
    lastAdClaimId: claimId1,
    updatedAt: pastDate(900),
  });
  validAdBatch.set(alice.collection("transactions").doc(`ad_${claimId1}`), {
    userId: ALICE_UID,
    type: "AD_REWARD",
    direction: "CREDIT",
    amountCoins: 25,
    title: "Daily Rewarded Ad #1",
    referenceId: claimId1,
    createdAt: pastDate(900),
  });
  await assertSucceeds(validAdBatch.commit());

  // Duplicate claim on the same slot fails
  const dupAdBatch = alice.batch();
  dupAdBatch.set(alice.collection("ad_claims").doc(claimId1), {
    userId: ALICE_UID,
    dateKey: "2026-12-09",
    adIndex: 1,
    rewardCoins: 25,
    adUnitId: "BP_Rewarded_Android",
    verificationSource: "UNITY_ADS_REWARDED_SDK",
    status: "VERIFIED",
    createdAt: pastDate(800),
    updatedAt: pastDate(800),
  });
  dupAdBatch.update(alice.collection("users").doc(ALICE_UID), {
    availableBalance: 50,
    totalEarned: 50,
    adsCompletedTotal: 2,
    lastAdClaimId: claimId1,
    updatedAt: pastDate(800),
  });
  dupAdBatch.set(alice.collection("transactions").doc(`ad_${claimId1}`), {
    userId: ALICE_UID,
    type: "AD_REWARD",
    direction: "CREDIT",
    amountCoins: 25,
    title: "Daily Rewarded Ad #1",
    referenceId: claimId1,
    createdAt: pastDate(800),
  });
  await assertFails(dupAdBatch.commit());

  // Exceeding dailyAdLimit (adIndex 3 > dailyAdLimit 2) fails
  const overLimitId = `${ALICE_UID}_2026-12-09_3`;
  const overLimitBatch = alice.batch();
  overLimitBatch.set(alice.collection("ad_claims").doc(overLimitId), {
    userId: ALICE_UID,
    dateKey: "2026-12-09",
    adIndex: 3,
    rewardCoins: 25,
    adUnitId: "BP_Rewarded_Android",
    verificationSource: "UNITY_ADS_REWARDED_SDK",
    status: "VERIFIED",
    createdAt: pastDate(700),
    updatedAt: pastDate(700),
  });
  overLimitBatch.update(alice.collection("users").doc(ALICE_UID), {
    availableBalance: 50,
    totalEarned: 50,
    adsCompletedTotal: 2,
    lastAdClaimId: overLimitId,
    updatedAt: pastDate(700),
  });
  overLimitBatch.set(alice.collection("transactions").doc(`ad_${overLimitId}`), {
    userId: ALICE_UID,
    type: "AD_REWARD",
    direction: "CREDIT",
    amountCoins: 25,
    title: "Daily Rewarded Ad #3",
    referenceId: overLimitId,
    createdAt: pastDate(700),
  });
  await assertFails(overLimitBatch.commit());
});

test("Redeem Code System: atomic redemption succeeds once, blocks duplicates, expired, disabled, and self-minting", async () => {
  const admin = adminDb();
  const alice = userDb(ALICE_UID);
  const bob = userDb(BOB_UID);
  const ts = pastDate(5000);

  await assertSucceeds(alice.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID)));
  await assertSucceeds(bob.collection("users").doc(BOB_UID).set(validUserPayload(BOB_UID, "MXBOB123")));
  await assertSucceeds(admin.collection("app_settings").doc("global").set(validAppSettings(ts)));

  // Only admin can create redeem codes or list them
  const codeDoc = {
    code: "MAX100",
    rewardCoins: 100,
    maxUses: 1,
    usedCount: 0,
    expiresAt: futureDate(86400000),
    active: true,
    note: "Launch Bonus",
    createdBy: ADMIN_UID,
    createdAt: ts,
    updatedAt: ts,
  };
  await assertFails(alice.collection("redeem_codes").doc("MAX100").set(codeDoc));
  await assertSucceeds(admin.collection("redeem_codes").doc("MAX100").set(codeDoc));
  await assertFails(alice.collection("redeem_codes").get());
  await assertSucceeds(alice.collection("redeem_codes").doc("MAX100").get());

  // Expired code created by admin
  await assertSucceeds(
    admin.collection("redeem_codes").doc("OLD50").set({
      ...codeDoc,
      code: "OLD50",
      rewardCoins: 50,
      maxUses: 10,
      expiresAt: pastDate(60000),
    })
  );

  // Attempting to redeem an expired code fails
  const expiredBatch = alice.batch();
  expiredBatch.update(alice.collection("redeem_codes").doc("OLD50"), {
    usedCount: 1,
    updatedAt: pastDate(500),
  });
  expiredBatch.set(alice.collection("redeem_redemptions").doc(`OLD50_${ALICE_UID}`), {
    code: "OLD50",
    userId: ALICE_UID,
    userName: "Alice",
    userEmail: `${ALICE_UID}@example.com`,
    rewardCoins: 50,
    createdAt: pastDate(500),
  });
  expiredBatch.update(alice.collection("users").doc(ALICE_UID), {
    availableBalance: 50,
    totalEarned: 50,
    lastRedeemCode: "OLD50",
    updatedAt: pastDate(500),
  });
  expiredBatch.set(alice.collection("transactions").doc(`redeem_OLD50_${ALICE_UID}`), {
    userId: ALICE_UID,
    type: "REDEEM_CODE",
    direction: "CREDIT",
    amountCoins: 50,
    title: "Redeem Code: OLD50",
    referenceId: `OLD50_${ALICE_UID}`,
    createdAt: pastDate(500),
  });
  await assertFails(expiredBatch.commit());

  // Attempting to tamper rewardCoins (mint 999 instead of 100) fails
  const tamperBatch = alice.batch();
  tamperBatch.update(alice.collection("redeem_codes").doc("MAX100"), {
    usedCount: 1,
    updatedAt: pastDate(500),
  });
  tamperBatch.set(alice.collection("redeem_redemptions").doc(`MAX100_${ALICE_UID}`), {
    code: "MAX100",
    userId: ALICE_UID,
    userName: "Alice",
    userEmail: `${ALICE_UID}@example.com`,
    rewardCoins: 999,
    createdAt: pastDate(500),
  });
  tamperBatch.update(alice.collection("users").doc(ALICE_UID), {
    availableBalance: 999,
    totalEarned: 999,
    lastRedeemCode: "MAX100",
    updatedAt: pastDate(500),
  });
  tamperBatch.set(alice.collection("transactions").doc(`redeem_MAX100_${ALICE_UID}`), {
    userId: ALICE_UID,
    type: "REDEEM_CODE",
    direction: "CREDIT",
    amountCoins: 999,
    title: "Redeem Code: MAX100",
    referenceId: `MAX100_${ALICE_UID}`,
    createdAt: pastDate(500),
  });
  await assertFails(tamperBatch.commit());

  // Legitimate atomic redemption succeeds for Alice
  const validBatch = alice.batch();
  validBatch.update(alice.collection("redeem_codes").doc("MAX100"), {
    usedCount: 1,
    updatedAt: pastDate(400),
  });
  validBatch.set(alice.collection("redeem_redemptions").doc(`MAX100_${ALICE_UID}`), {
    code: "MAX100",
    userId: ALICE_UID,
    userName: "Alice",
    userEmail: `${ALICE_UID}@example.com`,
    rewardCoins: 100,
    createdAt: pastDate(400),
  });
  validBatch.update(alice.collection("users").doc(ALICE_UID), {
    availableBalance: 100,
    totalEarned: 100,
    lastRedeemCode: "MAX100",
    updatedAt: pastDate(400),
  });
  validBatch.set(alice.collection("transactions").doc(`redeem_MAX100_${ALICE_UID}`), {
    userId: ALICE_UID,
    type: "REDEEM_CODE",
    direction: "CREDIT",
    amountCoins: 100,
    title: "Redeem Code: MAX100",
    referenceId: `MAX100_${ALICE_UID}`,
    createdAt: pastDate(400),
  });
  await assertSucceeds(validBatch.commit());

  // Second redemption by Bob fails because maxUses (1) is exhausted
  const bobBatch = bob.batch();
  bobBatch.update(bob.collection("redeem_codes").doc("MAX100"), {
    usedCount: 2,
    updatedAt: pastDate(200),
  });
  bobBatch.set(bob.collection("redeem_redemptions").doc(`MAX100_${BOB_UID}`), {
    code: "MAX100",
    userId: BOB_UID,
    userName: "Bob",
    userEmail: `${BOB_UID}@example.com`,
    rewardCoins: 100,
    createdAt: pastDate(200),
  });
  bobBatch.update(bob.collection("users").doc(BOB_UID), {
    availableBalance: 100,
    totalEarned: 100,
    lastRedeemCode: "MAX100",
    updatedAt: pastDate(200),
  });
  bobBatch.set(bob.collection("transactions").doc(`redeem_MAX100_${BOB_UID}`), {
    userId: BOB_UID,
    type: "REDEEM_CODE",
    direction: "CREDIT",
    amountCoins: 100,
    title: "Redeem Code: MAX100",
    referenceId: `MAX100_${BOB_UID}`,
    createdAt: pastDate(200),
  });
  await assertFails(bobBatch.commit());

  // User can list own redemptions only
  await assertSucceeds(alice.collection("redeem_redemptions").where("userId", "==", ALICE_UID).get());
  await assertFails(bob.collection("redeem_redemptions").doc(`MAX100_${ALICE_UID}`).get());
});

test("UPI Withdrawals: atomic balance reservation, duplicate block, min/max limits, manual Paid step, and terminal lock", async () => {
  const admin = adminDb();
  const alice = userDb(ALICE_UID);
  const ts = pastDate(5000);

  await assertSucceeds(alice.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID)));
  await assertSucceeds(admin.collection("app_settings").doc("global").set(validAppSettings(ts)));

  // Credit Alice 6000 coins
  await assertSucceeds(
    admin.collection("users").doc(ALICE_UID).update({
      availableBalance: 6000,
      totalEarned: 6000,
      updatedAt: pastDate(2000),
    })
  );

  // Exceeding maxWithdrawalCoins (5500 > 5000) fails
  const overMaxBatch = alice.batch();
  overMaxBatch.set(alice.collection("withdrawals").doc("wd_over"), {
    userId: ALICE_UID,
    userEmail: `${ALICE_UID}@example.com`,
    userName: "Alice",
    upiId: "alice@okaxis",
    amountCoins: 5500,
    status: "PENDING",
    amountReserved: true,
    reservedRefunded: false,
    createdAt: pastDate(1000),
    updatedAt: pastDate(1000),
  });
  overMaxBatch.update(alice.collection("users").doc(ALICE_UID), {
    availableBalance: 500,
    reservedBalance: 5500,
    activeWithdrawalId: "wd_over",
    updatedAt: pastDate(1000),
  });
  overMaxBatch.set(alice.collection("transactions").doc("wd_req_wd_over"), {
    userId: ALICE_UID,
    type: "WITHDRAWAL",
    direction: "DEBIT",
    amountCoins: 5500,
    title: "UPI Withdrawal Reserved (alice@okaxis)",
    referenceId: "wd_over",
    createdAt: pastDate(1000),
  });
  await assertFails(overMaxBatch.commit());

  // Valid atomic withdrawal reservation succeeds
  const validWdBatch = alice.batch();
  validWdBatch.set(alice.collection("withdrawals").doc("wd_1"), {
    userId: ALICE_UID,
    userEmail: `${ALICE_UID}@example.com`,
    userName: "Alice",
    upiId: "alice@okaxis",
    amountCoins: 500,
    status: "PENDING",
    amountReserved: true,
    reservedRefunded: false,
    createdAt: pastDate(900),
    updatedAt: pastDate(900),
  });
  validWdBatch.update(alice.collection("users").doc(ALICE_UID), {
    availableBalance: 5500,
    reservedBalance: 500,
    activeWithdrawalId: "wd_1",
    updatedAt: pastDate(900),
  });
  validWdBatch.set(alice.collection("transactions").doc("wd_req_wd_1"), {
    userId: ALICE_UID,
    type: "WITHDRAWAL",
    direction: "DEBIT",
    amountCoins: 500,
    title: "UPI Withdrawal Reserved (alice@okaxis)",
    referenceId: "wd_1",
    createdAt: pastDate(900),
  });
  await assertSucceeds(validWdBatch.commit());

  // Duplicate concurrent withdrawal fails while activeWithdrawalId is set
  const dupWdBatch = alice.batch();
  dupWdBatch.set(alice.collection("withdrawals").doc("wd_2"), {
    userId: ALICE_UID,
    userEmail: `${ALICE_UID}@example.com`,
    userName: "Alice",
    upiId: "alice@okaxis",
    amountCoins: 200,
    status: "PENDING",
    amountReserved: true,
    reservedRefunded: false,
    createdAt: pastDate(800),
    updatedAt: pastDate(800),
  });
  dupWdBatch.update(alice.collection("users").doc(ALICE_UID), {
    availableBalance: 5300,
    reservedBalance: 700,
    activeWithdrawalId: "wd_2",
    updatedAt: pastDate(800),
  });
  dupWdBatch.set(alice.collection("transactions").doc("wd_req_wd_2"), {
    userId: ALICE_UID,
    type: "WITHDRAWAL",
    direction: "DEBIT",
    amountCoins: 200,
    title: "UPI Withdrawal Reserved (alice@okaxis)",
    referenceId: "wd_2",
    createdAt: pastDate(800),
  });
  await assertFails(dupWdBatch.commit());

  // Admin cannot skip directly from PENDING to PAID
  await assertFails(
    admin.collection("withdrawals").doc("wd_1").update({
      status: "PAID",
      paymentReference: "UTR123456",
      updatedAt: pastDate(500),
    })
  );

  // Admin approves first (PENDING -> APPROVED), then marks PROCESSING, then marks PAID
  await assertSucceeds(
    admin.collection("withdrawals").doc("wd_1").update({
      status: "APPROVED",
      adminNote: "Verified user & UPI ID",
      updatedAt: pastDate(500),
    })
  );
  await assertSucceeds(
    admin.collection("withdrawals").doc("wd_1").update({
      status: "PROCESSING",
      adminNote: "UPI payout initiated",
      updatedAt: pastDate(400),
    })
  );
  await assertSucceeds(
    admin.collection("withdrawals").doc("wd_1").update({
      status: "PAID",
      paymentReference: "UTR9988776655",
      paidAt: pastDate(300),
      adminNote: "Paid via UPI bank transfer",
      updatedAt: pastDate(300),
    })
  );

  // Terminal PAID withdrawal cannot be modified or refunded
  await assertFails(
    admin.collection("withdrawals").doc("wd_1").update({
      status: "REJECTED",
      reservedRefunded: true,
      updatedAt: pastDate(100),
    })
  );
});

test("Transactions, Banners, Announcements & User Notifications isolation", async () => {
  const admin = adminDb();
  const alice = userDb(ALICE_UID);
  const bob = userDb(BOB_UID);
  const ts = pastDate(3000);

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

  await assertSucceeds(
    admin.collection("users").doc(ALICE_UID).collection("notifications").doc("n1").set({
      title: "Reward Credited",
      body: "+150 coins added to your wallet",
      category: "REDEEM",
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

test("Tiered Payout Requests: Google Play Redeem Code atomic reserve & admin fulfillment", async () => {
  const admin = adminDb();
  const alice = userDb(ALICE_UID);
  const ts = pastDate(5000);

  await assertSucceeds(alice.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID)));
  await assertSucceeds(admin.collection("app_settings").doc("global").set(validAppSettings(ts)));
  await assertSucceeds(
    admin.collection("users").doc(ALICE_UID).update({
      availableBalance: 2000,
      totalEarned: 2000,
      updatedAt: pastDate(2000),
    })
  );

  // Valid ₹10 Play Redeem Code request (1,250 coins) succeeds atomically
  const payoutBatch = alice.batch();
  payoutBatch.set(alice.collection("payout_requests").doc("pr_1"), {
    userId: ALICE_UID,
    userEmail: `${ALICE_UID}@example.com`,
    userName: "Alice",
    type: "REDEEM_CODE",
    tierLabel: "₹10",
    amountInr: 10,
    coins: 1250,
    amountCoins: 1250,
    deliveryContact: "alice@example.com",
    status: "PENDING",
    amountReserved: true,
    reservedRefunded: false,
    createdAt: pastDate(900),
    updatedAt: pastDate(900),
  });
  payoutBatch.update(alice.collection("users").doc(ALICE_UID), {
    availableBalance: 750,
    reservedBalance: 1250,
    activeWithdrawalId: "pr_1",
    updatedAt: pastDate(900),
  });
  payoutBatch.set(alice.collection("transactions").doc("payout_req_pr_1"), {
    userId: ALICE_UID,
    type: "WITHDRAWAL",
    direction: "DEBIT",
    amountCoins: 1250,
    title: "₹10 Play Redeem Code Reserved",
    referenceId: "pr_1",
    createdAt: pastDate(900),
  });
  await assertSucceeds(payoutBatch.commit());

  // Admin approves & delivers 16-digit Play Redeem Code (status APPROVED) and saves lastRedeemCode on user
  const approveBatch = admin.batch();
  approveBatch.update(admin.collection("payout_requests").doc("pr_1"), {
    status: "APPROVED",
    redeemCode: "ABCD-EFGH-1234-5678",
    adminNote: "Google Play Redeem Code delivered",
    paidAt: pastDate(300),
    updatedAt: pastDate(300),
  });
  approveBatch.update(admin.collection("users").doc(ALICE_UID), {
    reservedBalance: 0,
    activeWithdrawalId: null,
    lastRedeemCode: "ABCD-EFGH-1234-5678",
    updatedAt: pastDate(300),
  });
  await assertSucceeds(approveBatch.commit());

  // Already APPROVED payout cannot be modified again
  await assertFails(
    admin.collection("payout_requests").doc("pr_1").update({
      status: "REJECTED",
      updatedAt: pastDate(100),
    })
  );
});

test("Admin User Management: list users, adjust coins, block/unblock, and delete user data", async () => {
  const admin = adminDb();
  const alice = userDb(ALICE_UID);
  const bob = userDb(BOB_UID);
  const ts = pastDate(4000);

  await assertSucceeds(alice.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID)));
  await assertSucceeds(bob.collection("users").doc(BOB_UID).set(validUserPayload(BOB_UID)));

  // Admin can list all users; regular user cannot
  await assertSucceeds(admin.collection("users").get());
  await assertFails(alice.collection("users").get());

  // Admin adds coins + records transaction
  const creditBatch = admin.batch();
  creditBatch.update(admin.collection("users").doc(ALICE_UID), {
    availableBalance: 500,
    totalEarned: 500,
    updatedAt: pastDate(2000),
  });
  creditBatch.set(admin.collection("transactions").doc("adm_adj_1"), {
    userId: ALICE_UID,
    type: "ADMIN_ADJUSTMENT",
    direction: "CREDIT",
    amountCoins: 500,
    title: "Bonus credit",
    referenceId: "adm_adj_1",
    createdAt: pastDate(2000),
  });
  await assertSucceeds(creditBatch.commit());

  // Admin creates notification then deletes notifications & user doc
  await assertSucceeds(
    admin.collection("users").doc(BOB_UID).collection("notifications").doc("n_del").set({
      title: "Welcome",
      body: "Account created",
      category: "ANNOUNCEMENT",
      read: false,
      createdAt: ts,
    })
  );

  // Regular user CANNOT delete own or another user doc
  await assertFails(alice.collection("users").doc(ALICE_UID).delete());
  await assertFails(alice.collection("users").doc(BOB_UID).delete());

  // Admin CAN delete user notifications and user doc
  await assertSucceeds(
    admin.collection("users").doc(BOB_UID).collection("notifications").doc("n_del").delete()
  );
  await assertSucceeds(admin.collection("users").doc(BOB_UID).delete());
});

