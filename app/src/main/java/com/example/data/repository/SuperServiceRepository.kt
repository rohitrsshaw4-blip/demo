package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.AttendanceRecord
import com.example.data.model.ClientProfile
import com.example.data.model.ClientUpdateLog
import com.example.data.model.DebtCase
import com.example.data.model.Invoice
import com.example.data.model.MonthlyStaffAttendanceSummary
import com.example.data.model.OrgMember
import com.example.data.model.Organization
import com.example.data.model.PaymentRecord
import com.example.data.model.ServiceBooking
import com.example.data.model.ServiceComplaint
import com.example.data.model.ServiceRequest
import com.example.data.model.SessionAccessState
import com.example.data.model.StaffEnrollment
import com.example.data.model.StaffEnrollmentRequest
import com.example.data.model.StaffMember
import com.example.data.model.SuperServiceDefaults
import com.example.data.model.UserSession
import com.example.data.model.WorkTask
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale

class SuperServiceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        auth = Firebase.auth
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun orgRef(orgId: String) = db.collection("organizations").document(orgId)

    private fun <T> observeSubcollection(
        orgId: String,
        collectionName: String,
        clazz: Class<T>
    ): Flow<List<T>> = flow {
        val uid = requireUserId()
        val path = "organizations/$orgId/$collectionName"
        val query = orgRef(orgId)
            .collection(collectionName)
            .whereEqualTo("ownerUid", orgId)
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path, auth)
                    }
                    throw error
                }
        )
    }

    // --- Bootstrap Session & Organization ---

    suspend fun ensureSessionAndOrg(
        preferredPortalMode: String
    ): Result<SessionAccessState> = runCatching {
        val user = auth.currentUser ?: throw IllegalStateException("Not authenticated")
        val uid = user.uid
        val rawEmail = user.email.orEmpty().trim()
        val normalizedEmail = rawEmail.lowercase(Locale.US)
        val displayName = user.displayName?.takeIf { it.isNotBlank() }
            ?: normalizedEmail.substringBefore('@').ifBlank { "Super Service User" }
        val isSuperAdmin = SuperServiceDefaults.isAdminEmail(normalizedEmail)
        val orgId = SuperServiceDefaults.ORG_ID

        if (preferredPortalMode == "admin" && !isSuperAdmin) {
            return@runCatching SessionAccessState.AdminRestricted(normalizedEmail)
        }

        val orgDocRef = orgRef(orgId)
        val userDocRef = db.collection("users").document(uid)

        if (preferredPortalMode == "guest") {
            val existingUserSnap = try {
                userDocRef.get().await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.GET, userDocRef.path, auth)
                throw e
            }

            val guestPayload = if (!existingUserSnap.exists()) {
                mapOf(
                    "userId" to uid,
                    "email" to normalizedEmail,
                    "displayName" to displayName,
                    "activeOrgId" to orgId,
                    "portalMode" to "guest",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            } else {
                mapOf(
                    "email" to normalizedEmail,
                    "displayName" to displayName,
                    "activeOrgId" to orgId,
                    "portalMode" to "guest",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }

            try {
                if (!existingUserSnap.exists()) {
                    userDocRef.set(guestPayload).await()
                } else {
                    userDocRef.update(guestPayload).await()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.WRITE, userDocRef.path, auth)
                throw e
            }

            val updatedSession = userDocRef.get().await()
                .toObject(UserSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: UserSession(
                    id = uid,
                    userId = uid,
                    email = normalizedEmail,
                    displayName = displayName,
                    activeOrgId = orgId,
                    portalMode = "guest"
                )

            return@runCatching SessionAccessState.GuestAuthorized(
                session = updatedSession,
                organization = Organization(id = orgId)
            )
        }

        if (isSuperAdmin) {
            val existingUserSnap = try {
                userDocRef.get().await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.GET, userDocRef.path, auth)
                throw e
            }

            val portalMode = if (preferredPortalMode == "staff") "staff" else "admin"
            val sessionPayload = if (!existingUserSnap.exists()) {
                mapOf(
                    "userId" to uid,
                    "email" to normalizedEmail,
                    "displayName" to displayName,
                    "activeOrgId" to orgId,
                    "portalMode" to portalMode,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            } else {
                mapOf(
                    "email" to normalizedEmail,
                    "displayName" to displayName,
                    "activeOrgId" to orgId,
                    "portalMode" to portalMode,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }

            try {
                if (!existingUserSnap.exists()) {
                    userDocRef.set(sessionPayload).await()
                } else {
                    userDocRef.update(sessionPayload).await()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.WRITE, userDocRef.path, auth)
                throw e
            }

            val orgSnap = try {
                orgDocRef.get().await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.GET, orgDocRef.path, auth)
                throw e
            }

            if (!orgSnap.exists()) {
                val orgPayload = mapOf(
                    "ownerUid" to uid,
                    "memberUids" to listOf(orgId, uid).distinct(),
                    "companyName" to SuperServiceDefaults.COMPANY_NAME,
                    "tagline" to SuperServiceDefaults.TAGLINE,
                    "registeredOffice" to SuperServiceDefaults.REGISTERED_OFFICE,
                    "gstin" to SuperServiceDefaults.GSTIN,
                    "phone" to SuperServiceDefaults.PHONE,
                    "email" to SuperServiceDefaults.EMAIL,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                try {
                    orgDocRef.set(orgPayload).await()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    handleFirestoreError(e, OperationType.CREATE, orgDocRef.path, auth)
                    throw e
                }
            }

            val memberRef = orgDocRef.collection("members").document(uid)
            val memberSnap = try {
                memberRef.get().await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.GET, memberRef.path, auth)
                throw e
            }

            if (!memberSnap.exists()) {
                val memberPayload = mapOf(
                    "ownerUid" to orgId,
                    "memberUids" to listOf(orgId, uid).distinct(),
                    "memberUid" to uid,
                    "email" to normalizedEmail,
                    "displayName" to displayName,
                    "role" to "admin",
                    "permStaff" to true,
                    "permAttendance" to true,
                    "permClients" to true,
                    "permBookings" to true,
                    "permDebts" to true,
                    "permTasks" to true,
                    "permBilling" to true,
                    "permSettings" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                try {
                    memberRef.set(memberPayload).await()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    handleFirestoreError(e, OperationType.CREATE, memberRef.path, auth)
                    throw e
                }
            }

            val updatedSession = userDocRef.get().await()
                .toObject(UserSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: UserSession(
                    id = uid,
                    userId = uid,
                    email = normalizedEmail,
                    displayName = displayName,
                    activeOrgId = orgId,
                    portalMode = portalMode
                )
            val org = orgDocRef.get().await()
                .toObject(Organization::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: Organization(id = orgId, ownerUid = uid)

            return@runCatching SessionAccessState.Authorized(
                session = updatedSession,
                organization = org,
                isSuperAdmin = true,
                enrollment = null
            )
        }

        // Staff Portal Path: strictly requires prior enrollment by superservice.kolkata@gmail.com
        if (normalizedEmail.isBlank()) {
            return@runCatching SessionAccessState.StaffNotEnrolled("", displayName, null)
        }

        val enrollmentRef = orgDocRef.collection("enrollments").document(normalizedEmail)
        val enrollmentSnap = try {
            enrollmentRef.get().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, enrollmentRef.path, auth)
            throw e
        }

        if (!enrollmentSnap.exists()) {
            val requestRef = orgDocRef.collection("enrollmentRequests").document(normalizedEmail)
            val existingRequest = try {
                requestRef.get().await().toObject(
                    StaffEnrollmentRequest::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            return@runCatching SessionAccessState.StaffNotEnrolled(
                email = normalizedEmail,
                displayName = displayName,
                enrollmentRequest = existingRequest
            )
        }

        val enrollment = enrollmentSnap.toObject(
            StaffEnrollment::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
        ) ?: return@runCatching SessionAccessState.StaffNotEnrolled(normalizedEmail, displayName, null)

        if (!enrollment.isActive) {
            return@runCatching SessionAccessState.StaffInactive(normalizedEmail)
        }

        val existingUserSnap = try {
            userDocRef.get().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, userDocRef.path, auth)
            throw e
        }

        val sessionPayload = if (!existingUserSnap.exists()) {
            mapOf(
                "userId" to uid,
                "email" to normalizedEmail,
                "displayName" to enrollment.name.ifBlank { displayName },
                "activeOrgId" to orgId,
                "portalMode" to "staff",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        } else {
            mapOf(
                "email" to normalizedEmail,
                "displayName" to enrollment.name.ifBlank { displayName },
                "activeOrgId" to orgId,
                "portalMode" to "staff",
                "updatedAt" to FieldValue.serverTimestamp()
            )
        }

        try {
            if (!existingUserSnap.exists()) {
                userDocRef.set(sessionPayload).await()
            } else {
                userDocRef.update(sessionPayload).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, userDocRef.path, auth)
            throw e
        }

        val memberRef = orgDocRef.collection("members").document(uid)
        val memberSnap = try {
            memberRef.get().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, memberRef.path, auth)
            throw e
        }

        try {
            if (!memberSnap.exists()) {
                memberRef.set(
                    mapOf(
                        "ownerUid" to orgId,
                        "memberUids" to listOf(orgId, uid).distinct(),
                        "memberUid" to uid,
                        "email" to normalizedEmail,
                        "displayName" to enrollment.name.ifBlank { displayName },
                        "role" to "staff",
                        "permStaff" to enrollment.permStaff,
                        "permAttendance" to enrollment.permAttendance,
                        "permClients" to enrollment.permClients,
                        "permBookings" to enrollment.permBookings,
                        "permDebts" to enrollment.permDebts,
                        "permTasks" to enrollment.permTasks,
                        "permBilling" to enrollment.permBilling,
                        "permSettings" to enrollment.permSettings,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                memberRef.update(
                    mapOf(
                        "email" to normalizedEmail,
                        "displayName" to enrollment.name.ifBlank { displayName },
                        "role" to "staff",
                        "permStaff" to enrollment.permStaff,
                        "permAttendance" to enrollment.permAttendance,
                        "permClients" to enrollment.permClients,
                        "permBookings" to enrollment.permBookings,
                        "permDebts" to enrollment.permDebts,
                        "permTasks" to enrollment.permTasks,
                        "permBilling" to enrollment.permBilling,
                        "permSettings" to enrollment.permSettings,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, memberRef.path, auth)
            throw e
        }

        val updatedSession = userDocRef.get().await()
            .toObject(UserSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?: UserSession(
                id = uid,
                userId = uid,
                email = normalizedEmail,
                displayName = enrollment.name.ifBlank { displayName },
                activeOrgId = orgId,
                portalMode = "staff"
            )
        val org = orgDocRef.get().await()
            .toObject(Organization::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?: Organization(id = orgId)

        SessionAccessState.Authorized(
            session = updatedSession,
            organization = org,
            isSuperAdmin = false,
            enrollment = enrollment
        )
    }

    fun observeOwnEnrollment(orgId: String, email: String): Flow<StaffEnrollment?> = flow {
        val uid = requireUserId()
        val emailLower = email.trim().lowercase(Locale.US)
        if (emailLower.isBlank()) {
            emit(null)
            return@flow
        }
        val ref = orgRef(orgId).collection("enrollments").document(emailLower)
        emitAll(
            ref.snapshots()
                .map { it.toObject(StaffEnrollment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, ref.path, auth)
                    }
                    throw error
                }
        )
    }

    fun observeOwnEnrollmentRequest(orgId: String, email: String): Flow<StaffEnrollmentRequest?> = flow {
        val uid = requireUserId()
        val emailLower = email.trim().lowercase(Locale.US)
        if (!emailLower.contains("@") || !emailLower.contains(".")) {
            emit(null)
            return@flow
        }
        val ref = orgRef(orgId).collection("enrollmentRequests").document(emailLower)
        emitAll(
            ref.snapshots()
                .map { it.toObject(StaffEnrollmentRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, ref.path, auth)
                    }
                    throw error
                }
        )
    }

    fun observeOrganization(orgId: String): Flow<Organization?> = flow {
        val uid = requireUserId()
        val ref = orgRef(orgId)
        emitAll(
            ref.snapshots()
                .map { it.toObject(Organization::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, ref.path, auth)
                    }
                    throw error
                }
        )
    }

    fun observeCurrentMember(orgId: String): Flow<OrgMember?> = flow {
        val uid = requireUserId()
        val ref = orgRef(orgId).collection("members").document(uid)
        emitAll(
            ref.snapshots()
                .map { it.toObject(OrgMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, ref.path, auth)
                    }
                    throw error
                }
        )
    }

    suspend fun updateOrganizationProfile(org: Organization): Result<Unit> = runCatching {
        requireUserId()
        require(org.id.isNotBlank()) { "Organization ID cannot be blank" }
        val ref = orgRef(org.id)
        try {
            ref.update(
                mapOf(
                    "companyName" to org.companyName,
                    "tagline" to org.tagline,
                    "registeredOffice" to org.registeredOffice,
                    "gstin" to org.gstin,
                    "phone" to org.phone,
                    "email" to org.email,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path, auth)
            throw e
        }
    }

    // --- Staff & Permission Management ---

    fun observeStaff(orgId: String): Flow<List<StaffMember>> =
        observeSubcollection(orgId, "staff", StaffMember::class.java)

    fun observeStaffForUser(
        orgId: String,
        isSuperAdmin: Boolean,
        emailLower: String
    ): Flow<List<StaffMember>> {
        if (isSuperAdmin) return observeStaff(orgId)
        val cleanEmail = emailLower.trim().lowercase(Locale.US)
        if (cleanEmail.isBlank()) return flow { emit(emptyList()) }
        return flow {
            val uid = requireUserId()
            val path = "organizations/$orgId/staff"
            val query = orgRef(orgId)
                .collection("staff")
                .whereEqualTo("email", cleanEmail)
            emitAll(
                query.snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(StaffMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val exceptionToLog = firestoreError ?: (error as? Exception)
                        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                            handleFirestoreError(exceptionToLog, OperationType.LIST, path, auth)
                        }
                        throw error
                    }
            )
        }
    }

    fun observeEnrollmentRequests(orgId: String): Flow<List<StaffEnrollmentRequest>> =
        observeSubcollection(orgId, "enrollmentRequests", StaffEnrollmentRequest::class.java)

    suspend fun submitSelfEnrollmentRequest(
        name: String,
        phone: String,
        requestedRole: String,
        zone: String,
        notes: String
    ): Result<StaffEnrollmentRequest> = runCatching {
        val user = auth.currentUser ?: throw IllegalStateException("Not authenticated")
        val uid = user.uid
        val emailLower = user.email.orEmpty().trim().lowercase(Locale.US)
        require(emailLower.contains("@") && emailLower.contains(".")) {
            "A verified Google email address is required."
        }
        require(!SuperServiceDefaults.isAdminEmail(emailLower)) {
            "Admin account does not need staff self-enrollment."
        }
        val cleanName = name.trim()
        val cleanPhone = phone.trim()
        require(cleanName.isNotBlank()) { "Full name is required." }
        require(cleanPhone.length >= 3) { "A valid mobile number is required." }
        val safeRole = if (requestedRole.equals("Admin", ignoreCase = true) || requestedRole.isBlank()) {
            "Field Officer"
        } else {
            requestedRole.trim()
        }
        val cleanZone = zone.trim().ifBlank { "Kolkata Central" }
        val cleanNotes = notes.trim().take(500)
        val orgId = SuperServiceDefaults.ORG_ID
        val reqRef = orgRef(orgId).collection("enrollmentRequests").document(emailLower)

        val existingSnap = try {
            reqRef.get().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, reqRef.path, auth)
            throw e
        }

        try {
            if (!existingSnap.exists()) {
                reqRef.set(
                    mapOf(
                        "ownerUid" to orgId,
                        "memberUids" to listOf(orgId, uid).distinct(),
                        "requesterUid" to uid,
                        "email" to emailLower,
                        "name" to cleanName,
                        "phone" to cleanPhone,
                        "requestedRole" to safeRole,
                        "zone" to cleanZone,
                        "notes" to cleanNotes,
                        "status" to "pending",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                reqRef.update(
                    mapOf(
                        "memberUids" to listOf(orgId, uid).distinct(),
                        "name" to cleanName,
                        "phone" to cleanPhone,
                        "requestedRole" to safeRole,
                        "zone" to cleanZone,
                        "notes" to cleanNotes,
                        "status" to "pending",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, reqRef.path, auth)
            throw e
        }

        reqRef.get().await().toObject(
            StaffEnrollmentRequest::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
        ) ?: StaffEnrollmentRequest(
            id = emailLower,
            ownerUid = orgId,
            memberUids = listOf(orgId, uid).distinct(),
            requesterUid = uid,
            email = emailLower,
            name = cleanName,
            phone = cleanPhone,
            requestedRole = safeRole,
            zone = cleanZone,
            notes = cleanNotes,
            status = "pending"
        )
    }

    suspend fun approveEnrollmentRequest(
        orgId: String,
        request: StaffEnrollmentRequest,
        assignedRole: String = request.requestedRole,
        permAttendance: Boolean = true,
        permClients: Boolean = true,
        permBookings: Boolean = true,
        permDebts: Boolean = true,
        permTasks: Boolean = true,
        permBilling: Boolean = false
    ): Result<String> = runCatching {
        requireUserId()
        val emailLower = request.email.trim().lowercase(Locale.US)
        require(emailLower.contains("@") && emailLower.contains(".")) {
            "Invalid staff email on enrollment request."
        }
        require(!SuperServiceDefaults.isAdminEmail(emailLower)) {
            "Admin email cannot be enrolled as staff."
        }
        val safeRole = if (assignedRole.equals("Admin", ignoreCase = true) || assignedRole.isBlank()) {
            "Field Officer"
        } else {
            assignedRole.trim()
        }

        val staffCol = orgRef(orgId).collection("staff")
        val existingStaffSnap = try {
            staffCol.whereEqualTo("ownerUid", orgId)
                .whereEqualTo("email", emailLower)
                .get()
                .await()
                .documents
                .firstOrNull()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }

        val staffDocRef = existingStaffSnap?.reference ?: staffCol.document()
        val enrollRef = orgRef(orgId).collection("enrollments").document(emailLower)
        val enrollExists = try {
            enrollRef.get().await().exists()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
        val reqRef = orgRef(orgId).collection("enrollmentRequests").document(emailLower)

        val memberUids = listOf(orgId, request.requesterUid).filter { it.isNotBlank() }.distinct()
        val batch = db.batch()

        if (existingStaffSnap == null) {
            batch.set(
                staffDocRef,
                mapOf(
                    "ownerUid" to orgId,
                    "memberUids" to memberUids,
                    "name" to request.name.trim(),
                    "phone" to request.phone.trim(),
                    "email" to emailLower,
                    "role" to safeRole,
                    "zone" to request.zone.trim().ifBlank { "Kolkata Central" },
                    "isActive" to true,
                    "linkedUid" to request.requesterUid,
                    "permStaff" to false,
                    "permAttendance" to permAttendance,
                    "permClients" to permClients,
                    "permBookings" to permBookings,
                    "permDebts" to permDebts,
                    "permTasks" to permTasks,
                    "permBilling" to permBilling,
                    "permSettings" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        } else {
            batch.update(
                staffDocRef,
                mapOf(
                    "memberUids" to memberUids,
                    "name" to request.name.trim(),
                    "phone" to request.phone.trim(),
                    "email" to emailLower,
                    "role" to safeRole,
                    "zone" to request.zone.trim().ifBlank { "Kolkata Central" },
                    "isActive" to true,
                    "linkedUid" to request.requesterUid,
                    "permStaff" to false,
                    "permAttendance" to permAttendance,
                    "permClients" to permClients,
                    "permBookings" to permBookings,
                    "permDebts" to permDebts,
                    "permTasks" to permTasks,
                    "permBilling" to permBilling,
                    "permSettings" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }

        if (enrollExists) {
            batch.update(
                enrollRef,
                mapOf(
                    "memberUids" to listOf(orgId),
                    "staffId" to staffDocRef.id,
                    "email" to emailLower,
                    "name" to request.name.trim(),
                    "phone" to request.phone.trim(),
                    "role" to safeRole,
                    "zone" to request.zone.trim().ifBlank { "Kolkata Central" },
                    "isActive" to true,
                    "permStaff" to false,
                    "permAttendance" to permAttendance,
                    "permClients" to permClients,
                    "permBookings" to permBookings,
                    "permDebts" to permDebts,
                    "permTasks" to permTasks,
                    "permBilling" to permBilling,
                    "permSettings" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        } else {
            batch.set(
                enrollRef,
                mapOf(
                    "ownerUid" to orgId,
                    "memberUids" to listOf(orgId),
                    "staffId" to staffDocRef.id,
                    "email" to emailLower,
                    "name" to request.name.trim(),
                    "phone" to request.phone.trim(),
                    "role" to safeRole,
                    "zone" to request.zone.trim().ifBlank { "Kolkata Central" },
                    "isActive" to true,
                    "permStaff" to false,
                    "permAttendance" to permAttendance,
                    "permClients" to permClients,
                    "permBookings" to permBookings,
                    "permDebts" to permDebts,
                    "permTasks" to permTasks,
                    "permBilling" to permBilling,
                    "permSettings" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }

        batch.update(
            reqRef,
            mapOf(
                "status" to "approved",
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )

        try {
            batch.commit().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, reqRef.path, auth)
            throw e
        }

        staffDocRef.id
    }

    suspend fun rejectEnrollmentRequest(orgId: String, emailLower: String): Result<Unit> = runCatching {
        requireUserId()
        val key = emailLower.trim().lowercase(Locale.US)
        val reqRef = orgRef(orgId).collection("enrollmentRequests").document(key)
        try {
            reqRef.update(
                mapOf(
                    "status" to "rejected",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, reqRef.path, auth)
            throw e
        }
    }

    suspend fun saveStaffMember(orgId: String, staff: StaffMember): Result<String> = runCatching {
        requireUserId()
        val emailLower = staff.email.trim().lowercase(Locale.US)
        require(emailLower.contains("@") && emailLower.contains(".")) {
            "A valid staff Google email address is required for enrollment."
        }
        require(!SuperServiceDefaults.isAdminEmail(emailLower)) {
            "Admin email cannot be enrolled as a staff account."
        }
        val safeRole = if (staff.role.equals("Admin", ignoreCase = true) || staff.role.isBlank()) {
            "Field Officer"
        } else {
            staff.role.trim()
        }

        val staffCol = orgRef(orgId).collection("staff")
        val enrollCol = orgRef(orgId).collection("enrollments")
        val docRef = if (staff.id.isBlank()) staffCol.document() else staffCol.document(staff.id)

        val existingStaff = if (staff.id.isNotBlank()) {
            try {
                docRef.get().await().toObject(StaffMember::class.java)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        } else {
            null
        }

        val oldEmailLower = existingStaff?.email?.trim()?.lowercase(Locale.US).orEmpty()
        val preservedLinkedUid = staff.linkedUid.ifBlank { existingStaff?.linkedUid.orEmpty() }
        val memberUids = (listOf(orgId) + staff.memberUids + listOfNotNull(preservedLinkedUid.takeIf { it.isNotBlank() })).distinct()

        val enrollmentRef = enrollCol.document(emailLower)
        val enrollmentExists = try {
            enrollmentRef.get().await().exists()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }

        val batch = db.batch()
        if (staff.id.isBlank()) {
            batch.set(
                docRef,
                mapOf(
                    "ownerUid" to orgId,
                    "memberUids" to memberUids,
                    "name" to staff.name.trim(),
                    "phone" to staff.phone.trim(),
                    "email" to emailLower,
                    "role" to safeRole,
                    "zone" to staff.zone.trim(),
                    "isActive" to staff.isActive,
                    "linkedUid" to preservedLinkedUid,
                    "permStaff" to staff.permStaff,
                    "permAttendance" to staff.permAttendance,
                    "permClients" to staff.permClients,
                    "permBookings" to staff.permBookings,
                    "permDebts" to staff.permDebts,
                    "permTasks" to staff.permTasks,
                    "permBilling" to staff.permBilling,
                    "permSettings" to staff.permSettings,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        } else {
            batch.update(
                docRef,
                mapOf(
                    "name" to staff.name.trim(),
                    "phone" to staff.phone.trim(),
                    "email" to emailLower,
                    "role" to safeRole,
                    "zone" to staff.zone.trim(),
                    "isActive" to staff.isActive,
                    "linkedUid" to preservedLinkedUid,
                    "memberUids" to memberUids,
                    "permStaff" to staff.permStaff,
                    "permAttendance" to staff.permAttendance,
                    "permClients" to staff.permClients,
                    "permBookings" to staff.permBookings,
                    "permDebts" to staff.permDebts,
                    "permTasks" to staff.permTasks,
                    "permBilling" to staff.permBilling,
                    "permSettings" to staff.permSettings,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }

        if (oldEmailLower.isNotBlank() && oldEmailLower != emailLower) {
            batch.delete(enrollCol.document(oldEmailLower))
        }

        if (enrollmentExists) {
            batch.update(
                enrollmentRef,
                mapOf(
                    "memberUids" to listOf(orgId),
                    "staffId" to docRef.id,
                    "email" to emailLower,
                    "name" to staff.name.trim(),
                    "phone" to staff.phone.trim(),
                    "role" to safeRole,
                    "zone" to staff.zone.trim(),
                    "isActive" to staff.isActive,
                    "permStaff" to staff.permStaff,
                    "permAttendance" to staff.permAttendance,
                    "permClients" to staff.permClients,
                    "permBookings" to staff.permBookings,
                    "permDebts" to staff.permDebts,
                    "permTasks" to staff.permTasks,
                    "permBilling" to staff.permBilling,
                    "permSettings" to staff.permSettings,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        } else {
            batch.set(
                enrollmentRef,
                mapOf(
                    "ownerUid" to orgId,
                    "memberUids" to listOf(orgId),
                    "staffId" to docRef.id,
                    "email" to emailLower,
                    "name" to staff.name.trim(),
                    "phone" to staff.phone.trim(),
                    "role" to safeRole,
                    "zone" to staff.zone.trim(),
                    "isActive" to staff.isActive,
                    "permStaff" to staff.permStaff,
                    "permAttendance" to staff.permAttendance,
                    "permClients" to staff.permClients,
                    "permBookings" to staff.permBookings,
                    "permDebts" to staff.permDebts,
                    "permTasks" to staff.permTasks,
                    "permBilling" to staff.permBilling,
                    "permSettings" to staff.permSettings,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }

        try {
            batch.commit().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path, auth)
            throw e
        }

        docRef.id
    }

    suspend fun deleteStaffMember(orgId: String, staffId: String): Result<Unit> = runCatching {
        requireUserId()
        val ref = orgRef(orgId).collection("staff").document(staffId)
        val snap = try {
            ref.get().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, ref.path, auth)
            throw e
        }

        val existing = snap.toObject(StaffMember::class.java)
        val emailLower = existing?.email?.trim()?.lowercase(Locale.US).orEmpty()
        val linkedUid = existing?.linkedUid?.trim().orEmpty()

        val batch = db.batch()
        batch.delete(ref)
        if (emailLower.isNotBlank()) {
            batch.delete(orgRef(orgId).collection("enrollments").document(emailLower))
            batch.delete(orgRef(orgId).collection("enrollmentRequests").document(emailLower))
        }
        if (linkedUid.isNotBlank()) {
            batch.delete(orgRef(orgId).collection("members").document(linkedUid))
        }

        try {
            batch.commit().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, ref.path, auth)
            throw e
        }
    }

    // --- GPS Attendance & Monthly Reports ---

    fun observeAttendance(orgId: String): Flow<List<AttendanceRecord>> =
        observeSubcollection(orgId, "attendance", AttendanceRecord::class.java)

    fun observeAttendanceForUser(orgId: String, isSuperAdmin: Boolean): Flow<List<AttendanceRecord>> {
        if (isSuperAdmin) return observeAttendance(orgId)
        return flow {
            val uid = requireUserId()
            val path = "organizations/$orgId/attendance"
            val query = orgRef(orgId)
                .collection("attendance")
                .whereEqualTo("staffUid", uid)
            emitAll(
                query.snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(AttendanceRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val exceptionToLog = firestoreError ?: (error as? Exception)
                        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                            handleFirestoreError(exceptionToLog, OperationType.LIST, path, auth)
                        }
                        throw error
                    }
            )
        }
    }

    suspend fun logAttendanceCheckIn(orgId: String, record: AttendanceRecord): Result<String> = runCatching {
        val uid = requireUserId()
        val docRef = orgRef(orgId).collection("attendance").document()
        val memberUids = (listOf(orgId, uid) + record.memberUids).distinct()
        val payload = mapOf(
            "ownerUid" to orgId,
            "memberUids" to memberUids,
            "staffId" to record.staffId.ifBlank { uid },
            "staffName" to record.staffName,
            "staffUid" to record.staffUid.ifBlank { uid },
            "dateKey" to record.dateKey,
            "monthKey" to record.monthKey,
            "checkInTimeMs" to record.checkInTimeMs,
            "latitude" to record.latitude,
            "longitude" to record.longitude,
            "locationAccuracyMeters" to record.locationAccuracyMeters,
            "addressLabel" to record.addressLabel,
            "status" to record.status,
            "notes" to record.notes,
            "reviewStatus" to "pending_review",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            docRef.set(payload).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path, auth)
            throw e
        }
        docRef.id
    }

    suspend fun logAttendanceCheckOut(
        orgId: String,
        recordId: String,
        checkOutTimeMs: Long,
        notes: String
    ): Result<Unit> = runCatching {
        requireUserId()
        val ref = orgRef(orgId).collection("attendance").document(recordId)
        try {
            ref.update(
                mapOf(
                    "checkOutTimeMs" to checkOutTimeMs,
                    "notes" to notes,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path, auth)
            throw e
        }
    }

    suspend fun adminUpdateAttendanceRecord(
        orgId: String,
        record: AttendanceRecord,
        reviewStatus: String,
        adminRemarks: String
    ): Result<Unit> = runCatching {
        requireUserId()
        require(record.id.isNotBlank()) { "Attendance record ID is required" }
        val reviewer = auth.currentUser?.email?.trim()?.lowercase(Locale.US)
            ?.ifBlank { SuperServiceDefaults.ADMIN_EMAIL }
            ?: SuperServiceDefaults.ADMIN_EMAIL
        val safeReviewStatus = when (reviewStatus) {
            "approved", "edited", "flagged", "pending_review" -> reviewStatus
            else -> "edited"
        }
        val ref = orgRef(orgId).collection("attendance").document(record.id)
        val updates = mutableMapOf<String, Any>(
            "staffName" to record.staffName.trim(),
            "dateKey" to record.dateKey.trim(),
            "monthKey" to record.monthKey.trim(),
            "checkInTimeMs" to record.checkInTimeMs,
            "addressLabel" to record.addressLabel.trim(),
            "status" to record.status,
            "notes" to record.notes.trim(),
            "reviewStatus" to safeReviewStatus,
            "reviewedBy" to reviewer,
            "reviewedAtMs" to System.currentTimeMillis(),
            "adminRemarks" to adminRemarks.trim().take(500),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (record.checkOutTimeMs != null) {
            updates["checkOutTimeMs"] = record.checkOutTimeMs
        } else {
            updates["checkOutTimeMs"] = FieldValue.delete()
        }
        try {
            ref.update(updates).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path, auth)
            throw e
        }
    }

    suspend fun deleteAttendanceRecord(orgId: String, recordId: String): Result<Unit> = runCatching {
        requireUserId()
        require(recordId.isNotBlank()) { "Attendance record ID is required" }
        val ref = orgRef(orgId).collection("attendance").document(recordId)
        try {
            ref.delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, ref.path, auth)
            throw e
        }
    }

    fun generateMonthlyAttendanceReport(
        records: List<AttendanceRecord>,
        monthKey: String
    ): List<MonthlyStaffAttendanceSummary> {
        val filtered = records.filter { it.monthKey == monthKey }
        return filtered.groupBy { it.staffId.ifBlank { it.staffName } }
            .map { (key, list) ->
                val hours = list.sumOf { rec ->
                    val outMs = rec.checkOutTimeMs
                    if (outMs != null && outMs > rec.checkInTimeMs) {
                        (outMs - rec.checkInTimeMs) / 3_600_000.0
                    } else {
                        if (rec.status == "half_day") 4.0 else 8.0
                    }
                }
                MonthlyStaffAttendanceSummary(
                    staffName = list.first().staffName,
                    staffId = key,
                    totalDaysLogged = list.map { it.dateKey }.distinct().size,
                    presentDays = list.count { it.status == "present" },
                    lateDays = list.count { it.status == "late" },
                    fieldVisits = list.count { it.status == "field_visit" },
                    halfDays = list.count { it.status == "half_day" },
                    totalHoursWorked = hours
                )
            }
            .sortedBy { it.staffName }
    }

    // --- Clients & External Communication Updates ---

    fun observeClients(orgId: String): Flow<List<ClientProfile>> =
        observeSubcollection(orgId, "clients", ClientProfile::class.java)

    fun observeClientUpdates(orgId: String): Flow<List<ClientUpdateLog>> =
        observeSubcollection(orgId, "clientUpdates", ClientUpdateLog::class.java)

    suspend fun saveClient(orgId: String, client: ClientProfile): Result<String> = runCatching {
        val uid = requireUserId()
        val col = orgRef(orgId).collection("clients")
        val docRef = if (client.id.isBlank()) col.document() else col.document(client.id)
        val memberUids = (listOf(orgId, uid) + client.memberUids).distinct()
        if (client.id.isBlank()) {
            val payload = mapOf(
                "ownerUid" to orgId,
                "memberUids" to memberUids,
                "name" to client.name,
                "companyName" to client.companyName,
                "phone" to client.phone,
                "email" to client.email,
                "address" to client.address,
                "serviceCategory" to client.serviceCategory,
                "projectStatus" to client.projectStatus,
                "lastUpdateNote" to client.lastUpdateNote,
                "lastContactedAtMs" to client.lastContactedAtMs,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            try {
                docRef.set(payload).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.CREATE, docRef.path, auth)
                throw e
            }
        } else {
            try {
                docRef.update(
                    mapOf(
                        "projectStatus" to client.projectStatus,
                        "lastUpdateNote" to client.lastUpdateNote,
                        "lastContactedAtMs" to client.lastContactedAtMs,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, docRef.path, auth)
                throw e
            }
        }
        docRef.id
    }

    suspend fun logClientCommunication(
        orgId: String,
        client: ClientProfile,
        channel: String,
        subject: String,
        message: String,
        newStatus: String
    ): Result<String> = runCatching {
        val uid = requireUserId()
        val senderName = auth.currentUser?.displayName?.takeIf { it.isNotBlank() } ?: "Team Member"
        val logRef = orgRef(orgId).collection("clientUpdates").document()
        val clientRef = orgRef(orgId).collection("clients").document(client.id)
        val memberUids = (listOf(orgId, uid) + client.memberUids).distinct()
        val nowMs = System.currentTimeMillis()

        val batch = db.batch()
        batch.set(
            logRef,
            mapOf(
                "ownerUid" to orgId,
                "memberUids" to memberUids,
                "clientId" to client.id,
                "clientName" to client.name,
                "channel" to channel,
                "subject" to subject,
                "message" to message,
                "sentByUid" to uid,
                "sentByName" to senderName,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.update(
            clientRef,
            mapOf(
                "projectStatus" to newStatus,
                "lastUpdateNote" to message.take(450),
                "lastContactedAtMs" to nowMs,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        try {
            batch.commit().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, logRef.path, auth)
            throw e
        }
        logRef.id
    }

    private fun <T> observeGuestSubcollection(
        orgId: String,
        collectionName: String,
        clazz: Class<T>
    ): Flow<List<T>> = flow {
        val uid = requireUserId()
        val path = "organizations/$orgId/$collectionName"
        val query = orgRef(orgId)
            .collection(collectionName)
            .whereEqualTo("requesterUid", uid)
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path, auth)
                    }
                    throw error
                }
        )
    }

    // --- Bookings, Service Requests & Complaints ---

    fun observeBookings(orgId: String): Flow<List<ServiceBooking>> =
        observeSubcollection(orgId, "bookings", ServiceBooking::class.java)

    fun observeGuestBookings(orgId: String): Flow<List<ServiceBooking>> =
        observeGuestSubcollection(orgId, "bookings", ServiceBooking::class.java)

    suspend fun saveBooking(orgId: String, booking: ServiceBooking): Result<String> = runCatching {
        val uid = requireUserId()
        val callerEmail = auth.currentUser?.email?.trim()?.lowercase(Locale.US).orEmpty()
        val col = orgRef(orgId).collection("bookings")
        val docRef = if (booking.id.isBlank()) col.document() else col.document(booking.id)
        val memberUids = (listOf(orgId, uid) + booking.memberUids).distinct()
        if (booking.id.isBlank()) {
            val payload = mapOf(
                "ownerUid" to orgId,
                "memberUids" to memberUids,
                "requesterUid" to booking.requesterUid.ifBlank { uid },
                "requesterEmail" to booking.requesterEmail.ifBlank { callerEmail },
                "clientName" to booking.clientName,
                "clientPhone" to booking.clientPhone,
                "serviceType" to booking.serviceType,
                "scheduledDateKey" to booking.scheduledDateKey,
                "timeSlot" to booking.timeSlot,
                "location" to booking.location,
                "assignedStaffId" to booking.assignedStaffId,
                "assignedStaffName" to booking.assignedStaffName,
                "estimatedAmount" to booking.estimatedAmount,
                "status" to booking.status,
                "notes" to booking.notes,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            try {
                docRef.set(payload).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.CREATE, docRef.path, auth)
                throw e
            }
        } else {
            try {
                docRef.update(
                    mapOf(
                        "status" to booking.status,
                        "assignedStaffId" to booking.assignedStaffId,
                        "assignedStaffName" to booking.assignedStaffName,
                        "notes" to booking.notes,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, docRef.path, auth)
                throw e
            }
        }
        docRef.id
    }

    suspend fun cancelGuestBooking(orgId: String, bookingId: String): Result<Unit> = runCatching {
        requireUserId()
        val ref = orgRef(orgId).collection("bookings").document(bookingId)
        try {
            ref.update(
                mapOf(
                    "status" to "cancelled",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path, auth)
            throw e
        }
    }

    fun observeServiceRequests(orgId: String): Flow<List<ServiceRequest>> =
        observeSubcollection(orgId, "serviceRequests", ServiceRequest::class.java)

    fun observeGuestServiceRequests(orgId: String): Flow<List<ServiceRequest>> =
        observeGuestSubcollection(orgId, "serviceRequests", ServiceRequest::class.java)

    suspend fun saveServiceRequest(orgId: String, req: ServiceRequest): Result<String> = runCatching {
        val uid = requireUserId()
        val callerEmail = auth.currentUser?.email?.trim()?.lowercase(Locale.US).orEmpty()
        val col = orgRef(orgId).collection("serviceRequests")
        val docRef = if (req.id.isBlank()) col.document() else col.document(req.id)
        val memberUids = (listOf(orgId, uid) + req.memberUids).distinct()
        if (req.id.isBlank()) {
            val payload = mapOf(
                "ownerUid" to orgId,
                "memberUids" to memberUids,
                "requesterUid" to req.requesterUid.ifBlank { uid },
                "requesterEmail" to req.requesterEmail.ifBlank { callerEmail },
                "requestCode" to req.requestCode,
                "clientName" to req.clientName,
                "clientPhone" to req.clientPhone,
                "category" to req.category,
                "title" to req.title,
                "description" to req.description,
                "priority" to req.priority,
                "status" to req.status,
                "assignedStaffId" to req.assignedStaffId,
                "assignedStaffName" to req.assignedStaffName,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            try {
                docRef.set(payload).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.CREATE, docRef.path, auth)
                throw e
            }
        } else {
            try {
                docRef.update(
                    mapOf(
                        "status" to req.status,
                        "priority" to req.priority,
                        "assignedStaffId" to req.assignedStaffId,
                        "assignedStaffName" to req.assignedStaffName,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, docRef.path, auth)
                throw e
            }
        }
        docRef.id
    }

    fun observeComplaints(orgId: String): Flow<List<ServiceComplaint>> =
        observeSubcollection(orgId, "serviceComplaints", ServiceComplaint::class.java)

    fun observeGuestComplaints(orgId: String): Flow<List<ServiceComplaint>> =
        observeGuestSubcollection(orgId, "serviceComplaints", ServiceComplaint::class.java)

    suspend fun saveComplaint(orgId: String, complaint: ServiceComplaint): Result<String> = runCatching {
        val uid = requireUserId()
        val callerEmail = auth.currentUser?.email?.trim()?.lowercase(Locale.US).orEmpty()
        val col = orgRef(orgId).collection("serviceComplaints")
        val docRef = if (complaint.id.isBlank()) col.document() else col.document(complaint.id)
        val memberUids = (listOf(orgId, uid) + complaint.memberUids).distinct()
        if (complaint.id.isBlank()) {
            val payload = mapOf(
                "ownerUid" to orgId,
                "memberUids" to memberUids,
                "complaintCode" to complaint.complaintCode.ifBlank { "CMP-${System.currentTimeMillis() % 10000}" },
                "requesterUid" to complaint.requesterUid.ifBlank { uid },
                "requesterEmail" to complaint.requesterEmail.ifBlank { callerEmail },
                "clientName" to complaint.clientName,
                "clientPhone" to complaint.clientPhone,
                "location" to complaint.location,
                "relatedReference" to complaint.relatedReference,
                "category" to complaint.category,
                "severity" to complaint.severity,
                "subject" to complaint.subject,
                "description" to complaint.description,
                "status" to complaint.status,
                "assignedStaffId" to complaint.assignedStaffId,
                "assignedStaffName" to complaint.assignedStaffName,
                "resolutionNote" to complaint.resolutionNote,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            try {
                docRef.set(payload).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.CREATE, docRef.path, auth)
                throw e
            }
        } else {
            try {
                docRef.update(
                    mapOf(
                        "status" to complaint.status,
                        "severity" to complaint.severity,
                        "assignedStaffId" to complaint.assignedStaffId,
                        "assignedStaffName" to complaint.assignedStaffName,
                        "resolutionNote" to complaint.resolutionNote,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, docRef.path, auth)
                throw e
            }
        }
        docRef.id
    }

    // --- Debt Management ---

    fun observeDebtCases(orgId: String): Flow<List<DebtCase>> =
        observeSubcollection(orgId, "debts", DebtCase::class.java)

    suspend fun saveDebtCase(orgId: String, debt: DebtCase): Result<String> = runCatching {
        val uid = requireUserId()
        val col = orgRef(orgId).collection("debts")
        val docRef = if (debt.id.isBlank()) col.document() else col.document(debt.id)
        val memberUids = (listOf(orgId, uid) + debt.memberUids).distinct()
        if (debt.id.isBlank()) {
            val payload = mapOf(
                "ownerUid" to orgId,
                "memberUids" to memberUids,
                "caseCode" to debt.caseCode,
                "debtorName" to debt.debtorName,
                "debtorPhone" to debt.debtorPhone,
                "clientCreditorName" to debt.clientCreditorName,
                "principalAmount" to debt.principalAmount,
                "recoveredAmount" to debt.recoveredAmount,
                "dueDateKey" to debt.dueDateKey,
                "assignedStaffId" to debt.assignedStaffId,
                "assignedStaffName" to debt.assignedStaffName,
                "priority" to debt.priority,
                "status" to debt.status,
                "lastFollowUpNote" to debt.lastFollowUpNote,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            try {
                docRef.set(payload).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.CREATE, docRef.path, auth)
                throw e
            }
        } else {
            try {
                docRef.update(
                    mapOf(
                        "recoveredAmount" to debt.recoveredAmount,
                        "status" to debt.status,
                        "lastFollowUpNote" to debt.lastFollowUpNote,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, docRef.path, auth)
                throw e
            }
        }
        docRef.id
    }

    // --- Tasks & Calendar ---

    fun observeTasks(orgId: String): Flow<List<WorkTask>> =
        observeSubcollection(orgId, "tasks", WorkTask::class.java)

    suspend fun saveTask(orgId: String, task: WorkTask): Result<String> = runCatching {
        val uid = requireUserId()
        val col = orgRef(orgId).collection("tasks")
        val docRef = if (task.id.isBlank()) col.document() else col.document(task.id)
        val memberUids = (listOf(orgId, uid) + task.memberUids).distinct()
        if (task.id.isBlank()) {
            val payload = mapOf(
                "ownerUid" to orgId,
                "memberUids" to memberUids,
                "title" to task.title,
                "description" to task.description,
                "dueDateKey" to task.dueDateKey,
                "dueTime" to task.dueTime,
                "category" to task.category,
                "priority" to task.priority,
                "assignedStaffId" to task.assignedStaffId,
                "assignedStaffName" to task.assignedStaffName,
                "status" to task.status,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            try {
                docRef.set(payload).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.CREATE, docRef.path, auth)
                throw e
            }
        } else {
            try {
                docRef.update(
                    mapOf(
                        "status" to task.status,
                        "description" to task.description,
                        "dueDateKey" to task.dueDateKey,
                        "dueTime" to task.dueTime,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, docRef.path, auth)
                throw e
            }
        }
        docRef.id
    }

    // --- Billing & Integrated Payment Processing ---

    fun observeInvoices(orgId: String): Flow<List<Invoice>> =
        observeSubcollection(orgId, "invoices", Invoice::class.java)

    fun observePayments(orgId: String): Flow<List<PaymentRecord>> =
        observeSubcollection(orgId, "payments", PaymentRecord::class.java)

    suspend fun createInvoice(orgId: String, invoice: Invoice): Result<String> = runCatching {
        val uid = requireUserId()
        val docRef = orgRef(orgId).collection("invoices").document()
        val memberUids = (listOf(orgId, uid) + invoice.memberUids).distinct()
        val payload = mapOf(
            "ownerUid" to orgId,
            "memberUids" to memberUids,
            "invoiceNumber" to invoice.invoiceNumber,
            "clientName" to invoice.clientName,
            "clientGstin" to invoice.clientGstin,
            "description" to invoice.description,
            "subtotalAmount" to invoice.subtotalAmount,
            "gstPercent" to invoice.gstPercent,
            "totalAmount" to invoice.totalAmount,
            "paidAmount" to invoice.paidAmount,
            "dueDateKey" to invoice.dueDateKey,
            "status" to invoice.status,
            "paymentMethod" to invoice.paymentMethod,
            "paymentReference" to invoice.paymentReference,
            "paidAtMs" to invoice.paidAtMs,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            docRef.set(payload).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path, auth)
            throw e
        }
        docRef.id
    }

    suspend fun processInvoicePayment(
        orgId: String,
        invoice: Invoice,
        paymentAmount: Double,
        method: String,
        referenceNumber: String,
        notes: String
    ): Result<String> = runCatching {
        val uid = requireUserId()
        require(paymentAmount > 0.0) { "Payment amount must be greater than zero" }
        val recorderName = auth.currentUser?.displayName?.takeIf { it.isNotBlank() } ?: "Staff"
        val invRef = orgRef(orgId).collection("invoices").document(invoice.id)
        val payRef = orgRef(orgId).collection("payments").document()
        val newPaid = (invoice.paidAmount + paymentAmount).coerceAtMost(invoice.totalAmount)
        val newStatus = if (newPaid + 0.01 >= invoice.totalAmount) "paid" else "partial"
        val memberUids = (listOf(orgId, uid) + invoice.memberUids).distinct()
        val nowMs = System.currentTimeMillis()

        val batch = db.batch()
        batch.update(
            invRef,
            mapOf(
                "paidAmount" to newPaid,
                "status" to newStatus,
                "paymentMethod" to method,
                "paymentReference" to referenceNumber,
                "paidAtMs" to nowMs,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            payRef,
            mapOf(
                "ownerUid" to orgId,
                "memberUids" to memberUids,
                "invoiceId" to invoice.id,
                "invoiceNumber" to invoice.invoiceNumber,
                "clientName" to invoice.clientName,
                "amount" to paymentAmount,
                "method" to method,
                "referenceNumber" to referenceNumber,
                "recordedByUid" to uid,
                "recordedByName" to recorderName,
                "notes" to notes,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        try {
            batch.commit().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, invRef.path, auth)
            throw e
        }
        payRef.id
    }
}
