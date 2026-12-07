package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AttendanceRecord
import com.example.data.model.StaffEnrollmentRequest
import com.example.data.model.StaffMember
import com.example.data.model.SuperServiceDefaults
import com.example.ui.components.EmptyModuleCard
import com.example.ui.components.EnrollmentApprovalCard
import com.example.ui.components.MetricTile
import com.example.ui.components.StatusPill
import com.example.ui.components.formatTimeMs
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.CyanLotus
import com.example.ui.theme.CyanSoft
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.IndigoBrand
import com.example.ui.theme.IndigoSoft
import com.example.ui.viewmodel.ActivePermissions
import com.example.ui.viewmodel.UiState

/**
 * Secure Admin Dashboard retrieving enrolled staff members and pending registration requests
 * from Firestore (`SuperServiceRepository` streams) exclusively for `superservice.kolkata@gmail.com`.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminDashboard(
    currentUserEmail: String,
    isSuperAdmin: Boolean,
    permissions: ActivePermissions,
    staffState: UiState<List<StaffMember>>,
    enrollmentRequestsState: UiState<List<StaffEnrollmentRequest>>,
    attendanceList: List<AttendanceRecord> = emptyList(),
    onApproveRequest: (request: StaffEnrollmentRequest, assignedRole: String, permBilling: Boolean) -> Unit,
    onRejectRequest: (request: StaffEnrollmentRequest) -> Unit,
    onUpdateStaffMember: (StaffMember) -> Unit = {},
    onAdminUpdateAttendance: (record: AttendanceRecord, reviewStatus: String, adminRemarks: String) -> Unit = { _, _, _ -> },
    onNavigateToAttendanceReview: () -> Unit = {},
    onSwitchToAdminMode: (() -> Unit)? = null
) {
    val isVerifiedAdminEmail = SuperServiceDefaults.isAdminEmail(currentUserEmail)

    // Strict security gate: only the verified Super Admin email in active Admin mode may view/approve staff.
    if (!isVerifiedAdminEmail || !isSuperAdmin || !permissions.isAdmin) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp)
                .testTag("admin_dashboard_restricted"),
            contentAlignment = Alignment.Center
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.35f)),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        color = CrimsonSoft,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.size(52.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = "Admin access restricted",
                                tint = CrimsonAlert
                            )
                        }
                    }
                    Text(
                        text = if (isVerifiedAdminEmail && isSuperAdmin) {
                            "Admin Oversight Paused in Staff Preview"
                        } else {
                            "Admin Dashboard Restricted"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isVerifiedAdminEmail && isSuperAdmin) {
                            "You are currently previewing the Staff Field View. Switch back to Admin Oversight to inspect staff roles and approve pending registrations."
                        } else {
                            "Only ${SuperServiceDefaults.ADMIN_EMAIL} is authorized to list staff registrations and approve Staff Portal access."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isVerifiedAdminEmail && isSuperAdmin && onSwitchToAdminMode != null) {
                        Button(
                            onClick = onSwitchToAdminMode,
                            colors = ButtonDefaults.buttonColors(containerColor = IndigoBrand),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("admin_dashboard_resume_admin_btn")
                        ) {
                            Icon(Icons.Filled.AdminPanelSettings, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Resume Admin Oversight")
                        }
                    }
                }
            }
        }
        return
    }

    var searchQuery by remember { mutableStateOf("") }
    var selectedRoleFilter by remember { mutableStateOf("All") }
    var editingRoleStaff by remember { mutableStateOf<StaffMember?>(null) }

    val staffList = (staffState as? UiState.Success)?.data.orEmpty()
    val allRequests = (enrollmentRequestsState as? UiState.Success)?.data.orEmpty()
    val pendingRequests = remember(allRequests) {
        allRequests.filter { it.status.equals("pending", ignoreCase = true) }
    }

    val roleOptions = remember(staffList) {
        val defaults = listOf(
            "All",
            "Field Officer",
            "Facility Supervisor",
            "Technician",
            "Accounts",
            "Recovery Officer"
        )
        val extra = staffList.map { it.role.trim() }
            .filter { it.isNotBlank() && it !in defaults }
            .distinct()
        defaults + extra
    }

    val filteredStaff = remember(staffList, searchQuery, selectedRoleFilter) {
        val q = searchQuery.trim().lowercase()
        staffList.filter { staff ->
            val roleMatches = selectedRoleFilter == "All" ||
                staff.role.equals(selectedRoleFilter, ignoreCase = true)
            val queryMatches = q.isBlank() ||
                staff.name.lowercase().contains(q) ||
                staff.email.lowercase().contains(q) ||
                staff.role.lowercase().contains(q) ||
                staff.zone.lowercase().contains(q)
            roleMatches && queryMatches
        }.sortedBy { it.name.lowercase() }
    }

    val activeStaffCount = staffList.count { it.isActive }
    val distinctRoleCount = staffList.map { it.role.trim() }.filter { it.isNotBlank() }.distinct().size

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("admin_dashboard_root"),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .testTag("admin_dashboard_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Security Header & Live Summary
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, IndigoBrand.copy(alpha = 0.25f)),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                color = IndigoSoft,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.VerifiedUser,
                                        contentDescription = "Verified Admin",
                                        tint = IndigoBrand
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Admin Staff & Approval Console",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Verified: $currentUserEmail",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CyanLotus,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            StatusPill(text = "ADMIN", tone = "admin")
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MetricTile(
                                title = "Pending Approval",
                                value = "${pendingRequests.size}",
                                subtitle = "Registration queue",
                                icon = Icons.Filled.HourglassTop,
                                accentColor = if (pendingRequests.isNotEmpty()) AmberWarning else IndigoBrand,
                                containerColor = if (pendingRequests.isNotEmpty()) AmberSoft else IndigoSoft,
                                onClick = {},
                                testTag = "admin_metric_pending",
                                modifier = Modifier.weight(1f)
                            )
                            MetricTile(
                                title = "Firestore Staff",
                                value = "$activeStaffCount / ${staffList.size}",
                                subtitle = "$distinctRoleCount assigned roles",
                                icon = Icons.Filled.Group,
                                accentColor = EmeraldSuccess,
                                containerColor = EmeraldSoft,
                                onClick = {
                                    selectedRoleFilter = "All"
                                    searchQuery = ""
                                },
                                testTag = "admin_metric_staff",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // 2. Pending Staff Registrations Section (from Firestore)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.HourglassTop,
                            contentDescription = null,
                            tint = AmberWarning,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Pending Staff Registrations (${pendingRequests.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            when (enrollmentRequestsState) {
                is UiState.Loading -> {
                    item {
                        LoadingStateCard(label = "Syncing pending staff registrations from Firestore…")
                    }
                }
                is UiState.Error -> {
                    item {
                        ErrorStateCard(message = enrollmentRequestsState.message)
                    }
                }
                is UiState.Success -> {
                    if (pendingRequests.isEmpty()) {
                        item {
                            Surface(
                                color = EmeraldSoft.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.25f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = EmeraldSuccess
                                    )
                                    Text(
                                        text = "No pending staff registration requests right now.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    } else {
                        items(pendingRequests, key = { "pending_${it.id}" }) { req ->
                            EnrollmentApprovalCard(
                                request = req,
                                onApprove = onApproveRequest,
                                onReject = onRejectRequest
                            )
                        }
                    }
                }
            }

            // 2b. Attendance Logs Awaiting Admin Review
            val pendingAttendance = attendanceList
                .filter { it.reviewStatus.ifBlank { "pending_review" } == "pending_review" }
                .sortedByDescending { it.checkInTimeMs }
            if (pendingAttendance.isNotEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, CyanLotus.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_pending_attendance_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Attendance Awaiting Review (${pendingAttendance.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = IndigoBrand
                                )
                                TextButton(onClick = onNavigateToAttendanceReview) {
                                    Text("Review & Edit All")
                                }
                            }
                            pendingAttendance.take(3).forEach { rec ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${rec.staffName} • ${rec.status.replace('_', ' ')}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "${formatTimeMs(rec.checkInTimeMs)} • ${rec.addressLabel}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    OutlinedButton(
                                        onClick = {
                                            onAdminUpdateAttendance(rec, "approved", "Verified by Admin")
                                        },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier.height(38.dp)
                                    ) {
                                        Text("Approve", color = EmeraldSuccess)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Enrolled Staff Roster & Role Inspection (from Firestore)
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Badge,
                        contentDescription = null,
                        tint = IndigoBrand,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Enrolled Staff & Roles (${filteredStaff.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = { Text("Search staff by name, email, role, or zone") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Filled.Clear, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_dashboard_staff_search")
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(roleOptions) { role ->
                            FilterChip(
                                selected = selectedRoleFilter == role,
                                onClick = { selectedRoleFilter = role },
                                label = { Text(role) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = IndigoSoft,
                                    selectedLabelColor = IndigoBrand
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("role_filter_${role.lowercase().replace(' ', '_')}")
                            )
                        }
                    }
                }
            }

            when (staffState) {
                is UiState.Loading -> {
                    item {
                        LoadingStateCard(label = "Loading enrolled staff from Firestore…")
                    }
                }
                is UiState.Error -> {
                    item {
                        ErrorStateCard(message = staffState.message)
                    }
                }
                is UiState.Success -> {
                    if (filteredStaff.isEmpty()) {
                        item {
                            EmptyModuleCard(
                                icon = Icons.Filled.Badge,
                                title = if (staffList.isEmpty()) {
                                    "No staff members enrolled in Firestore"
                                } else {
                                    "No staff match the current filter"
                                },
                                description = if (staffList.isEmpty()) {
                                    "Approve a pending registration above or enroll staff members in Staff & GPS."
                                } else {
                                    "Try clearing your search or choosing 'All' roles above."
                                }
                            )
                        }
                    } else {
                        items(filteredStaff, key = { "staff_${it.id}" }) { staff ->
                            AdminStaffRoleCard(
                                staff = staff,
                                onEditRoleClick = { editingRoleStaff = staff },
                                onToggleActive = { active ->
                                    onUpdateStaffMember(staff.copy(isActive = active))
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    editingRoleStaff?.let { target ->
        EditStaffRoleDialog(
            staff = target,
            onDismiss = { editingRoleStaff = null },
            onSave = { updated ->
                onUpdateStaffMember(updated)
                editingRoleStaff = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminStaffRoleCard(
    staff: StaffMember,
    onEditRoleClick: () -> Unit,
    onToggleActive: (Boolean) -> Unit
) {
    val activePerms = remember(staff) {
        buildList {
            if (staff.permAttendance) add("GPS Attendance")
            if (staff.permClients) add("Clients")
            if (staff.permBookings) add("Bookings & Requests")
            if (staff.permDebts) add("Debt Recovery")
            if (staff.permTasks) add("Tasks")
            if (staff.permBilling) add("Billing & Pay")
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_staff_card_${staff.id}")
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = staff.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = IndigoSoft,
                            shape = RoundedCornerShape(50.dp)
                        ) {
                            Text(
                                text = "Role: ${staff.role}",
                                style = MaterialTheme.typography.labelMedium,
                                color = IndigoBrand,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        StatusPill(
                            text = if (staff.isActive) "Active" else "Paused",
                            tone = if (staff.isActive) "active" else "on_hold"
                        )
                    }
                }
                IconButton(
                    onClick = onEditRoleClick,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("edit_role_btn_${staff.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = "Edit role for ${staff.name}",
                        tint = IndigoBrand
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Filled.Email, contentDescription = null, tint = CyanLotus, modifier = Modifier.size(16.dp))
                Text(
                    text = staff.email.ifBlank { "No Google email assigned" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Filled.Phone, contentDescription = null, tint = CyanLotus, modifier = Modifier.size(15.dp))
                    Text(
                        text = staff.phone.ifBlank { "—" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Filled.LocationOn, contentDescription = null, tint = CyanLotus, modifier = Modifier.size(15.dp))
                    Text(
                        text = staff.zone.ifBlank { "Kolkata" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (activePerms.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    activePerms.forEach { permLabel ->
                        Surface(
                            color = CyanSoft.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = permLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = IndigoBrand,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Staff Portal Access",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold
                )
                Switch(
                    checked = staff.isActive,
                    onCheckedChange = onToggleActive,
                    modifier = Modifier.testTag("toggle_staff_active_${staff.id}")
                )
            }
        }
    }
}

@Composable
private fun EditStaffRoleDialog(
    staff: StaffMember,
    onDismiss: () -> Unit,
    onSave: (StaffMember) -> Unit
) {
    val roles = remember {
        listOf("Field Officer", "Facility Supervisor", "Technician", "Accounts", "Recovery Officer")
    }
    var selectedRole by remember(staff.id) { mutableStateOf(staff.role.ifBlank { "Field Officer" }) }
    var zone by remember(staff.id) { mutableStateOf(staff.zone) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Update Staff Role") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${staff.name} (${staff.email})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text("Select Assigned Role", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(roles) { role ->
                        FilterChip(
                            selected = selectedRole == role,
                            onClick = { selectedRole = role },
                            label = { Text(role) }
                        )
                    }
                }
                OutlinedTextField(
                    value = zone,
                    onValueChange = { zone = it },
                    label = { Text("Assigned Zone") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(staff.copy(role = selectedRole, zone = zone.trim()))
                },
                colors = ButtonDefaults.buttonColors(containerColor = IndigoBrand),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Save Role")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun LoadingStateCard(label: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp, color = IndigoBrand)
            Text(label, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun ErrorStateCard(message: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = CrimsonSoft),
        border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Firestore Sync Error",
                style = MaterialTheme.typography.labelLarge,
                color = CrimsonAlert,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
