package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.BusinessCenter
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.BusinessCenter
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.repository.SuperServiceRepository
import com.example.ui.auth.LoginScreen
import com.example.ui.auth.PendingStaffRegistration
import com.example.ui.auth.RegistrationScreen
import com.example.ui.auth.signOut
import com.example.ui.components.StatusPill
import com.example.ui.screens.AdminDashboard
import com.example.ui.screens.AdminPermissionsScreen
import com.example.ui.screens.ClientsAndBillingScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.GuestPortalScreen
import com.example.ui.screens.OperationsScreen
import com.example.ui.screens.StaffAndAttendanceScreen
import com.example.ui.theme.IndigoBrand
import com.example.ui.theme.SuperServiceTheme
import com.example.ui.viewmodel.SuperServiceViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.ui.text.style.TextAlign
import com.example.data.model.SessionAccessState
import com.example.data.model.SuperServiceDefaults
import com.example.ui.theme.CyanSoft
import com.example.ui.theme.IndigoSoft

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SuperServiceTheme {
                AppNavigation()
            }
        }
    }
}

private fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

private data class NavDestination(
    val index: Int,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@Composable
fun AppNavigation(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    var selectedPortalMode by remember { mutableStateOf("staff") }
    var showRegistrationScreen by remember { mutableStateOf(false) }
    var pendingRegistrationDraft by remember { mutableStateOf<PendingStaffRegistration?>(null) }

    val user = currentUser
    if (user == null) {
        if (showRegistrationScreen) {
            RegistrationScreen(
                initialDraft = pendingRegistrationDraft,
                onNavigateToLogin = { showRegistrationScreen = false },
                onGoogleRegistrationAuthenticated = { draft ->
                    pendingRegistrationDraft = draft
                    selectedPortalMode = "staff"
                    showRegistrationScreen = false
                }
            )
        } else {
            LoginScreen(
                selectedPortalMode = selectedPortalMode,
                onPortalModeChanged = { selectedPortalMode = it },
                onNavigateToRegistration = {
                    selectedPortalMode = "staff"
                    showRegistrationScreen = true
                },
                onAuthSuccess = {}
            )
        }
    } else {
        val effectiveInitialMode = if (
            SuperServiceDefaults.isAdminEmail(user.email) && selectedPortalMode != "guest"
        ) {
            "admin"
        } else {
            selectedPortalMode
        }
        key(user.uid) {
            SuperServiceShell(
                currentUserId = user.uid,
                currentUserDisplayName = user.displayName?.takeIf { it.isNotBlank() } ?: user.email.orEmpty(),
                currentUserEmail = user.email.orEmpty(),
                initialPortalMode = effectiveInitialMode,
                initialRegistrationDraft = pendingRegistrationDraft,
                onDraftConsumed = { pendingRegistrationDraft = null }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SuperServiceShell(
    currentUserId: String,
    currentUserDisplayName: String,
    currentUserEmail: String,
    initialPortalMode: String,
    initialRegistrationDraft: PendingStaffRegistration? = null,
    onDraftConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val viewModel: SuperServiceViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                SuperServiceViewModel(
                    repository = SuperServiceRepository(db),
                    currentUserId = currentUserId,
                    currentUserEmail = currentUserEmail,
                    currentUserDisplayName = currentUserDisplayName,
                    initialPortalMode = initialPortalMode
                )
            }
        }
    )

    val accessState by viewModel.accessState.collectAsStateWithLifecycle()
    val activeOrgId by viewModel.activeOrgId.collectAsStateWithLifecycle()
    val portalMode by viewModel.portalMode.collectAsStateWithLifecycle()
    val selectedStaffPreviewId by viewModel.selectedStaffPreviewId.collectAsStateWithLifecycle()
    val permissions by viewModel.effectivePermissions.collectAsStateWithLifecycle()

    val orgState by viewModel.organizationState.collectAsStateWithLifecycle()
    val staffState by viewModel.staffState.collectAsStateWithLifecycle()
    val attendanceState by viewModel.attendanceState.collectAsStateWithLifecycle()
    val clientsState by viewModel.clientsState.collectAsStateWithLifecycle()
    val clientUpdatesState by viewModel.clientUpdatesState.collectAsStateWithLifecycle()
    val bookingsState by viewModel.bookingsState.collectAsStateWithLifecycle()
    val requestsState by viewModel.serviceRequestsState.collectAsStateWithLifecycle()
    val complaintsState by viewModel.complaintsState.collectAsStateWithLifecycle()
    val guestBookingsState by viewModel.guestBookingsState.collectAsStateWithLifecycle()
    val guestRequestsState by viewModel.guestServiceRequestsState.collectAsStateWithLifecycle()
    val guestComplaintsState by viewModel.guestComplaintsState.collectAsStateWithLifecycle()
    val debtsState by viewModel.debtsState.collectAsStateWithLifecycle()
    val tasksState by viewModel.tasksState.collectAsStateWithLifecycle()
    val invoicesState by viewModel.invoicesState.collectAsStateWithLifecycle()
    val paymentsState by viewModel.paymentsState.collectAsStateWithLifecycle()

    val selectedMonthKey by viewModel.selectedMonthKey.collectAsStateWithLifecycle()
    val selectedDateKey by viewModel.selectedDateKey.collectAsStateWithLifecycle()
    val monthlyReport by viewModel.monthlyAttendanceReport.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
    val enrollmentRequestsState by viewModel.enrollmentRequestsState.collectAsStateWithLifecycle()
    val isSubmittingEnrollment by viewModel.isSubmittingEnrollment.collectAsStateWithLifecycle()
    val enrollmentError by viewModel.enrollmentError.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(actionMessage) {
        val msg = actionMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    var selectedNavIndex by remember { mutableIntStateOf(0) }
    var operationsSubTab by remember { mutableIntStateOf(0) }
    var clientsBillingSubTab by remember { mutableIntStateOf(0) }
    var adminSubTab by remember { mutableIntStateOf(0) }

    val destinations = remember {
        listOf(
            NavDestination(0, R.string.nav_dashboard, Icons.Filled.Dashboard, Icons.Outlined.Dashboard, "nav_dashboard"),
            NavDestination(1, R.string.nav_staff, Icons.Filled.Groups, Icons.Outlined.Groups, "nav_staff"),
            NavDestination(2, R.string.nav_operations, Icons.Filled.BusinessCenter, Icons.Outlined.BusinessCenter, "nav_operations"),
            NavDestination(3, R.string.nav_clients_billing, Icons.AutoMirrored.Filled.ReceiptLong, Icons.AutoMirrored.Outlined.ReceiptLong, "nav_clients_billing"),
            NavDestination(4, R.string.nav_admin, Icons.Filled.AdminPanelSettings, Icons.Outlined.AdminPanelSettings, "nav_admin")
        )
    }

    val organization = (orgState as? UiState.Success)?.data
    val staffList = (staffState as? UiState.Success)?.data.orEmpty()
    val attendanceList = (attendanceState as? UiState.Success)?.data.orEmpty()
    val clientsList = (clientsState as? UiState.Success)?.data.orEmpty()
    val clientUpdates = (clientUpdatesState as? UiState.Success)?.data.orEmpty()
    val bookingsList = (bookingsState as? UiState.Success)?.data.orEmpty()
    val serviceRequests = (requestsState as? UiState.Success)?.data.orEmpty()
    val complaintsList = (complaintsState as? UiState.Success)?.data.orEmpty()
    val guestBookingsList = (guestBookingsState as? UiState.Success)?.data.orEmpty()
    val guestServiceRequests = (guestRequestsState as? UiState.Success)?.data.orEmpty()
    val guestComplaintsList = (guestComplaintsState as? UiState.Success)?.data.orEmpty()
    val debtCases = (debtsState as? UiState.Success)?.data.orEmpty()
    val tasksList = (tasksState as? UiState.Success)?.data.orEmpty()
    val invoicesList = (invoicesState as? UiState.Success)?.data.orEmpty()
    val paymentsList = (paymentsState as? UiState.Success)?.data.orEmpty()
    val pendingEnrollmentRequests = (enrollmentRequestsState as? UiState.Success)?.data
        .orEmpty()
        .filter { it.status == "pending" }

    when (val currentAccess = accessState) {
        is SessionAccessState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = IndigoBrand)
                    Spacer(Modifier.size(12.dp))
                    Text("Verifying Super Service credentials…", style = MaterialTheme.typography.bodyMedium)
                }
            }
            return
        }
        is SessionAccessState.AdminRestricted -> {
            AccessRestrictedScreen(
                title = "Admin Portal Restricted",
                signedInEmail = currentAccess.email,
                message = "Admin access is restricted strictly to ${SuperServiceDefaults.ADMIN_EMAIL}.\n\nIf you are a staff member, continue to the Staff Portal to log in or submit a self-enrollment request for Admin approval. Guests & clients can continue directly to Guest Services.",
                primaryActionLabel = "Continue to Staff Portal / Self-Enroll",
                onPrimaryAction = { viewModel.verifyAndEnterPortal("staff") },
                secondaryActionLabel = "Guest Services (Book / Request / Complain)",
                onSecondaryAction = { viewModel.verifyAndEnterPortal("guest") },
                onSignOut = { signOut(credentialManager = credentialManager, scope = scope) }
            )
            return
        }
        is SessionAccessState.StaffNotEnrolled -> {
            LaunchedEffect(currentAccess.email, currentAccess.enrollmentRequest?.status, initialRegistrationDraft) {
                val draft = initialRegistrationDraft
                if (draft != null && currentAccess.enrollmentRequest == null &&
                    draft.name.isNotBlank() && draft.phone.trim().length >= 3
                ) {
                    viewModel.submitSelfEnrollment(
                        name = draft.name,
                        phone = draft.phone,
                        requestedRole = draft.requestedRole,
                        zone = draft.zone,
                        notes = draft.notes
                    )
                    onDraftConsumed()
                }
            }
            RegistrationScreen(
                signedInEmail = currentAccess.email,
                initialDisplayName = currentAccess.displayName.ifBlank { currentUserDisplayName },
                initialDraft = initialRegistrationDraft,
                existingRequest = currentAccess.enrollmentRequest,
                isSubmitting = isSubmittingEnrollment,
                errorMessage = enrollmentError,
                onSubmitRequest = { name, phone, role, zone, notes ->
                    onDraftConsumed()
                    viewModel.submitSelfEnrollment(name, phone, role, zone, notes)
                },
                onRetryAccessCheck = { viewModel.verifyAndEnterPortal("staff") },
                onContinueAsGuest = { viewModel.verifyAndEnterPortal("guest") },
                onSignOut = {
                    onDraftConsumed()
                    signOut(credentialManager = credentialManager, scope = scope)
                }
            )
            return
        }
        is SessionAccessState.GuestAuthorized -> {
            GuestPortalScreen(
                guestEmail = currentAccess.session.email.ifBlank { currentUserEmail },
                guestName = currentAccess.session.displayName.ifBlank { currentUserDisplayName },
                bookingsList = guestBookingsList,
                serviceRequests = guestServiceRequests,
                complaintsList = guestComplaintsList,
                snackbarHostState = snackbarHostState,
                onCreateBooking = viewModel::submitGuestBooking,
                onCancelBooking = viewModel::cancelGuestBooking,
                onCreateServiceRequest = viewModel::submitGuestServiceRequest,
                onCreateComplaint = viewModel::submitGuestComplaint,
                onSwitchToStaffPortal = { viewModel.verifyAndEnterPortal("staff") },
                onSignOut = { signOut(credentialManager = credentialManager, scope = scope) }
            )
            return
        }
        is SessionAccessState.StaffInactive -> {
            AccessRestrictedScreen(
                title = "Staff Access Paused",
                signedInEmail = currentAccess.email,
                message = "Your staff profile (${currentAccess.email}) is currently marked inactive by the Admin (${SuperServiceDefaults.ADMIN_EMAIL}).",
                primaryActionLabel = "Retry Access Check",
                onPrimaryAction = { viewModel.verifyAndEnterPortal("staff") },
                onSignOut = { signOut(credentialManager = credentialManager, scope = scope) }
            )
            return
        }
        is SessionAccessState.Authorized -> Unit
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = IndigoBrand
                    ),
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                color = Color.White,
                                shape = RoundedCornerShape(8.dp),
                                shadowElevation = 1.dp,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.super_service_logo),
                                    contentDescription = stringResource(R.string.cd_company_logo),
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(2.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = organization?.companyName ?: "Super Service",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Kolkata • Debt & Facility Mgmt",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    },
                    actions = {
                        StatusPill(
                            text = if (permissions.isAdmin) "ADMIN" else "STAFF",
                            tone = if (permissions.isAdmin) "admin" else "info",
                            modifier = Modifier.padding(end = 12.dp)
                        )
                    }
                )
            },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar {
                        destinations.forEach { dest ->
                            val selected = selectedNavIndex == dest.index
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectedNavIndex = dest.index },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        Spacer(Modifier.size(8.dp))
                        destinations.forEach { dest ->
                            val selected = selectedNavIndex == dest.index
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectedNavIndex = dest.index },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                if (activeOrgId == null) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = IndigoBrand)
                            Spacer(Modifier.size(12.dp))
                            Text("Connecting to Super Service workspace…", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                } else {
                    when (selectedNavIndex) {
                        0 -> DashboardScreen(
                            organization = organization,
                            permissions = permissions,
                            staffList = staffList,
                            attendanceList = attendanceList,
                            bookingsList = bookingsList,
                            serviceRequests = serviceRequests,
                            complaintsList = complaintsList,
                            debtCases = debtCases,
                            tasksList = tasksList,
                            invoicesList = invoicesList,
                            paymentsList = paymentsList,
                            pendingEnrollmentCount = pendingEnrollmentRequests.size,
                            onNavigateToStaff = { selectedNavIndex = 1 },
                            onNavigateToOperations = { subTab ->
                                operationsSubTab = subTab
                                selectedNavIndex = 2
                            },
                            onNavigateToBilling = {
                                clientsBillingSubTab = 1
                                selectedNavIndex = 3
                            },
                            onCreateInvoice = viewModel::createInvoice,
                            onProcessPayment = viewModel::processInvoicePayment
                        )
                        1 -> StaffAndAttendanceScreen(
                            permissions = permissions,
                            currentUserId = currentUserId,
                            currentUserDisplayName = currentUserDisplayName,
                            staffList = staffList,
                            pendingRequests = pendingEnrollmentRequests,
                            attendanceList = attendanceList,
                            selectedMonthKey = selectedMonthKey,
                            monthlyReport = monthlyReport,
                            onSelectMonthKey = viewModel::selectMonthKey,
                            onApproveRequest = viewModel::approveEnrollmentRequest,
                            onRejectRequest = viewModel::rejectEnrollmentRequest,
                            onSaveStaff = viewModel::saveStaffMember,
                            onDeleteStaff = viewModel::deleteStaffMember,
                            onLogCheckIn = viewModel::logAttendanceCheckIn,
                            onLogCheckOut = viewModel::logAttendanceCheckOut,
                            onAdminUpdateAttendance = viewModel::adminUpdateAttendanceRecord,
                            onDeleteAttendance = viewModel::deleteAttendanceRecord
                        )
                        2 -> OperationsScreen(
                            initialTab = operationsSubTab,
                            permissions = permissions,
                            staffList = staffList,
                            debtCases = debtCases,
                            bookingsList = bookingsList,
                            serviceRequests = serviceRequests,
                            complaintsList = complaintsList,
                            tasksList = tasksList,
                            selectedDateKey = selectedDateKey,
                            onSelectDateKey = viewModel::selectDateKey,
                            onSaveDebtCase = viewModel::saveDebtCase,
                            onSaveBooking = viewModel::saveBooking,
                            onSaveServiceRequest = viewModel::saveServiceRequest,
                            onSaveComplaint = viewModel::saveComplaint,
                            onSaveTask = viewModel::saveTask
                        )
                        3 -> ClientsAndBillingScreen(
                            initialTab = clientsBillingSubTab,
                            organization = organization,
                            permissions = permissions,
                            clientsList = clientsList,
                            clientUpdates = clientUpdates,
                            invoicesList = invoicesList,
                            paymentsList = paymentsList,
                            onSaveClient = viewModel::saveClient,
                            onSendClientUpdate = viewModel::sendClientUpdate,
                            onCreateInvoice = viewModel::createInvoice,
                            onProcessPayment = viewModel::processInvoicePayment
                        )
                        4 -> {
                            val isSuperAdminFlag = (accessState as? SessionAccessState.Authorized)?.isSuperAdmin == true
                            Column(modifier = Modifier.fillMaxSize()) {
                                PrimaryTabRow(selectedTabIndex = adminSubTab) {
                                    Tab(
                                        selected = adminSubTab == 0,
                                        onClick = { adminSubTab = 0 },
                                        text = {
                                            Text(
                                                text = "Staff & Approvals (${pendingEnrollmentRequests.size})",
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        modifier = Modifier.testTag("tab_admin_dashboard")
                                    )
                                    Tab(
                                        selected = adminSubTab == 1,
                                        onClick = { adminSubTab = 1 },
                                        text = {
                                            Text(
                                                text = "Permissions & Org",
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        modifier = Modifier.testTag("tab_admin_permissions")
                                    )
                                }
                                when (adminSubTab) {
                                    0 -> AdminDashboard(
                                        currentUserEmail = currentUserEmail,
                                        isSuperAdmin = isSuperAdminFlag,
                                        permissions = permissions,
                                        staffState = staffState,
                                        enrollmentRequestsState = enrollmentRequestsState,
                                        attendanceList = attendanceList,
                                        onApproveRequest = viewModel::approveEnrollmentRequest,
                                        onRejectRequest = viewModel::rejectEnrollmentRequest,
                                        onUpdateStaffMember = viewModel::saveStaffMember,
                                        onAdminUpdateAttendance = viewModel::adminUpdateAttendanceRecord,
                                        onNavigateToAttendanceReview = { selectedNavIndex = 1 },
                                        onSwitchToAdminMode = { viewModel.setPortalMode("admin", null) }
                                    )
                                    else -> AdminPermissionsScreen(
                                        activeOrgId = activeOrgId.orEmpty(),
                                        currentUserId = currentUserId,
                                        currentUserEmail = currentUserEmail,
                                        isSuperAdmin = isSuperAdminFlag,
                                        portalMode = portalMode,
                                        selectedStaffPreviewId = selectedStaffPreviewId,
                                        organization = organization,
                                        permissions = permissions,
                                        staffList = staffList,
                                        pendingRequests = pendingEnrollmentRequests,
                                        onPortalModeChanged = viewModel::setPortalMode,
                                        onApproveRequest = viewModel::approveEnrollmentRequest,
                                        onRejectRequest = viewModel::rejectEnrollmentRequest,
                                        onUpdateStaffPermissions = viewModel::saveStaffMember,
                                        onUpdateOrganization = viewModel::updateOrganizationProfile,
                                        onSignOut = {
                                            signOut(credentialManager = credentialManager, scope = scope)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AccessRestrictedScreen(
    title: String,
    signedInEmail: String,
    message: String,
    primaryActionLabel: String,
    onPrimaryAction: () -> Unit,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
    onSignOut: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, IndigoBrand.copy(alpha = 0.25f)),
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(12.dp),
                    shadowElevation = 2.dp,
                    modifier = Modifier.size(72.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.super_service_logo),
                        contentDescription = stringResource(R.string.cd_company_logo),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(6.dp)
                    )
                }

                Surface(
                    color = IndigoSoft,
                    shape = RoundedCornerShape(50.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = IndigoBrand,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelLarge,
                            color = IndigoBrand,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (signedInEmail.isNotBlank()) {
                    Surface(
                        color = CyanSoft,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "Signed in: $signedInEmail",
                            style = MaterialTheme.typography.labelMedium,
                            color = IndigoBrand,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Button(
                    onClick = onPrimaryAction,
                    colors = ButtonDefaults.buttonColors(containerColor = IndigoBrand),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("restricted_primary_action_btn")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(primaryActionLabel)
                }

                if (secondaryActionLabel != null && onSecondaryAction != null) {
                    OutlinedButton(
                        onClick = onSecondaryAction,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("restricted_guest_action_btn")
                    ) {
                        Text(secondaryActionLabel)
                    }
                }

                OutlinedButton(
                    onClick = onSignOut,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("restricted_sign_out_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Sign Out & Switch Account")
                }
            }
        }
    }
}
