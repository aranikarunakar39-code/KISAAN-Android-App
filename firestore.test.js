const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users are denied all access", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.doc(`users/${ALICE_UID}`).get());
  await assertFails(db.collection(`users/${ALICE_UID}/crops`).get());
  await assertFails(
    db.doc(`users/${ALICE_UID}`).set({
      userId: ALICE_UID,
      fullName: "Hacker",
      phone: "9876543210",
      state: "Telangana",
      district: "Warangal",
      languageCode: "en",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Farmer owner can create, read, and update profile; list and cross-user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}`).set({
      userId: ALICE_UID,
      fullName: "Ramesh Kumar",
      phone: "9876543210",
      state: "Telangana",
      district: "Warangal",
      languageCode: "te",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(aliceDb.doc(`users/${ALICE_UID}`).get());
  await assertFails(aliceDb.collection("users").get());
  await assertFails(bobDb.doc(`users/${ALICE_UID}`).get());

  // Valid partial update preserving createdAt and userId
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}`).update({
      languageCode: "hi",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}`).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject shadow/ghost field injection
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}`).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}`).update({
      fullName: "Future Edit",
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject invalid phone number
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}`).update({
      phone: "12345",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Subcollections (crops, finance, reminders, scans) enforce ownership and schema", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  // Crops
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/crops/crop_1`).set({
      name: "Paddy",
      variety: "BPT 5204",
      areaAcres: 2.5,
      stage: "Vegetative",
      plantedDate: "2026-11-01",
      notes: "North plot",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/crops`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/crops`).get());
  await assertFails(bobDb.doc(`users/${ALICE_UID}/crops/crop_1`).delete());

  // Finance
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/finance/fin_1`).set({
      type: "EXPENSE",
      category: "Seeds",
      title: "Certified paddy seeds",
      amount: 1500,
      entryDate: "2026-11-02",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/finance/fin_bad`).set({
      type: "OTHER",
      category: "Seeds",
      title: "Bad type",
      amount: -50,
      entryDate: "2026-11-02",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reminders
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/reminders/rem_1`).set({
      title: "Irrigate field",
      category: "Irrigation",
      triggerTimeMillis: Date.now() + 86400000,
      completed: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Disease Scans
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/scans/scan_1`).set({
      predictedLabel: "Tomato___Late_blight",
      cropName: "Tomato",
      conditionName: "Late blight",
      confidence: 0.89,
      topPredictions: "Tomato - Late blight (89.0%)",
      advice: "Remove infected leaves.",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/scans/scan_bad`).set({
      predictedLabel: "Tomato___Late_blight",
      cropName: "Tomato",
      conditionName: "Late blight",
      confidence: 1.5,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Disease reports enforce pending status, privacy, and admin-only verification", async () => {
  const ADMIN_UID = "admin_uid_999";
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().doc(`admins/${ADMIN_UID}`).set({ role: "ADMIN", active: true });
  });

  const anonDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const now = new Date(Date.now() - 5000);

  // Unauthenticated denied
  await assertFails(anonDb.collection("diseaseAlerts").get());
  await assertFails(anonDb.collection("diseaseReports").get());

  // Clients cannot self-assign admin role
  await assertFails(aliceDb.doc(`admins/${ALICE_UID}`).set({ role: "ADMIN", active: true }));

  // Farmer can submit a valid PENDING report without PII
  await assertSucceeds(
    aliceDb.doc("diseaseReports/rep_1").set({
      reporterUid: ALICE_UID,
      state: "Telangana",
      district: "Warangal",
      cropName: "Tomato",
      diseaseName: "Early blight",
      severity: "MODERATE",
      affectedArea: "2 acres",
      description: "Brown concentric rings on lower leaves",
      latitude: 17.9689,
      longitude: 79.5941,
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Farmer CANNOT submit a pre-VERIFIED report or inject phone PII
  await assertFails(
    aliceDb.doc("diseaseReports/rep_fake_verified").set({
      reporterUid: ALICE_UID,
      state: "Telangana",
      district: "Warangal",
      cropName: "Tomato",
      diseaseName: "Late blight",
      severity: "HIGH",
      status: "VERIFIED",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    aliceDb.doc("diseaseReports/rep_pii").set({
      reporterUid: ALICE_UID,
      state: "Telangana",
      district: "Warangal",
      cropName: "Tomato",
      diseaseName: "Late blight",
      severity: "HIGH",
      reportedByPhone: "9876543210",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Farmer CANNOT verify own report or publish directly to diseaseAlerts
  await assertFails(
    aliceDb.doc("diseaseReports/rep_1").update({
      status: "VERIFIED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.doc("diseaseAlerts/alert_fake").set({
      state: "Telangana",
      district: "Warangal",
      cropName: "Tomato",
      diseaseName: "Late blight",
      severity: "HIGH",
      status: "VERIFIED",
      verifiedByUid: ALICE_UID,
      verifiedAt: now,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Cross-user privacy: Bob cannot read Alice's unverified report; Alice can query her own
  await assertSucceeds(aliceDb.collection("diseaseReports").where("reporterUid", "==", ALICE_UID).get());
  await assertFails(bobDb.doc("diseaseReports/rep_1").get());
  await assertFails(bobDb.collection("diseaseReports").where("reporterUid", "==", ALICE_UID).get());

  // Admin can list all reports, verify report, and publish public verified alert
  await assertSucceeds(adminDb.collection("diseaseReports").get());
  await assertSucceeds(
    adminDb.doc("diseaseReports/rep_1").update({
      status: "VERIFIED",
      adminNote: "Confirmed by local agronomist",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    adminDb.doc("diseaseAlerts/alert_1").set({
      sourceReportId: "rep_1",
      state: "Telangana",
      district: "Warangal",
      cropName: "Tomato",
      diseaseName: "Early blight",
      severity: "MODERATE",
      affectedArea: "2 acres",
      description: "Brown concentric rings on lower leaves",
      symptoms: "Dark target-like spots on older leaves",
      preventiveMeasures: "Remove affected leaves and improve airflow",
      latitude: 17.9689,
      longitude: 79.5941,
      status: "VERIFIED",
      verifiedByUid: ADMIN_UID,
      verifiedAt: new Date(Date.now() - 1000),
      createdAt: now,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Any signed-in farmer can read verified public alerts, cannot delete them
  await assertSucceeds(bobDb.collection("diseaseAlerts").get());
  await assertFails(bobDb.doc("diseaseAlerts/alert_1").delete());
});
