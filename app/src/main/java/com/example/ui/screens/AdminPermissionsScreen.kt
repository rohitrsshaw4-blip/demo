package com.example.ui.screens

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
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Organization
import com.example.data.model.StaffEnrollmentRequest
import com.example.data.model.StaffMember
import com.example.ui.components.EnrollmentApprovalCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.CyanLotus
import com.example.ui.theme.CyanSoft
import com.example.ui.theme.IndigoBrand
import com.example.ui.theme.IndigoSoft
import com.example.ui.viewmodel.ActivePermissions

@Composable
fun AdminPermissionsScreen(
    activeOrgId: String,
    currentUserId: String,
    currentUserEmail: String,
    isSuperAdmin: Boolean,
    portalMode: String,
    selectedStaffPreviewId: String?,
    organization: Organization?,
    permissions: ActivePermissions,
    staffList: List<StaffMember>,
    pendingRequests: List<StaffEnrollmentRequest> = emptyList(),
    onPortalModeChanged: (mode: String, staffPreviewId: String?) -> Unit,
    onApproveRequest: (request: StaffEnrollmentRequest, assignedRole: String, permBilling: Boolean) -> Unit = { _, _, _ -> },
    onRejectRequest: (request: StaffEnrollmentRequest) -> Unit = {},
    onUpdateStaffPermissions: (StaffMember) -> Unit,
    onUpdateOrganization: (Organization) -> Unit,
    onSignOut: () -> Unit
) {
    var office by remember(organization) { mutableStateOf(organization?.registeredOffice ?: "") }
    var gstin by remember(organization) { mutableStateOf(organization?.gstin ?: "") }
    var phone by remember(organization) { mutableStateOf(organization?.phone ?: "") }
    var email by remember(organization) { mutableStateOf(organization?.email ?: "") }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Account & Portal Switcher
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, IndigoBrand.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                color = IndigoSoft,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = IndigoBrand)
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("System Oversight & Session", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    text = currentUserEmail.ifBlank { currentUserId },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(
                                text = if (permissions.isAdmin) "ADMIN" else "STAFF",
                                tone = if (permissions.isAdmin) "admin" else "info"
                            )
                        }

                        if (isSuperAdmin) {
                            Text("Active View / Portal Mode", style = MaterialTheme.typography.labelLarge)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = portalMode == "admin",
                                    onClick = { onPortalModeChanged("admin", null) },
                                    label = { Text("Admin Oversight") },
                                    modifier = Modifier.testTag("switch_admin_mode_chip")
                                )
                                FilterChip(
                                    selected = portalMode == "staff",
                                    onClick = { onPortalModeChanged("staff", staffList.firstOrNull()?.id) },
                                    label = { Text("Staff Field View") },
                                    modifier = Modifier.testTag("switch_staff_mode_chip")
                                )
                            }
                            if (portalMode == "staff" && staffList.isNotEmpty()) {
                                Text("Preview Staff Member Permissions", style = MaterialTheme.typography.bodySmall)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(staffList, key = { it.id }) { staff ->
                                        FilterChip(
                                            selected = selectedStaffPreviewId == staff.id,
                                            onClick = { onPortalModeChanged("staff", staff.id) },
                                            label = { Text(staff.name) }
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider()

                        Surface(
                            color = CyanSoft.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (isSuperAdmin) "Admin Access Policy" else "Enrolled Staff Account",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = IndigoBrand
                                )
                                Text(
                                    text = if (isSuperAdmin) {
                                        "Admin Oversight is locked to superservice.kolkata@gmail.com. Enroll staff Google emails in Staff & GPS to grant Staff Portal access."
                                    } else {
                                        "You are signed in to the Staff Portal as an Admin-enrolled team member."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = onSignOut,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .testTag("sign_out_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Sign Out")
                        }
                    }
                }
            }

            // 2. Comprehensive Permission Management Matrix
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.Security, contentDescription = null, tint = IndigoBrand)
                    Text(
                        text = if (isSuperAdmin) "Staff Permission Management" else "Your Assigned Permissions",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (!isSuperAdmin || !permissions.isAdmin) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = if (isSuperAdmin) {
                                        "Permission settings are locked in Staff Field preview. Switch back to Admin Oversight above to manage permissions."
                                    } else {
                                        "Admin Oversight and staff permission changes are restricted exclusively to superservice.kolkata@gmail.com."
                                    },
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            if (!isSuperAdmin) {
                                HorizontalDivider()
                                PermissionReadOnlyRow("GPS Attendance Check-In", permissions.permAttendance)
                                PermissionReadOnlyRow("Client Outreach & Updates", permissions.permClients)
                                PermissionReadOnlyRow("Bookings & Service Requests", permissions.permBookings)
                                PermissionReadOnlyRow("Debt Recovery Management", permissions.permDebts)
                                PermissionReadOnlyRow("Tasks & Calendar", permissions.permTasks)
                                PermissionReadOnlyRow("Billing & Payment Processing", permissions.permBilling)
                            }
                        }
                    }
                }
            } else {
                if (pendingRequests.isNotEmpty()) {
                    item {
                        Text(
                            text = "Pending Staff Approvals (${pendingRequests.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = IndigoBrand
                        )
                    }
                    items(pendingRequests, key = { "admin_req_${it.id}" }) { req ->
                        EnrollmentApprovalCard(
                            request = req,
                            onApprove = onApproveRequest,
                            onReject = onRejectRequest
                        )
                    }
                }
                if (staffList.isEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Enroll staff members in the Staff & GPS tab to configure their individual Staff Portal permissions here.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(staffList, key = { it.id }) { staff ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(staff.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text("${staff.role} • ${staff.email}", style = MaterialTheme.typography.bodySmall, color = CyanLotus)
                                    }
                                    StatusPill(text = if (staff.isActive) "Enrolled" else "Paused", tone = if (staff.isActive) "active" else "on_hold")
                                }
                                HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                                PermissionToggleRow("Staff Portal Access Active", staff.isActive) {
                                    onUpdateStaffPermissions(staff.copy(isActive = it))
                                }
                                PermissionToggleRow("GPS Attendance Check-In", staff.permAttendance) {
                                    onUpdateStaffPermissions(staff.copy(permAttendance = it))
                                }
                                PermissionToggleRow("Client Outreach & Updates", staff.permClients) {
                                    onUpdateStaffPermissions(staff.copy(permClients = it))
                                }
                                PermissionToggleRow("Bookings & Service Requests", staff.permBookings) {
                                    onUpdateStaffPermissions(staff.copy(permBookings = it))
                                }
                                PermissionToggleRow("Debt Recovery Management", staff.permDebts) {
                                    onUpdateStaffPermissions(staff.copy(permDebts = it))
                                }
                                PermissionToggleRow("Tasks & Calendar", staff.permTasks) {
                                    onUpdateStaffPermissions(staff.copy(permTasks = it))
                                }
                                PermissionToggleRow("Billing & Payment Processing", staff.permBilling) {
                                    onUpdateStaffPermissions(staff.copy(permBilling = it))
                                }
                            }
                        }
                    }
                }

                // 3. Super Service Company Settings Editor
                if (organization != null) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(color = CyanSoft, shape = RoundedCornerShape(10.dp), modifier = Modifier.size(34.dp)) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Filled.Business, contentDescription = null, tint = IndigoBrand, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    Text("Super Service Company Profile", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                                OutlinedTextField(
                                    value = office,
                                    onValueChange = { office = it },
                                    label = { Text("Registered Office") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = gstin,
                                    onValueChange = { gstin = it },
                                    label = { Text("GSTIN") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = phone,
                                    onValueChange = { phone = it },
                                    label = { Text("Official Mobile") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = email,
                                    onValueChange = { email = it },
                                    label = { Text("Official Email") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Button(
                                    onClick = {
                                        onUpdateOrganization(
                                            organization.copy(
                                                registeredOffice = office.trim(),
                                                gstin = gstin.trim(),
                                                phone = phone.trim(),
                                                email = email.trim()
                                            )
                                        )
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = IndigoBrand),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("save_company_profile_button")
                                ) {
                                    Text("Update Company Profile")
                                }
                            }
                        }
                    }
                }

                // 4. Web & Windows Desktop Portal Companion Info
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = IndigoSoft.copy(alpha = 0.55f)),
                        border = BorderStroke(1.dp, IndigoBrand.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Web & Windows Desktop App Sync",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = IndigoBrand
                            )
                            Text(
                                text = "The companion Web & installable Windows Desktop PWA in /web connects to the same Firestore database ($activeOrgId) and enforces identical Admin, Staff, and Guest protections.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun PermissionReadOnlyRow(
    label: String,
    allowed: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f)
        )
        StatusPill(
            text = if (allowed) "Allowed" else "Restricted",
            tone = if (allowed) "active" else "on_hold"
        )
    }
}
