package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.location.GpsSnapshot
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
import com.example.data.model.WorkTask
import com.example.data.repository.SuperServiceRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class ActivePermissions(
    val isAdmin: Boolean = false,
    val permStaff: Boolean = false,
    val permAttendance: Boolean = false,
    val permClients: Boolean = false,
    val permBookings: Boolean = false,
    val permDebts: Boolean = false,
    val permTasks: Boolean = false,
    val permBilling: Boolean = false,
    val permSettings: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class SuperServiceViewModel(
    private val repository: SuperServiceRepository,
    val currentUserId: String,
    val currentUserEmail: String,
    val currentUserDisplayName: String = "",
    initialPortalMode: String = "staff"
) : ViewModel() {

    private val _bootstrapAccessState = MutableStateFlow<SessionAccessState>(SessionAccessState.Loading)

    private val _activeOrgId = MutableStateFlow<String?>(null)
    val activeOrgId: StateFlow<String?> = _activeOrgId.asStateFlow()

    private val _guestOrgId = MutableStateFlow<String?>(null)

    private val _portalMode = MutableStateFlow(initialPortalMode)
    val portalMode: StateFlow<String> = _portalMode.asStateFlow()

    private val _selectedStaffPreviewId = MutableStateFlow<String?>(null)
    val selectedStaffPreviewId: StateFlow<String?> = _selectedStaffPreviewId.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _isSubmittingEnrollment = MutableStateFlow(false)
    val isSubmittingEnrollment: StateFlow<Boolean> = _isSubmittingEnrollment.asStateFlow()

    private val _enrollmentError = MutableStateFlow<String?>(null)
    val enrollmentError: StateFlow<String?> = _enrollmentError.asStateFlow()

    private val _selectedMonthKey = MutableStateFlow(currentMonthKey())
    val selectedMonthKey: StateFlow<String> = _selectedMonthKey.asStateFlow()

    private val _selectedDateKey = MutableStateFlow(currentDateKey())
    val selectedDateKey: StateFlow<String> = _selectedDateKey.asStateFlow()

    fun verifyAndEnterPortal(preferredMode: String) {
        val normalizedMode = when (preferredMode) {
            "staff" -> "staff"
            "guest" -> "guest"
            else -> "admin"
        }
        _portalMode.value = normalizedMode
        _bootstrapAccessState.value = SessionAccessState.Loading
        viewModelScope.launch {
            repository.ensureSessionAndOrg(preferredPortalMode = normalizedMode)
                .onSuccess { state ->
                    when (state) {
                        is SessionAccessState.Authorized -> {
                            _guestOrgId.value = null
                            _portalMode.value = state.session.portalMode
                            _activeOrgId.value = state.session.activeOrgId
                            _bootstrapAccessState.value = state
                        }
                        is SessionAccessState.GuestAuthorized -> {
                            _activeOrgId.value = null
                            _portalMode.value = "guest"
                            _guestOrgId.value = state.session.activeOrgId.ifBlank { SuperServiceDefaults.ORG_ID }
                            _bootstrapAccessState.value = state
                        }
                        else -> {
                            _activeOrgId.value = null
                            _guestOrgId.value = null
                            _bootstrapAccessState.value = state
                        }
                    }
                }
                .onFailure { err ->
                    Log.e(TAG, "Failed to verify portal access", err)
                    _activeOrgId.value = null
                    _guestOrgId.value = null
                    val emailLower = currentUserEmail.trim().lowercase(Locale.US)
                    _bootstrapAccessState.value = if (normalizedMode == "admin" && !SuperServiceDefaults.isAdminEmail(emailLower)) {
                        SessionAccessState.AdminRestricted(emailLower)
                    } else {
                        SessionAccessState.StaffNotEnrolled(emailLower, currentUserDisplayName, null)
                    }
                    _actionMessage.value = err.localizedMessage ?: "Failed to verify workspace access"
                }
        }
    }

    private data class StreamPolicy(
        val orgId: String,
        val isSuperAdmin: Boolean,
        val emailLower: String,
        val permAttendance: Boolean,
        val permClients: Boolean,
        val permBookings: Boolean,
        val permDebts: Boolean,
        val permTasks: Boolean,
        val permBilling: Boolean
    )

    val ownEnrollmentState: StateFlow<UiState<StaffEnrollment?>> =
        if (!SuperServiceDefaults.isAdminEmail(currentUserEmail) && currentUserEmail.contains("@") && currentUserEmail.contains(".")) {
            repository.observeOwnEnrollment(SuperServiceDefaults.ORG_ID, currentUserEmail)
                .map<StaffEnrollment?, UiState<StaffEnrollment?>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    emit(UiState.Error((firestoreError ?: error).message ?: "Failed to observe enrollment"))
                }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
        } else {
            MutableStateFlow(UiState.Success(null))
        }

    val ownEnrollmentRequestState: StateFlow<UiState<StaffEnrollmentRequest?>> =
        if (!SuperServiceDefaults.isAdminEmail(currentUserEmail) && currentUserEmail.contains("@") && currentUserEmail.contains(".")) {
            repository.observeOwnEnrollmentRequest(SuperServiceDefaults.ORG_ID, currentUserEmail)
                .map<StaffEnrollmentRequest?, UiState<StaffEnrollmentRequest?>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    emit(UiState.Error((firestoreError ?: error).message ?: "Failed to observe enrollment request"))
                }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
        } else {
            MutableStateFlow(UiState.Success(null))
        }

    val accessState: StateFlow<SessionAccessState> = combine(
        _bootstrapAccessState,
        ownEnrollmentState,
        ownEnrollmentRequestState
    ) { boot, enrollUi, reqUi ->
        val emailLower = currentUserEmail.trim().lowercase(Locale.US)
        val liveEnroll = (enrollUi as? UiState.Success)?.data
        val liveReq = (reqUi as? UiState.Success)?.data
        when {
            boot is SessionAccessState.Authorized && !boot.isSuperAdmin && enrollUi is UiState.Success -> {
                when {
                    liveEnroll == null -> SessionAccessState.StaffNotEnrolled(emailLower, currentUserDisplayName, liveReq)
                    !liveEnroll.isActive -> SessionAccessState.StaffInactive(emailLower)
                    else -> boot.copy(enrollment = liveEnroll)
                }
            }
            boot is SessionAccessState.StaffNotEnrolled -> {
                if (liveEnroll != null && !liveEnroll.isActive) {
                    SessionAccessState.StaffInactive(emailLower)
                } else {
                    boot.copy(enrollmentRequest = liveReq ?: boot.enrollmentRequest)
                }
            }
            else -> boot
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), SessionAccessState.Loading)

    private val streamPolicyFlow: Flow<StreamPolicy?> = combine(_activeOrgId, accessState) { orgId, access ->
        if (orgId == null || access !is SessionAccessState.Authorized) {
            null
        } else {
            val isAdmin = access.isSuperAdmin
            val enr = access.enrollment
            StreamPolicy(
                orgId = orgId,
                isSuperAdmin = isAdmin,
                emailLower = currentUserEmail.trim().lowercase(Locale.US),
                permAttendance = isAdmin || enr?.permAttendance == true,
                permClients = isAdmin || enr?.permClients == true,
                permBookings = isAdmin || enr?.permBookings == true,
                permDebts = isAdmin || enr?.permDebts == true,
                permTasks = isAdmin || enr?.permTasks == true,
                permBilling = isAdmin || enr?.permBilling == true
            )
        }
    }

    init {
        verifyAndEnterPortal(initialPortalMode)
        if (!SuperServiceDefaults.isAdminEmail(currentUserEmail)) {
            viewModelScope.launch {
                ownEnrollmentState.collect { enrollUi ->
                    val enroll = (enrollUi as? UiState.Success)?.data
                    val boot = _bootstrapAccessState.value
                    if (enroll != null && enroll.isActive &&
                        (boot is SessionAccessState.StaffNotEnrolled || boot is SessionAccessState.StaffInactive)
                    ) {
                        verifyAndEnterPortal("staff")
                    }
                }
            }
        }
    }

    private fun <T> orgStream(
        label: String,
        streamBuilder: (String) -> Flow<T>
    ): StateFlow<UiState<T>> {
        return _activeOrgId
            .filterNotNull()
            .flatMapLatest { orgId ->
                streamBuilder(orgId)
                    .map<T, UiState<T>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        Log.w(TAG, "Error observing $label", rootError)
                        emit(UiState.Error(rootError.message ?: "Failed to load $label"))
                    }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )
    }

    private fun <T> policyOrgListStream(
        label: String,
        isAllowed: (StreamPolicy) -> Boolean,
        streamBuilder: (StreamPolicy) -> Flow<List<T>>
    ): StateFlow<UiState<List<T>>> {
        return streamPolicyFlow
            .filterNotNull()
            .flatMapLatest { policy ->
                val flow = if (isAllowed(policy)) streamBuilder(policy) else flowOf(emptyList())
                flow.map<List<T>, UiState<List<T>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        Log.w(TAG, "Error observing $label", rootError)
                        emit(UiState.Error(rootError.message ?: "Failed to load $label"))
                    }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )
    }

    val organizationState: StateFlow<UiState<Organization?>> = orgStream("organization") { repository.observeOrganization(it) }
    val memberState: StateFlow<UiState<OrgMember?>> = orgStream("member") { repository.observeCurrentMember(it) }
    val enrollmentRequestsState: StateFlow<UiState<List<StaffEnrollmentRequest>>> = orgStream("enrollmentRequests") { orgId ->
        if (SuperServiceDefaults.isAdminEmail(currentUserEmail)) {
            repository.observeEnrollmentRequests(orgId)
        } else {
            flowOf(emptyList())
        }
    }
    val staffState: StateFlow<UiState<List<StaffMember>>> =
        policyOrgListStream("staff", { true }) { policy ->
            repository.observeStaffForUser(policy.orgId, policy.isSuperAdmin, policy.emailLower)
        }
    val attendanceState: StateFlow<UiState<List<AttendanceRecord>>> =
        policyOrgListStream("attendance", { it.permAttendance }) { policy ->
            repository.observeAttendanceForUser(policy.orgId, policy.isSuperAdmin)
        }
    val clientsState: StateFlow<UiState<List<ClientProfile>>> =
        policyOrgListStream("clients", { it.permClients }) { policy ->
            repository.observeClients(policy.orgId)
        }
    val clientUpdatesState: StateFlow<UiState<List<ClientUpdateLog>>> =
        policyOrgListStream("clientUpdates", { it.permClients }) { policy ->
            repository.observeClientUpdates(policy.orgId)
        }
    private fun <T> guestStream(
        label: String,
        streamBuilder: (String) -> Flow<T>
    ): StateFlow<UiState<T>> {
        return _guestOrgId
            .filterNotNull()
            .flatMapLatest { orgId ->
                streamBuilder(orgId)
                    .map<T, UiState<T>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        Log.w(TAG, "Error observing guest $label", rootError)
                        emit(UiState.Error(rootError.message ?: "Failed to load $label"))
                    }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )
    }

    val bookingsState: StateFlow<UiState<List<ServiceBooking>>> =
        policyOrgListStream("bookings", { it.permBookings }) { policy ->
            repository.observeBookings(policy.orgId)
        }
    val serviceRequestsState: StateFlow<UiState<List<ServiceRequest>>> =
        policyOrgListStream("serviceRequests", { it.permBookings }) { policy ->
            repository.observeServiceRequests(policy.orgId)
        }
    val complaintsState: StateFlow<UiState<List<ServiceComplaint>>> =
        policyOrgListStream("complaints", { it.permBookings }) { policy ->
            repository.observeComplaints(policy.orgId)
        }
    val guestBookingsState: StateFlow<UiState<List<ServiceBooking>>> = guestStream("bookings") { repository.observeGuestBookings(it) }
    val guestServiceRequestsState: StateFlow<UiState<List<ServiceRequest>>> = guestStream("serviceRequests") { repository.observeGuestServiceRequests(it) }
    val guestComplaintsState: StateFlow<UiState<List<ServiceComplaint>>> = guestStream("complaints") { repository.observeGuestComplaints(it) }
    val debtsState: StateFlow<UiState<List<DebtCase>>> =
        policyOrgListStream("debts", { it.permDebts }) { policy ->
            repository.observeDebtCases(policy.orgId)
        }
    val tasksState: StateFlow<UiState<List<WorkTask>>> =
        policyOrgListStream("tasks", { it.permTasks }) { policy ->
            repository.observeTasks(policy.orgId)
        }
    val invoicesState: StateFlow<UiState<List<Invoice>>> =
        policyOrgListStream("invoices", { it.permBilling }) { policy ->
            repository.observeInvoices(policy.orgId)
        }
    val paymentsState: StateFlow<UiState<List<PaymentRecord>>> =
        policyOrgListStream("payments", { it.permBilling }) { policy ->
            repository.observePayments(policy.orgId)
        }

    val effectivePermissions: StateFlow<ActivePermissions> = combine(
        accessState,
        ownEnrollmentState,
        memberState,
        staffState,
        _portalMode,
        _selectedStaffPreviewId
    ) { values ->
        val access = values[0] as SessionAccessState
        val enrollUi = values[1] as UiState<StaffEnrollment?>
        val memberUi = values[2] as UiState<OrgMember?>
        val staffUi = values[3] as UiState<List<StaffMember>>
        val mode = values[4] as String
        val previewStaffId = values[5] as String?

        val authorized = access as? SessionAccessState.Authorized
        val isSuperAdmin = authorized?.isSuperAdmin == true
        val staffList = (staffUi as? UiState.Success)?.data.orEmpty()
        val previewStaff = previewStaffId?.let { id -> staffList.firstOrNull { it.id == id } }
        val liveEnrollment = (enrollUi as? UiState.Success)?.data ?: authorized?.enrollment
        val member = (memberUi as? UiState.Success)?.data

        when {
            isSuperAdmin && mode == "admin" -> ActivePermissions(
                isAdmin = true,
                permStaff = true,
                permAttendance = true,
                permClients = true,
                permBookings = true,
                permDebts = true,
                permTasks = true,
                permBilling = true,
                permSettings = true
            )
            isSuperAdmin && mode == "staff" && previewStaff != null -> ActivePermissions(
                isAdmin = false,
                permStaff = false,
                permAttendance = previewStaff.permAttendance,
                permClients = previewStaff.permClients,
                permBookings = previewStaff.permBookings,
                permDebts = previewStaff.permDebts,
                permTasks = previewStaff.permTasks,
                permBilling = previewStaff.permBilling,
                permSettings = false
            )
            isSuperAdmin -> ActivePermissions(
                isAdmin = false,
                permStaff = false,
                permAttendance = true,
                permClients = true,
                permBookings = true,
                permDebts = true,
                permTasks = true,
                permBilling = true,
                permSettings = false
            )
            liveEnrollment != null && liveEnrollment.isActive -> ActivePermissions(
                isAdmin = false,
                permStaff = false,
                permAttendance = liveEnrollment.permAttendance,
                permClients = liveEnrollment.permClients,
                permBookings = liveEnrollment.permBookings,
                permDebts = liveEnrollment.permDebts,
                permTasks = liveEnrollment.permTasks,
                permBilling = liveEnrollment.permBilling,
                permSettings = false
            )
            member != null -> ActivePermissions(
                isAdmin = false,
                permStaff = false,
                permAttendance = member.permAttendance,
                permClients = member.permClients,
                permBookings = member.permBookings,
                permDebts = member.permDebts,
                permTasks = member.permTasks,
                permBilling = member.permBilling,
                permSettings = false
            )
            else -> ActivePermissions()
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), ActivePermissions())

    val monthlyAttendanceReport: StateFlow<List<MonthlyStaffAttendanceSummary>> = combine(
        attendanceState,
        _selectedMonthKey
    ) { attUi, monthKey ->
        val records = (attUi as? UiState.Success)?.data.orEmpty()
        repository.generateMonthlyAttendanceReport(records, monthKey)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    fun clearMessage() {
        _actionMessage.value = null
    }

    fun setPortalMode(mode: String, staffPreviewId: String? = null) {
        val authorized = _bootstrapAccessState.value as? SessionAccessState.Authorized ?: return
        if (!authorized.isSuperAdmin) return
        _portalMode.value = mode
        _selectedStaffPreviewId.value = staffPreviewId
    }

    fun selectMonthKey(monthKey: String) {
        _selectedMonthKey.value = monthKey
    }

    fun selectDateKey(dateKey: String) {
        _selectedDateKey.value = dateKey
    }

    fun updateOrganizationProfile(org: Organization) = launchAction("Company profile updated") {
        repository.updateOrganizationProfile(org).getOrThrow()
    }

    fun submitSelfEnrollment(
        name: String,
        phone: String,
        requestedRole: String,
        zone: String,
        notes: String
    ) {
        _enrollmentError.value = null
        _isSubmittingEnrollment.value = true
        viewModelScope.launch {
            repository.submitSelfEnrollmentRequest(name, phone, requestedRole, zone, notes)
                .onSuccess { savedReq ->
                    val emailLower = currentUserEmail.trim().lowercase(Locale.US)
                    _bootstrapAccessState.value = SessionAccessState.StaffNotEnrolled(
                        email = emailLower,
                        displayName = savedReq.name,
                        enrollmentRequest = savedReq
                    )
                    _actionMessage.value = "Enrollment request submitted for Admin approval"
                }
                .onFailure { err ->
                    Log.w(TAG, "Self-enrollment request failed", err)
                    _enrollmentError.value = err.localizedMessage ?: "Failed to submit enrollment request"
                }
            _isSubmittingEnrollment.value = false
        }
    }

    fun approveEnrollmentRequest(
        request: StaffEnrollmentRequest,
        assignedRole: String,
        permBilling: Boolean
    ) = launchAction("Approved ${request.name} for Staff Portal") {
        val orgId = requireOrgId()
        repository.approveEnrollmentRequest(
            orgId = orgId,
            request = request,
            assignedRole = assignedRole,
            permBilling = permBilling
        ).getOrThrow()
    }

    fun rejectEnrollmentRequest(request: StaffEnrollmentRequest) =
        launchAction("Declined enrollment request for ${request.name}") {
            val orgId = requireOrgId()
            repository.rejectEnrollmentRequest(orgId, request.email).getOrThrow()
        }

    fun saveStaffMember(staff: StaffMember) = launchAction("Staff member saved") {
        val orgId = requireOrgId()
        repository.saveStaffMember(orgId, staff).getOrThrow()
    }

    fun deleteStaffMember(staffId: String) = launchAction("Staff member removed") {
        val orgId = requireOrgId()
        repository.deleteStaffMember(orgId, staffId).getOrThrow()
    }

    fun logAttendanceCheckIn(
        staffId: String,
        staffName: String,
        gps: GpsSnapshot,
        status: String,
        notes: String
    ) = launchAction("GPS Attendance logged (${gps.addressLabel})") {
        val orgId = requireOrgId()
        val now = System.currentTimeMillis()
        val record = AttendanceRecord(
            staffId = staffId.ifBlank { currentUserId },
            staffName = staffName,
            staffUid = currentUserId,
            dateKey = currentDateKey(),
            monthKey = currentMonthKey(),
            checkInTimeMs = now,
            latitude = gps.latitude,
            longitude = gps.longitude,
            locationAccuracyMeters = gps.accuracyMeters,
            addressLabel = gps.addressLabel,
            status = status,
            notes = notes
        )
        repository.logAttendanceCheckIn(orgId, record).getOrThrow()
    }

    fun logAttendanceCheckOut(recordId: String, notes: String) = launchAction("Checked out successfully") {
        val orgId = requireOrgId()
        repository.logAttendanceCheckOut(orgId, recordId, System.currentTimeMillis(), notes).getOrThrow()
    }

    fun adminUpdateAttendanceRecord(
        record: AttendanceRecord,
        reviewStatus: String,
        adminRemarks: String
    ) = launchAction("Attendance ${reviewStatus.replace('_', ' ')} saved") {
        val orgId = requireOrgId()
        repository.adminUpdateAttendanceRecord(orgId, record, reviewStatus, adminRemarks).getOrThrow()
    }

    fun deleteAttendanceRecord(recordId: String) = launchAction("Attendance entry removed") {
        val orgId = requireOrgId()
        repository.deleteAttendanceRecord(orgId, recordId).getOrThrow()
    }

    fun saveClient(client: ClientProfile) = launchAction("Client saved") {
        val orgId = requireOrgId()
        repository.saveClient(orgId, client).getOrThrow()
    }

    fun sendClientUpdate(
        client: ClientProfile,
        channel: String,
        subject: String,
        message: String,
        newStatus: String
    ) = launchAction("Client status update logged") {
        val orgId = requireOrgId()
        repository.logClientCommunication(orgId, client, channel, subject, message, newStatus).getOrThrow()
    }

    fun saveBooking(booking: ServiceBooking) = launchAction("Service booking saved") {
        val orgId = requireOrgId()
        repository.saveBooking(orgId, booking).getOrThrow()
    }

    fun submitGuestBooking(booking: ServiceBooking) = launchAction("Service booking submitted") {
        val orgId = _guestOrgId.value ?: SuperServiceDefaults.ORG_ID
        val guestEmail = currentUserEmail.trim().lowercase(Locale.US)
        repository.saveBooking(
            orgId = orgId,
            booking = booking.copy(
                requesterUid = currentUserId,
                requesterEmail = guestEmail,
                status = "pending"
            )
        ).getOrThrow()
    }

    fun cancelGuestBooking(bookingId: String) = launchAction("Booking cancelled") {
        val orgId = _guestOrgId.value ?: SuperServiceDefaults.ORG_ID
        repository.cancelGuestBooking(orgId, bookingId).getOrThrow()
    }

    fun saveServiceRequest(req: ServiceRequest) = launchAction("Service request saved") {
        val orgId = requireOrgId()
        repository.saveServiceRequest(orgId, req).getOrThrow()
    }

    fun submitGuestServiceRequest(req: ServiceRequest) = launchAction("Service request submitted") {
        val orgId = _guestOrgId.value ?: SuperServiceDefaults.ORG_ID
        val guestEmail = currentUserEmail.trim().lowercase(Locale.US)
        repository.saveServiceRequest(
            orgId = orgId,
            req = req.copy(
                requesterUid = currentUserId,
                requesterEmail = guestEmail,
                status = "open"
            )
        ).getOrThrow()
    }

    fun saveComplaint(complaint: ServiceComplaint) = launchAction("Complaint updated") {
        val orgId = requireOrgId()
        repository.saveComplaint(orgId, complaint).getOrThrow()
    }

    fun submitGuestComplaint(complaint: ServiceComplaint) = launchAction("Complaint logged with Super Service desk") {
        val orgId = _guestOrgId.value ?: SuperServiceDefaults.ORG_ID
        val guestEmail = currentUserEmail.trim().lowercase(Locale.US)
        repository.saveComplaint(
            orgId = orgId,
            complaint = complaint.copy(
                requesterUid = currentUserId,
                requesterEmail = guestEmail,
                status = "open"
            )
        ).getOrThrow()
    }

    fun saveDebtCase(debt: DebtCase) = launchAction("Debt case updated") {
        val orgId = requireOrgId()
        repository.saveDebtCase(orgId, debt).getOrThrow()
    }

    fun saveTask(task: WorkTask) = launchAction("Task saved") {
        val orgId = requireOrgId()
        repository.saveTask(orgId, task).getOrThrow()
    }

    fun createInvoice(invoice: Invoice) = launchAction("Invoice generated") {
        val orgId = requireOrgId()
        repository.createInvoice(orgId, invoice).getOrThrow()
    }

    fun processInvoicePayment(
        invoice: Invoice,
        amount: Double,
        method: String,
        referenceNumber: String,
        notes: String
    ) = launchAction("Payment processed for ${invoice.invoiceNumber}") {
        val orgId = requireOrgId()
        repository.processInvoicePayment(orgId, invoice, amount, method, referenceNumber, notes).getOrThrow()
    }

    private fun requireOrgId(): String =
        _activeOrgId.value ?: throw IllegalStateException("Workspace is still loading")

    private fun launchAction(successMsg: String, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
                _actionMessage.value = successMsg
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Action failed", e)
                _actionMessage.value = e.localizedMessage ?: "Operation failed"
            }
        }
    }

    companion object {
        private const val TAG = "SuperServiceVM"

        fun currentDateKey(timeMs: Long = System.currentTimeMillis()): String =
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(timeMs))

        fun currentMonthKey(timeMs: Long = System.currentTimeMillis()): String =
            SimpleDateFormat("yyyy-MM", Locale.US).format(Date(timeMs))
    }
}
