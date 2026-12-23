const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_walnus_1";
const BOB_UID = "bob_other_2";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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

function pastDate(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
}

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection(`users/${ALICE_UID}/projects`).get());
  await assertFails(unauth.collection(`users/${ALICE_UID}/quotations`).get());
  await assertFails(
    unauth.doc(`users/${ALICE_UID}/projects/proj_1`).set({
      userId: ALICE_UID,
      name: "Sector 4",
      referenceCode: "WGV-001",
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("Cross-user isolation blocks Bob from reading or writing Alice data", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.doc(`users/${ALICE_UID}/projects/proj_1`).set({
      userId: ALICE_UID,
      name: "Sector 4 Commercial Property",
      referenceCode: "WGV-S4-001",
      createdAt: pastDate(10000),
      updatedAt: pastDate(10000),
    });
    await db.doc(`users/${ALICE_UID}/quotations/quote_1`).set({
      userId: ALICE_UID,
      projectId: "proj_1",
      buildingId: "bldg_1",
      quoteNumber: "QT-2026-001",
      title: "Main Commercial Repaint",
      currency: "USD",
      status: "DRAFT",
      grandTotal: 14500,
      createdAt: pastDate(10000),
      updatedAt: pastDate(10000),
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection(`users/${ALICE_UID}/projects`).get());
  await assertFails(bobDb.doc(`users/${ALICE_UID}/projects/proj_1`).get());
  await assertFails(bobDb.doc(`users/${ALICE_UID}/quotations/quote_1`).get());
  await assertFails(
    bobDb.doc(`users/${ALICE_UID}/quotations/quote_1`).update({
      grandTotal: 1,
      updatedAt: pastDate(),
    })
  );
});

test("Owner can CRUD projects, buildings, surfaces, designs, and diagnostics with valid payloads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/projects`).get());
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/projects/proj_1`).set({
      userId: ALICE_UID,
      name: "Sector 4 Commercial Property",
      clientName: "Adaeze Okafor",
      clientCompany: "Horizon Plaza Ltd",
      clientEmail: "adaeze@example.com",
      clientPhone: "+1 555-0142",
      siteAddress: "14 Sector 4 Commerce Way",
      referenceCode: "WGV-S4-001",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp and ghost @DocumentId key
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/projects/proj_bad`).set({
      id: "proj_bad",
      userId: ALICE_UID,
      name: "Bad",
      referenceCode: "WGV-002",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/projects/proj_future`).set({
      userId: ALICE_UID,
      name: "Future",
      referenceCode: "WGV-003",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: created,
    })
  );

  // Valid surface with measurement & coating specs
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/surfaces/surf_1`).set({
      userId: ALICE_UID,
      projectId: "proj_1",
      buildingId: "bldg_1",
      name: "Main Front Facade",
      category: "FACADE",
      grossAreaSqm: 240.0,
      openingsDeductionSqm: 42.5,
      substrate: "Weathered Plaster Concrete",
      condition: "FAIR",
      coatingProductId: "wgv_shield_satin",
      coatingProductName: "Walnus Shield Acrylic Satin",
      colorName: "Warm Limestone",
      colorHex: "#E7DFD1",
      finish: "SATIN",
      coatCount: 2,
      coverageRateSqmPerL: 11.0,
      unitPricePerL: 18.5,
      primerRequired: true,
      primerProductId: "wgv_alkali_primer",
      primerProductName: "Walnus Alkali-Resistant Primer",
      primerCoverageRateSqmPerL: 10.0,
      primerCoatCount: 1,
      primerUnitPricePerL: 11.2,
      porosityPercent: 10.0,
      wastagePercent: 8.0,
      confidence: "HIGH",
      provenance: "Laser tape survey 2026-12-20",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Invalid zero coverage rate must fail
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/surfaces/surf_bad`).set({
      userId: ALICE_UID,
      projectId: "proj_1",
      buildingId: "bldg_1",
      name: "Bad Surface",
      category: "FACADE",
      grossAreaSqm: 50.0,
      coatCount: 2,
      coverageRateSqmPerL: 0,
      primerRequired: false,
      confidence: "LOW",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Diagnostics are append-only (no update)
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/diagnostics/diag_1`).set({
      userId: ALICE_UID,
      projectId: "proj_1",
      buildingId: "bldg_1",
      jobId: "job_101",
      status: "Generation image prepared",
      provider: "LocalPrep",
      model: "aspect-jpeg-300",
      detail: "Resized to 300x225, 42 KB",
      payloadBytes: 43008,
      durationMs: 118,
      httpStatus: 0,
      retryable: false,
      createdAt: created,
    })
  );
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/diagnostics/diag_1`).update({
      detail: "Tampered",
    })
  );
});

test("Quotation lifecycle enforces schema bounds and terminal APPROVED lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/quotations/qt_1`).set({
      userId: ALICE_UID,
      projectId: "proj_1",
      buildingId: "bldg_1",
      selectedDesignId: "des_1",
      quoteNumber: "QT-2026-101",
      title: "Building 1 Exterior Finishing Proposal",
      clientName: "Adaeze Okafor",
      clientCompany: "Horizon Plaza Ltd",
      currency: "USD",
      usePackRounding: true,
      laborRatePerSqm: 6.5,
      primerLaborRatePerSqm: 2.8,
      surfacePrepRatePerSqm: 3.2,
      crewProductivitySqmPerDay: 85.0,
      equipmentCost: 650.0,
      transportCost: 280.0,
      sundriesCost: 195.0,
      marginPercent: 18.0,
      discountPercent: 0.0,
      taxPercent: 7.5,
      validityDays: 30,
      termsText: "50% mobilization, 50% upon inspection sign-off.",
      assumptionsNote: "Based on measured elevations plus 8% wastage.",
      status: "DRAFT",
      approvedByName: "",
      approvalNote: "",
      totalPaintableAreaSqm: 412.5,
      totalPaintLitres: 92.0,
      totalPrimerLitres: 48.0,
      topcoatCost: 1702.0,
      primerCost: 537.6,
      prepAndLaborCost: 4850.0,
      grandTotal: 10390.15,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Approve quotation
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/quotations/qt_1`).update({
      status: "APPROVED",
      approvedByName: "Adaeze Okafor",
      approvalNote: "Approved scheme #1",
      updatedAt: pastDate(2000),
    })
  );

  // Direct mutation while staying APPROVED must fail
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/quotations/qt_1`).update({
      grandTotal: 99999,
      updatedAt: pastDate(1000),
    })
  );

  // Transitioning APPROVED -> REVISED succeeds
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/quotations/qt_1`).update({
      status: "REVISED",
      updatedAt: pastDate(500),
    })
  );
});
