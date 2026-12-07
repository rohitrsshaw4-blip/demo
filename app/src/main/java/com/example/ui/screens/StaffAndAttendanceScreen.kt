package com.example.ui.screens

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.location.GpsSnapshot
import com.example.data.location.LocationTracker
import com.example.data.model.AttendanceRecord
import com.example.data.model.MonthlyStaffAttendanceSummary
import com.example.data.model.StaffEnrollmentRequest
import com.example.data.model.StaffMember
import com.example.ui.components.EmptyModuleCard
import com.example.ui.components.EnrollmentApprovalCard
import com.example.ui.components.IntentHelpers
import com.example.ui.components.StatusPill
import com.example.ui.components.formatTimeMs
import com.example.ui.theme.CyanLotus
import com.example.ui.theme.CyanSoft
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.IndigoBrand
import com.example.ui.theme.IndigoSoft
import com.example.ui.viewmodel.ActivePermissions
import com.example.ui.viewmodel.SuperServiceViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Verified
import com.example.data.model.SuperServiceDefaults
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonSoft
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StaffAndAttendanceScreen(
    permissions: ActivePermissions,
    currentUserId: String = "",
    currentUserDisplayName: String,
    staffList: List<StaffMember>,
    pendingRequests: List<StaffEnrollmentRequest> = emptyList(),
    attendanceList: List<AttendanceRecord>,
    selectedMonthKey: String,
    monthlyReport: List<MonthlyStaffAttendanceSummary>,
    onSelectMonthKey: (String) -> Unit,
    onApproveRequest: (request: StaffEnrollmentRequest, assignedRole: String, permBilling: Boolean) -> Unit = { _, _, _ -> },
    onRejectRequest: (request: StaffEnrollmentRequest) -> Unit = {},
    onSaveStaff: (StaffMember) -> Unit,
    onDeleteStaff: (String) -> Unit,
    onLogCheckIn: (staffId: String, staffName: String, gps: GpsSnapshot, status: String, notes: String) -> Unit,
    onLogCheckOut: (recordId: String, notes: String) -> Unit,
    onAdminUpdateAttendance: (record: AttendanceRecord, reviewStatus: String, adminRemarks: String) -> Unit = { _, _, _ -> },
    onDeleteAttendance: (recordId: String) -> Unit = {}
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var editingStaff by remember { mutableStateOf<StaffMember?>(null) }
    var showStaffDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Staff (${staffList.size})", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.testTag("tab_staff_directory")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("GPS Attendance", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.testTag("tab_gps_attendance")
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text("Monthly Report", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.testTag("tab_monthly_report")
            )
        }

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            when (selectedTab) {
                0 -> StaffDirectoryTab(
                    permissions = permissions,
                    staffList = staffList,
                    pendingRequests = pendingRequests,
                    onApproveRequest = onApproveRequest,
                    onRejectRequest = onRejectRequest,
                    onAddClick = {
                        editingStaff = null
                        showStaffDialog = true
                    },
                    onEditClick = { staff ->
                        editingStaff = staff
                        showStaffDialog = true
                    },
                    onDeleteClick = onDeleteStaff
                )
                1 -> GpsAttendanceTab(
                    permissions = permissions,
                    currentUserId = currentUserId,
                    currentUserDisplayName = currentUserDisplayName,
                    staffList = staffList,
                    attendanceList = attendanceList,
                    onLogCheckIn = onLogCheckIn,
                    onLogCheckOut = onLogCheckOut,
                    onAdminUpdateAttendance = onAdminUpdateAttendance,
                    onDeleteAttendance = onDeleteAttendance
                )
                2 -> MonthlyReportTab(
                    selectedMonthKey = selectedMonthKey,
                    monthlyReport = monthlyReport,
                    onSelectMonthKey = onSelectMonthKey
                )
            }
        }
    }

    if (showStaffDialog) {
        StaffMemberDialog(
            initial = editingStaff,
            onDismiss = { showStaffDialog = false },
            onSave = { staff ->
                onSaveStaff(staff)
                showStaffDialog = false
            }
        )
    }
}

@Composable
private fun StaffDirectoryTab(
    permissions: ActivePermissions,
    staffList: List<StaffMember>,
    pendingRequests: List<StaffEnrollmentRequest>,
    onApproveRequest: (request: StaffEnrollmentRequest, assignedRole: String, permBilling: Boolean) -> Unit,
    onRejectRequest: (request: StaffEnrollmentRequest) -> Unit,
    onAddClick: () -> Unit,
    onEditClick: (StaffMember) -> Unit,
    onDeleteClick: (String) -> Unit
) {
    val context = LocalContext.current
    val canEnrollStaff = permissions.isAdmin

    LazyColumn(
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (canEnrollStaff) {
            item {
                Button(
                    onClick = onAddClick,
                    colors = ButtonDefaults.buttonColors(containerColor = IndigoBrand),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("add_staff_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Enroll Staff Member & Assign Role")
                }
            }
            if (pendingRequests.isNotEmpty()) {
                item {
                    Text(
                        text = "Pending Self-Enrollment Requests (${pendingRequests.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = IndigoBrand
                    )
                }
                items(pendingRequests, key = { "req_${it.id}" }) { req ->
                    EnrollmentApprovalCard(
                        request = req,
                        onApprove = onApproveRequest,
                        onReject = onRejectRequest
                    )
                }
            }
        } else {
            item {
                Surface(
                    color = IndigoSoft.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = IndigoBrand, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Protected view: you see only your own staff profile. Only Admin (${SuperServiceDefaults.ADMIN_EMAIL}) manages the full roster.",
                            style = MaterialTheme.typography.bodySmall,
                            color = IndigoBrand
                        )
                    }
                }
            }
        }

        if (staffList.isEmpty()) {
            item {
                EmptyModuleCard(
                    icon = Icons.Filled.Badge,
                    title = "No staff members enrolled yet",
                    description = "Admin can enroll field recovery officers, facility supervisors, technicians, and accounts staff with their Google email for Staff Portal access.",
                    actionLabel = if (canEnrollStaff) "Enroll First Staff Member" else null,
                    onActionClick = if (canEnrollStaff) onAddClick else null,
                    actionTestTag = "empty_add_staff_btn"
                )
            }
        } else {
            items(staffList.sortedBy { it.name }, key = { it.id }) { staff ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = staff.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${staff.role} • ${staff.zone}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CyanLotus,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            StatusPill(
                                text = if (staff.isActive) "Active" else "Inactive",
                                tone = if (staff.isActive) "active" else "on_hold"
                            )
                        }

                        Text(
                            text = "Phone: ${staff.phone} • ${staff.email}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { IntentHelpers.dialPhone(context, staff.phone) },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.height(40.dp)
                            ) {
                                Icon(Icons.Filled.Call, contentDescription = "Call", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Call")
                            }
                            if (staff.email.isNotBlank()) {
                                OutlinedButton(
                                    onClick = {
                                        IntentHelpers.sendEmail(
                                            context,
                                            staff.email,
                                            "Super Service Assignment",
                                            "Hello ${staff.name},"
                                        )
                                    },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.height(40.dp)
                                ) {
                                    Icon(Icons.Filled.Email, contentDescription = "Email", modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Email")
                                }
                            }
                            Spacer(Modifier.weight(1f))
                            if (canEnrollStaff) {
                                IconButton(
                                    onClick = { onEditClick(staff) },
                                    modifier = Modifier.testTag("edit_staff_${staff.id}")
                                ) {
                                    Icon(Icons.Filled.Edit, contentDescription = "Edit staff")
                                }
                                IconButton(
                                    onClick = { onDeleteClick(staff.id) },
                                    modifier = Modifier.testTag("delete_staff_${staff.id}")
                                ) {
                                    Icon(
                                        Icons.Filled.DeleteOutline,
                                        contentDescription = "Remove staff",
                                        tint = MaterialTheme.colorScheme.error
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
private fun GpsAttendanceTab(
    permissions: ActivePermissions,
    currentUserId: String,
    currentUserDisplayName: String,
    staffList: List<StaffMember>,
    attendanceList: List<AttendanceRecord>,
    onLogCheckIn: (staffId: String, staffName: String, gps: GpsSnapshot, status: String, notes: String) -> Unit,
    onLogCheckOut: (recordId: String, notes: String) -> Unit,
    onAdminUpdateAttendance: (record: AttendanceRecord, reviewStatus: String, adminRemarks: String) -> Unit,
    onDeleteAttendance: (recordId: String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var hasLocationPermission by remember { mutableStateOf(LocationTracker.hasLocationPermission(context)) }
    var isCapturingGps by remember { mutableStateOf(false) }
    val ownStaffProfile = remember(staffList, currentUserId) {
        staffList.firstOrNull { it.linkedUid == currentUserId && currentUserId.isNotBlank() }
            ?: staffList.firstOrNull()
    }
    var selectedStaff by remember(staffList, permissions.isAdmin) {
        mutableStateOf<StaffMember?>(if (permissions.isAdmin) staffList.firstOrNull() else ownStaffProfile)
    }
    var selectedStatus by remember { mutableStateOf("present") }
    var notes by remember { mutableStateOf("") }
    var gpsError by remember { mutableStateOf<String?>(null) }
    var reviewFilter by remember { mutableStateOf("all") }
    var editingRecord by remember { mutableStateOf<AttendanceRecord?>(null) }

    val captureAndSubmit = {
        scope.launch {
            isCapturingGps = true
            gpsError = null
            val snapshot = LocationTracker.captureCurrentLocation(context)
            isCapturingGps = false
            if (snapshot != null) {
                val targetStaff = if (permissions.isAdmin) selectedStaff else ownStaffProfile
                val staffName = targetStaff?.name?.takeIf { it.isNotBlank() } ?: currentUserDisplayName
                val staffId = targetStaff?.id?.ifBlank { currentUserId } ?: currentUserId
                onLogCheckIn(staffId, staffName, snapshot, selectedStatus, notes.trim())
                notes = ""
            } else {
                gpsError = "Unable to acquire GPS fix. Ensure device Location / GPS is enabled and retry."
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        hasLocationPermission = granted
        if (granted) {
            captureAndSubmit()
        } else {
            gpsError = "Location permission is required to log field staff GPS coordinates."
        }
    }

    val canLogAttendance = permissions.isAdmin || permissions.permAttendance
    val filteredRecords = remember(attendanceList, reviewFilter, permissions.isAdmin) {
        val sorted = attendanceList.sortedByDescending { it.checkInTimeMs }
        if (!permissions.isAdmin || reviewFilter == "all") {
            sorted
        } else {
            sorted.filter { it.reviewStatus.ifBlank { "pending_review" } == reviewFilter }
        }
    }

    LazyColumn(
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxSize()
            .testTag("attendance_lazy_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (canLogAttendance) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, CyanLotus.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                color = CyanSoft,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.MyLocation, contentDescription = null, tint = IndigoBrand)
                                }
                            }
                            Column {
                                Text(
                                    text = if (permissions.isAdmin) "Live GPS Attendance Check-In" else "Mark My GPS Attendance",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (permissions.isAdmin) {
                                        "Log GPS attendance or review & edit staff logs below"
                                    } else {
                                        "Marks your own GPS check-in; Admin reviews & edits final logs"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (permissions.isAdmin && staffList.isNotEmpty()) {
                            Text("Select Staff Member", style = MaterialTheme.typography.labelLarge)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(staffList, key = { it.id }) { member ->
                                    FilterChip(
                                        selected = selectedStaff?.id == member.id,
                                        onClick = { selectedStaff = member },
                                        label = { Text(member.name) }
                                    )
                                }
                            }
                        } else {
                            val selfName = ownStaffProfile?.name?.takeIf { it.isNotBlank() } ?: currentUserDisplayName
                            Surface(
                                color = IndigoSoft.copy(alpha = 0.6f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Marking attendance as: $selfName (Submitted for Admin review)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = IndigoBrand,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }

                        Text("Attendance Type", style = MaterialTheme.typography.labelLarge)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val statuses = listOf(
                                "present" to "Present",
                                "field_visit" to "Field Visit",
                                "late" to "Late",
                                "half_day" to "Half Day"
                            )
                            items(statuses) { (code, label) ->
                                FilterChip(
                                    selected = selectedStatus == code,
                                    onClick = { selectedStatus = code },
                                    label = { Text(label) }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it },
                            label = { Text("Site / Visit Remarks (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (!gpsError.isNullOrBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = gpsError.orEmpty(),
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        Button(
                            onClick = {
                                if (LocationTracker.hasLocationPermission(context)) {
                                    hasLocationPermission = true
                                    captureAndSubmit()
                                } else {
                                    permissionLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION
                                        )
                                    )
                                }
                            },
                            enabled = !isCapturingGps,
                            colors = ButtonDefaults.buttonColors(containerColor = IndigoBrand),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("capture_gps_checkin_button")
                        ) {
                            if (isCapturingGps) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(10.dp))
                                Text("Acquiring GPS Location…")
                            } else {
                                Icon(Icons.Filled.LocationOn, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    if (hasLocationPermission) "Capture GPS & Check In"
                                    else "Grant Location & Check In"
                                )
                            }
                        }
                    }
                }
            }
        }

        if (permissions.isAdmin) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Admin Attendance Review & Audit (${filteredRecords.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = IndigoBrand
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val filters = listOf(
                            "all" to "All (${attendanceList.size})",
                            "pending_review" to "Pending (${attendanceList.count { it.reviewStatus.ifBlank { "pending_review" } == "pending_review" }})",
                            "approved" to "Approved",
                            "edited" to "Edited",
                            "flagged" to "Flagged"
                        )
                        items(filters) { (key, label) ->
                            FilterChip(
                                selected = reviewFilter == key,
                                onClick = { reviewFilter = key },
                                label = { Text(label) },
                                modifier = Modifier.testTag("attendance_review_filter_$key")
                            )
                        }
                    }
                }
            }
        }

        if (filteredRecords.isEmpty()) {
            item {
                EmptyModuleCard(
                    icon = Icons.Filled.LocationOn,
                    title = if (attendanceList.isEmpty()) "No GPS attendance logs yet" else "No logs match selected review filter",
                    description = "Staff GPS check-ins appear here for real-time tracking and Admin review."
                )
            }
        } else {
            items(filteredRecords, key = { it.id }) { rec ->
                val effectiveReviewStatus = rec.reviewStatus.ifBlank { "pending_review" }
                val reviewTone = when (effectiveReviewStatus) {
                    "approved" -> "success"
                    "edited" -> "brand"
                    "flagged" -> "danger"
                    else -> "warning"
                }
                val reviewLabel = when (effectiveReviewStatus) {
                    "approved" -> "Approved"
                    "edited" -> "Edited by Admin"
                    "flagged" -> "Flagged"
                    else -> "Pending Review"
                }
                val isOwnRecord = currentUserId.isBlank() || rec.staffUid == currentUserId || rec.staffUid.isBlank()

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("attendance_card_${rec.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = rec.staffName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusPill(text = rec.status, tone = rec.status)
                                StatusPill(text = reviewLabel, tone = reviewTone)
                            }
                        }
                        Text(
                            text = rec.addressLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = String.format(
                                Locale.US,
                                "Lat %.5f, Lng %.5f (±%.0fm)",
                                rec.latitude,
                                rec.longitude,
                                rec.locationAccuracyMeters
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = CyanLotus
                        )
                        if (rec.notes.isNotBlank()) {
                            Text(
                                text = "Staff Note: ${rec.notes}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (rec.adminRemarks.isNotBlank() || rec.reviewedBy.isNotBlank()) {
                            Surface(
                                color = when (effectiveReviewStatus) {
                                    "flagged" -> CrimsonSoft.copy(alpha = 0.6f)
                                    "approved" -> IndigoSoft.copy(alpha = 0.45f)
                                    else -> AmberSoft.copy(alpha = 0.55f)
                                },
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                    if (rec.adminRemarks.isNotBlank()) {
                                        Text(
                                            text = "Admin Remarks: ${rec.adminRemarks}",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    if (rec.reviewedBy.isNotBlank()) {
                                        Text(
                                            text = "Reviewed by ${rec.reviewedBy}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "In: ${formatTimeMs(rec.checkInTimeMs)}" +
                                    if (rec.checkOutTimeMs != null) "\nOut: ${formatTimeMs(rec.checkOutTimeMs)}" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (rec.checkOutTimeMs == null && canLogAttendance && (permissions.isAdmin || isOwnRecord)) {
                                OutlinedButton(
                                    onClick = { onLogCheckOut(rec.id, rec.notes) },
                                    modifier = Modifier
                                        .height(40.dp)
                                        .testTag("checkout_btn_${rec.id}")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Check Out")
                                }
                            }
                        }

                        if (permissions.isAdmin) {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (effectiveReviewStatus != "approved") {
                                    OutlinedButton(
                                        onClick = {
                                            onAdminUpdateAttendance(
                                                rec,
                                                "approved",
                                                rec.adminRemarks.ifBlank { "Verified by Admin" }
                                            )
                                        },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                            .testTag("approve_attendance_${rec.id}")
                                    ) {
                                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = EmeraldSuccess, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Approve", color = EmeraldSuccess)
                                    }
                                }
                                Button(
                                    onClick = { editingRecord = rec },
                                    colors = ButtonDefaults.buttonColors(containerColor = IndigoBrand),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .testTag("edit_attendance_${rec.id}")
                                ) {
                                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Review & Edit")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingRecord?.let { target ->
        AdminEditAttendanceDialog(
            record = target,
            onDismiss = { editingRecord = null },
            onSave = { updated, reviewStatus, adminRemarks ->
                onAdminUpdateAttendance(updated, reviewStatus, adminRemarks)
                editingRecord = null
            },
            onDelete = {
                onDeleteAttendance(target.id)
                editingRecord = null
            }
        )
    }
}

@Composable
private fun AdminEditAttendanceDialog(
    record: AttendanceRecord,
    onDismiss: () -> Unit,
    onSave: (AttendanceRecord, String, String) -> Unit,
    onDelete: () -> Unit
) {
    val statuses = listOf(
        "present" to "Present",
        "field_visit" to "Field Visit",
        "late" to "Late",
        "half_day" to "Half Day"
    )
    val reviewOptions = listOf(
        "approved" to "Approved",
        "edited" to "Edited",
        "flagged" to "Flagged",
        "pending_review" to "Pending"
    )
    var status by remember(record.id) { mutableStateOf(record.status) }
    var reviewStatus by remember(record.id) {
        mutableStateOf(
            if (record.reviewStatus == "pending_review" || record.reviewStatus.isBlank()) "edited"
            else record.reviewStatus
        )
    }
    var checkInHm by remember(record.id) { mutableStateOf(formatHhMm(record.checkInTimeMs)) }
    var checkOutHm by remember(record.id) {
        mutableStateOf(record.checkOutTimeMs?.let { formatHhMm(it) }.orEmpty())
    }
    var addressLabel by remember(record.id) { mutableStateOf(record.addressLabel) }
    var notes by remember(record.id) { mutableStateOf(record.notes) }
    var adminRemarks by remember(record.id) { mutableStateOf(record.adminRemarks) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Verified, contentDescription = null, tint = IndigoBrand)
                Text("Review & Edit Attendance")
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "${record.staffName} • ${record.dateKey}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = IndigoBrand
                )
                Text("Attendance Status", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(statuses) { (code, label) ->
                        FilterChip(
                            selected = status == code,
                            onClick = { status = code },
                            label = { Text(label) },
                            modifier = Modifier.testTag("admin_att_status_$code")
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = checkInHm,
                        onValueChange = { checkInHm = it },
                        label = { Text("Check-In (HH:mm)") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("admin_att_checkin_input")
                    )
                    OutlinedTextField(
                        value = checkOutHm,
                        onValueChange = { checkOutHm = it },
                        label = { Text("Check-Out (HH:mm)") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("admin_att_checkout_input")
                    )
                }
                OutlinedTextField(
                    value = addressLabel,
                    onValueChange = { addressLabel = it },
                    label = { Text("Location / Site Address") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Staff / Shift Notes") },
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Admin Review Decision", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(reviewOptions) { (code, label) ->
                        FilterChip(
                            selected = reviewStatus == code,
                            onClick = { reviewStatus = code },
                            label = { Text(label) },
                            modifier = Modifier.testTag("admin_att_review_$code")
                        )
                    }
                }
                OutlinedTextField(
                    value = adminRemarks,
                    onValueChange = { adminRemarks = it },
                    label = { Text("Admin Remarks") },
                    placeholder = { Text("e.g., Adjusted shift time after supervisor check") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_att_remarks_input")
                )
                TextButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_admin_attendance_btn")
                ) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = CrimsonAlert)
                    Spacer(Modifier.width(6.dp))
                    Text("Delete Attendance Entry", color = CrimsonAlert)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsedIn = parseHhMmOnBase(record.checkInTimeMs, checkInHm) ?: record.checkInTimeMs
                    val parsedOut = if (checkOutHm.trim().isBlank()) {
                        null
                    } else {
                        parseHhMmOnBase(record.checkOutTimeMs ?: parsedIn, checkOutHm)
                            ?: record.checkOutTimeMs
                    }
                    val updated = record.copy(
                        status = status,
                        checkInTimeMs = parsedIn,
                        checkOutTimeMs = parsedOut,
                        addressLabel = addressLabel.trim().ifBlank { record.addressLabel },
                        notes = notes.trim()
                    )
                    onSave(updated, reviewStatus, adminRemarks.trim())
                },
                colors = ButtonDefaults.buttonColors(containerColor = IndigoBrand),
                modifier = Modifier.testTag("save_admin_attendance_btn")
            ) {
                Text("Save Review & Changes")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

private fun formatHhMm(timeMs: Long): String {
    if (timeMs <= 0L) return "09:30"
    return SimpleDateFormat("HH:mm", Locale.US).format(Date(timeMs))
}

private fun parseHhMmOnBase(baseMs: Long, hhMm: String): Long? {
    val parts = hhMm.trim().split(":")
    if (parts.size != 2) return null
    val hour = parts[0].toIntOrNull() ?: return null
    val minute = parts[1].toIntOrNull() ?: return null
    if (hour !in 0..23 || minute !in 0..59) return null
    val cal = Calendar.getInstance().apply {
        timeInMillis = if (baseMs > 0L) baseMs else System.currentTimeMillis()
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, minute)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return cal.timeInMillis
}

@Composable
private fun MonthlyReportTab(
    selectedMonthKey: String,
    monthlyReport: List<MonthlyStaffAttendanceSummary>,
    onSelectMonthKey: (String) -> Unit
) {
    val context = LocalContext.current
    val recentMonths = remember {
        val fmt = SimpleDateFormat("yyyy-MM", Locale.US)
        val cal = Calendar.getInstance()
        (0..4).map { offset ->
            val c = (cal.clone() as Calendar).apply { add(Calendar.MONTH, -offset) }
            fmt.format(c.time)
        }
    }

    val totalDays = monthlyReport.sumOf { it.totalDaysLogged }
    val totalVisits = monthlyReport.sumOf { it.fieldVisits }
    val totalHours = monthlyReport.sumOf { it.totalHoursWorked }

    LazyColumn(
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Automated Monthly Management Report", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(recentMonths) { mk ->
                    FilterChip(
                        selected = selectedMonthKey == mk,
                        onClick = { onSelectMonthKey(mk) },
                        label = { Text(mk) }
                    )
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = IndigoSoft),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        ReportStat("Staff Logged", "${monthlyReport.size}")
                        ReportStat("Total Shifts", "$totalDays")
                        ReportStat("Field Visits", "$totalVisits")
                        ReportStat("Est. Hours", String.format(Locale.US, "%.1fh", totalHours))
                    }
                    Button(
                        onClick = {
                            if (monthlyReport.isEmpty()) {
                                Toast.makeText(context, "No attendance entries for $selectedMonthKey", Toast.LENGTH_SHORT).show()
                            } else {
                                val reportBody = buildString {
                                    appendLine("SUPER SERVICE - MONTHLY ATTENDANCE REPORT ($selectedMonthKey)")
                                    appendLine("Registered Office: 2/H/26, Bipra Das Street, Kolkata-700009")
                                    appendLine("--------------------------------------------------")
                                    monthlyReport.forEach { s ->
                                        appendLine("${s.staffName}: ${s.totalDaysLogged} days | Present: ${s.presentDays} | Field: ${s.fieldVisits} | Late: ${s.lateDays} | Half: ${s.halfDays} | Hours: ${String.format(Locale.US, "%.1f", s.totalHoursWorked)}")
                                    }
                                }
                                IntentHelpers.shareText(context, "Super Service Attendance $selectedMonthKey", reportBody)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = IndigoBrand),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("export_monthly_report_button")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Export / Share Monthly Report")
                    }
                }
            }
        }

        if (monthlyReport.isEmpty()) {
            item {
                EmptyModuleCard(
                    icon = Icons.Filled.Assessment,
                    title = "No attendance records for $selectedMonthKey",
                    description = "Monthly management summaries automatically aggregate GPS check-ins, field visits, late marks, and total hours."
                )
            }
        } else {
            items(monthlyReport, key = { it.staffId }) { row ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(row.staffName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                text = String.format(Locale.US, "%.1f hrs", row.totalHoursWorked),
                                style = MaterialTheme.typography.labelLarge,
                                color = EmeraldSuccess
                            )
                        }
                        HorizontalDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            ReportStat("Days", "${row.totalDaysLogged}")
                            ReportStat("Present", "${row.presentDays}")
                            ReportStat("Field", "${row.fieldVisits}")
                            ReportStat("Late", "${row.lateDays}")
                            ReportStat("Half", "${row.halfDays}")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = IndigoBrand)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun StaffMemberDialog(
    initial: StaffMember?,
    onDismiss: () -> Unit,
    onSave: (StaffMember) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var email by remember { mutableStateOf(initial?.email ?: "") }
    var role by remember { mutableStateOf(initial?.role?.takeUnless { it.equals("Admin", ignoreCase = true) } ?: "Field Officer") }
    var zone by remember { mutableStateOf(initial?.zone ?: "Kolkata Central") }
    var isActive by remember { mutableStateOf(initial?.isActive ?: true) }
    var permBilling by remember { mutableStateOf(initial?.permBilling ?: false) }

    val roles = listOf("Field Officer", "Facility Supervisor", "Technician", "Accounts", "Recovery Officer")
    val trimmedEmail = email.trim().lowercase(Locale.US)
    val isEmailValid = trimmedEmail.contains("@") &&
        trimmedEmail.contains(".") &&
        !trimmedEmail.contains(" ") &&
        !com.example.data.model.SuperServiceDefaults.isAdminEmail(trimmedEmail)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Enroll Staff Member" else "Edit Enrolled Staff") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Full Name*") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Mobile Number*") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Staff Google Email*") },
                    supportingText = { Text("Required so this staff member can access the Staff Portal") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Assigned Role", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(roles) { r ->
                        FilterChip(selected = role == r, onClick = { role = r }, label = { Text(r) })
                    }
                }
                OutlinedTextField(
                    value = zone,
                    onValueChange = { zone = it },
                    label = { Text("Assigned Zone / Branch") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Staff Portal Access Active")
                    Switch(checked = isActive, onCheckedChange = { isActive = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Allow Billing & Payments")
                    Switch(checked = permBilling, onCheckedChange = { permBilling = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val base = initial ?: StaffMember()
                    onSave(
                        base.copy(
                            name = name.trim(),
                            phone = phone.trim(),
                            email = trimmedEmail,
                            role = role,
                            zone = zone.trim().ifBlank { "Kolkata" },
                            isActive = isActive,
                            permBilling = permBilling,
                            permStaff = false,
                            permSettings = false
                        )
                    )
                },
                enabled = name.isNotBlank() && phone.trim().length >= 3 && isEmailValid,
                modifier = Modifier.testTag("confirm_save_staff_button")
            ) {
                Text("Save & Enroll")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
