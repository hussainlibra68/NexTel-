const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const CLINICIAN_UID = "clinician_alice";
const OTHER_UID = "clinician_bob";
const DISTRIBUTOR_UID = "dist_nexus_uk";
const ADMIN_UID = "admin_root";
const ADMIN_EMAIL = "hussainlibra68@gmail.com";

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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("products").get());
  await assertFails(unauthDb.collection("orders").get());
  await assertFails(unauthDb.collection("users").doc(CLINICIAN_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(CLINICIAN_UID).collection("patients").doc("p1").set({
      userId: CLINICIAN_UID,
      patientCode: "NVX-001",
      fullName: "Test Patient",
    })
  );
});

test("Professional profile creation enforces PENDING role/status for non-admin and blocks privilege escalation", async () => {
  const aliceDb = testEnv.authenticatedContext(CLINICIAN_UID, {
    email: "alice@clinic.uk",
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 2000);

  // Valid PENDING registration succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(CLINICIAN_UID).set({
      userId: CLINICIAN_UID,
      email: "alice@clinic.uk",
      fullName: "Dr. Alice Vance",
      role: "PENDING",
      status: "PENDING",
      licenseNumber: "GOC-19283",
      workplaceName: "Poole Eye Care",
      workplaceCity: "Poole, UK",
      distributorCode: "NVX-UK-2026",
      twoFactorEnabled: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Non-admin cannot self-approve or escalate role
  await assertFails(
    aliceDb.collection("users").doc(CLINICIAN_UID).update({
      status: "APPROVED",
      role: "ADMIN",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Non-admin cannot inject ghost fields
  await assertFails(
    aliceDb.collection("users").doc("spoof_id").set({
      userId: "spoof_id",
      email: "alice@clinic.uk",
      fullName: "Dr. Alice Vance",
      role: "ADMIN",
      status: "APPROVED",
      workplaceName: "Poole Eye Care",
      twoFactorEnabled: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Owner can update allowed workplace fields
  await assertSucceeds(
    aliceDb.collection("users").doc(CLINICIAN_UID).update({
      workplaceCity: "London, UK",
      twoFactorEnabled: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Bootstrapped Admin can approve professional accounts and rejects spoofed unverified email", async () => {
  const aliceDb = testEnv.authenticatedContext(CLINICIAN_UID, {
    email: "alice@clinic.uk",
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(CLINICIAN_UID).set({
      userId: CLINICIAN_UID,
      email: "alice@clinic.uk",
      fullName: "Dr. Alice Vance",
      role: "PENDING",
      status: "PENDING",
      workplaceName: "Poole Eye Care",
      twoFactorEnabled: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Spoofed unverified admin email must fail
  const spoofDb = testEnv.authenticatedContext("spoof_admin", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  await assertFails(
    spoofDb.collection("users").doc(CLINICIAN_UID).update({
      status: "APPROVED",
      role: "OPTOMETRIST",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Verified admin succeeds
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  await assertSucceeds(
    adminDb.collection("users").doc(CLINICIAN_UID).update({
      status: "APPROVED",
      role: "OPTOMETRIST",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Clinician patients and measurements are strictly isolated by userId", async () => {
  const aliceDb = testEnv.authenticatedContext(CLINICIAN_UID).firestore();
  const bobDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(CLINICIAN_UID).collection("patients").doc("pat_1").set({
      userId: CLINICIAN_UID,
      patientCode: "NVX-PT-101",
      fullName: "Patient One",
      ageYears: 28,
      consentSigned: true,
      odSphere: -2.25,
      odCylinder: -0.75,
      odAxis: 180,
      odAdd: 0.0,
      osSphere: -2.0,
      osCylinder: -0.5,
      osAxis: 175,
      osAdd: 0.0,
      notes: "High screen exposure",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot read or list Alice's patients
  await assertFails(bobDb.collection("users").doc(CLINICIAN_UID).collection("patients").get());
  await assertFails(bobDb.collection("users").doc(CLINICIAN_UID).collection("patients").doc("pat_1").get());

  // Measurement creation & verification update
  await assertSucceeds(
    aliceDb.collection("users").doc(CLINICIAN_UID).collection("measurements").doc("meas_1").set({
      userId: CLINICIAN_UID,
      patientId: "pat_1",
      patientCode: "NVX-PT-101",
      measurementMode: "DISTANCE",
      binocularIpdMm: 63.5,
      rightMonoIpdMm: 31.5,
      leftMonoIpdMm: 32.0,
      rightPupilDiameterMm: 3.8,
      leftPupilDiameterMm: 3.9,
      rightVisibleIrisMm: 11.7,
      leftVisibleIrisMm: 11.8,
      lightingLuxLevel: "PHOTOPIC",
      focusSharpnessScore: 86.0,
      confidenceScore: 88.5,
      calibrationSource: "CARD_REF_85_6MM",
      verifiedByClinician: true,
      fittingHeightMm: 18.5,
      clinicalNote: "Verified with 85.6mm reference strip",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject `@DocumentId` 'id' injection in payload
  await assertFails(
    aliceDb.collection("users").doc(CLINICIAN_UID).collection("measurements").doc("meas_2").set({
      id: "meas_2",
      userId: CLINICIAN_UID,
      patientId: "pat_1",
      patientCode: "NVX-PT-101",
      measurementMode: "DISTANCE",
      binocularIpdMm: 63.5,
      rightMonoIpdMm: 31.5,
      leftMonoIpdMm: 32.0,
      rightPupilDiameterMm: 3.8,
      leftPupilDiameterMm: 3.9,
      rightVisibleIrisMm: 11.7,
      leftVisibleIrisMm: 11.8,
      lightingLuxLevel: "PHOTOPIC",
      focusSharpnessScore: 86.0,
      confidenceScore: 88.5,
      calibrationSource: "CARD_REF_85_6MM",
      verifiedByClinician: true,
      fittingHeightMm: 18.5,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Digital Lens Orders enforce filtered queries and role-scoped status transitions", async () => {
  const aliceDb = testEnv.authenticatedContext(CLINICIAN_UID).firestore();
  const distDb = testEnv.authenticatedContext(DISTRIBUTOR_UID).firestore();
  const bobDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("orders").doc("ord_1").set({
      userId: CLINICIAN_UID,
      clinicianName: "Dr. Alice Vance",
      distributorId: DISTRIBUTOR_UID,
      patientCode: "NVX-PT-101",
      productSku: "NVX-UVHD-156",
      productName: "NexVue UV HD Prime 1.56",
      selectedIndex: "1.56",
      coating: "HMC Super Hydrophobic Green EMI",
      odRxSummary: "-2.25 / -0.75 x 180",
      osRxSummary: "-2.00 / -0.50 x 175",
      rightMonoPdMm: 31.5,
      leftMonoPdMm: 32.0,
      fittingHeightMm: 18.5,
      frameDimensions: "52-18-140",
      status: "PENDING",
      trackingNote: "Submitted to UK hub",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Filtered clinician and distributor queries succeed; unfiltered fails for non-admin
  await assertSucceeds(aliceDb.collection("orders").where("userId", "==", CLINICIAN_UID).get());
  await assertSucceeds(distDb.collection("orders").where("distributorId", "==", DISTRIBUTOR_UID).get());
  await assertFails(bobDb.collection("orders").get());

  // Assigned distributor advances status to PROCESSING -> COMPLETED -> DELIVERED
  await assertSucceeds(
    distDb.collection("orders").doc("ord_1").update({
      status: "PROCESSING",
      trackingNote: "Surfacing in lab",
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Unrelated clinician cannot modify order
  await assertFails(
    bobDb.collection("orders").doc("ord_1").update({
      status: "CANCELLED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
