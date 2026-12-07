package com.example.data.repository

import com.example.base.FirestoreEmulatorTestBase
import com.example.data.model.AttendanceRecord
import com.example.data.model.DebtCase
import com.example.data.model.Invoice
import com.example.data.model.ServiceBooking
import com.example.data.model.ServiceComplaint
import com.example.data.model.ServiceRequest
import com.example.data.model.SessionAccessState
import com.example.data.model.StaffMember
import com.example.data.model.SuperServiceDefaults
import com.example.data.model.WorkTask
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SuperServiceRepositoryRuleTest : FirestoreEmulatorTestBase() {

    @Test
    fun ensureSessionAndOrg_superAdmin_createsCanonicalOrgAndEnrollsStaff() = runBlocking {
        signInTestUser(ADMIN_EMAIL)
        val repo = SuperServiceRepository(firestore, auth)

        val accessState = withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.ensureSessionAndOrg(preferredPortalMode = "admin").getOrThrow()
        }
        assertTrue(accessState is SessionAccessState.Authorized)
        val authorized = accessState as SessionAccessState.Authorized
        assertTrue(authorized.isSuperAdmin)
        assertEquals(SuperServiceDefaults.ORG_ID, authorized.session.activeOrgId)
        assertEquals("Super Service", authorized.organization.companyName)

        val staffId = withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.saveStaffMember(
                orgId = SuperServiceDefaults.ORG_ID,
                staff = StaffMember(
                    name = "Arjun Das",
                    phone = "9830098300",
                    email = STAFF_EMAIL,
                    role = "Field Officer",
                    zone = "North Kolkata",
                    isActive = true,
                    permAttendance = true,
                    permDebts = true,
                    permBilling = false
                )
            ).getOrThrow()
        }
        assertTrue(staffId.isNotBlank())

        val staffList = withTimeout(FLOW_TIMEOUT_MS) {
            repo.observeStaff(SuperServiceDefaults.ORG_ID).first { list -> list.any { it.id == staffId } }
        }
        assertTrue(staffList.any { it.id == staffId && it.name == "Arjun Das" })
    }

    @Test
    fun nonAdminAndUnenrolledStaff_blockedFromAdminAndStaffPortalsAndWritesRejected() = runBlocking {
        signInTestUser(ADMIN_EMAIL)
        val adminRepo = SuperServiceRepository(firestore, auth)
        withTimeout(DEFAULT_TIMEOUT_MS) {
            adminRepo.ensureSessionAndOrg(preferredPortalMode = "admin").getOrThrow()
            adminRepo.saveDebtCase(
                orgId = SuperServiceDefaults.ORG_ID,
                debt = DebtCase(
                    caseCode = "DBT-201",
                    debtorName = "S. Chatterjee",
                    debtorPhone = "9831122334",
                    clientCreditorName = "Eastern Credit",
                    principalAmount = 25000.0,
                    recoveredAmount = 5000.0,
                    dueDateKey = "2026-11-28",
                    priority = "high",
                    status = "in_follow_up"
                )
            ).getOrThrow()
        }

        // Unenrolled user attempting Admin Portal gets AdminRestricted
        signInTestUser(OUTSIDER_EMAIL)
        val outsiderRepo = SuperServiceRepository(firestore, auth)
        val adminAttempt = withTimeout(DEFAULT_TIMEOUT_MS) {
            outsiderRepo.ensureSessionAndOrg(preferredPortalMode = "admin").getOrThrow()
        }
        assertTrue(adminAttempt is SessionAccessState.AdminRestricted)

        // Unenrolled user attempting Staff Portal gets StaffNotEnrolled
        val staffAttempt = withTimeout(DEFAULT_TIMEOUT_MS) {
            outsiderRepo.ensureSessionAndOrg(preferredPortalMode = "staff").getOrThrow()
        }
        assertTrue(staffAttempt is SessionAccessState.StaffNotEnrolled)

        // Unenrolled user cannot write tasks or enroll staff in canonical org
        val writeTaskException = assertFailsWithSuspend<Exception> {
            withTimeout(DEFAULT_TIMEOUT_MS) {
                outsiderRepo.saveTask(
                    orgId = SuperServiceDefaults.ORG_ID,
                    task = WorkTask(
                        title = "Unauthorized task",
                        dueDateKey = "2026-11-15",
                        dueTime = "10:00",
                        category = "admin",
                        priority = "low",
                        status = "todo"
                    )
                ).getOrThrow()
            }
        }
        val fsTaskEx = checkNotNull(writeTaskException.unwrapFirestoreException()) {
            "Expected FirebaseFirestoreException, got $writeTaskException"
        }
        assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, fsTaskEx.code)

        val enrollException = assertFailsWithSuspend<Exception> {
            withTimeout(DEFAULT_TIMEOUT_MS) {
                outsiderRepo.saveStaffMember(
                    orgId = SuperServiceDefaults.ORG_ID,
                    staff = StaffMember(
                        name = "Unauthorized Staff",
                        phone = "9830011111",
                        email = "rogue@test.com",
                        role = "Field Officer"
                    )
                ).getOrThrow()
            }
        }
        val fsEnrollEx = checkNotNull(enrollException.unwrapFirestoreException()) {
            "Expected FirebaseFirestoreException, got $enrollException"
        }
        assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, fsEnrollEx.code)
    }

    @Test
    fun enrolledActiveStaff_entersStaffPortalRespectsPermissionsAndLocksWhenPaused() = runBlocking {
        // Admin initializes org and enrolls Bob with attendance=true, billing=false
        signInTestUser(ADMIN_EMAIL)
        val adminRepo = SuperServiceRepository(firestore, auth)
        withTimeout(DEFAULT_TIMEOUT_MS) {
            adminRepo.ensureSessionAndOrg(preferredPortalMode = "admin").getOrThrow()
        }
        val bobStaffId = withTimeout(DEFAULT_TIMEOUT_MS) {
            adminRepo.saveStaffMember(
                orgId = SuperServiceDefaults.ORG_ID,
                staff = StaffMember(
                    name = "Bob Field",
                    phone = "9830022222",
                    email = STAFF_EMAIL,
                    role = "Field Officer",
                    zone = "South Kolkata",
                    isActive = true,
                    permAttendance = true,
                    permBilling = false
                )
            ).getOrThrow()
        }

        // Bob signs in to Staff Portal
        val bobUid = signInTestUser(STAFF_EMAIL)
        val bobRepo = SuperServiceRepository(firestore, auth)
        val bobState = withTimeout(DEFAULT_TIMEOUT_MS) {
            bobRepo.ensureSessionAndOrg(preferredPortalMode = "staff").getOrThrow()
        }
        assertTrue(bobState is SessionAccessState.Authorized)
        val bobAuthorized = bobState as SessionAccessState.Authorized
        assertFalse(bobAuthorized.isSuperAdmin)
        assertEquals(SuperServiceDefaults.ORG_ID, bobAuthorized.session.activeOrgId)

        // Bob can log own GPS attendance
        val attId = withTimeout(DEFAULT_TIMEOUT_MS) {
            bobRepo.logAttendanceCheckIn(
                orgId = SuperServiceDefaults.ORG_ID,
                record = AttendanceRecord(
                    staffId = bobStaffId,
                    staffName = "Bob Field",
                    staffUid = bobUid,
                    dateKey = "2026-11-12",
                    monthKey = "2026-11",
                    checkInTimeMs = System.currentTimeMillis(),
                    latitude = 22.5867,
                    longitude = 88.3687,
                    locationAccuracyMeters = 8.0,
                    addressLabel = "Bipra Das Street, Kolkata",
                    status = "present"
                )
            ).getOrThrow()
        }
        assertTrue(attId.isNotBlank())

        // Bob is denied from creating invoices (permBilling = false)
        val billingEx = assertFailsWithSuspend<Exception> {
            withTimeout(DEFAULT_TIMEOUT_MS) {
                bobRepo.createInvoice(
                    orgId = SuperServiceDefaults.ORG_ID,
                    invoice = Invoice(
                        invoiceNumber = "SS-DENIED-01",
                        clientName = "Test Client",
                        description = "Unauthorized invoice",
                        subtotalAmount = 1000.0,
                        gstPercent = 18.0,
                        totalAmount = 1180.0,
                        paidAmount = 0.0,
                        dueDateKey = "2026-11-30",
                        status = "sent"
                    )
                ).getOrThrow()
            }
        }
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            billingEx.unwrapFirestoreException()?.code
        )

        // Admin pauses Bob's Staff Portal access
        signInTestUser(ADMIN_EMAIL)
        withTimeout(DEFAULT_TIMEOUT_MS) {
            val savedBob = adminRepo.observeStaff(SuperServiceDefaults.ORG_ID).first { list ->
                list.any { it.id == bobStaffId }
            }.first { it.id == bobStaffId }
            adminRepo.saveStaffMember(
                orgId = SuperServiceDefaults.ORG_ID,
                staff = savedBob.copy(isActive = false)
            ).getOrThrow()
        }

        // Bob is now blocked as StaffInactive and rejected on org reads
        signInTestUser(STAFF_EMAIL)
        val pausedState = withTimeout(DEFAULT_TIMEOUT_MS) {
            bobRepo.ensureSessionAndOrg(preferredPortalMode = "staff").getOrThrow()
        }
        assertTrue(pausedState is SessionAccessState.StaffInactive)

        val pausedReadEx = assertFailsWithSuspend<Exception> {
            withTimeout(FLOW_TIMEOUT_MS) {
                bobRepo.observeStaff(SuperServiceDefaults.ORG_ID).first()
            }
        }
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            pausedReadEx.unwrapFirestoreException()?.code
        )
    }

    @Test
    fun attendanceAndBilling_superAdmin_logsGpsAndProcessesPayment() = runBlocking {
        val uid = signInTestUser(ADMIN_EMAIL)
        val repo = SuperServiceRepository(firestore, auth)
        withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.ensureSessionAndOrg(preferredPortalMode = "admin").getOrThrow()
        }

        val attId = withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.logAttendanceCheckIn(
                orgId = SuperServiceDefaults.ORG_ID,
                record = AttendanceRecord(
                    staffId = uid,
                    staffName = "Admin Field",
                    staffUid = uid,
                    dateKey = "2026-11-12",
                    monthKey = "2026-11",
                    checkInTimeMs = System.currentTimeMillis(),
                    latitude = 22.5867,
                    longitude = 88.3687,
                    locationAccuracyMeters = 10.0,
                    addressLabel = "Bipra Das Street, Kolkata",
                    status = "present"
                )
            ).getOrThrow()
        }
        assertTrue(attId.isNotBlank())

        val invId = withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.createInvoice(
                orgId = SuperServiceDefaults.ORG_ID,
                invoice = Invoice(
                    invoiceNumber = "SS-2026-001",
                    clientName = "Bengal Towers",
                    description = "Facility Management Retainer",
                    subtotalAmount = 10000.0,
                    gstPercent = 18.0,
                    totalAmount = 11800.0,
                    paidAmount = 0.0,
                    dueDateKey = "2026-11-30",
                    status = "sent"
                )
            ).getOrThrow()
        }
        val invoices = withTimeout(FLOW_TIMEOUT_MS) {
            repo.observeInvoices(SuperServiceDefaults.ORG_ID).first { list -> list.any { it.id == invId } }
        }
        val createdInvoice = invoices.first { it.id == invId }

        val payId = withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.processInvoicePayment(
                orgId = SuperServiceDefaults.ORG_ID,
                invoice = createdInvoice,
                paymentAmount = 11800.0,
                method = "upi",
                referenceNumber = "UPI-998877",
                notes = "Settled in full"
            ).getOrThrow()
        }
        assertTrue(payId.isNotBlank())

        val paidInvoices = withTimeout(FLOW_TIMEOUT_MS) {
            repo.observeInvoices(SuperServiceDefaults.ORG_ID).first { list -> list.any { it.id == invId && it.status == "paid" } }
        }
        assertEquals(11800.0, paidInvoices.first { it.id == invId }.paidAmount, 0.01)
    }

    @Test
    fun observeStaff_unauthenticatedCaller_failsWithIllegalStateOrPermissionDenied() = runBlocking {
        auth.signOut()
        val repo = SuperServiceRepository(firestore, auth)
        val exception = assertFailsWithSuspend<Exception> {
            withTimeout(FLOW_TIMEOUT_MS) {
                repo.observeStaff(SuperServiceDefaults.ORG_ID).first()
            }
        }
        assertTrue(
            exception is IllegalStateException ||
                exception.unwrapFirestoreException()?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
        )
    }

    @Test
    fun selfEnrollment_staffSubmitsAndAdminApprovesOrRejects_grantsOrDeniesPortalAccess() = runBlocking {
        // 1. Super Admin initializes canonical organization
        signInTestUser(ADMIN_EMAIL)
        val adminRepo = SuperServiceRepository(firestore, auth)
        withTimeout(DEFAULT_TIMEOUT_MS) {
            adminRepo.ensureSessionAndOrg(preferredPortalMode = "admin").getOrThrow()
        }

        // 2. Unenrolled staff signs in and gets StaffNotEnrolled without a request yet
        signInTestUser(STAFF_EMAIL)
        val staffRepo = SuperServiceRepository(firestore, auth)
        val initialAccess = withTimeout(DEFAULT_TIMEOUT_MS) {
            staffRepo.ensureSessionAndOrg(preferredPortalMode = "staff").getOrThrow()
        }
        assertTrue(initialAccess is SessionAccessState.StaffNotEnrolled)
        assertEquals(null, (initialAccess as SessionAccessState.StaffNotEnrolled).enrollmentRequest)

        // 3. Staff submits self-enrollment request
        val submittedReq = withTimeout(DEFAULT_TIMEOUT_MS) {
            staffRepo.submitSelfEnrollmentRequest(
                name = "Ritwik Sen",
                phone = "9830044556",
                requestedRole = "Debt Recovery",
                zone = "South Kolkata",
                notes = "Joined morning shift"
            ).getOrThrow()
        }
        assertEquals("pending", submittedReq.status)
        assertEquals(STAFF_EMAIL, submittedReq.email)

        // Ensure staff still cannot enter portal before Admin approval
        val pendingAccess = withTimeout(DEFAULT_TIMEOUT_MS) {
            staffRepo.ensureSessionAndOrg(preferredPortalMode = "staff").getOrThrow()
        }
        assertTrue(pendingAccess is SessionAccessState.StaffNotEnrolled)
        assertEquals("pending", (pendingAccess as SessionAccessState.StaffNotEnrolled).enrollmentRequest?.status)

        // 4. Super Admin observes pending request and declines it first
        signInTestUser(ADMIN_EMAIL)
        val pendingRequests = withTimeout(FLOW_TIMEOUT_MS) {
            adminRepo.observeEnrollmentRequests(SuperServiceDefaults.ORG_ID)
                .first { list -> list.any { it.email == STAFF_EMAIL && it.status == "pending" } }
        }
        assertTrue(pendingRequests.any { it.email == STAFF_EMAIL })

        withTimeout(DEFAULT_TIMEOUT_MS) {
            adminRepo.rejectEnrollmentRequest(SuperServiceDefaults.ORG_ID, STAFF_EMAIL).getOrThrow()
        }

        // 5. Staff sees rejected status and resubmits with updated details
        signInTestUser(STAFF_EMAIL)
        val rejectedAccess = withTimeout(DEFAULT_TIMEOUT_MS) {
            staffRepo.ensureSessionAndOrg(preferredPortalMode = "staff").getOrThrow()
        }
        assertTrue(rejectedAccess is SessionAccessState.StaffNotEnrolled)
        assertEquals("rejected", (rejectedAccess as SessionAccessState.StaffNotEnrolled).enrollmentRequest?.status)

        val resubmittedReq = withTimeout(DEFAULT_TIMEOUT_MS) {
            staffRepo.submitSelfEnrollmentRequest(
                name = "Ritwik Sen",
                phone = "9830044556",
                requestedRole = "Field Officer",
                zone = "Bipra Das Street",
                notes = "Updated zone per office desk"
            ).getOrThrow()
        }
        assertEquals("pending", resubmittedReq.status)

        // 6. Super Admin approves the resubmitted request
        signInTestUser(ADMIN_EMAIL)
        withTimeout(DEFAULT_TIMEOUT_MS) {
            adminRepo.approveEnrollmentRequest(
                orgId = SuperServiceDefaults.ORG_ID,
                request = resubmittedReq,
                assignedRole = "Field Officer",
                permAttendance = true,
                permClients = true,
                permBookings = true,
                permDebts = true,
                permTasks = true,
                permBilling = false
            ).getOrThrow()
        }

        // 7. Staff can now access the Staff Portal and log GPS attendance
        val staffUid = signInTestUser(STAFF_EMAIL)
        val approvedAccess = withTimeout(DEFAULT_TIMEOUT_MS) {
            staffRepo.ensureSessionAndOrg(preferredPortalMode = "staff").getOrThrow()
        }
        assertTrue(approvedAccess is SessionAccessState.Authorized)
        val authorized = approvedAccess as SessionAccessState.Authorized
        assertFalse(authorized.isSuperAdmin)
        assertEquals(SuperServiceDefaults.ORG_ID, authorized.session.activeOrgId)

        val attId = withTimeout(DEFAULT_TIMEOUT_MS) {
            staffRepo.logAttendanceCheckIn(
                orgId = SuperServiceDefaults.ORG_ID,
                record = AttendanceRecord(
                    staffId = staffUid,
                    staffName = "Ritwik Sen",
                    staffUid = staffUid,
                    dateKey = "2026-11-12",
                    monthKey = "2026-11",
                    checkInTimeMs = System.currentTimeMillis(),
                    latitude = 22.5867,
                    longitude = 88.3687,
                    locationAccuracyMeters = 9.0,
                    addressLabel = "Bipra Das Street, Kolkata",
                    status = "present"
                )
            ).getOrThrow()
        }
        assertTrue(attId.isNotBlank())
    }

    @Test
    fun guestPortal_submitsBookingRequestAndComplaint_adminResolvesAndGuestIsolated() = runBlocking {
        // 1. Admin sets up canonical organization
        signInTestUser(ADMIN_EMAIL)
        val adminRepo = SuperServiceRepository(firestore, auth)
        withTimeout(DEFAULT_TIMEOUT_MS) {
            adminRepo.ensureSessionAndOrg(preferredPortalMode = "admin").getOrThrow()
        }

        // 2. Guest signs in under guest portal mode
        val guestUid = signInTestUser(OUTSIDER_EMAIL)
        val guestRepo = SuperServiceRepository(firestore, auth)
        val guestAccess = withTimeout(DEFAULT_TIMEOUT_MS) {
            guestRepo.ensureSessionAndOrg(preferredPortalMode = "guest").getOrThrow()
        }
        assertTrue(guestAccess is SessionAccessState.GuestAuthorized)

        // Guest is still denied internal org data like staff directory
        val staffReadEx = assertFailsWithSuspend<Exception> {
            withTimeout(FLOW_TIMEOUT_MS) {
                guestRepo.observeStaff(SuperServiceDefaults.ORG_ID).first()
            }
        }
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            staffReadEx.unwrapFirestoreException()?.code
        )

        // 3. Guest books a service, raises a service request, and lodges a service complaint
        val bookingId = withTimeout(DEFAULT_TIMEOUT_MS) {
            guestRepo.saveBooking(
                orgId = SuperServiceDefaults.ORG_ID,
                booking = ServiceBooking(
                    requesterUid = guestUid,
                    requesterEmail = OUTSIDER_EMAIL,
                    clientName = "Eve Client",
                    clientPhone = "9830088990",
                    serviceType = "Security Deployment",
                    scheduledDateKey = "2026-11-20",
                    timeSlot = "09:00 AM",
                    location = "Park Street Office",
                    status = "pending",
                    notes = "Day shift guard"
                )
            ).getOrThrow()
        }
        val requestId = withTimeout(DEFAULT_TIMEOUT_MS) {
            guestRepo.saveServiceRequest(
                orgId = SuperServiceDefaults.ORG_ID,
                req = ServiceRequest(
                    requesterUid = guestUid,
                    requesterEmail = OUTSIDER_EMAIL,
                    requestCode = "SR-7701",
                    clientName = "Eve Client",
                    clientPhone = "9830088990",
                    category = "facility_maintenance",
                    title = "Generator Checkup",
                    description = "Backup DG load test needed",
                    priority = "high",
                    status = "open"
                )
            ).getOrThrow()
        }
        val complaintId = withTimeout(DEFAULT_TIMEOUT_MS) {
            guestRepo.saveComplaint(
                orgId = SuperServiceDefaults.ORG_ID,
                complaint = ServiceComplaint(
                    complaintCode = "CMP-7702",
                    requesterUid = guestUid,
                    requesterEmail = OUTSIDER_EMAIL,
                    clientName = "Eve Client",
                    clientPhone = "9830088990",
                    location = "Park Street Office",
                    relatedReference = "SR-7701",
                    category = "delay",
                    severity = "high",
                    subject = "Technician delayed over 3 hours",
                    description = "Scheduled inspection did not arrive in morning slot.",
                    status = "open"
                )
            ).getOrThrow()
        }

        // Guest observes own booking, request, and complaint
        val myBookings = withTimeout(FLOW_TIMEOUT_MS) {
            guestRepo.observeGuestBookings(SuperServiceDefaults.ORG_ID).first { list -> list.any { it.id == bookingId } }
        }
        assertTrue(myBookings.any { it.id == bookingId && it.status == "pending" })

        val myRequests = withTimeout(FLOW_TIMEOUT_MS) {
            guestRepo.observeGuestServiceRequests(SuperServiceDefaults.ORG_ID).first { list -> list.any { it.id == requestId } }
        }
        assertTrue(myRequests.any { it.id == requestId && it.requestCode == "SR-7701" })

        val myComplaints = withTimeout(FLOW_TIMEOUT_MS) {
            guestRepo.observeGuestComplaints(SuperServiceDefaults.ORG_ID).first { list -> list.any { it.id == complaintId } }
        }
        assertTrue(myComplaints.any { it.id == complaintId && it.complaintCode == "CMP-7702" })

        // Guest cancels own pending booking
        withTimeout(DEFAULT_TIMEOUT_MS) {
            guestRepo.cancelGuestBooking(SuperServiceDefaults.ORG_ID, bookingId).getOrThrow()
        }
        val cancelledBookings = withTimeout(FLOW_TIMEOUT_MS) {
            guestRepo.observeGuestBookings(SuperServiceDefaults.ORG_ID).first { list ->
                list.any { it.id == bookingId && it.status == "cancelled" }
            }
        }
        assertTrue(cancelledBookings.any { it.id == bookingId && it.status == "cancelled" })

        // 4. Super Admin observes the complaint and resolves it
        signInTestUser(ADMIN_EMAIL)
        val allComplaints = withTimeout(FLOW_TIMEOUT_MS) {
            adminRepo.observeComplaints(SuperServiceDefaults.ORG_ID).first { list -> list.any { it.id == complaintId } }
        }
        val targetComplaint = allComplaints.first { it.id == complaintId }
        withTimeout(DEFAULT_TIMEOUT_MS) {
            adminRepo.saveComplaint(
                orgId = SuperServiceDefaults.ORG_ID,
                complaint = targetComplaint.copy(
                    status = "resolved",
                    resolutionNote = "Senior technician dispatched and work verified."
                )
            ).getOrThrow()
        }

        // 5. Guest sees live resolved complaint status and resolution note
        signInTestUser(OUTSIDER_EMAIL)
        val updatedComplaints = withTimeout(FLOW_TIMEOUT_MS) {
            guestRepo.observeGuestComplaints(SuperServiceDefaults.ORG_ID).first { list ->
                list.any { it.id == complaintId && it.status == "resolved" }
            }
        }
        assertEquals(
            "Senior technician dispatched and work verified.",
            updatedComplaints.first { it.id == complaintId }.resolutionNote
        )
    }

    @Test
    fun attendanceReviewAndGranularReadProtection_staffMarksOwnAndAdminReviewsEdits() = runBlocking {
        // 1. Admin initializes org and enrolls Bob (attendance=true, billing=false) and logs own admin attendance
        val adminUid = signInTestUser(ADMIN_EMAIL)
        val adminRepo = SuperServiceRepository(firestore, auth)
        withTimeout(DEFAULT_TIMEOUT_MS) {
            adminRepo.ensureSessionAndOrg(preferredPortalMode = "admin").getOrThrow()
            adminRepo.saveStaffMember(
                orgId = SuperServiceDefaults.ORG_ID,
                staff = StaffMember(
                    name = "Bob Field",
                    phone = "9830022222",
                    email = STAFF_EMAIL,
                    role = "Field Officer",
                    zone = "North Kolkata",
                    isActive = true,
                    permAttendance = true,
                    permBilling = false
                )
            ).getOrThrow()
            adminRepo.logAttendanceCheckIn(
                orgId = SuperServiceDefaults.ORG_ID,
                record = AttendanceRecord(
                    staffId = adminUid,
                    staffName = "Admin Desk",
                    staffUid = adminUid,
                    dateKey = "2026-11-12",
                    monthKey = "2026-11",
                    checkInTimeMs = 1794500000000L,
                    latitude = 22.5867,
                    longitude = 88.3687,
                    locationAccuracyMeters = 10.0,
                    addressLabel = "HQ Bipra Das Street",
                    status = "present"
                )
            ).getOrThrow()
        }

        // 2. Bob signs in, marks own GPS attendance, checks out, and is isolated from other staff & billing
        val bobUid = signInTestUser(STAFF_EMAIL)
        val bobRepo = SuperServiceRepository(firestore, auth)
        withTimeout(DEFAULT_TIMEOUT_MS) {
            bobRepo.ensureSessionAndOrg(preferredPortalMode = "staff").getOrThrow()
        }

        val bobAttId = withTimeout(DEFAULT_TIMEOUT_MS) {
            bobRepo.logAttendanceCheckIn(
                orgId = SuperServiceDefaults.ORG_ID,
                record = AttendanceRecord(
                    staffId = bobUid,
                    staffName = "Bob Field",
                    staffUid = bobUid,
                    dateKey = "2026-11-12",
                    monthKey = "2026-11",
                    checkInTimeMs = 1794500000000L,
                    latitude = 22.5867,
                    longitude = 88.3687,
                    locationAccuracyMeters = 8.0,
                    addressLabel = "Salt Lake Site",
                    status = "present",
                    notes = "Arrived at site"
                )
            ).getOrThrow()
        }

        // Bob reads only own attendance via observeAttendanceForUser
        val bobOwnAttendance = withTimeout(FLOW_TIMEOUT_MS) {
            bobRepo.observeAttendanceForUser(SuperServiceDefaults.ORG_ID, isSuperAdmin = false)
                .first { list -> list.any { it.id == bobAttId } }
        }
        assertEquals(1, bobOwnAttendance.size)
        assertEquals("pending_review", bobOwnAttendance.first().reviewStatus)

        // Bob can check out own attendance
        withTimeout(DEFAULT_TIMEOUT_MS) {
            bobRepo.logAttendanceCheckOut(
                orgId = SuperServiceDefaults.ORG_ID,
                recordId = bobAttId,
                checkOutTimeMs = 1794525200000L,
                notes = "Finished round"
            ).getOrThrow()
        }

        // Bob CANNOT call adminUpdateAttendanceRecord on own record
        val bobSelfEditEx = assertFailsWithSuspend<Exception> {
            withTimeout(DEFAULT_TIMEOUT_MS) {
                bobRepo.adminUpdateAttendanceRecord(
                    orgId = SuperServiceDefaults.ORG_ID,
                    record = bobOwnAttendance.first().copy(status = "field_visit"),
                    reviewStatus = "approved",
                    adminRemarks = "Self approved"
                ).getOrThrow()
            }
        }
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            bobSelfEditEx.unwrapFirestoreException()?.code
        )

        // Bob CANNOT read all org attendance or invoices without permBilling
        val bobAllAttEx = assertFailsWithSuspend<Exception> {
            withTimeout(FLOW_TIMEOUT_MS) {
                bobRepo.observeAttendance(SuperServiceDefaults.ORG_ID).first()
            }
        }
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            bobAllAttEx.unwrapFirestoreException()?.code
        )
        val bobInvoiceEx = assertFailsWithSuspend<Exception> {
            withTimeout(FLOW_TIMEOUT_MS) {
                bobRepo.observeInvoices(SuperServiceDefaults.ORG_ID).first()
            }
        }
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            bobInvoiceEx.unwrapFirestoreException()?.code
        )

        // 3. Super Admin observes Bob's attendance, reviews & edits it, and verifies persistence
        signInTestUser(ADMIN_EMAIL)
        val adminAllAtt = withTimeout(FLOW_TIMEOUT_MS) {
            adminRepo.observeAttendanceForUser(SuperServiceDefaults.ORG_ID, isSuperAdmin = true)
                .first { list -> list.any { it.id == bobAttId } }
        }
        val targetRecord = adminAllAtt.first { it.id == bobAttId }
        withTimeout(DEFAULT_TIMEOUT_MS) {
            adminRepo.adminUpdateAttendanceRecord(
                orgId = SuperServiceDefaults.ORG_ID,
                record = targetRecord.copy(
                    status = "late",
                    addressLabel = "Salt Lake Site (Gate 2)",
                    notes = "Verified delayed entry"
                ),
                reviewStatus = "edited",
                adminRemarks = "Adjusted shift start after field verification"
            ).getOrThrow()
        }

        val updatedList = withTimeout(FLOW_TIMEOUT_MS) {
            adminRepo.observeAttendanceForUser(SuperServiceDefaults.ORG_ID, isSuperAdmin = true)
                .first { list -> list.any { it.id == bobAttId && it.reviewStatus == "edited" } }
        }
        val edited = updatedList.first { it.id == bobAttId }
        assertEquals("late", edited.status)
        assertEquals("edited", edited.reviewStatus)
        assertEquals("Adjusted shift start after field verification", edited.adminRemarks)
        assertEquals(ADMIN_EMAIL, edited.reviewedBy)
    }

    private suspend inline fun <reified T : Throwable> assertFailsWithSuspend(
        crossinline block: suspend () -> Unit
    ): T {
        try {
            block()
        } catch (t: Throwable) {
            if (t is T) return t
            throw AssertionError("Expected ${T::class.java.name}, but caught ${t::class.java.name}", t)
        }
        throw AssertionError("Expected ${T::class.java.name}, but no exception was thrown")
    }

    private companion object {
        const val ADMIN_EMAIL = SuperServiceDefaults.ADMIN_EMAIL
        const val STAFF_EMAIL = "staff_bob@test.com"
        const val OUTSIDER_EMAIL = "outsider_eve@test.com"
        const val DEFAULT_TIMEOUT_MS = 8000L
        const val FLOW_TIMEOUT_MS = 5000L
    }
}
