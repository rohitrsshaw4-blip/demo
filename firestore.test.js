const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");
const ts = () => new Date(Date.now() - 1000);

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ORG_ID = "super_service_kolkata";
const SUPER_ADMIN_EMAIL = "superservice.kolkata@gmail.com";
const STAFF_EMAIL = "bob@superservice.in";
const ADMIN_UID = "admin_super_service_123";
const STAFF_UID = "staff_bob_456";
const OUTSIDER_UID = "outsider_eve_789";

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

function adminContext() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: SUPER_ADMIN_EMAIL,
    email_verified: true,
  });
}

function staffContext(email = STAFF_EMAIL, uid = STAFF_UID) {
  return testEnv.authenticatedContext(uid, {
    email,
    email_verified: true,
  });
}

function validOrgPayload(ownerUid = ADMIN_UID) {
  return {
    ownerUid,
    memberUids: [ORG_ID, ownerUid],
    companyName: "Super Service",
    tagline: "Debt and Facility Management",
    registeredOffice: "2/H/26, Bipra Das Street, Kolkata-700009",
    gstin: "19GOAPS4314R1Z7",
    phone: "6290242480",
    email: SUPER_ADMIN_EMAIL,
    createdAt: ts(),
    updatedAt: ts(),
  };
}

function validEnrollmentPayload(email = STAFF_EMAIL, overrides = {}) {
  return {
    ownerUid: ORG_ID,
    memberUids: [ORG_ID],
    staffId: "staff_bob_1",
    email,
    name: "Bob Field",
    phone: "9830011223",
    role: "Field Officer",
    zone: "North Kolkata",
    isActive: true,
    permStaff: false,
    permAttendance: true,
    permClients: true,
    permBookings: false,
    permDebts: true,
    permTasks: true,
    permBilling: false,
    permSettings: false,
    createdAt: ts(),
    updatedAt: ts(),
    ...overrides,
  };
}

test("Unauthenticated user: cannot read or write organizations, enrollments, staff, or users", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("organizations").doc(ORG_ID).get());
  await assertFails(unauthDb.collection("organizations").doc(ORG_ID).collection("enrollments").doc(STAFF_EMAIL).get());
  await assertFails(unauthDb.collection("organizations").doc(ORG_ID).collection("staff").get());
  await assertFails(unauthDb.collection("users").doc(ADMIN_UID).get());
});

test("Admin restriction: non-admin emails cannot create org, write enrollments, enroll staff, or set admin session", async () => {
  const otherAdminDb = testEnv.authenticatedContext(OUTSIDER_UID, {
    email: "other.admin@gmail.com",
    email_verified: true,
  }).firestore();

  await assertFails(otherAdminDb.collection("organizations").doc(ORG_ID).set(validOrgPayload(OUTSIDER_UID)));
  await assertFails(otherAdminDb.collection("organizations").doc("rogue_org").set({
    ...validOrgPayload(OUTSIDER_UID),
    memberUids: ["rogue_org", OUTSIDER_UID],
  }));
  await assertFails(
    otherAdminDb.collection("organizations").doc(ORG_ID).collection("enrollments").doc(STAFF_EMAIL).set(validEnrollmentPayload())
  );
  await assertFails(
    otherAdminDb.collection("organizations").doc(ORG_ID).collection("staff").doc("staff_1").set({
      ownerUid: ORG_ID,
      memberUids: [ORG_ID],
      name: "Rogue Staff",
      phone: "9830011223",
      email: STAFF_EMAIL,
      role: "Field Officer",
      zone: "Central",
      isActive: true,
      permStaff: false,
      permAttendance: true,
      permClients: true,
      permBookings: true,
      permDebts: true,
      permTasks: true,
      permBilling: false,
      permSettings: false,
      createdAt: ts(),
      updatedAt: ts(),
    })
  );
  await assertFails(
    otherAdminDb.collection("users").doc(OUTSIDER_UID).set({
      userId: OUTSIDER_UID,
      email: "other.admin@gmail.com",
      displayName: "Eve",
      activeOrgId: ORG_ID,
      portalMode: "admin",
      createdAt: ts(),
      updatedAt: ts(),
    })
  );
});

test("Super Admin (superservice.kolkata@gmail.com): creates canonical org, enrolls staff, and queries subcollections", async () => {
  const adminDb = adminContext().firestore();
  const orgRef = adminDb.collection("organizations").doc(ORG_ID);

  await assertSucceeds(orgRef.set(validOrgPayload(ADMIN_UID)));
  await assertSucceeds(
    orgRef.collection("staff").doc("staff_bob_1").set({
      ownerUid: ORG_ID,
      memberUids: [ORG_ID],
      name: "Bob Field",
      phone: "9830011223",
      email: STAFF_EMAIL,
      role: "Field Officer",
      zone: "North Kolkata",
      isActive: true,
      permStaff: false,
      permAttendance: true,
      permClients: true,
      permBookings: false,
      permDebts: true,
      permTasks: true,
      permBilling: false,
      permSettings: false,
      createdAt: ts(),
      updatedAt: ts(),
    })
  );
  await assertSucceeds(orgRef.collection("enrollments").doc(STAFF_EMAIL).set(validEnrollmentPayload()));
  await assertSucceeds(orgRef.collection("staff").where("ownerUid", "==", ORG_ID).get());
});

test("Non-enrolled user: cannot read org data or self-register as staff member", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("organizations").doc(ORG_ID).set(validOrgPayload(ADMIN_UID));
    await db.collection("organizations").doc(ORG_ID).collection("debts").doc("debt_1").set({
      ownerUid: ORG_ID,
      memberUids: [ORG_ID],
      caseCode: "DBT-101",
      debtorName: "Ramesh Kumar",
      debtorPhone: "9831000001",
      clientCreditorName: "Metro Finance",
      principalAmount: 50000,
      recoveredAmount: 10000,
      dueDateKey: "2026-11-30",
      priority: "high",
      status: "in_follow_up",
      createdAt: new Date(),
      updatedAt: new Date(),
    });
  });

  const outsiderDb = staffContext("unenrolled@example.com", OUTSIDER_UID).firestore();
  await assertFails(outsiderDb.collection("organizations").doc(ORG_ID).get());
  await assertFails(outsiderDb.collection("organizations").doc(ORG_ID).collection("debts").doc("debt_1").get());
  await assertFails(outsiderDb.collection("organizations").doc(ORG_ID).collection("debts").where("ownerUid", "==", ORG_ID).get());
  await assertFails(
    outsiderDb.collection("organizations").doc(ORG_ID).collection("members").doc(OUTSIDER_UID).set({
      ownerUid: ORG_ID,
      memberUids: [ORG_ID, OUTSIDER_UID],
      memberUid: OUTSIDER_UID,
      email: "unenrolled@example.com",
      displayName: "Eve",
      role: "staff",
      permStaff: false,
      permAttendance: true,
      permClients: true,
      permBookings: true,
      permDebts: true,
      permTasks: true,
      permBilling: false,
      permSettings: false,
      createdAt: ts(),
      updatedAt: ts(),
    })
  );
});

test("Enrolled active staff: can claim staff member doc, read org records, log own attendance, and cannot escalate or access restricted modules", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("organizations").doc(ORG_ID).set(validOrgPayload(ADMIN_UID));
    await db.collection("organizations").doc(ORG_ID).collection("enrollments").doc(STAFF_EMAIL).set(
      validEnrollmentPayload(STAFF_EMAIL, {
        permBilling: false,
        permAttendance: true,
      })
    );
  });

  const staffDb = staffContext(STAFF_EMAIL, STAFF_UID).firestore();
  const orgRef = staffDb.collection("organizations").doc(ORG_ID);

  // Can read own enrollment
  await assertSucceeds(orgRef.collection("enrollments").doc(STAFF_EMAIL).get());
  // Cannot read someone else's enrollment
  await assertFails(orgRef.collection("enrollments").doc("other@superservice.in").get());

  // Can claim own member doc matching enrollment permissions and role 'staff'
  await assertSucceeds(
    orgRef.collection("members").doc(STAFF_UID).set({
      ownerUid: ORG_ID,
      memberUids: [ORG_ID, STAFF_UID],
      memberUid: STAFF_UID,
      email: STAFF_EMAIL,
      displayName: "Bob Field",
      role: "staff",
      permStaff: false,
      permAttendance: true,
      permClients: true,
      permBookings: false,
      permDebts: true,
      permTasks: true,
      permBilling: false,
      permSettings: false,
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Cannot escalate own role to admin or inflate permissions beyond enrollment
  await assertFails(
    orgRef.collection("members").doc(STAFF_UID).update({
      role: "admin",
      permBilling: true,
      updatedAt: ts(),
    })
  );

  // Can log own GPS attendance
  await assertSucceeds(
    orgRef.collection("attendance").doc("att_1").set({
      ownerUid: ORG_ID,
      memberUids: [ORG_ID, STAFF_UID],
      staffId: STAFF_UID,
      staffName: "Bob Field",
      staffUid: STAFF_UID,
      dateKey: "2026-11-12",
      monthKey: "2026-11",
      checkInTimeMs: 1794500000000,
      latitude: 22.5867,
      longitude: 88.3687,
      locationAccuracyMeters: 12.5,
      addressLabel: "Bipra Das Street, Kolkata",
      status: "present",
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Blocked from creating invoice without permBilling
  await assertFails(
    orgRef.collection("invoices").doc("inv_1").set({
      ownerUid: ORG_ID,
      memberUids: [ORG_ID, STAFF_UID],
      invoiceNumber: "SS-INV-001",
      clientName: "Apex Mall",
      description: "Monthly Facility Services",
      subtotalAmount: 10000,
      gstPercent: 18,
      totalAmount: 11800,
      paidAmount: 0,
      dueDateKey: "2026-11-30",
      status: "sent",
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Blocked from creating/enrolling another staff member
  await assertFails(
    orgRef.collection("enrollments").doc("friend@superservice.in").set(
      validEnrollmentPayload("friend@superservice.in")
    )
  );
});

test("Paused / inactive staff enrollment: immediately blocked from org reads and writes", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("organizations").doc(ORG_ID).set(validOrgPayload(ADMIN_UID));
    await db.collection("organizations").doc(ORG_ID).collection("enrollments").doc(STAFF_EMAIL).set(
      validEnrollmentPayload(STAFF_EMAIL, { isActive: false })
    );
  });

  const staffDb = staffContext(STAFF_EMAIL, STAFF_UID).firestore();
  const orgRef = staffDb.collection("organizations").doc(ORG_ID);

  // Can inspect own enrollment to discover paused state
  await assertSucceeds(orgRef.collection("enrollments").doc(STAFF_EMAIL).get());
  // Blocked from reading org or logging attendance while inactive
  await assertFails(orgRef.get());
  await assertFails(orgRef.collection("staff").where("ownerUid", "==", ORG_ID).get());
  await assertFails(
    orgRef.collection("attendance").doc("att_paused").set({
      ownerUid: ORG_ID,
      memberUids: [ORG_ID, STAFF_UID],
      staffId: STAFF_UID,
      staffName: "Bob Field",
      staffUid: STAFF_UID,
      dateKey: "2026-11-12",
      monthKey: "2026-11",
      checkInTimeMs: 1794500000000,
      latitude: 22.5867,
      longitude: 88.3687,
      locationAccuracyMeters: 12.5,
      addressLabel: "Bipra Das Street, Kolkata",
      status: "present",
      createdAt: ts(),
      updatedAt: ts(),
    })
  );
});

test("Shadow fields: ghost fields rejected on staff creation by Super Admin", async () => {
  const adminDb = adminContext().firestore();
  await assertFails(
    adminDb.collection("organizations").doc(ORG_ID).collection("staff").doc("staff_ghost").set({
      ownerUid: ORG_ID,
      memberUids: [ORG_ID],
      name: "Ghost User",
      phone: "9830011223",
      email: "ghost@superservice.in",
      role: "Field Officer",
      zone: "Central",
      isActive: true,
      permStaff: false,
      permAttendance: true,
      permClients: false,
      permBookings: false,
      permDebts: false,
      permTasks: true,
      permBilling: false,
      permSettings: false,
      isVerifiedGhost: true,
      createdAt: ts(),
      updatedAt: ts(),
    })
  );
});

test("Staff self-enrollment: non-admin staff submits pending request, cannot self-approve or approve others; Super Admin reviews and approves", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("organizations").doc(ORG_ID).set(validOrgPayload(ADMIN_UID));
  });

  const staffDb = staffContext(STAFF_EMAIL, STAFF_UID).firestore();
  const otherDb = staffContext("other.staff@superservice.in", OUTSIDER_UID).firestore();
  const adminDb = adminContext().firestore();

  const staffReqRef = staffDb.collection("organizations").doc(ORG_ID).collection("enrollmentRequests").doc(STAFF_EMAIL);

  // Staff cannot submit with status 'approved' or 'rejected'
  await assertFails(
    staffReqRef.set({
      ownerUid: ORG_ID,
      memberUids: [ORG_ID, STAFF_UID],
      requesterUid: STAFF_UID,
      email: STAFF_EMAIL,
      name: "Bob Field",
      phone: "9830011223",
      requestedRole: "Field Officer",
      zone: "North Kolkata",
      notes: "Self-approved hack",
      status: "approved",
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Staff cannot submit for another email
  await assertFails(
    staffDb.collection("organizations").doc(ORG_ID).collection("enrollmentRequests").doc("someone@superservice.in").set({
      ownerUid: ORG_ID,
      memberUids: [ORG_ID, STAFF_UID],
      requesterUid: STAFF_UID,
      email: "someone@superservice.in",
      name: "Fake User",
      phone: "9830011223",
      requestedRole: "Field Officer",
      zone: "North Kolkata",
      notes: "",
      status: "pending",
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Staff submits valid pending self-enrollment request
  await assertSucceeds(
    staffReqRef.set({
      ownerUid: ORG_ID,
      memberUids: [ORG_ID, STAFF_UID],
      requesterUid: STAFF_UID,
      email: STAFF_EMAIL,
      name: "Bob Field",
      phone: "9830011223",
      requestedRole: "Field Officer",
      zone: "North Kolkata",
      notes: "Assigned to Salt Lake sector",
      status: "pending",
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Staff can read own request and update own request while keeping status pending
  await assertSucceeds(staffReqRef.get());
  await assertSucceeds(
    staffReqRef.update({
      zone: "Salt Lake Sector V",
      status: "pending",
      updatedAt: ts(),
    })
  );

  // Staff cannot self-update status to approved
  await assertFails(
    staffReqRef.update({
      status: "approved",
      updatedAt: ts(),
    })
  );

  // Another non-admin user cannot read or approve Bob's request or list all requests
  await assertFails(
    otherDb.collection("organizations").doc(ORG_ID).collection("enrollmentRequests").doc(STAFF_EMAIL).get()
  );
  await assertFails(
    otherDb.collection("organizations").doc(ORG_ID).collection("enrollmentRequests").where("ownerUid", "==", ORG_ID).get()
  );
  await assertFails(
    otherDb.collection("organizations").doc(ORG_ID).collection("enrollmentRequests").doc(STAFF_EMAIL).update({
      status: "approved",
      updatedAt: ts(),
    })
  );

  // Super Admin can list all requests and approve Bob's request
  await assertSucceeds(
    adminDb.collection("organizations").doc(ORG_ID).collection("enrollmentRequests").where("ownerUid", "==", ORG_ID).get()
  );
  await assertSucceeds(
    adminDb.collection("organizations").doc(ORG_ID).collection("enrollmentRequests").doc(STAFF_EMAIL).update({
      status: "approved",
      updatedAt: ts(),
    })
  );
});

test("Guest portal: verified guest creates & reads own booking, service request, and complaint, cancels pending booking, and is isolated from other users and internal org data", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("organizations").doc(ORG_ID).set(validOrgPayload(ADMIN_UID));
  });

  const GUEST_UID = "guest_rahul_101";
  const GUEST_EMAIL = "rahul.client@example.com";
  const guestDb = staffContext(GUEST_EMAIL, GUEST_UID).firestore();
  const otherGuestDb = staffContext("other.guest@example.com", OUTSIDER_UID).firestore();
  const adminDb = adminContext().firestore();

  const orgRef = guestDb.collection("organizations").doc(ORG_ID);
  const otherOrgRef = otherGuestDb.collection("organizations").doc(ORG_ID);
  const adminOrgRef = adminDb.collection("organizations").doc(ORG_ID);

  // Guest can create session with portalMode 'guest'
  await assertSucceeds(
    guestDb.collection("users").doc(GUEST_UID).set({
      userId: GUEST_UID,
      email: GUEST_EMAIL,
      displayName: "Rahul Client",
      activeOrgId: ORG_ID,
      portalMode: "guest",
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Guest cannot read internal staff or debts
  await assertFails(orgRef.collection("staff").where("ownerUid", "==", ORG_ID).get());
  await assertFails(orgRef.collection("debts").where("ownerUid", "==", ORG_ID).get());

  // Guest can create a pending service booking for self
  await assertSucceeds(
    orgRef.collection("bookings").doc("gb_1").set({
      ownerUid: ORG_ID,
      memberUids: [ORG_ID, GUEST_UID],
      requesterUid: GUEST_UID,
      requesterEmail: GUEST_EMAIL,
      clientName: "Rahul Client",
      clientPhone: "9830099112",
      serviceType: "Facility Deep Cleaning",
      scheduledDateKey: "2026-11-18",
      timeSlot: "10:00 AM",
      location: "Salt Lake Sector V",
      assignedStaffId: "",
      assignedStaffName: "",
      estimatedAmount: 0,
      status: "pending",
      notes: "2nd floor conference room",
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Guest cannot create pre-confirmed booking
  await assertFails(
    orgRef.collection("bookings").doc("gb_hack").set({
      ownerUid: ORG_ID,
      memberUids: [ORG_ID, GUEST_UID],
      requesterUid: GUEST_UID,
      requesterEmail: GUEST_EMAIL,
      clientName: "Rahul Client",
      clientPhone: "9830099112",
      serviceType: "Facility Deep Cleaning",
      scheduledDateKey: "2026-11-18",
      timeSlot: "10:00 AM",
      location: "Salt Lake Sector V",
      assignedStaffId: "",
      assignedStaffName: "",
      estimatedAmount: 0,
      status: "confirmed",
      notes: "",
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Guest can raise an open service request
  await assertSucceeds(
    orgRef.collection("serviceRequests").doc("gsr_1").set({
      ownerUid: ORG_ID,
      memberUids: [ORG_ID, GUEST_UID],
      requesterUid: GUEST_UID,
      requesterEmail: GUEST_EMAIL,
      requestCode: "SR-1001",
      clientName: "Rahul Client",
      clientPhone: "9830099112",
      category: "facility_maintenance",
      title: "AC Duct Inspection",
      description: "Floor 3 airflow check required",
      priority: "high",
      status: "open",
      assignedStaffId: "",
      assignedStaffName: "",
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Guest can lodge an open service work complaint
  await assertSucceeds(
    orgRef.collection("serviceComplaints").doc("gcmp_1").set({
      ownerUid: ORG_ID,
      memberUids: [ORG_ID, GUEST_UID],
      complaintCode: "CMP-2001",
      requesterUid: GUEST_UID,
      requesterEmail: GUEST_EMAIL,
      clientName: "Rahul Client",
      clientPhone: "9830099112",
      location: "Salt Lake Sector V",
      relatedReference: "SR-1001",
      category: "work_quality",
      severity: "high",
      subject: "Lobby cleaning incomplete",
      description: "Glass facade was left uncleaned during morning shift.",
      status: "open",
      assignedStaffId: "",
      assignedStaffName: "",
      resolutionNote: "",
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Guest can list ONLY own bookings/requests/complaints via requesterUid filter
  await assertSucceeds(orgRef.collection("bookings").where("requesterUid", "==", GUEST_UID).get());
  await assertSucceeds(orgRef.collection("serviceRequests").where("requesterUid", "==", GUEST_UID).get());
  await assertSucceeds(orgRef.collection("serviceComplaints").where("requesterUid", "==", GUEST_UID).get());

  // Guest CANNOT list all org bookings/requests/complaints without requesterUid scope
  await assertFails(orgRef.collection("bookings").where("ownerUid", "==", ORG_ID).get());
  await assertFails(orgRef.collection("serviceRequests").where("ownerUid", "==", ORG_ID).get());
  await assertFails(orgRef.collection("serviceComplaints").where("ownerUid", "==", ORG_ID).get());

  // Other guest CANNOT read Rahul's booking, request, or complaint
  await assertFails(otherOrgRef.collection("bookings").doc("gb_1").get());
  await assertFails(otherOrgRef.collection("serviceRequests").doc("gsr_1").get());
  await assertFails(otherOrgRef.collection("serviceComplaints").doc("gcmp_1").get());

  // Guest can cancel own pending booking, but cannot self-resolve complaint
  await assertSucceeds(
    orgRef.collection("bookings").doc("gb_1").update({
      status: "cancelled",
      updatedAt: ts(),
    })
  );
  await assertFails(
    orgRef.collection("serviceComplaints").doc("gcmp_1").update({
      status: "resolved",
      resolutionNote: "Self resolved",
      updatedAt: ts(),
    })
  );

  // Super Admin can list complaints and resolve Rahul's complaint
  await assertSucceeds(adminOrgRef.collection("serviceComplaints").where("ownerUid", "==", ORG_ID).get());
  await assertSucceeds(
    adminOrgRef.collection("serviceComplaints").doc("gcmp_1").update({
      status: "resolved",
      resolutionNote: "Re-cleaning team dispatched and completed inspection.",
      updatedAt: ts(),
    })
  );
});

test("Attendance & data isolation: staff marks own attendance & checks out only, cannot self-approve/edit status or read other staff/billing; Super Admin reviews, edits, and deletes", async () => {
  const OTHER_STAFF_EMAIL = "alice@superservice.in";
  const OTHER_STAFF_UID = "staff_alice_999";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const orgRef = db.collection("organizations").doc(ORG_ID);
    await orgRef.set(validOrgPayload(ADMIN_UID));
    await orgRef.collection("enrollments").doc(STAFF_EMAIL).set(
      validEnrollmentPayload(STAFF_EMAIL, { permAttendance: true, permBilling: false })
    );
    await orgRef.collection("enrollments").doc(OTHER_STAFF_EMAIL).set(
      validEnrollmentPayload(OTHER_STAFF_EMAIL, { staffId: "staff_alice_1", name: "Alice Supervisor", permAttendance: true, permBilling: false })
    );
    await orgRef.collection("staff").doc("staff_bob_1").set({
      ownerUid: ORG_ID,
      memberUids: [ORG_ID, STAFF_UID],
      name: "Bob Field",
      phone: "9830011223",
      email: STAFF_EMAIL,
      role: "Field Officer",
      zone: "North Kolkata",
      isActive: true,
      linkedUid: STAFF_UID,
      permStaff: false,
      permAttendance: true,
      permClients: true,
      permBookings: false,
      permDebts: true,
      permTasks: true,
      permBilling: false,
      permSettings: false,
      createdAt: ts(),
      updatedAt: ts(),
    });
    await orgRef.collection("staff").doc("staff_alice_1").set({
      ownerUid: ORG_ID,
      memberUids: [ORG_ID, OTHER_STAFF_UID],
      name: "Alice Supervisor",
      phone: "9830055667",
      email: OTHER_STAFF_EMAIL,
      role: "Facility Supervisor",
      zone: "South Kolkata",
      isActive: true,
      linkedUid: OTHER_STAFF_UID,
      permStaff: false,
      permAttendance: true,
      permClients: true,
      permBookings: false,
      permDebts: false,
      permTasks: true,
      permBilling: false,
      permSettings: false,
      createdAt: ts(),
      updatedAt: ts(),
    });
    await orgRef.collection("attendance").doc("att_alice_1").set({
      ownerUid: ORG_ID,
      memberUids: [ORG_ID, OTHER_STAFF_UID],
      staffId: "staff_alice_1",
      staffName: "Alice Supervisor",
      staffUid: OTHER_STAFF_UID,
      dateKey: "2026-11-12",
      monthKey: "2026-11",
      checkInTimeMs: 1794500000000,
      latitude: 22.57,
      longitude: 88.36,
      locationAccuracyMeters: 10.0,
      addressLabel: "Salt Lake Sector V",
      status: "present",
      reviewStatus: "pending_review",
      createdAt: ts(),
      updatedAt: ts(),
    });
    await orgRef.collection("invoices").doc("inv_secret").set({
      ownerUid: ORG_ID,
      memberUids: [ORG_ID],
      invoiceNumber: "SS-INV-900",
      clientName: "Bengal Towers",
      description: "Confidential invoice",
      subtotalAmount: 20000,
      gstPercent: 18,
      totalAmount: 23600,
      paidAmount: 0,
      dueDateKey: "2026-11-30",
      status: "sent",
      createdAt: ts(),
      updatedAt: ts(),
    });
  });

  const bobDb = staffContext(STAFF_EMAIL, STAFF_UID).firestore();
  const bobOrg = bobDb.collection("organizations").doc(ORG_ID);
  const adminOrg = adminContext().firestore().collection("organizations").doc(ORG_ID);

  // Bob can query ONLY his own staff profile & attendance; blocked from full lists or Alice's records
  await assertSucceeds(bobOrg.collection("staff").where("email", "==", STAFF_EMAIL).get());
  await assertFails(bobOrg.collection("staff").where("ownerUid", "==", ORG_ID).get());
  await assertFails(bobOrg.collection("staff").doc("staff_alice_1").get());

  await assertSucceeds(bobOrg.collection("attendance").where("staffUid", "==", STAFF_UID).get());
  await assertFails(bobOrg.collection("attendance").where("ownerUid", "==", ORG_ID).get());
  await assertFails(bobOrg.collection("attendance").doc("att_alice_1").get());

  // Bob blocked from listing/getting confidential billing records (permBilling == false)
  await assertFails(bobOrg.collection("invoices").where("ownerUid", "==", ORG_ID).get());
  await assertFails(bobOrg.collection("invoices").doc("inv_secret").get());

  // Bob cannot submit attendance already marked 'approved'
  await assertFails(
    bobOrg.collection("attendance").doc("att_bob_hack").set({
      ownerUid: ORG_ID,
      memberUids: [ORG_ID, STAFF_UID],
      staffId: "staff_bob_1",
      staffName: "Bob Field",
      staffUid: STAFF_UID,
      dateKey: "2026-11-12",
      monthKey: "2026-11",
      checkInTimeMs: 1794500000000,
      latitude: 22.5867,
      longitude: 88.3687,
      locationAccuracyMeters: 12.0,
      addressLabel: "Bipra Das Street",
      status: "present",
      reviewStatus: "approved",
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Bob marks own GPS attendance with reviewStatus 'pending_review'
  await assertSucceeds(
    bobOrg.collection("attendance").doc("att_bob_1").set({
      ownerUid: ORG_ID,
      memberUids: [ORG_ID, STAFF_UID],
      staffId: "staff_bob_1",
      staffName: "Bob Field",
      staffUid: STAFF_UID,
      dateKey: "2026-11-12",
      monthKey: "2026-11",
      checkInTimeMs: 1794500000000,
      latitude: 22.5867,
      longitude: 88.3687,
      locationAccuracyMeters: 12.0,
      addressLabel: "Bipra Das Street",
      status: "present",
      notes: "Morning shift start",
      reviewStatus: "pending_review",
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Bob checks out own attendance entry (checkOutTimeMs, notes, updatedAt only)
  await assertSucceeds(
    bobOrg.collection("attendance").doc("att_bob_1").update({
      checkOutTimeMs: 1794528800000,
      notes: "Completed client visit",
      updatedAt: ts(),
    })
  );

  // Bob CANNOT edit own status, checkInTimeMs, reviewStatus, or adminRemarks
  await assertFails(
    bobOrg.collection("attendance").doc("att_bob_1").update({
      status: "field_visit",
      reviewStatus: "approved",
      adminRemarks: "Self approved",
      updatedAt: ts(),
    })
  );

  // Super Admin lists all attendance, reviews & edits Bob's entry, and can delete entries
  await assertSucceeds(adminOrg.collection("attendance").where("ownerUid", "==", ORG_ID).get());
  await assertSucceeds(
    adminOrg.collection("attendance").doc("att_bob_1").update({
      status: "late",
      checkInTimeMs: 1794501800000,
      addressLabel: "Bipra Das Street (Verified)",
      reviewStatus: "edited",
      reviewedBy: SUPER_ADMIN_EMAIL,
      reviewedAtMs: 1794530000000,
      adminRemarks: "Corrected arrival to 10:10 after site supervisor call",
      updatedAt: ts(),
    })
  );
  await assertSucceeds(adminOrg.collection("attendance").doc("att_alice_1").delete());
});



