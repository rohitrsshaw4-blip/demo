import { initializeApp } from "https://www.gstatic.com/firebasejs/11.0.2/firebase-app.js";
import {
  getAuth,
  GoogleAuthProvider,
  onAuthStateChanged,
  signInWithPopup,
  signOut as firebaseSignOut,
  connectAuthEmulator,
} from "https://www.gstatic.com/firebasejs/11.0.2/firebase-auth.js";
import {
  initializeFirestore,
  connectFirestoreEmulator,
  collection,
  doc,
  getDoc,
  getDocs,
  setDoc,
  updateDoc,
  deleteDoc,
  deleteField,
  addDoc,
  onSnapshot,
  query,
  where,
  writeBatch,
  serverTimestamp,
} from "https://www.gstatic.com/firebasejs/11.0.2/firebase-firestore.js";

import {
  SUPER_SERVICE_DEFAULTS,
  FIRESTORE_DATABASE_ID,
  getFirebaseConfig,
  saveFirebaseConfigOverride,
  clearFirebaseConfigOverride,
  isAdminEmail,
} from "./firebase-config.js";

// --- PWA Registration & Windows Desktop Install Prompt ---
let deferredInstallPrompt = null;
if ("serviceWorker" in navigator) {
  navigator.serviceWorker.register("./sw.js").catch(() => {});
}
window.addEventListener("beforeinstallprompt", (e) => {
  e.preventDefault();
  deferredInstallPrompt = e;
  render();
});

// --- Firebase Bootstrap ---
const firebaseApp = initializeApp(getFirebaseConfig());
const auth = getAuth(firebaseApp);
const db = initializeFirestore(firebaseApp, {}, FIRESTORE_DATABASE_ID);

if (new URLSearchParams(window.location.search).get("emulator") === "1") {
  connectAuthEmulator(auth, "http://127.0.0.1:9099", { disableWarnings: true });
  connectFirestoreEmulator(db, "127.0.0.1", 8085);
}

// --- Application State ---
const state = {
  user: undefined, // undefined=booting, null=signedOut, object=signedIn
  authTab: "login", // "login" | "register"
  selectedPortalMode: "staff", // "admin" | "staff" | "guest"
  access: { status: "loading" }, // loading | admin_restricted | staff_not_enrolled | staff_inactive | guest | authorized
  isSuperAdmin: false,
  adminPreviewMode: "admin", // "admin" | "staff"
  activeNav: "dashboard", // dashboard | admin | staff | operations | billing
  staffSubTab: "directory", // directory | attendance | report
  opsSubTab: "debts", // debts | bookings | requests | complaints | tasks
  billingSubTab: "clients", // clients | invoices
  guestSubTab: "bookings", // bookings | requests | complaints
  attendanceFilter: "all",
  staffRoleFilter: "All",
  staffSearch: "",
  monthKey: currentMonthKey(),
  dateKey: currentDateKey(),
  org: null,
  enrollment: null,
  enrollmentRequest: null,
  enrollmentRequests: [],
  staffList: [],
  attendanceList: [],
  clientsList: [],
  clientUpdates: [],
  bookingsList: [],
  serviceRequests: [],
  complaintsList: [],
  debtsList: [],
  tasksList: [],
  invoicesList: [],
  paymentsList: [],
  guestBookings: [],
  guestRequests: [],
  guestComplaints: [],
};

let activeUnsubs = [];
function clearSubscriptions() {
  activeUnsubs.forEach((fn) => {
    try { fn(); } catch {}
  });
  activeUnsubs = [];
}

// --- Helpers ---
function esc(val) {
  return String(val ?? "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

function currentDateKey(ms = Date.now()) {
  const d = new Date(ms);
  const y = d.getFullYear();
  const m = String(d.getMonth() + 1).padStart(2, "0");
  const day = String(d.getDate()).padStart(2, "0");
  return `${y}-${m}-${day}`;
}

function currentMonthKey(ms = Date.now()) {
  return currentDateKey(ms).slice(0, 7);
}

function formatInr(amount) {
  const num = Number(amount || 0);
  return new Intl.NumberFormat("en-IN", {
    style: "currency",
    currency: "INR",
    maximumFractionDigits: num % 1 === 0 ? 0 : 2,
  }).format(num);
}

function formatTimeMs(ms) {
  if (!ms || Number(ms) <= 0) return "--";
  return new Date(Number(ms)).toLocaleString("en-IN", {
    day: "2-digit",
    month: "short",
    hour: "2-digit",
    minute: "2-digit",
  });
}

function formatHhMm(ms) {
  if (!ms || Number(ms) <= 0) return "09:30";
  const d = new Date(Number(ms));
  return `${String(d.getHours()).padStart(2, "0")}:${String(d.getMinutes()).padStart(2, "0")}`;
}

function parseHhMmOnBase(baseMs, hhMm) {
  const parts = String(hhMm || "").trim().split(":");
  if (parts.length !== 2) return baseMs;
  const h = Number(parts[0]);
  const m = Number(parts[1]);
  if (!Number.isInteger(h) || !Number.isInteger(m) || h < 0 || h > 23 || m < 0 || m > 59) {
    return baseMs;
  }
  const d = new Date(baseMs > 0 ? baseMs : Date.now());
  d.setHours(h, m, 0, 0);
  return d.getTime();
}

function toast(msg, isError = false) {
  const root = document.getElementById("toast-root");
  if (!root) return;
  const el = document.createElement("div");
  el.className = `toast${isError ? " error" : ""}`;
  el.textContent = msg;
  root.appendChild(el);
  setTimeout(() => el.remove(), 3800);
}

function effectivePermissions() {
  if (state.isSuperAdmin && state.adminPreviewMode === "admin") {
    return {
      isAdmin: true,
      permStaff: true,
      permAttendance: true,
      permClients: true,
      permBookings: true,
      permDebts: true,
      permTasks: true,
      permBilling: true,
    };
  }
  if (state.isSuperAdmin) {
    return {
      isAdmin: false,
      permStaff: false,
      permAttendance: true,
      permClients: true,
      permBookings: true,
      permDebts: true,
      permTasks: true,
      permBilling: true,
    };
  }
  const e = state.enrollment;
  if (e && e.isActive) {
    return {
      isAdmin: false,
      permStaff: false,
      permAttendance: !!e.permAttendance,
      permClients: !!e.permClients,
      permBookings: !!e.permBookings,
      permDebts: !!e.permDebts,
      permTasks: !!e.permTasks,
      permBilling: !!e.permBilling,
    };
  }
  return {
    isAdmin: false,
    permStaff: false,
    permAttendance: false,
    permClients: false,
    permBookings: false,
    permDebts: false,
    permTasks: false,
    permBilling: false,
  };
}

function pillTone(status) {
  const s = String(status || "").toLowerCase();
  if (["approved", "paid", "settled", "completed", "resolved", "closed", "done", "present", "active"].includes(s)) return "success";
  if (["edited", "admin", "field_visit"].includes(s)) return "brand";
  if (["flagged", "urgent", "critical", "overdue", "legal", "cancelled", "rejected", "on_hold"].includes(s)) return "danger";
  if (["pending_review", "pending", "partial", "in_follow_up", "promise_to_pay", "in_progress", "late", "half_day", "high"].includes(s)) return "warning";
  return "";
}

function reviewLabel(status) {
  switch (status) {
    case "approved": return "Approved";
    case "edited": return "Edited by Admin";
    case "flagged": return "Flagged";
    default: return "Pending Review";
  }
}

// --- Auth & Session Bootstrap ---
onAuthStateChanged(auth, async (user) => {
  clearSubscriptions();
  state.user = user;
  if (!user) {
    state.access = { status: "signed_out" };
    state.isSuperAdmin = false;
    state.enrollment = null;
    state.enrollmentRequest = null;
    render();
    return;
  }

  const emailLower = (user.email || "").trim().toLowerCase();
  state.isSuperAdmin = isAdminEmail(emailLower);
  const effectiveMode =
    state.isSuperAdmin && state.selectedPortalMode !== "guest"
      ? "admin"
      : state.selectedPortalMode;
  await bootstrapSession(effectiveMode);
});

async function bootstrapSession(preferredMode) {
  clearSubscriptions();
  const user = auth.currentUser;
  if (!user) return;
  const uid = user.uid;
  const emailLower = (user.email || "").trim().toLowerCase();
  const displayName = user.displayName || emailLower.split("@")[0] || "Super Service User";
  const orgId = SUPER_SERVICE_DEFAULTS.ORG_ID;
  const orgRef = doc(db, "organizations", orgId);
  const userRef = doc(db, "users", uid);

  state.selectedPortalMode = preferredMode;
  state.access = { status: "loading" };
  render();

  try {
    if (preferredMode === "admin" && !isAdminEmail(emailLower)) {
      state.access = { status: "admin_restricted", email: emailLower };
      render();
      return;
    }

    if (preferredMode === "guest") {
      const userSnap = await getDoc(userRef);
      if (!userSnap.exists()) {
        await setDoc(userRef, {
          userId: uid,
          email: emailLower,
          displayName,
          activeOrgId: orgId,
          portalMode: "guest",
          createdAt: serverTimestamp(),
          updatedAt: serverTimestamp(),
        });
      } else {
        await updateDoc(userRef, {
          email: emailLower,
          displayName,
          activeOrgId: orgId,
          portalMode: "guest",
          updatedAt: serverTimestamp(),
        });
      }
      state.access = { status: "guest", email: emailLower };
      attachGuestListeners(orgId, uid);
      render();
      return;
    }

    if (isAdminEmail(emailLower)) {
      const userSnap = await getDoc(userRef);
      const pMode = preferredMode === "staff" ? "staff" : "admin";
      if (!userSnap.exists()) {
        await setDoc(userRef, {
          userId: uid,
          email: emailLower,
          displayName,
          activeOrgId: orgId,
          portalMode: pMode,
          createdAt: serverTimestamp(),
          updatedAt: serverTimestamp(),
        });
      } else {
        await updateDoc(userRef, {
          email: emailLower,
          displayName,
          activeOrgId: orgId,
          portalMode: pMode,
          updatedAt: serverTimestamp(),
        });
      }

      const orgSnap = await getDoc(orgRef);
      if (!orgSnap.exists()) {
        await setDoc(orgRef, {
          ownerUid: uid,
          memberUids: [orgId, uid].filter((v, i, a) => a.indexOf(v) === i),
          companyName: SUPER_SERVICE_DEFAULTS.COMPANY_NAME,
          tagline: SUPER_SERVICE_DEFAULTS.TAGLINE,
          registeredOffice: SUPER_SERVICE_DEFAULTS.REGISTERED_OFFICE,
          gstin: SUPER_SERVICE_DEFAULTS.GSTIN,
          phone: SUPER_SERVICE_DEFAULTS.PHONE,
          email: SUPER_SERVICE_DEFAULTS.EMAIL,
          createdAt: serverTimestamp(),
          updatedAt: serverTimestamp(),
        });
      }

      const memberRef = doc(db, "organizations", orgId, "members", uid);
      const memberSnap = await getDoc(memberRef);
      if (!memberSnap.exists()) {
        await setDoc(memberRef, {
          ownerUid: orgId,
          memberUids: [orgId, uid].filter((v, i, a) => a.indexOf(v) === i),
          memberUid: uid,
          email: emailLower,
          displayName,
          role: "admin",
          permStaff: true,
          permAttendance: true,
          permClients: true,
          permBookings: true,
          permDebts: true,
          permTasks: true,
          permBilling: true,
          permSettings: true,
          createdAt: serverTimestamp(),
          updatedAt: serverTimestamp(),
        });
      }

      state.isSuperAdmin = true;
      state.adminPreviewMode = "admin";
      state.access = { status: "authorized" };
      attachOrgListeners(orgId, true, emailLower, {
        permAttendance: true,
        permClients: true,
        permBookings: true,
        permDebts: true,
        permTasks: true,
        permBilling: true,
      });
      render();
      return;
    }

    // Staff Path
    const enrollRef = doc(db, "organizations", orgId, "enrollments", emailLower);
    const enrollSnap = await getDoc(enrollRef);
    if (!enrollSnap.exists()) {
      const reqRef = doc(db, "organizations", orgId, "enrollmentRequests", emailLower);
      let existingReq = null;
      try {
        const reqSnap = await getDoc(reqRef);
        if (reqSnap.exists()) existingReq = { id: reqSnap.id, ...reqSnap.data() };
      } catch {}
      state.enrollmentRequest = existingReq;
      state.access = { status: "staff_not_enrolled", email: emailLower };
      attachSelfEnrollmentListeners(orgId, emailLower);
      render();
      return;
    }

    const enrollment = { id: enrollSnap.id, ...enrollSnap.data() };
    state.enrollment = enrollment;
    if (!enrollment.isActive) {
      state.access = { status: "staff_inactive", email: emailLower };
      attachSelfEnrollmentListeners(orgId, emailLower);
      render();
      return;
    }

    const userSnap = await getDoc(userRef);
    if (!userSnap.exists()) {
      await setDoc(userRef, {
        userId: uid,
        email: emailLower,
        displayName: enrollment.name || displayName,
        activeOrgId: orgId,
        portalMode: "staff",
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
    } else {
      await updateDoc(userRef, {
        email: emailLower,
        displayName: enrollment.name || displayName,
        activeOrgId: orgId,
        portalMode: "staff",
        updatedAt: serverTimestamp(),
      });
    }

    const memberRef = doc(db, "organizations", orgId, "members", uid);
    const memberSnap = await getDoc(memberRef);
    const memberPerms = {
      email: emailLower,
      displayName: enrollment.name || displayName,
      role: "staff",
      permStaff: !!enrollment.permStaff,
      permAttendance: !!enrollment.permAttendance,
      permClients: !!enrollment.permClients,
      permBookings: !!enrollment.permBookings,
      permDebts: !!enrollment.permDebts,
      permTasks: !!enrollment.permTasks,
      permBilling: !!enrollment.permBilling,
      permSettings: !!enrollment.permSettings,
      updatedAt: serverTimestamp(),
    };
    if (!memberSnap.exists()) {
      await setDoc(memberRef, {
        ownerUid: orgId,
        memberUids: [orgId, uid],
        memberUid: uid,
        ...memberPerms,
        createdAt: serverTimestamp(),
      });
    } else {
      await updateDoc(memberRef, memberPerms);
    }

    state.isSuperAdmin = false;
    state.access = { status: "authorized" };
    attachSelfEnrollmentListeners(orgId, emailLower);
    attachOrgListeners(orgId, false, emailLower, enrollment);
    render();
  } catch (err) {
    console.error("Bootstrap session error:", err);
    toast(err.message || "Failed to connect to Firebase.", true);
    state.access = { status: "staff_not_enrolled", email: emailLower };
    render();
  }
}

function attachSelfEnrollmentListeners(orgId, emailLower) {
  const unsubEnroll = onSnapshot(
    doc(db, "organizations", orgId, "enrollments", emailLower),
    (snap) => {
      const enr = snap.exists() ? { id: snap.id, ...snap.data() } : null;
      const prev = state.enrollment;
      state.enrollment = enr;
      if (enr && enr.isActive && state.access.status !== "authorized") {
        bootstrapSession("staff");
      } else if (state.access.status === "authorized" && !state.isSuperAdmin) {
        if (!enr) {
          state.access = { status: "staff_not_enrolled", email: emailLower };
          clearSubscriptions();
          attachSelfEnrollmentListeners(orgId, emailLower);
          render();
        } else if (!enr.isActive) {
          state.access = { status: "staff_inactive", email: emailLower };
          clearSubscriptions();
          attachSelfEnrollmentListeners(orgId, emailLower);
          render();
        } else if (
          prev &&
          (prev.permAttendance !== enr.permAttendance ||
            prev.permClients !== enr.permClients ||
            prev.permBookings !== enr.permBookings ||
            prev.permDebts !== enr.permDebts ||
            prev.permTasks !== enr.permTasks ||
            prev.permBilling !== enr.permBilling)
        ) {
          bootstrapSession("staff");
        } else {
          render();
        }
      }
    },
    () => {}
  );
  const unsubReq = onSnapshot(
    doc(db, "organizations", orgId, "enrollmentRequests", emailLower),
    (snap) => {
      state.enrollmentRequest = snap.exists() ? { id: snap.id, ...snap.data() } : null;
      render();
    },
    () => {}
  );
  activeUnsubs.push(unsubEnroll, unsubReq);
}

function attachGuestListeners(orgId, uid) {
  const bindGuestCol = (colName, key) => {
    const q = query(collection(db, "organizations", orgId, colName), where("requesterUid", "==", uid));
    activeUnsubs.push(
      onSnapshot(
        q,
        (snap) => {
          state[key] = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
          render();
        },
        (err) => console.warn(`Guest ${colName} error:`, err)
      )
    );
  };
  bindGuestCol("bookings", "guestBookings");
  bindGuestCol("serviceRequests", "guestRequests");
  bindGuestCol("serviceComplaints", "guestComplaints");
}

function attachOrgListeners(orgId, isSuperAdmin, emailLower, perms) {
  activeUnsubs.push(
    onSnapshot(doc(db, "organizations", orgId), (snap) => {
      if (snap.exists()) {
        state.org = { id: snap.id, ...snap.data() };
        render();
      }
    })
  );

  // Staff directory: Admin sees all; staff sees only own protected doc
  const staffQuery = isSuperAdmin
    ? query(collection(db, "organizations", orgId, "staff"), where("ownerUid", "==", orgId))
    : query(collection(db, "organizations", orgId, "staff"), where("email", "==", emailLower));
  activeUnsubs.push(
    onSnapshot(staffQuery, (snap) => {
      state.staffList = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
      render();
    }, () => {})
  );

  if (isSuperAdmin) {
    activeUnsubs.push(
      onSnapshot(
        query(collection(db, "organizations", orgId, "enrollmentRequests"), where("ownerUid", "==", orgId)),
        (snap) => {
          state.enrollmentRequests = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
          render();
        },
        () => {}
      )
    );
  }

  // Attendance: Admin sees all; Staff sees ONLY own attendance (staffUid == uid)
  if (isSuperAdmin || perms.permAttendance) {
    const uid = auth.currentUser?.uid || "";
    const attQuery = isSuperAdmin
      ? query(collection(db, "organizations", orgId, "attendance"), where("ownerUid", "==", orgId))
      : query(collection(db, "organizations", orgId, "attendance"), where("staffUid", "==", uid));
    activeUnsubs.push(
      onSnapshot(attQuery, (snap) => {
        state.attendanceList = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
        render();
      }, () => {})
    );
  } else {
    state.attendanceList = [];
  }

  const bindPermCol = (allowed, colName, stateKey) => {
    if (!allowed) {
      state[stateKey] = [];
      return;
    }
    activeUnsubs.push(
      onSnapshot(
        query(collection(db, "organizations", orgId, colName), where("ownerUid", "==", orgId)),
        (snap) => {
          state[stateKey] = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
          render();
        },
        () => {}
      )
    );
  };

  bindPermCol(isSuperAdmin || perms.permClients, "clients", "clientsList");
  bindPermCol(isSuperAdmin || perms.permClients, "clientUpdates", "clientUpdates");
  bindPermCol(isSuperAdmin || perms.permBookings, "bookings", "bookingsList");
  bindPermCol(isSuperAdmin || perms.permBookings, "serviceRequests", "serviceRequests");
  bindPermCol(isSuperAdmin || perms.permBookings, "serviceComplaints", "complaintsList");
  bindPermCol(isSuperAdmin || perms.permDebts, "debts", "debtsList");
  bindPermCol(isSuperAdmin || perms.permTasks, "tasks", "tasksList");
  bindPermCol(isSuperAdmin || perms.permBilling, "invoices", "invoicesList");
  bindPermCol(isSuperAdmin || perms.permBilling, "payments", "paymentsList");
}

// --- Firebase Actions ---
async function signInWithGoogle() {
  try {
    const provider = new GoogleAuthProvider();
    provider.setCustomParameters({ prompt: "select_account" });
    await signInWithPopup(auth, provider);
  } catch (err) {
    console.error("Google sign-in error:", err);
    toast(err.message || "Google sign-in failed. Ensure localhost/domain is authorized in Firebase Console.", true);
  }
}

async function handleSignOut() {
  clearSubscriptions();
  await firebaseSignOut(auth);
  toast("Signed out");
}

async function submitSelfEnrollment({ name, phone, requestedRole, zone, notes }) {
  const user = auth.currentUser;
  if (!user) return;
  const emailLower = (user.email || "").trim().toLowerCase();
  const orgId = SUPER_SERVICE_DEFAULTS.ORG_ID;
  const safeRole = requestedRole.trim().toLowerCase() === "admin" || !requestedRole.trim() ? "Field Officer" : requestedRole.trim();
  const reqRef = doc(db, "organizations", orgId, "enrollmentRequests", emailLower);
  const existing = await getDoc(reqRef);
  if (!existing.exists()) {
    await setDoc(reqRef, {
      ownerUid: orgId,
      memberUids: [orgId, user.uid],
      requesterUid: user.uid,
      email: emailLower,
      name: name.trim(),
      phone: phone.trim(),
      requestedRole: safeRole,
      zone: zone.trim() || "Kolkata Central",
      notes: notes.trim().slice(0, 500),
      status: "pending",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });
  } else {
    await updateDoc(reqRef, {
      memberUids: [orgId, user.uid],
      name: name.trim(),
      phone: phone.trim(),
      requestedRole: safeRole,
      zone: zone.trim() || "Kolkata Central",
      notes: notes.trim().slice(0, 500),
      status: "pending",
      updatedAt: serverTimestamp(),
    });
  }
  toast("Self-enrollment request submitted for Admin approval.");
}

async function approveEnrollmentRequest(req, assignedRole, permBilling) {
  const orgId = SUPER_SERVICE_DEFAULTS.ORG_ID;
  const emailLower = String(req.email || "").trim().toLowerCase();
  const safeRole = assignedRole && assignedRole.toLowerCase() !== "admin" ? assignedRole : "Field Officer";

  const existingStaffSnap = await getDocs(
    query(collection(db, "organizations", orgId, "staff"), where("ownerUid", "==", orgId), where("email", "==", emailLower))
  );
  const existingStaffDoc = existingStaffSnap.docs[0] || null;
  const staffRef = existingStaffDoc
    ? existingStaffDoc.ref
    : doc(collection(db, "organizations", orgId, "staff"));

  const enrollRef = doc(db, "organizations", orgId, "enrollments", emailLower);
  const enrollExists = (await getDoc(enrollRef)).exists();
  const reqRef = doc(db, "organizations", orgId, "enrollmentRequests", emailLower);
  const memberUids = [orgId, req.requesterUid].filter(Boolean).filter((v, i, a) => a.indexOf(v) === i);

  const staffPayload = {
    memberUids,
    name: req.name,
    phone: req.phone,
    email: emailLower,
    role: safeRole,
    zone: req.zone || "Kolkata Central",
    isActive: true,
    linkedUid: req.requesterUid || "",
    permStaff: false,
    permAttendance: true,
    permClients: true,
    permBookings: true,
    permDebts: true,
    permTasks: true,
    permBilling: !!permBilling,
    permSettings: false,
    updatedAt: serverTimestamp(),
  };

  const enrollPayload = {
    memberUids: [orgId],
    staffId: staffRef.id,
    email: emailLower,
    name: req.name,
    phone: req.phone,
    role: safeRole,
    zone: req.zone || "Kolkata Central",
    isActive: true,
    permStaff: false,
    permAttendance: true,
    permClients: true,
    permBookings: true,
    permDebts: true,
    permTasks: true,
    permBilling: !!permBilling,
    permSettings: false,
    updatedAt: serverTimestamp(),
  };

  const batch = writeBatch(db);
  if (!existingStaffDoc) {
    batch.set(staffRef, { ownerUid: orgId, ...staffPayload, createdAt: serverTimestamp() });
  } else {
    batch.update(staffRef, staffPayload);
  }
  if (!enrollExists) {
    batch.set(enrollRef, { ownerUid: orgId, ...enrollPayload, createdAt: serverTimestamp() });
  } else {
    batch.update(enrollRef, enrollPayload);
  }
  batch.update(reqRef, { status: "approved", updatedAt: serverTimestamp() });
  await batch.commit();
  toast(`Approved ${req.name} (${safeRole})`);
}

async function rejectEnrollmentRequest(emailLower) {
  const orgId = SUPER_SERVICE_DEFAULTS.ORG_ID;
  await updateDoc(doc(db, "organizations", orgId, "enrollmentRequests", emailLower), {
    status: "rejected",
    updatedAt: serverTimestamp(),
  });
  toast("Enrollment request declined.");
}

async function saveStaffMember(staff) {
  const orgId = SUPER_SERVICE_DEFAULTS.ORG_ID;
  const emailLower = String(staff.email || "").trim().toLowerCase();
  if (!emailLower.includes("@") || isAdminEmail(emailLower)) {
    throw new Error("Enter a valid non-admin staff Google email.");
  }
  const safeRole = staff.role && staff.role.toLowerCase() !== "admin" ? staff.role : "Field Officer";
  const staffRef = staff.id
    ? doc(db, "organizations", orgId, "staff", staff.id)
    : doc(collection(db, "organizations", orgId, "staff"));

  const enrollRef = doc(db, "organizations", orgId, "enrollments", emailLower);
  const enrollExists = (await getDoc(enrollRef)).exists();
  const memberUids = [orgId, staff.linkedUid].filter(Boolean).filter((v, i, a) => a.indexOf(v) === i);

  const staffPayload = {
    memberUids,
    name: staff.name.trim(),
    phone: staff.phone.trim(),
    email: emailLower,
    role: safeRole,
    zone: (staff.zone || "Kolkata Central").trim(),
    isActive: !!staff.isActive,
    linkedUid: staff.linkedUid || "",
    permStaff: !!staff.permStaff,
    permAttendance: !!staff.permAttendance,
    permClients: !!staff.permClients,
    permBookings: !!staff.permBookings,
    permDebts: !!staff.permDebts,
    permTasks: !!staff.permTasks,
    permBilling: !!staff.permBilling,
    permSettings: !!staff.permSettings,
    updatedAt: serverTimestamp(),
  };

  const enrollPayload = {
    memberUids: [orgId],
    staffId: staffRef.id,
    email: emailLower,
    name: staff.name.trim(),
    phone: staff.phone.trim(),
    role: safeRole,
    zone: (staff.zone || "Kolkata Central").trim(),
    isActive: !!staff.isActive,
    permStaff: !!staff.permStaff,
    permAttendance: !!staff.permAttendance,
    permClients: !!staff.permClients,
    permBookings: !!staff.permBookings,
    permDebts: !!staff.permDebts,
    permTasks: !!staff.permTasks,
    permBilling: !!staff.permBilling,
    permSettings: !!staff.permSettings,
    updatedAt: serverTimestamp(),
  };

  const batch = writeBatch(db);
  if (!staff.id) {
    batch.set(staffRef, { ownerUid: orgId, ...staffPayload, createdAt: serverTimestamp() });
  } else {
    batch.update(staffRef, staffPayload);
  }
  if (!enrollExists) {
    batch.set(enrollRef, { ownerUid: orgId, ...enrollPayload, createdAt: serverTimestamp() });
  } else {
    batch.update(enrollRef, enrollPayload);
  }
  await batch.commit();
  toast(`Saved staff member ${staff.name}`);
}

async function deleteStaffMember(staff) {
  const orgId = SUPER_SERVICE_DEFAULTS.ORG_ID;
  const batch = writeBatch(db);
  batch.delete(doc(db, "organizations", orgId, "staff", staff.id));
  if (staff.email) {
    const emailLower = staff.email.toLowerCase();
    batch.delete(doc(db, "organizations", orgId, "enrollments", emailLower));
    batch.delete(doc(db, "organizations", orgId, "enrollmentRequests", emailLower));
  }
  if (staff.linkedUid) {
    batch.delete(doc(db, "organizations", orgId, "members", staff.linkedUid));
  }
  await batch.commit();
  toast(`Removed ${staff.name}`);
}

async function markGpsAttendance({ staffId, staffName, status, notes }) {
  const user = auth.currentUser;
  if (!user) return;
  const orgId = SUPER_SERVICE_DEFAULTS.ORG_ID;

  const coords = await new Promise((resolve, reject) => {
    if (!navigator.geolocation) {
      reject(new Error("Browser Geolocation is unavailable on this device."));
      return;
    }
    navigator.geolocation.getCurrentPosition(
      (pos) => resolve(pos.coords),
      (err) => reject(new Error(err.message || "Location permission denied.")),
      { enableHighAccuracy: true, timeout: 12000, maximumAge: 15000 }
    );
  });

  const now = Date.now();
  const lat = Number(coords.latitude.toFixed(6));
  const lng = Number(coords.longitude.toFixed(6));
  const acc = Number((coords.accuracy || 25).toFixed(1));

  await addDoc(collection(db, "organizations", orgId, "attendance"), {
    ownerUid: orgId,
    memberUids: [orgId, user.uid],
    staffId: staffId || user.uid,
    staffName: staffName || user.displayName || user.email,
    staffUid: user.uid,
    dateKey: currentDateKey(now),
    monthKey: currentMonthKey(now),
    checkInTimeMs: now,
    latitude: lat,
    longitude: lng,
    locationAccuracyMeters: acc,
    addressLabel: `GPS (${lat.toFixed(4)}, ${lng.toFixed(4)})`,
    status,
    notes: notes.trim(),
    reviewStatus: "pending_review",
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });
  toast("GPS attendance marked (Pending Admin Review).");
}

async function checkOutAttendance(record) {
  const orgId = SUPER_SERVICE_DEFAULTS.ORG_ID;
  await updateDoc(doc(db, "organizations", orgId, "attendance", record.id), {
    checkOutTimeMs: Date.now(),
    notes: record.notes || "",
    updatedAt: serverTimestamp(),
  });
  toast("Checked out successfully.");
}

async function adminReviewEditAttendance(record, updates) {
  const orgId = SUPER_SERVICE_DEFAULTS.ORG_ID;
  const reviewer = (auth.currentUser?.email || SUPER_SERVICE_DEFAULTS.ADMIN_EMAIL).toLowerCase();
  const payload = {
    staffName: updates.staffName.trim(),
    status: updates.status,
    checkInTimeMs: updates.checkInTimeMs,
    addressLabel: updates.addressLabel.trim(),
    notes: updates.notes.trim(),
    reviewStatus: updates.reviewStatus,
    reviewedBy: reviewer,
    reviewedAtMs: Date.now(),
    adminRemarks: updates.adminRemarks.trim(),
    updatedAt: serverTimestamp(),
  };
  if (updates.checkOutTimeMs) {
    payload.checkOutTimeMs = updates.checkOutTimeMs;
  } else {
    payload.checkOutTimeMs = deleteField();
  }
  await updateDoc(doc(db, "organizations", orgId, "attendance", record.id), payload);
  toast(`Attendance ${updates.reviewStatus} saved.`);
}

async function deleteAttendance(recordId) {
  const orgId = SUPER_SERVICE_DEFAULTS.ORG_ID;
  await deleteDoc(doc(db, "organizations", orgId, "attendance", recordId));
  toast("Attendance entry removed.");
}

// --- Modal System ---
function openModal(title, bodyHtml, onMount) {
  const root = document.getElementById("modal-root");
  root.innerHTML = `
    <div class="modal-panel">
      <div class="row-between">
        <h3 style="margin:0;color:var(--indigo);">${esc(title)}</h3>
        <button class="btn btn-outline btn-sm" id="modal-close-btn" type="button">Close</button>
      </div>
      <div>${bodyHtml}</div>
    </div>
  `;
  root.classList.remove("hidden");
  document.getElementById("modal-close-btn").onclick = closeModal;
  root.onclick = (e) => { if (e.target === root) closeModal(); };
  if (onMount) onMount();
}

function closeModal() {
  const root = document.getElementById("modal-root");
  root.classList.add("hidden");
  root.innerHTML = "";
}

function openFirebaseSetupModal() {
  const cfg = getFirebaseConfig();
  openModal(
    "Firebase Web & Emulator Setup",
    `
    <form id="fb-cfg-form" class="form-grid">
      <div class="field full">
        <label>Firebase Project ID</label>
        <input name="projectId" value="${esc(cfg.projectId)}" required />
      </div>
      <div class="field full">
        <label>Web API Key</label>
        <input name="apiKey" value="${esc(cfg.apiKey)}" required />
      </div>
      <div class="field full">
        <label>Auth Domain</label>
        <input name="authDomain" value="${esc(cfg.authDomain)}" required />
      </div>
      <div class="field full">
        <label>Web App ID (optional override)</label>
        <input name="appId" value="${esc(cfg.appId)}" />
      </div>
      <div class="field full">
        <label>Named Firestore Database</label>
        <input value="${esc(FIRESTORE_DATABASE_ID)}" disabled />
      </div>
      <div class="field full row-between" style="margin-top:6px;">
        <button type="button" class="btn btn-outline" id="reset-fb-cfg">Reset Defaults</button>
        <button type="submit" class="btn btn-primary">Save &amp; Reload</button>
      </div>
    </form>
    `,
    () => {
      document.getElementById("reset-fb-cfg").onclick = () => {
        clearFirebaseConfigOverride();
        window.location.reload();
      };
      document.getElementById("fb-cfg-form").onsubmit = (e) => {
        e.preventDefault();
        const fd = new FormData(e.target);
        saveFirebaseConfigOverride(Object.fromEntries(fd.entries()));
        window.location.reload();
      };
    }
  );
}

// --- Renderers ---
function render() {
  const root = document.getElementById("app-root");
  if (state.user === undefined || state.access.status === "loading") {
    root.innerHTML = `
      <div class="boot-loader">
        <img src="./icons/super_service_logo.png" alt="Super Service Logo" class="boot-logo" />
        <div class="spinner"></div>
        <p>Verifying Super Service session &amp; role permissions…</p>
      </div>
    `;
    return;
  }

  if (!state.user) {
    root.innerHTML = renderAuthScreen();
    bindAuthEvents();
    return;
  }

  switch (state.access.status) {
    case "admin_restricted":
      root.innerHTML = renderRestrictedGate({
        title: "Admin Portal Restricted",
        email: state.access.email,
        message: `Admin access is restricted exclusively to ${SUPER_SERVICE_DEFAULTS.ADMIN_EMAIL}. Staff members can log in to the Staff Portal or submit self-enrollment; guests can enter Guest Services immediately.`,
        primaryText: "Continue to Staff Login / Self-Enroll",
        primaryMode: "staff",
        secondaryText: "Guest Services (Book / Request / Complain)",
        secondaryMode: "guest",
      });
      bindGateEvents();
      return;
    case "staff_inactive":
      root.innerHTML = renderRestrictedGate({
        title: "Staff Access Paused",
        email: state.access.email,
        message: `Your staff profile (${state.access.email}) is currently paused by the Admin (${SUPER_SERVICE_DEFAULTS.ADMIN_EMAIL}).`,
        primaryText: "Retry Access Check",
        primaryMode: "staff",
        secondaryText: "Open Guest Services",
        secondaryMode: "guest",
      });
      bindGateEvents();
      return;
    case "staff_not_enrolled":
      root.innerHTML = renderSelfEnrollmentGate();
      bindSelfEnrollmentEvents();
      return;
    case "guest":
      root.innerHTML = renderGuestPortal();
      bindGuestEvents();
      return;
    default:
      root.innerHTML = renderWorkspaceShell();
      bindWorkspaceEvents();
  }
}

function renderAuthScreen() {
  const mode = state.selectedPortalMode;
  const noteMap = {
    admin: `Admin Oversight is locked exclusively to <b>${esc(SUPER_SERVICE_DEFAULTS.ADMIN_EMAIL)}</b>. All organization data is protected by zero-trust role rules.`,
    staff: `Staff can log in freely with Google (no login restriction) or submit self-enrollment for Admin approval to mark GPS attendance and view assigned modules.`,
    guest: `Guests &amp; clients can log in themselves with Google to submit bookings, service requests, and work complaints — strictly isolated to their own records.`,
  };

  return `
    <div class="auth-stage">
      <div class="auth-card">
        <div class="row-between">
          <button class="btn btn-outline btn-sm" id="open-fb-setup-btn" type="button">Firebase Setup</button>
          ${deferredInstallPrompt ? `<button class="btn btn-outline btn-sm" id="install-pwa-btn" type="button">Install Windows App</button>` : `<span class="pill brand">Web &amp; Windows App</span>`}
        </div>

        <div class="brand-center">
          <img src="./icons/super_service_logo.png" alt="Super Service Logo" />
          <span class="tag-badge">${esc(SUPER_SERVICE_DEFAULTS.TAGLINE)}</span>
          <h1 style="margin:4px 0 0;font-size:24px;color:var(--indigo);">Super Service Portal</h1>
          <p style="margin:0;font-size:13.5px;color:var(--muted);">Debt recovery, facility management, GPS field attendance &amp; GST billing</p>
        </div>

        <div class="portal-grid">
          <button type="button" class="portal-chip ${mode === "admin" ? "active" : ""}" data-portal="admin">Admin Only</button>
          <button type="button" class="portal-chip ${mode === "staff" ? "active" : ""}" data-portal="staff">Staff Login</button>
          <button type="button" class="portal-chip ${mode === "guest" ? "active" : ""}" data-portal="guest">Guest Self-Login</button>
        </div>

        <div class="note-box ${mode === "admin" ? "admin" : ""}">${noteMap[mode]}</div>

        <button class="btn btn-primary" id="google-signin-btn" type="button" style="height:48px;font-size:15px;">
          Sign in with Google
        </button>

        <div class="company-meta-card">
          <div><b>GSTIN:</b> ${esc(SUPER_SERVICE_DEFAULTS.GSTIN)}</div>
          <div><b>Office:</b> ${esc(SUPER_SERVICE_DEFAULTS.REGISTERED_OFFICE)}</div>
          <div><b>Contact:</b> ${esc(SUPER_SERVICE_DEFAULTS.PHONE)} • ${esc(SUPER_SERVICE_DEFAULTS.EMAIL)}</div>
        </div>
      </div>
    </div>
  `;
}

function bindAuthEvents() {
  document.querySelectorAll("[data-portal]").forEach((btn) => {
    btn.onclick = () => {
      state.selectedPortalMode = btn.dataset.portal;
      render();
    };
  });
  document.getElementById("google-signin-btn").onclick = signInWithGoogle;
  document.getElementById("open-fb-setup-btn").onclick = openFirebaseSetupModal;
  const installBtn = document.getElementById("install-pwa-btn");
  if (installBtn && deferredInstallPrompt) {
    installBtn.onclick = async () => {
      deferredInstallPrompt.prompt();
      await deferredInstallPrompt.userChoice;
      deferredInstallPrompt = null;
      render();
    };
  }
}

function renderRestrictedGate({ title, email, message, primaryText, primaryMode, secondaryText, secondaryMode }) {
  return `
    <div class="auth-stage">
      <div class="auth-card">
        <div class="brand-center">
          <img src="./icons/super_service_logo.png" alt="Super Service Logo" />
          <span class="pill danger">${esc(title)}</span>
          <span class="pill brand">${esc(email)}</span>
        </div>
        <p style="text-align:center;color:var(--muted);font-size:14px;line-height:1.5;margin:0;">${esc(message)}</p>
        <button class="btn btn-primary" data-switch-mode="${esc(primaryMode)}" type="button">${esc(primaryText)}</button>
        <button class="btn btn-outline" data-switch-mode="${esc(secondaryMode)}" type="button">${esc(secondaryText)}</button>
        <button class="btn btn-danger" id="gate-signout-btn" type="button">Sign Out &amp; Switch Account</button>
      </div>
    </div>
  `;
}

function bindGateEvents() {
  document.querySelectorAll("[data-switch-mode]").forEach((btn) => {
    btn.onclick = () => bootstrapSession(btn.dataset.switchMode);
  });
  document.getElementById("gate-signout-btn").onclick = handleSignOut;
}

function renderSelfEnrollmentGate() {
  const req = state.enrollmentRequest;
  const email = (state.user?.email || "").toLowerCase();
  const displayName = state.user?.displayName || "";
  const statusBanner = req
    ? req.status === "rejected"
      ? `<div class="note-box danger"><b>Previous request declined.</b> Update your details below and resubmit for Admin approval.</div>`
      : `<div class="note-box warning"><b>Awaiting Admin Approval</b> (${esc(req.email)} • ${esc(req.requestedRole)}). Your Staff Portal unlocks automatically once ${esc(SUPER_SERVICE_DEFAULTS.ADMIN_EMAIL)} approves.</div>`
    : `<div class="note-box">No login restriction to apply: complete your staff registration below so Admin (${esc(SUPER_SERVICE_DEFAULTS.ADMIN_EMAIL)}) can approve your role and permissions.</div>`;

  return `
    <div class="auth-stage">
      <div class="auth-card" style="max-width:620px;">
        <div class="row-between">
          <span class="pill brand">Staff Registration</span>
          <span class="pill">${esc(email)}</span>
        </div>
        ${statusBanner}
        <form id="self-enroll-form" class="form-grid">
          <div class="field">
            <label>Full Name*</label>
            <input name="name" value="${esc(req?.name || displayName)}" required />
          </div>
          <div class="field">
            <label>Mobile Number*</label>
            <input name="phone" value="${esc(req?.phone || "")}" minlength="3" required />
          </div>
          <div class="field">
            <label>Requested Role*</label>
            <select name="requestedRole">
              ${["Field Officer", "Facility Supervisor", "Technician", "Accounts", "Recovery Officer"]
                .map((r) => `<option value="${esc(r)}" ${(req?.requestedRole || "Field Officer") === r ? "selected" : ""}>${esc(r)}</option>`)
                .join("")}
            </select>
          </div>
          <div class="field">
            <label>Zone / Sector</label>
            <input name="zone" value="${esc(req?.zone || "Kolkata Central")}" />
          </div>
          <div class="field full">
            <label>Notes for Admin (optional)</label>
            <textarea name="notes" rows="2">${esc(req?.notes || "")}</textarea>
          </div>
          <div class="field full row-between">
            <button type="button" class="btn btn-outline" id="retry-staff-access">Check Approval Status</button>
            <button type="submit" class="btn btn-primary">${req ? "Update & Resubmit Request" : "Submit for Admin Approval"}</button>
          </div>
        </form>
        <div class="row-between">
          <button type="button" class="btn btn-outline btn-sm" id="switch-guest-from-enroll">Continue as Guest Instead</button>
          <button type="button" class="btn btn-danger btn-sm" id="enroll-signout-btn">Sign Out</button>
        </div>
      </div>
    </div>
  `;
}

function bindSelfEnrollmentEvents() {
  document.getElementById("self-enroll-form").onsubmit = async (e) => {
    e.preventDefault();
    try {
      const fd = new FormData(e.target);
      await submitSelfEnrollment(Object.fromEntries(fd.entries()));
    } catch (err) {
      toast(err.message || "Failed to submit enrollment.", true);
    }
  };
  document.getElementById("retry-staff-access").onclick = () => bootstrapSession("staff");
  document.getElementById("switch-guest-from-enroll").onclick = () => bootstrapSession("guest");
  document.getElementById("enroll-signout-btn").onclick = handleSignOut;
}

// --- Guest Portal ---
function renderGuestPortal() {
  const email = (state.user?.email || "").toLowerCase();
  const name = state.user?.displayName || email;
  const tab = state.guestSubTab;

  return `
    <div class="guest-shell">
      <div class="card hero-card">
        <div class="row-gap">
          <img src="./icons/super_service_logo.png" alt="Logo" style="width:52px;height:52px;background:#fff;border-radius:12px;padding:4px;object-fit:contain;" />
          <div>
            <h2>Super Service — Guest Self-Service</h2>
            <p>Signed in as ${esc(name)} (${esc(email)}) • Only your own requests &amp; complaints are visible</p>
          </div>
        </div>
        <div class="row-gap">
          <button type="button" class="btn btn-outline btn-sm" id="guest-to-staff-btn">Staff Login</button>
          <button type="button" class="btn btn-danger btn-sm" id="guest-signout-btn">Sign Out</button>
        </div>
      </div>

      <div class="tabs-bar">
        <button type="button" class="tab-btn ${tab === "bookings" ? "active" : ""}" data-guest-tab="bookings">Service Bookings (${state.guestBookings.length})</button>
        <button type="button" class="tab-btn ${tab === "requests" ? "active" : ""}" data-guest-tab="requests">Service Requests (${state.guestRequests.length})</button>
        <button type="button" class="tab-btn ${tab === "complaints" ? "active" : ""}" data-guest-tab="complaints">Work Complaints (${state.guestComplaints.length})</button>
      </div>

      ${tab === "bookings" ? renderGuestBookingsSection(name) : ""}
      ${tab === "requests" ? renderGuestRequestsSection(name) : ""}
      ${tab === "complaints" ? renderGuestComplaintsSection(name) : ""}
    </div>
  `;
}

function renderGuestBookingsSection(defaultName) {
  return `
    <div class="grid-2">
      <div class="card">
        <h3 style="margin-top:0;">Book a Service</h3>
        <form id="guest-booking-form" class="form-grid">
          <div class="field"><label>Your Name*</label><input name="clientName" value="${esc(defaultName)}" required /></div>
          <div class="field"><label>Phone*</label><input name="clientPhone" minlength="3" required /></div>
          <div class="field"><label>Service Type*</label><input name="serviceType" placeholder="Facility Cleaning / Debt Audit" required /></div>
          <div class="field"><label>Preferred Date*</label><input type="date" name="scheduledDateKey" value="${esc(state.dateKey)}" required /></div>
          <div class="field"><label>Time Slot</label><input name="timeSlot" value="10:00 AM" /></div>
          <div class="field"><label>Site Location*</label><input name="location" required /></div>
          <div class="field full"><label>Notes</label><textarea name="notes" rows="2"></textarea></div>
          <div class="field full"><button type="submit" class="btn btn-primary">Submit Service Booking</button></div>
        </form>
      </div>
      <div class="card">
        <h3 style="margin-top:0;">My Bookings</h3>
        <div class="item-stack">
          ${state.guestBookings.length === 0 ? `<p style="color:var(--muted);">No bookings submitted yet.</p>` : state.guestBookings.map((b) => `
            <div class="list-card">
              <div class="row-between">
                <b>${esc(b.serviceType)}</b>
                <span class="pill ${pillTone(b.status)}">${esc(b.status)}</span>
              </div>
              <div style="font-size:12.5px;color:var(--muted);">${esc(b.scheduledDateKey)} ${esc(b.timeSlot)} • ${esc(b.location)}</div>
              ${b.status === "pending" ? `<button type="button" class="btn btn-danger btn-sm" data-cancel-booking="${esc(b.id)}">Cancel Booking</button>` : ""}
            </div>
          `).join("")}
        </div>
      </div>
    </div>
  `;
}

function renderGuestRequestsSection(defaultName) {
  return `
    <div class="grid-2">
      <div class="card">
        <h3 style="margin-top:0;">Raise Service Request</h3>
        <form id="guest-request-form" class="form-grid">
          <div class="field"><label>Your Name*</label><input name="clientName" value="${esc(defaultName)}" required /></div>
          <div class="field"><label>Phone*</label><input name="clientPhone" minlength="3" required /></div>
          <div class="field"><label>Category</label>
            <select name="category">
              <option value="facility_maintenance">Facility Maintenance</option>
              <option value="housekeeping">Housekeeping</option>
              <option value="security">Security</option>
              <option value="debt_recovery">Debt Recovery</option>
              <option value="audit">Audit</option>
              <option value="other">Other</option>
            </select>
          </div>
          <div class="field"><label>Priority</label>
            <select name="priority"><option value="medium">Medium</option><option value="high">High</option><option value="urgent">Urgent</option><option value="low">Low</option></select>
          </div>
          <div class="field full"><label>Request Title*</label><input name="title" required /></div>
          <div class="field full"><label>Details</label><textarea name="description" rows="2"></textarea></div>
          <div class="field full"><button type="submit" class="btn btn-primary">Submit Request</button></div>
        </form>
      </div>
      <div class="card">
        <h3 style="margin-top:0;">My Service Requests</h3>
        <div class="item-stack">
          ${state.guestRequests.length === 0 ? `<p style="color:var(--muted);">No requests logged yet.</p>` : state.guestRequests.map((r) => `
            <div class="list-card">
              <div class="row-between">
                <b>${esc(r.requestCode)} — ${esc(r.title)}</b>
                <span class="pill ${pillTone(r.status)}">${esc(r.status)}</span>
              </div>
              <div style="font-size:12.5px;color:var(--muted);">${esc(r.category)} • Priority: ${esc(r.priority)}</div>
            </div>
          `).join("")}
        </div>
      </div>
    </div>
  `;
}

function renderGuestComplaintsSection(defaultName) {
  return `
    <div class="grid-2">
      <div class="card">
        <h3 style="margin-top:0;">Lodge Service Work Complaint</h3>
        <form id="guest-complaint-form" class="form-grid">
          <div class="field"><label>Your Name*</label><input name="clientName" value="${esc(defaultName)}" required /></div>
          <div class="field"><label>Phone*</label><input name="clientPhone" minlength="3" required /></div>
          <div class="field"><label>Issue Type</label>
            <select name="category">
              <option value="work_quality">Work Quality</option>
              <option value="delay">Service Delay</option>
              <option value="incomplete_work">Incomplete Work</option>
              <option value="staff_behavior">Staff Behavior</option>
              <option value="billing_issue">Billing Issue</option>
              <option value="other">Other</option>
            </select>
          </div>
          <div class="field"><label>Severity</label>
            <select name="severity"><option value="medium">Medium</option><option value="high">High</option><option value="urgent">Urgent</option><option value="low">Low</option></select>
          </div>
          <div class="field full"><label>Subject*</label><input name="subject" required /></div>
          <div class="field full"><label>Complaint Description*</label><textarea name="description" rows="3" required></textarea></div>
          <div class="field full"><button type="submit" class="btn btn-primary">Submit Work Complaint</button></div>
        </form>
      </div>
      <div class="card">
        <h3 style="margin-top:0;">My Complaints</h3>
        <div class="item-stack">
          ${state.guestComplaints.length === 0 ? `<p style="color:var(--muted);">No complaints lodged.</p>` : state.guestComplaints.map((c) => `
            <div class="list-card">
              <div class="row-between">
                <b>${esc(c.complaintCode)} — ${esc(c.subject)}</b>
                <span class="pill ${pillTone(c.status)}">${esc(c.status)}</span>
              </div>
              <div style="font-size:12.5px;color:var(--muted);">${esc(c.description)}</div>
              ${c.resolutionNote ? `<div class="note-box success">Resolution: ${esc(c.resolutionNote)}</div>` : ""}
            </div>
          `).join("")}
        </div>
      </div>
    </div>
  `;
}

function bindGuestEvents() {
  document.getElementById("guest-to-staff-btn").onclick = () => bootstrapSession("staff");
  document.getElementById("guest-signout-btn").onclick = handleSignOut;
  document.querySelectorAll("[data-guest-tab]").forEach((btn) => {
    btn.onclick = () => {
      state.guestSubTab = btn.dataset.guestTab;
      render();
    };
  });

  const orgId = SUPER_SERVICE_DEFAULTS.ORG_ID;
  const uid = auth.currentUser.uid;
  const email = (auth.currentUser.email || "").toLowerCase();

  const bForm = document.getElementById("guest-booking-form");
  if (bForm) {
    bForm.onsubmit = async (e) => {
      e.preventDefault();
      const d = Object.fromEntries(new FormData(bForm).entries());
      await addDoc(collection(db, "organizations", orgId, "bookings"), {
        ownerUid: orgId,
        memberUids: [orgId, uid],
        requesterUid: uid,
        requesterEmail: email,
        clientName: d.clientName.trim(),
        clientPhone: d.clientPhone.trim(),
        serviceType: d.serviceType.trim(),
        scheduledDateKey: d.scheduledDateKey,
        timeSlot: d.timeSlot.trim() || "10:00 AM",
        location: d.location.trim(),
        assignedStaffId: "",
        assignedStaffName: "",
        estimatedAmount: 0,
        status: "pending",
        notes: d.notes.trim(),
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      bForm.reset();
      toast("Booking submitted!");
    };
  }

  document.querySelectorAll("[data-cancel-booking]").forEach((btn) => {
    btn.onclick = async () => {
      await updateDoc(doc(db, "organizations", orgId, "bookings", btn.dataset.cancelBooking), {
        status: "cancelled",
        updatedAt: serverTimestamp(),
      });
      toast("Booking cancelled.");
    };
  });

  const rForm = document.getElementById("guest-request-form");
  if (rForm) {
    rForm.onsubmit = async (e) => {
      e.preventDefault();
      const d = Object.fromEntries(new FormData(rForm).entries());
      await addDoc(collection(db, "organizations", orgId, "serviceRequests"), {
        ownerUid: orgId,
        memberUids: [orgId, uid],
        requesterUid: uid,
        requesterEmail: email,
        requestCode: `SR-${Math.floor(1000 + Math.random() * 9000)}`,
        clientName: d.clientName.trim(),
        clientPhone: d.clientPhone.trim(),
        category: d.category,
        title: d.title.trim(),
        description: d.description.trim(),
        priority: d.priority,
        status: "open",
        assignedStaffId: "",
        assignedStaffName: "",
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      rForm.reset();
      toast("Service request submitted!");
    };
  }

  const cForm = document.getElementById("guest-complaint-form");
  if (cForm) {
    cForm.onsubmit = async (e) => {
      e.preventDefault();
      const d = Object.fromEntries(new FormData(cForm).entries());
      await addDoc(collection(db, "organizations", orgId, "serviceComplaints"), {
        ownerUid: orgId,
        memberUids: [orgId, uid],
        complaintCode: `CMP-${Math.floor(1000 + Math.random() * 9000)}`,
        requesterUid: uid,
        requesterEmail: email,
        clientName: d.clientName.trim(),
        clientPhone: d.clientPhone.trim(),
        location: "",
        relatedReference: "",
        category: d.category,
        severity: d.severity,
        subject: d.subject.trim(),
        description: d.description.trim(),
        status: "open",
        assignedStaffId: "",
        assignedStaffName: "",
        resolutionNote: "",
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      cForm.reset();
      toast("Complaint logged with Super Service desk.");
    };
  }
}

// --- Workspace Shell (Admin & Enrolled Staff) ---
function renderWorkspaceShell() {
  const perms = effectivePermissions();
  const org = state.org || SUPER_SERVICE_DEFAULTS;
  const pendingReqCount = state.enrollmentRequests.filter((r) => r.status === "pending").length;
  const pendingAttCount = state.attendanceList.filter((a) => (a.reviewStatus || "pending_review") === "pending_review").length;

  const navItems = [
    { id: "dashboard", label: "Dashboard", badge: 0 },
    ...(state.isSuperAdmin ? [{ id: "admin", label: "Admin Console", badge: pendingReqCount }] : []),
    { id: "staff", label: "Staff & GPS Attendance", badge: perms.isAdmin ? pendingAttCount : 0 },
    ...(perms.isAdmin || perms.permDebts || perms.permBookings || perms.permTasks
      ? [{ id: "operations", label: "Operations", badge: 0 }] : []),
    ...(perms.isAdmin || perms.permClients || perms.permBilling
      ? [{ id: "billing", label: "Clients & Billing", badge: 0 }] : []),
  ];

  let bodyHtml = "";
  if (state.activeNav === "admin" && state.isSuperAdmin) {
    bodyHtml = renderAdminSection(perms);
  } else if (state.activeNav === "staff") {
    bodyHtml = renderStaffAndAttendanceSection(perms);
  } else if (state.activeNav === "operations") {
    bodyHtml = renderOperationsSection(perms);
  } else if (state.activeNav === "billing") {
    bodyHtml = renderClientsAndBillingSection(perms);
  } else {
    bodyHtml = renderDashboardSection(perms, pendingReqCount, pendingAttCount);
  }

  return `
    <div class="app-shell">
      <aside class="sidebar">
        <div class="sidebar-brand">
          <img src="./icons/super_service_logo.png" alt="Logo" />
          <div>
            <h2>${esc(org.companyName || SUPER_SERVICE_DEFAULTS.COMPANY_NAME)}</h2>
            <p>${esc(org.tagline || SUPER_SERVICE_DEFAULTS.TAGLINE)}</p>
          </div>
        </div>
        <nav class="nav-list">
          ${navItems.map((item) => `
            <button type="button" class="nav-btn ${state.activeNav === item.id ? "active" : ""}" data-nav="${item.id}">
              <span>${esc(item.label)}</span>
              ${item.badge > 0 ? `<span class="nav-badge">${item.badge}</span>` : ""}
            </button>
          `).join("")}
        </nav>
        <div style="font-size:11.5px;color:rgba(255,255,255,0.75);padding:8px;border-top:1px solid rgba(255,255,255,0.14);">
          <div><b>Signed in:</b> ${esc(state.user?.email)}</div>
          <div><b>GSTIN:</b> ${esc(org.gstin || SUPER_SERVICE_DEFAULTS.GSTIN)}</div>
        </div>
      </aside>

      <header class="topbar">
        <div class="topbar-title">
          <h1>${esc(navItems.find((n) => n.id === state.activeNav)?.label || "Dashboard")}</h1>
          <span>${esc(org.registeredOffice || SUPER_SERVICE_DEFAULTS.REGISTERED_OFFICE)}</span>
        </div>
        <div class="topbar-actions">
          ${state.isSuperAdmin ? `
            <button type="button" class="btn btn-outline btn-sm" id="toggle-preview-btn">
              ${state.adminPreviewMode === "admin" ? "Switch to Staff View" : "Resume Admin Oversight"}
            </button>
          ` : ""}
          ${deferredInstallPrompt ? `<button type="button" class="btn btn-outline btn-sm" id="install-pwa-btn">Install Windows App</button>` : ""}
          <span class="pill ${perms.isAdmin ? "brand" : ""}">${perms.isAdmin ? "ADMIN OVERSIGHT" : "STAFF PORTAL"}</span>
          <button type="button" class="btn btn-danger btn-sm" id="signout-btn">Sign Out</button>
        </div>
      </header>

      <main class="main-area">${bodyHtml}</main>
    </div>
  `;
}

function renderDashboardSection(perms, pendingReqCount, pendingAttCount) {
  const org = state.org || SUPER_SERVICE_DEFAULTS;
  const today = currentDateKey();
  const todayLogs = state.attendanceList.filter((a) => a.dateKey === today);
  const totalDebtDue = state.debtsList.reduce((acc, d) => acc + Math.max(0, Number(d.principalAmount || 0) - Number(d.recoveredAmount || 0)), 0);
  const totalBilled = state.invoicesList.reduce((acc, i) => acc + Number(i.totalAmount || 0), 0);
  const totalCollected = state.invoicesList.reduce((acc, i) => acc + Number(i.paidAmount || 0), 0);
  const openOps = state.bookingsList.filter((b) => !["completed", "cancelled"].includes(b.status)).length +
    state.serviceRequests.filter((r) => !["resolved", "closed"].includes(r.status)).length;

  return `
    <div class="card hero-card">
      <div>
        <h2>${esc(org.companyName || SUPER_SERVICE_DEFAULTS.COMPANY_NAME)} — Control Center</h2>
        <p>${esc(org.registeredOffice)} • GSTIN ${esc(org.gstin)} • Tel ${esc(org.phone)}</p>
      </div>
      <div class="row-gap">
        <button type="button" class="btn btn-outline btn-sm" data-nav="staff">Mark / Review GPS Attendance</button>
        ${perms.isAdmin ? `<button type="button" class="btn btn-success btn-sm" data-nav="admin">Admin Approvals</button>` : ""}
      </div>
    </div>

    ${perms.isAdmin && (pendingReqCount > 0 || pendingAttCount > 0) ? `
      <div class="grid-2">
        ${pendingReqCount > 0 ? `
          <div class="note-box warning row-between">
            <span><b>${pendingReqCount} Staff Self-Enrollment Request(s)</b> waiting for approval.</span>
            <button type="button" class="btn btn-primary btn-sm" data-nav="admin">Review Now</button>
          </div>
        ` : ""}
        ${pendingAttCount > 0 ? `
          <div class="note-box row-between">
            <span><b>${pendingAttCount} Attendance Log(s)</b> awaiting Admin review/edit.</span>
            <button type="button" class="btn btn-primary btn-sm" id="jump-att-review">Review Attendance</button>
          </div>
        ` : ""}
      </div>
    ` : ""}

    <div class="grid-4">
      <div class="metric-card">
        <span class="metric-label">Today's GPS Logs</span>
        <span class="metric-val tabular">${todayLogs.length}</span>
        <span class="metric-sub">${state.attendanceList.length} total records</span>
      </div>
      <div class="metric-card">
        <span class="metric-label">Debt Outstanding</span>
        <span class="metric-val tabular">${formatInr(totalDebtDue)}</span>
        <span class="metric-sub">${state.debtsList.length} cases</span>
      </div>
      <div class="metric-card">
        <span class="metric-label">Bookings &amp; Requests</span>
        <span class="metric-val tabular">${openOps}</span>
        <span class="metric-sub">${state.complaintsList.filter((c) => !["resolved", "closed"].includes(c.status)).length} open complaints</span>
      </div>
      <div class="metric-card">
        <span class="metric-label">Billing Collected</span>
        <span class="metric-val tabular">${formatInr(totalCollected)}</span>
        <span class="metric-sub">of ${formatInr(totalBilled)} billed</span>
      </div>
    </div>

    <div class="card">
      <div class="row-between" style="margin-bottom:10px;">
        <h3 style="margin:0;">Recent Attendance Activity</h3>
        <button type="button" class="btn btn-outline btn-sm" data-nav="staff">Open Attendance &amp; Reports</button>
      </div>
      ${state.attendanceList.length === 0 ? `<p style="color:var(--muted);margin:0;">No attendance check-ins recorded yet.</p>` : `
        <div class="table-wrap">
          <table>
            <thead><tr><th>Staff</th><th>Date &amp; In/Out</th><th>Status</th><th>GPS</th><th>Admin Review</th></tr></thead>
            <tbody>
              ${[...state.attendanceList].sort((a, b) => (b.checkInTimeMs || 0) - (a.checkInTimeMs || 0)).slice(0, 6).map((a) => `
                <tr>
                  <td><b>${esc(a.staffName)}</b></td>
                  <td class="tabular">${esc(a.dateKey)}<br><small>In: ${esc(formatTimeMs(a.checkInTimeMs))}${a.checkOutTimeMs ? ` • Out: ${esc(formatTimeMs(a.checkOutTimeMs))}` : ""}</small></td>
                  <td><span class="pill ${pillTone(a.status)}">${esc(a.status)}</span></td>
                  <td>${esc(a.addressLabel)}</td>
                  <td><span class="pill ${pillTone(a.reviewStatus || "pending_review")}">${esc(reviewLabel(a.reviewStatus))}</span></td>
                </tr>
              `).join("")}
            </tbody>
          </table>
        </div>
      `}
    </div>
  `;
}

function renderAdminSection(perms) {
  if (!perms.isAdmin) {
    return `<div class="note-box danger">Admin Oversight is currently paused in Staff Preview mode. Click "Resume Admin Oversight" in the top bar.</div>`;
  }
  const pendingReqs = state.enrollmentRequests.filter((r) => r.status === "pending");
  const roles = ["All", "Field Officer", "Facility Supervisor", "Technician", "Accounts", "Recovery Officer"];
  const q = state.staffSearch.trim().toLowerCase();
  const filteredStaff = state.staffList.filter((s) => {
    const rOk = state.staffRoleFilter === "All" || (s.role || "").toLowerCase() === state.staffRoleFilter.toLowerCase();
    const qOk = !q || [s.name, s.email, s.role, s.zone].some((f) => String(f || "").toLowerCase().includes(q));
    return rOk && qOk;
  });

  return `
    <div class="card">
      <div class="row-between" style="margin-bottom:12px;">
        <h3 style="margin:0;">Pending Staff Self-Enrollment Requests (${pendingReqs.length})</h3>
        <button type="button" class="btn btn-primary btn-sm" id="admin-add-staff-btn">+ Enroll Staff Directly</button>
      </div>
      ${pendingReqs.length === 0 ? `<div class="note-box success">No pending staff registrations right now.</div>` : `
        <div class="item-stack">
          ${pendingReqs.map((r) => `
            <div class="list-card">
              <div class="row-between">
                <div>
                  <b>${esc(r.name)}</b> <span class="pill">${esc(r.requestedRole)}</span>
                  <div style="font-size:12.5px;color:var(--muted);">${esc(r.email)} • ${esc(r.phone)} • Zone: ${esc(r.zone)}</div>
                  ${r.notes ? `<div style="font-size:12px;margin-top:4px;">${esc(r.notes)}</div>` : ""}
                </div>
                <div class="row-gap">
                  <select class="btn btn-outline btn-sm" id="approve-role-${esc(r.email)}">
                    ${roles.slice(1).map((role) => `<option value="${esc(role)}" ${r.requestedRole === role ? "selected" : ""}>${esc(role)}</option>`).join("")}
                  </select>
                  <button type="button" class="btn btn-success btn-sm" data-approve-req="${esc(r.email)}">Approve</button>
                  <button type="button" class="btn btn-danger btn-sm" data-reject-req="${esc(r.email)}">Decline</button>
                </div>
              </div>
            </div>
          `).join("")}
        </div>
      `}
    </div>

    <div class="card">
      <div class="row-between" style="margin-bottom:12px;">
        <h3 style="margin:0;">Enrolled Staff &amp; Granular Module Permissions (${filteredStaff.length})</h3>
        <input id="admin-staff-search" value="${esc(state.staffSearch)}" placeholder="Search name, email, role..." style="padding:8px 12px;border:1px solid var(--border);border-radius:10px;min-width:230px;" />
      </div>
      <div class="tabs-bar" style="margin-bottom:12px;">
        ${roles.map((r) => `<button type="button" class="tab-btn ${state.staffRoleFilter === r ? "active" : ""}" data-role-filter="${esc(r)}">${esc(r)}</button>`).join("")}
      </div>
      <div class="item-stack">
        ${filteredStaff.map((s) => `
          <div class="list-card">
            <div class="row-between">
              <div>
                <b>${esc(s.name)}</b> <span class="pill brand">${esc(s.role)}</span>
                <span class="pill ${s.isActive ? "success" : "danger"}">${s.isActive ? "Active" : "Paused"}</span>
                <div style="font-size:12.5px;color:var(--muted);margin-top:4px;">${esc(s.email)} • ${esc(s.phone)} • Zone: ${esc(s.zone)}</div>
              </div>
              <div class="row-gap">
                <button type="button" class="btn btn-outline btn-sm" data-toggle-staff-active="${esc(s.id)}">${s.isActive ? "Pause Access" : "Activate"}</button>
                <button type="button" class="btn btn-danger btn-sm" data-delete-staff="${esc(s.id)}">Remove</button>
              </div>
            </div>
            <div class="toggle-grid">
              ${[
                ["permAttendance", "GPS Attendance"],
                ["permClients", "Clients"],
                ["permBookings", "Bookings & Complaints"],
                ["permDebts", "Debt Recovery"],
                ["permTasks", "Tasks & Calendar"],
                ["permBilling", "Billing & Payments"],
              ].map(([k, label]) => `
                <label class="toggle-pill">
                  <span>${esc(label)}</span>
                  <input type="checkbox" data-staff-perm="${esc(s.id)}:${esc(k)}" ${s[k] ? "checked" : ""} />
                </label>
              `).join("")}
            </div>
          </div>
        `).join("")}
      </div>
    </div>
  `;
}

function renderStaffAndAttendanceSection(perms) {
  const uid = state.user?.uid || "";
  const ownProfile = state.staffList.find((s) => s.linkedUid === uid) || state.staffList[0];
  const canMark = perms.isAdmin || perms.permAttendance;
  const sortedAtt = [...state.attendanceList]
    .sort((a, b) => (b.checkInTimeMs || 0) - (a.checkInTimeMs || 0))
    .filter((a) => !perms.isAdmin || state.attendanceFilter === "all" || (a.reviewStatus || "pending_review") === state.attendanceFilter);

  return `
    <div class="tabs-bar">
      <button type="button" class="tab-btn ${state.staffSubTab === "directory" ? "active" : ""}" data-staff-tab="directory">Staff Roster (${state.staffList.length})</button>
      <button type="button" class="tab-btn ${state.staffSubTab === "attendance" ? "active" : ""}" data-staff-tab="attendance">GPS Attendance &amp; Review (${state.attendanceList.length})</button>
      <button type="button" class="tab-btn ${state.staffSubTab === "report" ? "active" : ""}" data-staff-tab="report">Monthly Report</button>
    </div>

    ${state.staffSubTab === "directory" ? `
      <div class="card">
        ${!perms.isAdmin ? `<div class="note-box admin" style="margin-bottom:12px;">Protected data: staff see only their own enrolled profile.</div>` : `
          <div class="row-between" style="margin-bottom:12px;">
            <h3 style="margin:0;">Enrolled Team Roster</h3>
            <button type="button" class="btn btn-primary btn-sm" id="roster-add-staff-btn">+ Enroll Staff Member</button>
          </div>
        `}
        <div class="table-wrap">
          <table>
            <thead><tr><th>Name</th><th>Role</th><th>Zone</th><th>Email</th><th>Phone</th><th>Status</th></tr></thead>
            <tbody>
              ${state.staffList.map((s) => `
                <tr>
                  <td><b>${esc(s.name)}</b></td>
                  <td>${esc(s.role)}</td>
                  <td>${esc(s.zone)}</td>
                  <td>${esc(s.email)}</td>
                  <td>${esc(s.phone)}</td>
                  <td><span class="pill ${s.isActive ? "success" : "danger"}">${s.isActive ? "Active" : "Paused"}</span></td>
                </tr>
              `).join("")}
            </tbody>
          </table>
        </div>
      </div>
    ` : ""}

    ${state.staffSubTab === "attendance" ? `
      ${canMark ? `
        <div class="card">
          <h3 style="margin-top:0;">${perms.isAdmin ? "Log GPS Attendance" : "Mark My GPS Attendance"}</h3>
          <form id="gps-checkin-form" class="form-grid">
            ${perms.isAdmin && state.staffList.length > 0 ? `
              <div class="field">
                <label>Staff Member</label>
                <select name="staffId">
                  <option value="">Admin Self (${esc(state.user?.displayName || state.user?.email)})</option>
                  ${state.staffList.map((s) => `<option value="${esc(s.id)}">${esc(s.name)} (${esc(s.role)})</option>`).join("")}
                </select>
              </div>
            ` : `
              <div class="field">
                <label>Marking Attendance As</label>
                <input value="${esc(ownProfile?.name || state.user?.displayName || state.user?.email)}" disabled />
              </div>
            `}
            <div class="field">
              <label>Attendance Type</label>
              <select name="status">
                <option value="present">Present</option>
                <option value="field_visit">Field Visit</option>
                <option value="late">Late</option>
                <option value="half_day">Half Day</option>
              </select>
            </div>
            <div class="field full">
              <label>Site / Visit Notes</label>
              <input name="notes" placeholder="Client site or field beat remarks" />
            </div>
            <div class="field full">
              <button type="submit" class="btn btn-primary">Capture Browser GPS &amp; Mark Attendance</button>
            </div>
          </form>
        </div>
      ` : `<div class="note-box danger">GPS attendance permission is disabled for your role.</div>`}

      <div class="card">
        <div class="row-between" style="margin-bottom:12px;">
          <h3 style="margin:0;">${perms.isAdmin ? "Admin Attendance Review & Audit" : "My Attendance Logs"}</h3>
          ${perms.isAdmin ? `
            <div class="row-gap">
              ${[
                ["all", "All"],
                ["pending_review", "Pending Review"],
                ["approved", "Approved"],
                ["edited", "Edited"],
                ["flagged", "Flagged"],
              ].map(([k, l]) => `<button type="button" class="tab-btn ${state.attendanceFilter === k ? "active" : ""}" data-att-filter="${k}">${l}</button>`).join("")}
            </div>
          ` : ""}
        </div>
        <div class="item-stack">
          ${sortedAtt.length === 0 ? `<p style="color:var(--muted);">No matching attendance logs.</p>` : sortedAtt.map((a) => `
            <div class="list-card">
              <div class="row-between">
                <div>
                  <b>${esc(a.staffName)}</b> • <span class="tabular">${esc(a.dateKey)}</span>
                </div>
                <div class="row-gap">
                  <span class="pill ${pillTone(a.status)}">${esc(a.status)}</span>
                  <span class="pill ${pillTone(a.reviewStatus || "pending_review")}">${esc(reviewLabel(a.reviewStatus))}</span>
                </div>
              </div>
              <div style="font-size:12.5px;color:var(--muted);">
                ${esc(a.addressLabel)} • Lat ${Number(a.latitude || 0).toFixed(4)}, Lng ${Number(a.longitude || 0).toFixed(4)}
                <br>In: <b>${esc(formatTimeMs(a.checkInTimeMs))}</b> ${a.checkOutTimeMs ? `• Out: <b>${esc(formatTimeMs(a.checkOutTimeMs))}</b>` : "• On Duty"}
              </div>
              ${a.notes ? `<div style="font-size:12.5px;">Staff Note: ${esc(a.notes)}</div>` : ""}
              ${a.adminRemarks ? `<div class="note-box admin">Admin Remarks: ${esc(a.adminRemarks)} ${a.reviewedBy ? `(${esc(a.reviewedBy)})` : ""}</div>` : ""}
              <div class="row-gap">
                ${!a.checkOutTimeMs && canMark && (perms.isAdmin || a.staffUid === uid) ? `
                  <button type="button" class="btn btn-outline btn-sm" data-att-checkout="${esc(a.id)}">Check Out</button>
                ` : ""}
                ${perms.isAdmin ? `
                  ${(a.reviewStatus || "pending_review") !== "approved" ? `<button type="button" class="btn btn-success btn-sm" data-att-approve="${esc(a.id)}">Approve</button>` : ""}
                  <button type="button" class="btn btn-primary btn-sm" data-att-edit="${esc(a.id)}">Review &amp; Edit</button>
                ` : ""}
              </div>
            </div>
          `).join("")}
        </div>
      </div>
    ` : ""}

    ${state.staffSubTab === "report" ? renderMonthlyReportTab() : ""}
  `;
}

function renderMonthlyReportTab() {
  const mk = state.monthKey;
  const rowsMap = new Map();
  state.attendanceList.filter((r) => r.monthKey === mk).forEach((r) => {
    const key = r.staffId || r.staffName;
    if (!rowsMap.has(key)) {
      rowsMap.set(key, { staffName: r.staffName, days: new Set(), present: 0, field: 0, late: 0, half: 0, hours: 0 });
    }
    const row = rowsMap.get(key);
    row.days.add(r.dateKey);
    if (r.status === "present") row.present += 1;
    if (r.status === "field_visit") row.field += 1;
    if (r.status === "late") row.late += 1;
    if (r.status === "half_day") row.half += 1;
    const hrs = r.checkOutTimeMs && r.checkOutTimeMs > r.checkInTimeMs
      ? (r.checkOutTimeMs - r.checkInTimeMs) / 3600000
      : (r.status === "half_day" ? 4 : 8);
    row.hours += hrs;
  });
  const rows = [...rowsMap.values()];

  return `
    <div class="card">
      <div class="row-between" style="margin-bottom:12px;">
        <h3 style="margin:0;">Automated Monthly Report (${esc(mk)})</h3>
        <div class="row-gap">
          <input type="month" id="report-month-input" value="${esc(mk)}" style="padding:7px 10px;border:1px solid var(--border);border-radius:10px;" />
          <button type="button" class="btn btn-primary btn-sm" id="export-csv-btn">Download CSV</button>
        </div>
      </div>
      ${rows.length === 0 ? `<p style="color:var(--muted);">No attendance entries for ${esc(mk)}.</p>` : `
        <div class="table-wrap">
          <table>
            <thead><tr><th>Staff</th><th>Days</th><th>Present</th><th>Field Visits</th><th>Late</th><th>Half Day</th><th>Est. Hours</th></tr></thead>
            <tbody>
              ${rows.map((r) => `
                <tr>
                  <td><b>${esc(r.staffName)}</b></td>
                  <td class="tabular">${r.days.size}</td>
                  <td class="tabular">${r.present}</td>
                  <td class="tabular">${r.field}</td>
                  <td class="tabular">${r.late}</td>
                  <td class="tabular">${r.half}</td>
                  <td class="tabular"><b>${r.hours.toFixed(1)}h</b></td>
                </tr>
              `).join("")}
            </tbody>
          </table>
        </div>
      `}
    </div>
  `;
}

function renderOperationsSection(perms) {
  const subTabs = [
    ...(perms.isAdmin || perms.permDebts ? [["debts", `Debts (${state.debtsList.length})`]] : []),
    ...(perms.isAdmin || perms.permBookings ? [
      ["bookings", `Bookings (${state.bookingsList.length})`],
      ["requests", `Requests (${state.serviceRequests.length})`],
      ["complaints", `Complaints (${state.complaintsList.length})`],
    ] : []),
    ...(perms.isAdmin || perms.permTasks ? [["tasks", `Tasks & Calendar (${state.tasksList.length})`]] : []),
  ];
  if (subTabs.length === 0) return `<div class="note-box danger">No operations modules enabled for your account.</div>`;
  if (!subTabs.some(([id]) => id === state.opsSubTab)) state.opsSubTab = subTabs[0][0];

  return `
    <div class="tabs-bar">
      ${subTabs.map(([id, label]) => `<button type="button" class="tab-btn ${state.opsSubTab === id ? "active" : ""}" data-ops-tab="${id}">${esc(label)}</button>`).join("")}
    </div>
    ${state.opsSubTab === "debts" ? `
      <div class="card">
        <div class="row-between" style="margin-bottom:12px;">
          <h3 style="margin:0;">Debt Recovery Cases</h3>
          <button type="button" class="btn btn-primary btn-sm" id="new-debt-btn">+ New Debt Case</button>
        </div>
        <div class="item-stack">
          ${state.debtsList.map((d) => `
            <div class="list-card">
              <div class="row-between">
                <b>${esc(d.caseCode)} — ${esc(d.debtorName)}</b>
                <span class="pill ${pillTone(d.status)}">${esc(d.status)}</span>
              </div>
              <div class="tabular" style="font-size:13px;">Creditor: ${esc(d.clientCreditorName)} • Principal ${formatInr(d.principalAmount)} • Recovered ${formatInr(d.recoveredAmount)}</div>
              <div class="row-gap">
                ${d.status !== "settled" ? `<button type="button" class="btn btn-success btn-sm" data-settle-debt="${esc(d.id)}">Mark Settled</button>` : ""}
              </div>
            </div>
          `).join("") || `<p style="color:var(--muted);">No debt cases recorded.</p>`}
        </div>
      </div>
    ` : ""}
    ${state.opsSubTab === "bookings" ? `
      <div class="card">
        <h3 style="margin-top:0;">Service Bookings</h3>
        <div class="item-stack">
          ${state.bookingsList.map((b) => `
            <div class="list-card">
              <div class="row-between">
                <b>${esc(b.clientName)} — ${esc(b.serviceType)}</b>
                <span class="pill ${pillTone(b.status)}">${esc(b.status)}</span>
              </div>
              <div style="font-size:12.5px;color:var(--muted);">${esc(b.scheduledDateKey)} ${esc(b.timeSlot)} • ${esc(b.location)} • ${esc(b.clientPhone)}</div>
              <div class="row-gap">
                ${b.status === "pending" ? `<button type="button" class="btn btn-primary btn-sm" data-booking-status="${esc(b.id)}:confirmed">Confirm</button>` : ""}
                ${!["completed", "cancelled"].includes(b.status) ? `<button type="button" class="btn btn-success btn-sm" data-booking-status="${esc(b.id)}:completed">Complete</button>` : ""}
              </div>
            </div>
          `).join("") || `<p style="color:var(--muted);">No service bookings.</p>`}
        </div>
      </div>
    ` : ""}
    ${state.opsSubTab === "requests" ? `
      <div class="card">
        <h3 style="margin-top:0;">Service Requests</h3>
        <div class="item-stack">
          ${state.serviceRequests.map((r) => `
            <div class="list-card">
              <div class="row-between">
                <b>${esc(r.requestCode)} — ${esc(r.title)}</b>
                <span class="pill ${pillTone(r.status)}">${esc(r.status)}</span>
              </div>
              <div style="font-size:12.5px;color:var(--muted);">${esc(r.clientName)} (${esc(r.clientPhone)}) • ${esc(r.category)}</div>
              <div class="row-gap">
                ${!["resolved", "closed"].includes(r.status) ? `<button type="button" class="btn btn-success btn-sm" data-req-status="${esc(r.id)}:resolved">Resolve</button>` : ""}
              </div>
            </div>
          `).join("") || `<p style="color:var(--muted);">No service requests.</p>`}
        </div>
      </div>
    ` : ""}
    ${state.opsSubTab === "complaints" ? `
      <div class="card">
        <h3 style="margin-top:0;">Service Work Complaints</h3>
        <div class="item-stack">
          ${state.complaintsList.map((c) => `
            <div class="list-card">
              <div class="row-between">
                <b>${esc(c.complaintCode)} — ${esc(c.subject)}</b>
                <span class="pill ${pillTone(c.status)}">${esc(c.status)}</span>
              </div>
              <div style="font-size:12.5px;color:var(--muted);">${esc(c.clientName)} (${esc(c.clientPhone)}) • ${esc(c.description)}</div>
              ${c.resolutionNote ? `<div class="note-box success">Resolution: ${esc(c.resolutionNote)}</div>` : ""}
              ${!["resolved", "closed"].includes(c.status) ? `<button type="button" class="btn btn-success btn-sm" data-resolve-complaint="${esc(c.id)}">Resolve Complaint</button>` : ""}
            </div>
          `).join("") || `<p style="color:var(--muted);">No complaints logged.</p>`}
        </div>
      </div>
    ` : ""}
    ${state.opsSubTab === "tasks" ? `
      <div class="card">
        <div class="row-between" style="margin-bottom:12px;">
          <h3 style="margin:0;">Tasks &amp; Schedule</h3>
          <button type="button" class="btn btn-primary btn-sm" id="new-task-btn">+ New Task</button>
        </div>
        <div class="item-stack">
          ${state.tasksList.map((t) => `
            <div class="list-card">
              <div class="row-between">
                <b>${esc(t.title)}</b>
                <span class="pill ${pillTone(t.status)}">${esc(t.status)}</span>
              </div>
              <div style="font-size:12.5px;color:var(--muted);">Due ${esc(t.dueDateKey)} ${esc(t.dueTime)} • ${esc(t.category)} • ${esc(t.priority)}</div>
              ${t.status !== "done" ? `<button type="button" class="btn btn-success btn-sm" data-done-task="${esc(t.id)}">Mark Done</button>` : ""}
            </div>
          `).join("") || `<p style="color:var(--muted);">No tasks created yet.</p>`}
        </div>
      </div>
    ` : ""}
  `;
}

function renderClientsAndBillingSection(perms) {
  const subTabs = [
    ...(perms.isAdmin || perms.permClients ? [["clients", `Clients (${state.clientsList.length})`]] : []),
    ...(perms.isAdmin || perms.permBilling ? [["invoices", `Invoices & Payments (${state.invoicesList.length})`]] : []),
  ];
  if (subTabs.length === 0) return `<div class="note-box danger">Clients &amp; Billing are restricted for your role.</div>`;
  if (!subTabs.some(([id]) => id === state.billingSubTab)) state.billingSubTab = subTabs[0][0];

  return `
    <div class="tabs-bar">
      ${subTabs.map(([id, label]) => `<button type="button" class="tab-btn ${state.billingSubTab === id ? "active" : ""}" data-billing-tab="${id}">${esc(label)}</button>`).join("")}
    </div>
    ${state.billingSubTab === "clients" ? `
      <div class="card">
        <div class="row-between" style="margin-bottom:12px;">
          <h3 style="margin:0;">Clients Directory &amp; Outreach</h3>
          <button type="button" class="btn btn-primary btn-sm" id="new-client-btn">+ Add Client</button>
        </div>
        <div class="item-stack">
          ${state.clientsList.map((c) => `
            <div class="list-card">
              <div class="row-between">
                <b>${esc(c.name)} ${c.companyName ? `(${esc(c.companyName)})` : ""}</b>
                <span class="pill ${pillTone(c.projectStatus)}">${esc(c.projectStatus)}</span>
              </div>
              <div style="font-size:12.5px;color:var(--muted);">${esc(c.phone)} • ${esc(c.email)} • ${esc(c.serviceCategory)}</div>
              ${c.lastUpdateNote ? `<div style="font-size:12.5px;">Last update: ${esc(c.lastUpdateNote)}</div>` : ""}
            </div>
          `).join("") || `<p style="color:var(--muted);">No clients added yet.</p>`}
        </div>
      </div>
    ` : ""}
    ${state.billingSubTab === "invoices" ? `
      <div class="card">
        <div class="row-between" style="margin-bottom:12px;">
          <h3 style="margin:0;">GST Invoices &amp; Integrated Payments</h3>
          <button type="button" class="btn btn-primary btn-sm" id="new-invoice-btn">+ Create Invoice</button>
        </div>
        <div class="item-stack">
          ${state.invoicesList.map((inv) => {
            const due = Math.max(0, Number(inv.totalAmount || 0) - Number(inv.paidAmount || 0));
            return `
              <div class="list-card">
                <div class="row-between">
                  <b>${esc(inv.invoiceNumber)} — ${esc(inv.clientName)}</b>
                  <span class="pill ${pillTone(inv.status)}">${esc(inv.status)}</span>
                </div>
                <div class="tabular" style="font-size:13px;">Total: ${formatInr(inv.totalAmount)} • Paid: ${formatInr(inv.paidAmount)} • Due: <b>${formatInr(due)}</b></div>
                ${inv.status !== "paid" && due > 0.01 ? `<button type="button" class="btn btn-success btn-sm" data-pay-invoice="${esc(inv.id)}">Record Payment</button>` : ""}
              </div>
            `;
          }).join("") || `<p style="color:var(--muted);">No invoices generated yet.</p>`}
        </div>
      </div>
    ` : ""}
  `;
}

// --- Workspace Events & Modals ---
function bindWorkspaceEvents() {
  const orgId = SUPER_SERVICE_DEFAULTS.ORG_ID;
  const perms = effectivePermissions();

  document.querySelectorAll("[data-nav]").forEach((btn) => {
    btn.onclick = () => {
      state.activeNav = btn.dataset.nav;
      render();
    };
  });

  const signout = document.getElementById("signout-btn");
  if (signout) signout.onclick = handleSignOut;

  const previewBtn = document.getElementById("toggle-preview-btn");
  if (previewBtn) {
    previewBtn.onclick = () => {
      state.adminPreviewMode = state.adminPreviewMode === "admin" ? "staff" : "admin";
      if (state.adminPreviewMode === "staff" && state.activeNav === "admin") state.activeNav = "dashboard";
      render();
    };
  }

  const jumpAtt = document.getElementById("jump-att-review");
  if (jumpAtt) {
    jumpAtt.onclick = () => {
      state.activeNav = "staff";
      state.staffSubTab = "attendance";
      state.attendanceFilter = "pending_review";
      render();
    };
  }

  const installBtn = document.getElementById("install-pwa-btn");
  if (installBtn && deferredInstallPrompt) {
    installBtn.onclick = async () => {
      deferredInstallPrompt.prompt();
      await deferredInstallPrompt.userChoice;
      deferredInstallPrompt = null;
      render();
    };
  }

  // Admin Console events
  const searchInput = document.getElementById("admin-staff-search");
  if (searchInput) {
    searchInput.oninput = (e) => {
      state.staffSearch = e.target.value;
      render();
      const again = document.getElementById("admin-staff-search");
      if (again) {
        again.focus();
        again.setSelectionRange(state.staffSearch.length, state.staffSearch.length);
      }
    };
  }
  document.querySelectorAll("[data-role-filter]").forEach((btn) => {
    btn.onclick = () => { state.staffRoleFilter = btn.dataset.roleFilter; render(); };
  });
  document.querySelectorAll("[data-approve-req]").forEach((btn) => {
    btn.onclick = async () => {
      const email = btn.dataset.approveReq;
      const req = state.enrollmentRequests.find((r) => r.email === email);
      const roleEl = document.getElementById(`approve-role-${email}`);
      if (req) await approveEnrollmentRequest(req, roleEl ? roleEl.value : req.requestedRole, false);
    };
  });
  document.querySelectorAll("[data-reject-req]").forEach((btn) => {
    btn.onclick = () => rejectEnrollmentRequest(btn.dataset.rejectReq);
  });
  document.querySelectorAll("[data-toggle-staff-active]").forEach((btn) => {
    btn.onclick = async () => {
      const s = state.staffList.find((x) => x.id === btn.dataset.toggleStaffActive);
      if (s) await saveStaffMember({ ...s, isActive: !s.isActive });
    };
  });
  document.querySelectorAll("[data-delete-staff]").forEach((btn) => {
    btn.onclick = async () => {
      const s = state.staffList.find((x) => x.id === btn.dataset.deleteStaff);
      if (s) await deleteStaffMember(s);
    };
  });
  document.querySelectorAll("[data-staff-perm]").forEach((chk) => {
    chk.onchange = async () => {
      const [id, key] = chk.dataset.staffPerm.split(":");
      const s = state.staffList.find((x) => x.id === id);
      if (s) await saveStaffMember({ ...s, [key]: chk.checked });
    };
  });
  const addStaffBtns = [document.getElementById("admin-add-staff-btn"), document.getElementById("roster-add-staff-btn")].filter(Boolean);
  addStaffBtns.forEach((btn) => { btn.onclick = openEnrollStaffModal; });

  // Staff & GPS Attendance tabs
  document.querySelectorAll("[data-staff-tab]").forEach((btn) => {
    btn.onclick = () => { state.staffSubTab = btn.dataset.staffTab; render(); };
  });
  document.querySelectorAll("[data-att-filter]").forEach((btn) => {
    btn.onclick = () => { state.attendanceFilter = btn.dataset.attFilter; render(); };
  });
  const gpsForm = document.getElementById("gps-checkin-form");
  if (gpsForm) {
    gpsForm.onsubmit = async (e) => {
      e.preventDefault();
      try {
        const fd = Object.fromEntries(new FormData(gpsForm).entries());
        const target = perms.isAdmin && fd.staffId ? state.staffList.find((s) => s.id === fd.staffId) : state.staffList.find((s) => s.linkedUid === state.user?.uid) || state.staffList[0];
        await markGpsAttendance({
          staffId: target?.id || state.user?.uid || "",
          staffName: target?.name || state.user?.displayName || state.user?.email || "",
          status: fd.status,
          notes: fd.notes || "",
        });
        gpsForm.reset();
      } catch (err) {
        toast(err.message || "Failed to capture GPS attendance.", true);
      }
    };
  }
  document.querySelectorAll("[data-att-checkout]").forEach((btn) => {
    btn.onclick = async () => {
      const rec = state.attendanceList.find((a) => a.id === btn.dataset.attCheckout);
      if (rec) await checkOutAttendance(rec);
    };
  });
  document.querySelectorAll("[data-att-approve]").forEach((btn) => {
    btn.onclick = async () => {
      const rec = state.attendanceList.find((a) => a.id === btn.dataset.attApprove);
      if (rec) {
        await adminReviewEditAttendance(rec, {
          staffName: rec.staffName,
          status: rec.status,
          checkInTimeMs: rec.checkInTimeMs,
          checkOutTimeMs: rec.checkOutTimeMs || null,
          addressLabel: rec.addressLabel,
          notes: rec.notes || "",
          reviewStatus: "approved",
          adminRemarks: rec.adminRemarks || "Verified by Admin",
        });
      }
    };
  });
  document.querySelectorAll("[data-att-edit]").forEach((btn) => {
    btn.onclick = () => {
      const rec = state.attendanceList.find((a) => a.id === btn.dataset.attEdit);
      if (rec) openEditAttendanceModal(rec);
    };
  });
  const monthInput = document.getElementById("report-month-input");
  if (monthInput) {
    monthInput.onchange = (e) => { state.monthKey = e.target.value || currentMonthKey(); render(); };
  }
  const csvBtn = document.getElementById("export-csv-btn");
  if (csvBtn) {
    csvBtn.onclick = () => downloadAttendanceCsv(state.monthKey);
  }

  // Operations & Billing events
  document.querySelectorAll("[data-ops-tab]").forEach((btn) => {
    btn.onclick = () => { state.opsSubTab = btn.dataset.opsTab; render(); };
  });
  document.querySelectorAll("[data-billing-tab]").forEach((btn) => {
    btn.onclick = () => { state.billingSubTab = btn.dataset.billingTab; render(); };
  });

  const newDebtBtn = document.getElementById("new-debt-btn");
  if (newDebtBtn) newDebtBtn.onclick = openNewDebtModal;
  document.querySelectorAll("[data-settle-debt]").forEach((btn) => {
    btn.onclick = async () => {
      const d = state.debtsList.find((x) => x.id === btn.dataset.settleDebt);
      if (!d) return;
      await updateDoc(doc(db, "organizations", orgId, "debts", d.id), {
        recoveredAmount: d.principalAmount,
        status: "settled",
        lastFollowUpNote: "Settled from Web Portal",
        updatedAt: serverTimestamp(),
      });
      toast("Debt case settled.");
    };
  });
  document.querySelectorAll("[data-booking-status]").forEach((btn) => {
    btn.onclick = async () => {
      const [id, status] = btn.dataset.bookingStatus.split(":");
      await updateDoc(doc(db, "organizations", orgId, "bookings", id), { status, updatedAt: serverTimestamp() });
      toast(`Booking updated to ${status}`);
    };
  });
  document.querySelectorAll("[data-req-status]").forEach((btn) => {
    btn.onclick = async () => {
      const [id, status] = btn.dataset.reqStatus.split(":");
      await updateDoc(doc(db, "organizations", orgId, "serviceRequests", id), { status, updatedAt: serverTimestamp() });
      toast(`Request updated to ${status}`);
    };
  });
  document.querySelectorAll("[data-resolve-complaint]").forEach((btn) => {
    btn.onclick = () => {
      const c = state.complaintsList.find((x) => x.id === btn.dataset.resolveComplaint);
      if (!c) return;
      openModal(
        `Resolve Complaint ${c.complaintCode}`,
        `<form id="resolve-cmp-form" class="form-grid">
          <div class="field full"><label>Resolution Note*</label><textarea name="note" rows="3" required></textarea></div>
          <div class="field full"><button type="submit" class="btn btn-success">Mark Resolved</button></div>
        </form>`,
        () => {
          document.getElementById("resolve-cmp-form").onsubmit = async (e) => {
            e.preventDefault();
            const note = new FormData(e.target).get("note");
            await updateDoc(doc(db, "organizations", orgId, "serviceComplaints", c.id), {
              status: "resolved",
              resolutionNote: String(note || "").trim(),
              updatedAt: serverTimestamp(),
            });
            closeModal();
            toast("Complaint resolved.");
          };
        }
      );
    };
  });
  const newTaskBtn = document.getElementById("new-task-btn");
  if (newTaskBtn) newTaskBtn.onclick = openNewTaskModal;
  document.querySelectorAll("[data-done-task]").forEach((btn) => {
    btn.onclick = async () => {
      await updateDoc(doc(db, "organizations", orgId, "tasks", btn.dataset.doneTask), {
        status: "done",
        updatedAt: serverTimestamp(),
      });
      toast("Task completed.");
    };
  });
  const newClientBtn = document.getElementById("new-client-btn");
  if (newClientBtn) newClientBtn.onclick = openNewClientModal;
  const newInvBtn = document.getElementById("new-invoice-btn");
  if (newInvBtn) newInvBtn.onclick = openNewInvoiceModal;
  document.querySelectorAll("[data-pay-invoice]").forEach((btn) => {
    btn.onclick = () => {
      const inv = state.invoicesList.find((i) => i.id === btn.dataset.payInvoice);
      if (inv) openPayInvoiceModal(inv);
    };
  });
}

function openEnrollStaffModal() {
  openModal(
    "Enroll Staff Member",
    `<form id="enroll-staff-form" class="form-grid">
      <div class="field"><label>Full Name*</label><input name="name" required /></div>
      <div class="field"><label>Phone*</label><input name="phone" minlength="3" required /></div>
      <div class="field full"><label>Google Email*</label><input type="email" name="email" required /></div>
      <div class="field"><label>Role*</label>
        <select name="role">
          <option value="Field Officer">Field Officer</option>
          <option value="Facility Supervisor">Facility Supervisor</option>
          <option value="Technician">Technician</option>
          <option value="Accounts">Accounts</option>
          <option value="Recovery Officer">Recovery Officer</option>
        </select>
      </div>
      <div class="field"><label>Zone</label><input name="zone" value="Kolkata Central" /></div>
      <div class="field full"><label><input type="checkbox" name="permBilling" /> Allow Billing &amp; Payments</label></div>
      <div class="field full"><button type="submit" class="btn btn-primary">Save &amp; Enroll Staff</button></div>
    </form>`,
    () => {
      document.getElementById("enroll-staff-form").onsubmit = async (e) => {
        e.preventDefault();
        try {
          const fd = new FormData(e.target);
          await saveStaffMember({
            name: fd.get("name"),
            phone: fd.get("phone"),
            email: fd.get("email"),
            role: fd.get("role"),
            zone: fd.get("zone"),
            isActive: true,
            permStaff: false,
            permAttendance: true,
            permClients: true,
            permBookings: true,
            permDebts: true,
            permTasks: true,
            permBilling: !!fd.get("permBilling"),
            permSettings: false,
          });
          closeModal();
        } catch (err) {
          toast(err.message, true);
        }
      };
    }
  );
}

function openEditAttendanceModal(rec) {
  openModal(
    `Review & Edit Attendance (${rec.staffName})`,
    `<form id="edit-att-form" class="form-grid">
      <div class="field"><label>Attendance Status</label>
        <select name="status">
          ${["present", "field_visit", "late", "half_day"].map((s) => `<option value="${s}" ${rec.status === s ? "selected" : ""}>${s}</option>`).join("")}
        </select>
      </div>
      <div class="field"><label>Admin Review Decision</label>
        <select name="reviewStatus">
          ${["edited", "approved", "flagged", "pending_review"].map((s) => `<option value="${s}" ${(rec.reviewStatus === "pending_review" ? "edited" : rec.reviewStatus) === s ? "selected" : ""}>${reviewLabel(s)}</option>`).join("")}
        </select>
      </div>
      <div class="field"><label>Check-In Time (HH:mm)</label><input name="inHm" value="${esc(formatHhMm(rec.checkInTimeMs))}" required /></div>
      <div class="field"><label>Check-Out Time (HH:mm, optional)</label><input name="outHm" value="${rec.checkOutTimeMs ? esc(formatHhMm(rec.checkOutTimeMs)) : ""}" /></div>
      <div class="field full"><label>Location Label</label><input name="addressLabel" value="${esc(rec.addressLabel)}" required /></div>
      <div class="field full"><label>Staff Notes</label><input name="notes" value="${esc(rec.notes || "")}" /></div>
      <div class="field full"><label>Admin Remarks</label><textarea name="adminRemarks" rows="2">${esc(rec.adminRemarks || "")}</textarea></div>
      <div class="field full row-between">
        <button type="button" class="btn btn-danger" id="del-att-btn">Delete Entry</button>
        <button type="submit" class="btn btn-primary">Save Review &amp; Changes</button>
      </div>
    </form>`,
    () => {
      document.getElementById("del-att-btn").onclick = async () => {
        await deleteAttendance(rec.id);
        closeModal();
      };
      document.getElementById("edit-att-form").onsubmit = async (e) => {
        e.preventDefault();
        const fd = Object.fromEntries(new FormData(e.target).entries());
        const newIn = parseHhMmOnBase(rec.checkInTimeMs, fd.inHm);
        const newOut = fd.outHm.trim() ? parseHhMmOnBase(rec.checkOutTimeMs || newIn, fd.outHm) : null;
        await adminReviewEditAttendance(rec, {
          staffName: rec.staffName,
          status: fd.status,
          checkInTimeMs: newIn,
          checkOutTimeMs: newOut,
          addressLabel: fd.addressLabel,
          notes: fd.notes,
          reviewStatus: fd.reviewStatus,
          adminRemarks: fd.adminRemarks,
        });
        closeModal();
      };
    }
  );
}

function openNewDebtModal() {
  const orgId = SUPER_SERVICE_DEFAULTS.ORG_ID;
  const uid = auth.currentUser.uid;
  openModal(
    "New Debt Recovery Case",
    `<form id="new-debt-form" class="form-grid">
      <div class="field"><label>Case Code*</label><input name="caseCode" value="DBT-${Math.floor(100 + Math.random() * 900)}" required /></div>
      <div class="field"><label>Debtor Name*</label><input name="debtorName" required /></div>
      <div class="field"><label>Debtor Phone*</label><input name="debtorPhone" minlength="3" required /></div>
      <div class="field"><label>Creditor / Client*</label><input name="clientCreditorName" required /></div>
      <div class="field"><label>Principal (INR)*</label><input type="number" name="principalAmount" min="0" step="0.01" required /></div>
      <div class="field"><label>Due Date*</label><input type="date" name="dueDateKey" value="${esc(state.dateKey)}" required /></div>
      <div class="field full"><button type="submit" class="btn btn-primary">Save Debt Case</button></div>
    </form>`,
    () => {
      document.getElementById("new-debt-form").onsubmit = async (e) => {
        e.preventDefault();
        const fd = Object.fromEntries(new FormData(e.target).entries());
        await addDoc(collection(db, "organizations", orgId, "debts"), {
          ownerUid: orgId,
          memberUids: [orgId, uid],
          caseCode: fd.caseCode.trim(),
          debtorName: fd.debtorName.trim(),
          debtorPhone: fd.debtorPhone.trim(),
          clientCreditorName: fd.clientCreditorName.trim(),
          principalAmount: Number(fd.principalAmount || 0),
          recoveredAmount: 0,
          dueDateKey: fd.dueDateKey,
          assignedStaffId: "",
          assignedStaffName: "",
          priority: "high",
          status: "open",
          lastFollowUpNote: "",
          createdAt: serverTimestamp(),
          updatedAt: serverTimestamp(),
        });
        closeModal();
        toast("Debt case saved.");
      };
    }
  );
}

function openNewTaskModal() {
  const orgId = SUPER_SERVICE_DEFAULTS.ORG_ID;
  const uid = auth.currentUser.uid;
  openModal(
    "New Operational Task",
    `<form id="new-task-form" class="form-grid">
      <div class="field full"><label>Title*</label><input name="title" required /></div>
      <div class="field"><label>Due Date*</label><input type="date" name="dueDateKey" value="${esc(state.dateKey)}" required /></div>
      <div class="field"><label>Due Time</label><input name="dueTime" value="10:30" /></div>
      <div class="field"><label>Category</label>
        <select name="category"><option value="facility_audit">Facility Audit</option><option value="debt_visit">Debt Visit</option><option value="client_call">Client Call</option><option value="billing">Billing</option><option value="admin">Admin</option></select>
      </div>
      <div class="field"><label>Priority</label>
        <select name="priority"><option value="medium">Medium</option><option value="high">High</option><option value="low">Low</option></select>
      </div>
      <div class="field full"><label>Description</label><textarea name="description" rows="2"></textarea></div>
      <div class="field full"><button type="submit" class="btn btn-primary">Create Task</button></div>
    </form>`,
    () => {
      document.getElementById("new-task-form").onsubmit = async (e) => {
        e.preventDefault();
        const fd = Object.fromEntries(new FormData(e.target).entries());
        await addDoc(collection(db, "organizations", orgId, "tasks"), {
          ownerUid: orgId,
          memberUids: [orgId, uid],
          title: fd.title.trim(),
          description: fd.description.trim(),
          dueDateKey: fd.dueDateKey,
          dueTime: fd.dueTime.trim() || "10:00",
          category: fd.category,
          priority: fd.priority,
          assignedStaffId: "",
          assignedStaffName: "",
          status: "todo",
          createdAt: serverTimestamp(),
          updatedAt: serverTimestamp(),
        });
        closeModal();
        toast("Task created.");
      };
    }
  );
}

function openNewClientModal() {
  const orgId = SUPER_SERVICE_DEFAULTS.ORG_ID;
  const uid = auth.currentUser.uid;
  openModal(
    "Add Client",
    `<form id="new-client-form" class="form-grid">
      <div class="field"><label>Client Name*</label><input name="name" required /></div>
      <div class="field"><label>Company</label><input name="companyName" /></div>
      <div class="field"><label>Phone*</label><input name="phone" minlength="3" required /></div>
      <div class="field"><label>Email</label><input type="email" name="email" /></div>
      <div class="field full"><label>Service Category</label><input name="serviceCategory" value="Facility Management" /></div>
      <div class="field full"><button type="submit" class="btn btn-primary">Save Client</button></div>
    </form>`,
    () => {
      document.getElementById("new-client-form").onsubmit = async (e) => {
        e.preventDefault();
        const fd = Object.fromEntries(new FormData(e.target).entries());
        await addDoc(collection(db, "organizations", orgId, "clients"), {
          ownerUid: orgId,
          memberUids: [orgId, uid],
          name: fd.name.trim(),
          companyName: fd.companyName.trim(),
          phone: fd.phone.trim(),
          email: fd.email.trim(),
          address: "",
          serviceCategory: fd.serviceCategory.trim() || "Facility Management",
          projectStatus: "active",
          lastUpdateNote: "",
          lastContactedAtMs: 0,
          createdAt: serverTimestamp(),
          updatedAt: serverTimestamp(),
        });
        closeModal();
        toast("Client saved.");
      };
    }
  );
}

function openNewInvoiceModal() {
  const orgId = SUPER_SERVICE_DEFAULTS.ORG_ID;
  const uid = auth.currentUser.uid;
  openModal(
    "Create GST Invoice",
    `<form id="new-inv-form" class="form-grid">
      <div class="field"><label>Invoice #*</label><input name="invoiceNumber" value="SS-${new Date().getFullYear()}-${Math.floor(100 + Math.random() * 900)}" required /></div>
      <div class="field"><label>Client Name*</label><input name="clientName" required /></div>
      <div class="field full"><label>Description*</label><input name="description" required /></div>
      <div class="field"><label>Subtotal (INR)*</label><input type="number" name="subtotalAmount" min="1" step="0.01" required /></div>
      <div class="field"><label>GST %*</label><input type="number" name="gstPercent" value="18" min="0" max="100" required /></div>
      <div class="field full"><label>Due Date*</label><input type="date" name="dueDateKey" value="${esc(state.dateKey)}" required /></div>
      <div class="field full"><button type="submit" class="btn btn-primary">Generate Invoice</button></div>
    </form>`,
    () => {
      document.getElementById("new-inv-form").onsubmit = async (e) => {
        e.preventDefault();
        const fd = Object.fromEntries(new FormData(e.target).entries());
        const sub = Number(fd.subtotalAmount || 0);
        const gst = Number(fd.gstPercent || 18);
        const total = Number((sub * (1 + gst / 100)).toFixed(2));
        await addDoc(collection(db, "organizations", orgId, "invoices"), {
          ownerUid: orgId,
          memberUids: [orgId, uid],
          invoiceNumber: fd.invoiceNumber.trim(),
          clientName: fd.clientName.trim(),
          clientGstin: "",
          description: fd.description.trim(),
          subtotalAmount: sub,
          gstPercent: gst,
          totalAmount: total,
          paidAmount: 0,
          dueDateKey: fd.dueDateKey,
          status: "sent",
          paymentMethod: "",
          paymentReference: "",
          paidAtMs: 0,
          createdAt: serverTimestamp(),
          updatedAt: serverTimestamp(),
        });
        closeModal();
        toast("GST Invoice created.");
      };
    }
  );
}

function openPayInvoiceModal(inv) {
  const orgId = SUPER_SERVICE_DEFAULTS.ORG_ID;
  const uid = auth.currentUser.uid;
  const due = Math.max(0, Number(inv.totalAmount || 0) - Number(inv.paidAmount || 0));
  openModal(
    `Record Payment (${inv.invoiceNumber})`,
    `<form id="pay-inv-form" class="form-grid">
      <div class="field"><label>Amount (INR)*</label><input type="number" name="amount" value="${due}" max="${due}" min="1" step="0.01" required /></div>
      <div class="field"><label>Method</label>
        <select name="method"><option value="upi">UPI</option><option value="bank_transfer">Bank Transfer</option><option value="cash">Cash</option><option value="card">Card</option><option value="cheque">Cheque</option></select>
      </div>
      <div class="field full"><label>Reference #</label><input name="referenceNumber" required /></div>
      <div class="field full"><label>Notes</label><input name="notes" /></div>
      <div class="field full"><button type="submit" class="btn btn-success">Process Payment</button></div>
    </form>`,
    () => {
      document.getElementById("pay-inv-form").onsubmit = async (e) => {
        e.preventDefault();
        const fd = Object.fromEntries(new FormData(e.target).entries());
        const amt = Number(fd.amount || 0);
        const newPaid = Math.min(Number(inv.totalAmount || 0), Number(inv.paidAmount || 0) + amt);
        const newStatus = newPaid + 0.01 >= Number(inv.totalAmount || 0) ? "paid" : "partial";
        const batch = writeBatch(db);
        batch.update(doc(db, "organizations", orgId, "invoices", inv.id), {
          paidAmount: newPaid,
          status: newStatus,
          paymentMethod: fd.method,
          paymentReference: fd.referenceNumber.trim(),
          paidAtMs: Date.now(),
          updatedAt: serverTimestamp(),
        });
        batch.set(doc(collection(db, "organizations", orgId, "payments")), {
          ownerUid: orgId,
          memberUids: [orgId, uid],
          invoiceId: inv.id,
          invoiceNumber: inv.invoiceNumber,
          clientName: inv.clientName,
          amount: amt,
          method: fd.method,
          referenceNumber: fd.referenceNumber.trim(),
          recordedByUid: uid,
          recordedByName: state.user?.displayName || state.user?.email || "Staff",
          notes: String(fd.notes || "").trim(),
          createdAt: serverTimestamp(),
          updatedAt: serverTimestamp(),
        });
        await batch.commit();
        closeModal();
        toast("Payment recorded.");
      };
    }
  );
}

function downloadAttendanceCsv(monthKey) {
  const rows = state.attendanceList
    .filter((a) => a.monthKey === monthKey)
    .map((a) => [
      a.dateKey,
      a.staffName,
      a.status,
      a.reviewStatus || "pending_review",
      formatTimeMs(a.checkInTimeMs),
      a.checkOutTimeMs ? formatTimeMs(a.checkOutTimeMs) : "",
      a.addressLabel,
      a.adminRemarks || "",
    ]);
  const csv = [
    ["Date", "Staff", "Status", "AdminReview", "CheckIn", "CheckOut", "Location", "AdminRemarks"],
    ...rows,
  ]
    .map((r) => r.map((v) => `"${String(v ?? "").replace(/"/g, '""')}"`).join(","))
    .join("\n");

  const blob = new Blob([csv], { type: "text/csv;charset=utf-8;" });
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = `super-service-attendance-${monthKey}.csv`;
  a.click();
  URL.revokeObjectURL(url);
}
