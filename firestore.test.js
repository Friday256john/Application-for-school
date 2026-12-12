const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_principal_123";
const BOB_UID = "bob_other_456";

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

test("Unauthenticated user cannot read or write any school collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/attendance`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/fees`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/requirements`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/staff`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/parents`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/school_profile`).get());
  await assertFails(
    unauthDb.collection(`users/${ALICE_UID}/attendance`).doc("att_1").set({
      userId: ALICE_UID,
      studentName: "Maya Lin",
      grade: "Grade 5A",
      date: "2026-12-12",
      status: "PRESENT",
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Attendance: owner create, partial update, list, and cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/attendance`).doc("att_1").set({
      userId: ALICE_UID,
      studentName: "Maya Lin",
      grade: "Grade 5A",
      date: "2026-12-12",
      status: "PRESENT",
      notes: "On time",
      photoData: "base64_stub_student",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/attendance`).get());

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/attendance`).doc("att_1").update({
      status: "LATE",
      notes: "Arrived 10 mins after bell",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject future timestamp, extra @DocumentId 'id', invalid status, cross-user read/write
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/attendance`).doc("att_2").set({
      id: "att_2",
      userId: ALICE_UID,
      studentName: "Liam Patel",
      grade: "Grade 5A",
      date: "2026-12-12",
      status: "PRESENT",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/attendance`).doc("att_1").update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/attendance`).doc("att_1").update({
      status: "INVALID_STATUS",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobDb.collection(`users/${ALICE_UID}/attendance`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/attendance`).doc("att_1").delete());
});

test("Fees: owner create, partial payment update, and bound enforcement", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/fees`).doc("fee_1").set({
      userId: ALICE_UID,
      studentName: "Noah Kim",
      grade: "Grade 7B",
      category: "TUITION",
      totalAmount: 1200.0,
      paidAmount: 600.0,
      dueDate: "2026-12-20",
      status: "PARTIAL",
      receiptNo: "RCP-2026-01",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/fees`).doc("fee_1").update({
      paidAmount: 1200.0,
      status: "PAID",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Overpaying beyond totalAmount must fail
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/fees`).doc("fee_1").update({
      paidAmount: 1500.0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Requirements, Staff, Parents, and SchoolProfile CRUD and isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  // Requirement
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/requirements`).doc("req_1").set({
      userId: ALICE_UID,
      title: "Science Lab Microscopes",
      category: "LAB_SUPPLIES",
      targetGrade: "Grade 8",
      quantityNeeded: 12,
      quantityFulfilled: 8,
      priority: "HIGH",
      status: "IN_PROGRESS",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Staff
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/staff`).doc("staff_1").set({
      userId: ALICE_UID,
      fullName: "Dr. Elena Vance",
      employeeId: "EMP-104",
      department: "Sciences",
      role: "Senior Physics Teacher",
      qualification: "Ph.D. Applied Physics",
      email: "e.vance@oakridge.edu",
      phone: "+1 555 210 8812",
      room: "Lab 204",
      status: "ACTIVE",
      joinedYear: 2018,
      photoData: "base64_staff_photo",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Parents (with parent + child photos)
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/parents`).doc("parent_1").set({
      userId: ALICE_UID,
      parentName: "Grace Okafor",
      studentName: "Daniel Okafor",
      grade: "Grade 6A",
      relationship: "MOTHER",
      phone: "+1 555 480 9921",
      email: "grace.okafor@example.com",
      address: "42 Maplewood Terrace",
      preferredChannel: "PHONE",
      photoData: "base64_parent_photo",
      childPhotoData: "base64_child_photo",
      createdAt: past,
      updatedAt: past,
    })
  );

  // SchoolProfile (location, mission, history, campus photos)
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/school_profile`).doc("main").set({
      userId: ALICE_UID,
      schoolName: "Oakridge Heritage Academy",
      motto: "Curiosity, Character, Community",
      address: "740 Evergreen Scholars Way",
      cityRegion: "Brookfield, MA 01506",
      latitude: 42.2145,
      longitude: -72.1042,
      phone: "+1 555 301 4400",
      email: "office@oakridgeheritage.edu",
      website: "https://oakridgeheritage.edu",
      foundedYear: 1968,
      principalName: "Dr. Arthur Pendelton",
      mission: "Cultivating analytical thinkers and compassionate citizens.",
      vision: "Every student empowered to lead with integrity.",
      historySummary: "Founded in 1968 as a neighborhood grammar school, Oakridge expanded into a K-12 campus.",
      milestones: [
        "1968|Campus Founded|Opened with 4 classrooms and 60 students.",
        "1995|STEM Wing|Dedicated the new science and mathematics pavilion."
      ],
      campusPhotoData: "base64_campus_cover",
      galleryPhotos: ["base64_gallery_1", "base64_gallery_2"],
      createdAt: past,
      updatedAt: past,
    })
  );

  // Cross-user isolation check on SchoolProfile & Staff & Parents
  await assertFails(bobDb.collection(`users/${ALICE_UID}/school_profile`).doc("main").get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/staff`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/parents`).get());
});
