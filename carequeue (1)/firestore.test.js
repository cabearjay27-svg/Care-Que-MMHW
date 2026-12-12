const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const PATIENT_ALICE = "patient_alice_123";
const PATIENT_BOB = "patient_bob_456";
const ADMIN_CARLA = "admin_carla_789";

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

async function seedAdminCarla() {
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("admins").doc(ADMIN_CARLA).set({
      userId: ADMIN_CARLA,
      staffName: "Nurse Carla Reyes",
      companyId: "EMP-2026-01",
      role: "ADMIN",
      createdAt: now,
      updatedAt: now,
    });
  });
}

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("patients").doc(PATIENT_ALICE).get());
  await assertFails(unauthDb.collection("queues").where("userId", "==", PATIENT_ALICE).get());
  await assertFails(unauthDb.collection("service_queues").get());
  await assertFails(unauthDb.collection("duty_logs").get());
  await assertFails(unauthDb.collection("system_settings").doc("config").get());
});

test("Patient account: owner can create PWD profile as PENDING, cannot self-verify or read Bob's profile", async () => {
  const aliceDb = testEnv.authenticatedContext(PATIENT_ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(PATIENT_BOB).firestore();
  const now = new Date(Date.now() - 2000);

  // Valid PWD create payload (no @DocumentId id field, optional null fields omitted)
  await assertSucceeds(
    aliceDb.collection("patients").doc(PATIENT_ALICE).set({
      userId: PATIENT_ALICE,
      fullName: "Alice Santos",
      patientType: "PWD",
      idNumber: "PWD-2026-001234",
      idPhotoName: "pwd_id.jpg",
      verificationStatus: "PENDING",
      accountActive: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Cannot self-verify as VERIFIED on create
  await assertFails(
    bobDb.collection("patients").doc(PATIENT_BOB).set({
      userId: PATIENT_BOB,
      fullName: "Bob Cruz",
      patientType: "SENIOR_CITIZEN",
      idNumber: "SC-2026-999111",
      verificationStatus: "VERIFIED",
      accountActive: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Cannot inject @DocumentId `id` or future timestamp
  await assertFails(
    bobDb.collection("patients").doc(PATIENT_BOB).set({
      id: PATIENT_BOB,
      userId: PATIENT_BOB,
      fullName: "Bob Cruz",
      patientType: "NORMAL",
      verificationStatus: "NOT_REQUIRED",
      accountActive: true,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: now,
    })
  );

  // Cross-user PII isolation: Bob cannot read Alice's patient record
  await assertFails(bobDb.collection("patients").doc(PATIENT_ALICE).get());
  // Owner can read own profile
  await assertSucceeds(aliceDb.collection("patients").doc(PATIENT_ALICE).get());
});

test("Admin staff: can verify PWD/Senior account and view duty logs with immutable loginAt/staffName", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_CARLA).firestore();
  const aliceDb = testEnv.authenticatedContext(PATIENT_ALICE).firestore();
  const now = new Date(Date.now() - 4000);

  // Admin registers via Company ID gate
  await assertSucceeds(
    adminDb.collection("admins").doc(ADMIN_CARLA).set({
      userId: ADMIN_CARLA,
      staffName: "Nurse Carla Reyes",
      companyId: "EMP-2026-01",
      role: "ADMIN",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin creates immutable duty log on login
  await assertSucceeds(
    adminDb.collection("duty_logs").doc("log_001").set({
      adminUid: ADMIN_CARLA,
      staffName: "Nurse Carla Reyes",
      companyId: "EMP-2026-01",
      status: "ON_DUTY",
      loginAt: now,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Patient cannot read duty logs
  await assertFails(aliceDb.collection("duty_logs").get());
  // Admin can read duty logs
  await assertSucceeds(adminDb.collection("duty_logs").get());

  // Attempt to tamper with staffName or loginAt must FAIL
  await assertFails(
    adminDb.collection("duty_logs").doc("log_001").update({
      staffName: "Someone Else",
      status: "COMPLETED",
      logoutAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    adminDb.collection("duty_logs").doc("log_001").update({
      loginAt: new Date(Date.now() - 2000),
      status: "COMPLETED",
      logoutAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Valid admin logout updates ONLY status, logoutAt, updatedAt
  await assertSucceeds(
    adminDb.collection("duty_logs").doc("log_001").update({
      status: "COMPLETED",
      logoutAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Second update after COMPLETED must FAIL
  await assertFails(
    adminDb.collection("duty_logs").doc("log_001").update({
      status: "COMPLETED",
      logoutAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Queue tickets & non-PII service summaries: scoped patient queries succeed, unfiltered fails, admin manages all", async () => {
  await seedAdminCarla();
  const aliceDb = testEnv.authenticatedContext(PATIENT_ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(PATIENT_BOB).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_CARLA).firestore();
  const now = new Date(Date.now() - 3000);

  // Patient creates service_queues summary if missing and increments on ticket creation
  await assertSucceeds(
    aliceDb.collection("service_queues").doc("pharmacy").set({
      serviceId: "pharmacy",
      serviceName: "Pharmacy",
      nowServingNumber: "PH-001",
      nextTicketSeq: 1,
      waitingCount: 1,
      updatedAt: now,
    })
  );

  // Alice creates her queue ticket
  await assertSucceeds(
    aliceDb.collection("queues").doc("ticket_alice_1").set({
      userId: PATIENT_ALICE,
      patientName: "Alice Santos",
      patientType: "PWD",
      serviceId: "pharmacy",
      serviceName: "Pharmacy",
      serviceCategory: "PEAK_MORNING",
      ticketNumber: "PH-001",
      queueOrder: 1,
      priorityLevel: "PRIORITY_PWD_SENIOR",
      status: "WAITING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Scoped patient query succeeds
  await assertSucceeds(
    aliceDb.collection("queues").where("userId", "==", PATIENT_ALICE).get()
  );

  // Unfiltered list query by patient fails (PII protection)
  await assertFails(bobDb.collection("queues").get());
  await assertFails(bobDb.collection("queues").doc("ticket_alice_1").get());

  // Admin can list all queues and edit queueOrder / status / counter
  await assertSucceeds(adminDb.collection("queues").get());
  await assertSucceeds(
    adminDb.collection("queues").doc("ticket_alice_1").update({
      status: "SERVING",
      assignedCounter: "Window 2",
      queueOrder: 0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Once SERVING, Alice cannot cancel via patient branch
  await assertFails(
    aliceDb.collection("queues").doc("ticket_alice_1").update({
      status: "CANCELLED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("System settings: signed-in users can read config, only admins can update config", async () => {
  await seedAdminCarla();
  const aliceDb = testEnv.authenticatedContext(PATIENT_ALICE).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_CARLA).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    adminDb.collection("system_settings").doc("config").set({
      peakHoursLabel: "8:00 AM - 11:00 AM",
      priorityLaneEnabled: true,
      walkInOpen: true,
      maxDailyPerService: 150,
      appointmentGraceMinutes: 15,
      announcementBanner: "Priority lane active for PWD & Senior Citizens.",
      updatedByUid: ADMIN_CARLA,
      updatedAt: now,
    })
  );

  await assertSucceeds(aliceDb.collection("system_settings").doc("config").get());

  // Patient cannot modify system settings
  await assertFails(
    aliceDb.collection("system_settings").doc("config").update({
      walkInOpen: false,
      updatedByUid: PATIENT_ALICE,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Department availability: admin can mark department available/unavailable, PWD and Senior Citizens are also blocked when disabled", async () => {
  await seedAdminCarla();
  const aliceDb = testEnv.authenticatedContext(PATIENT_ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(PATIENT_BOB).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_CARLA).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    adminDb.collection("service_queues").doc("dental_services").set({
      serviceId: "dental_services",
      serviceName: "Dental Services",
      nowServingNumber: "--",
      nextTicketSeq: 0,
      waitingCount: 0,
      departmentAvailable: false,
      updatedAt: now,
    })
  );

  // Patient cannot toggle departmentAvailable
  await assertFails(
    aliceDb.collection("service_queues").doc("dental_services").update({
      departmentAvailable: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // PWD patient cannot increment summary or create ticket while department is disabled
  await assertFails(
    aliceDb.collection("service_queues").doc("dental_services").update({
      nextTicketSeq: 1,
      waitingCount: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("queues").doc("ticket_pwd_blocked").set({
      userId: PATIENT_ALICE,
      patientName: "Alice PWD",
      patientType: "PWD",
      serviceId: "dental_services",
      serviceName: "Dental Services",
      serviceCategory: "APPOINTMENT",
      ticketNumber: "DEN-001",
      queueOrder: 1001,
      priorityLevel: "PRIORITY_PWD_SENIOR",
      status: "WAITING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Senior Citizen patient cannot create ticket while department is disabled
  await assertFails(
    bobDb.collection("queues").doc("ticket_senior_blocked").set({
      userId: PATIENT_BOB,
      patientName: "Bob Senior",
      patientType: "SENIOR_CITIZEN",
      serviceId: "dental_services",
      serviceName: "Dental Services",
      serviceCategory: "APPOINTMENT",
      ticketNumber: "DEN-002",
      queueOrder: 1002,
      priorityLevel: "PRIORITY_PWD_SENIOR",
      status: "WAITING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin can re-enable department, then Senior Citizen can join
  await assertSucceeds(
    adminDb.collection("service_queues").doc("dental_services").update({
      departmentAvailable: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    bobDb.collection("queues").doc("ticket_senior_allowed").set({
      userId: PATIENT_BOB,
      patientName: "Bob Senior",
      patientType: "SENIOR_CITIZEN",
      serviceId: "dental_services",
      serviceName: "Dental Services",
      serviceCategory: "APPOINTMENT",
      ticketNumber: "DEN-001",
      queueOrder: 1001,
      priorityLevel: "PRIORITY_PWD_SENIOR",
      status: "WAITING",
      createdAt: now,
      updatedAt: now,
    })
  );
});


