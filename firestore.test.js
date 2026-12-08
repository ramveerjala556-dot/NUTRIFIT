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
const ADMIN_UID = "admin_789";
const ADMIN_EMAIL = "ram.veerjala556@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfilePayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    displayName: "Aarav Sharma",
    email: "aarav@example.com",
    age: 26,
    gender: "MALE",
    currentWeightKg: 74.5,
    heightCm: 175.0,
    targetWeightKg: 70.0,
    activityLevel: "MODERATE",
    fitnessExperience: "INTERMEDIATE",
    fitnessGoal: "WEIGHT_LOSS",
    foodPreference: "VEGETARIAN",
    foodCultures: ["INDIAN", "SOUTH_INDIAN"],
    preferredStaples: ["Idli", "Dosa", "Dal", "Paneer"],
    budgetTier: "MEDIUM",
    dailyBudgetInr: 250,
    healthConditions: [],
    customConditions: "",
    allergies: ["Peanuts"],
    workoutDays: ["MON", "WED", "FRI"],
    workoutTime: "07:00 AM",
    workoutType: "Strength & Cardio",
    workoutDurationMin: 45,
    preferredLanguage: "EN",
    themePreference: "SYSTEM",
    onboardingCompleted: true,
    dailyCalorieTarget: 2100,
    proteinTargetG: 130,
    carbsTargetG: 230,
    fatTargetG: 65,
    waterTargetMl: 2800,
    mealRemindersEnabled: true,
    waterRemindersEnabled: true,
    workoutRemindersEnabled: true,
    createdAt: now,
    updatedAt: now,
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
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("food_items").get());
  await assertFails(unauthDb.collection("reported_ai_responses").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID))
  );
});

test("User profile isolation: owner can create/update/delete, cross-user access denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID))
  );

  // Partial update preserves createdAt and updates weight/theme
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      currentWeightKg: 73.2,
      themePreference: "DARK",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field injection & immutable createdAt tampering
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

  // Reject future timestamps
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).set(
      validProfilePayload(BOB_UID, { createdAt: new Date(Date.now() + 60000) })
    )
  );

  // Bob cannot read or update Alice's profile
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Regular users cannot list all users
  await assertFails(aliceDb.collection("users").get());
});

test("Diet plans, daily logs, weight logs, and chat messages enforce owner subcollection isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("diet_plans").doc("plan_1").set({
      userId: ALICE_UID,
      title: "South Indian Fat Loss Plan",
      goal: "WEIGHT_LOSS",
      dailyCalorieTarget: 2000,
      plannedAvgCalories: 1980,
      language: "EN",
      budgetTier: "MEDIUM",
      estimatedWeeklyCostInr: 1450,
      activePlan: true,
      days: [{ dayName: "Monday", totalCalories: 1980, meals: [] }],
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("daily_logs").doc("2026-12-08").set({
      userId: ALICE_UID,
      dateKey: "2026-12-08",
      waterMl: 1250,
      caloriesConsumed: 1400,
      proteinConsumedG: 75.5,
      carbsConsumedG: 150.0,
      fatConsumedG: 42.0,
      completedMealIds: ["mon_breakfast"],
      skippedMealIds: [],
      loggedEntries: [],
      workoutCompleted: true,
      workoutMinutes: 45,
      workoutType: "Strength",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("weight_logs").doc("w_1").set({
      userId: ALICE_UID,
      dateKey: "2026-12-08",
      weightKg: 74.2,
      note: "Morning check-in",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject @DocumentId "id" key in map writes
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("weight_logs").doc("w_2").set({
      id: "w_2",
      userId: ALICE_UID,
      dateKey: "2026-12-08",
      weightKg: 74.0,
      note: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot read Alice's subcollections
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("diet_plans").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("daily_logs").doc("2026-12-08").get()
  );
});

test("Food catalog and admin RBAC enforce verified admin privileges", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const spoofedAdminDb = testEnv.authenticatedContext(BOB_UID, {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  const realAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 2000);

  const foodPayload = {
    name: "Cooked Idli",
    category: "GRAINS",
    servingSizeG: 120,
    householdMeasure: "2 medium idlis",
    caloriesPer100g: 132,
    proteinPer100g: 4.1,
    carbsPer100g: 27.5,
    fatPer100g: 0.4,
    fiberPer100g: 1.2,
    estimatedCostInrPer100g: 12,
    dataSource: "IFCT",
    sourceId: "IFCT-IDLI-01",
    verificationStatus: "VERIFIED",
    dietTags: ["VEGETARIAN", "VEGAN", "SOUTH_INDIAN"],
    allergenTags: [],
    createdBy: ADMIN_UID,
    createdAt: now,
    updatedAt: now,
  };

  // Regular user & unverified email spoof cannot create/modify food items or claim admin role
  await assertFails(aliceDb.collection("food_items").doc("idli").set(foodPayload));
  await assertFails(spoofedAdminDb.collection("food_items").doc("idli").set(foodPayload));
  await assertFails(
    aliceDb.collection("admins").doc(ALICE_UID).set({
      email: "alice@example.com",
      role: "ADMIN",
      createdAt: now,
    })
  );

  // Verified admin succeeds
  await assertSucceeds(
    realAdminDb.collection("admins").doc(ADMIN_UID).set({
      email: ADMIN_EMAIL,
      role: "ADMIN",
      createdAt: now,
    })
  );
  await assertSucceeds(realAdminDb.collection("food_items").doc("idli").set(foodPayload));
  await assertSucceeds(aliceDb.collection("food_items").get());

  // Reports: regular user can submit OPEN report, unfiltered query fails, filtered own query succeeds, admin can list & review
  await assertSucceeds(
    aliceDb.collection("reported_ai_responses").doc("rep_1").set({
      userId: ALICE_UID,
      reportType: "AI_RESPONSE",
      prompt: "Can I eat paneer?",
      responseText: "Sample AI text",
      reason: "Needs dietitian check",
      status: "OPEN",
      adminNote: "",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(aliceDb.collection("reported_ai_responses").get());
  await assertSucceeds(
    aliceDb.collection("reported_ai_responses").where("userId", "==", ALICE_UID).get()
  );
  await assertSucceeds(realAdminDb.collection("reported_ai_responses").get());
  await assertSucceeds(
    realAdminDb.collection("reported_ai_responses").doc("rep_1").update({
      status: "REVIEWED",
      adminNote: "Verified safe.",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
