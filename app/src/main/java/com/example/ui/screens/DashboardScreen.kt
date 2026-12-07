package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Payment
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AttendanceRecord
import com.example.data.model.DebtCase
import com.example.data.model.Invoice
import com.example.data.model.Organization
import com.example.data.model.PaymentRecord
import com.example.data.model.ServiceBooking
import com.example.data.model.ServiceComplaint
import com.example.data.model.ServiceRequest
import com.example.data.model.StaffMember
import com.example.data.model.SuperServiceDefaults
import com.example.data.model.WorkTask
import com.example.ui.components.EmptyModuleCard
import com.example.ui.components.IntentHelpers
import com.example.ui.components.MetricTile
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StatusPill
import com.example.ui.components.formatInr
import com.example.ui.components.formatShortTimeMs
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CyanLotus
import com.example.ui.theme.CyanSoft
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.IndigoBrand
import com.example.ui.theme.IndigoDark
import com.example.ui.theme.IndigoSoft
import com.example.ui.viewmodel.ActivePermissions
import com.example.ui.viewmodel.SuperServiceViewModel

@Composable
fun DashboardScreen(
    organization: Organization?,
    permissions: ActivePermissions,
    staffList: List<StaffMember>,
    attendanceList: List<AttendanceRecord>,
    bookingsList: List<ServiceBooking>,
    serviceRequests: List<ServiceRequest>,
    complaintsList: List<ServiceComplaint> = emptyList(),
    debtCases: List<DebtCase>,
    tasksList: List<WorkTask>,
    invoicesList: List<Invoice>,
    paymentsList: List<PaymentRecord>,
    pendingEnrollmentCount: Int = 0,
    onNavigateToStaff: () -> Unit,
    onNavigateToOperations: (Int) -> Unit,
    onNavigateToBilling: () -> Unit,
    onCreateInvoice: (Invoice) -> Unit,
    onProcessPayment: (Invoice, Double, String, String, String) -> Unit
) {
    val context = LocalContext.current
    val org = organization ?: Organization()
    val todayKey = remember { SuperServiceViewModel.currentDateKey() }

    val activeStaffCount = staffList.count { it.isActive }
    val todayAttendanceCount = attendanceList.count { it.dateKey == todayKey }
    val openDebtsTotal = debtCases.sumOf { it.balanceAmount }
    val recoveredDebtsTotal = debtCases.sumOf { it.recoveredAmount }
    val openRequestsCount = serviceRequests.count { it.status !in listOf("resolved", "closed") }
    val openComplaintsCount = complaintsList.count { it.status !in listOf("resolved", "closed") }
    val pendingBookingsCount = bookingsList.count { it.status in listOf("pending", "confirmed", "in_progress") }
    val todayTasksCount = tasksList.count { it.dueDateKey == todayKey && it.status != "done" }

    val totalBilled = invoicesList.sumOf { it.totalAmount }
    val totalCollected = invoicesList.sumOf { it.paidAmount }
    val totalOutstanding = (totalBilled - totalCollected).coerceAtLeast(0.0)
    val unpaidInvoices = invoicesList.filter { it.status != "paid" && it.balanceDue > 0.01 }
        .sortedBy { it.dueDateKey }

    var showNewInvoiceDialog by remember { mutableStateOf(false) }
    var paymentTargetInvoice by remember { mutableStateOf<Invoice?>(null) }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Company Hero Card
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(IndigoBrand, IndigoDark)
                                )
                            )
                            .padding(18.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Surface(
                                    color = Color.White,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.size(64.dp)
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.super_service_logo),
                                        contentDescription = "Super Service Logo",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(6.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = org.companyName.ifBlank { SuperServiceDefaults.COMPANY_NAME },
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    Text(
                                        text = org.tagline.ifBlank { SuperServiceDefaults.TAGLINE },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.85f)
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Surface(
                                        color = Color.White.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(50.dp)
                                    ) {
                                        Text(
                                            text = if (permissions.isAdmin) "ADMIN OVERSIGHT" else "STAFF PORTAL",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }

                            Surface(
                                color = Color.White.copy(alpha = 0.10f),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.LocationOn,
                                            contentDescription = null,
                                            tint = Color(0xFF7DD3FC),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = org.registeredOffice.ifBlank { SuperServiceDefaults.REGISTERED_OFFICE },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "GSTIN: ${org.gstin.ifBlank { SuperServiceDefaults.GSTIN }}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color(0xFFBAE6FD)
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Surface(
                                                onClick = { IntentHelpers.dialPhone(context, org.phone) },
                                                color = Color.White.copy(alpha = 0.18f),
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.testTag("hero_call_company_btn")
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Call,
                                                        contentDescription = "Call Super Service",
                                                        tint = Color.White,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Text(
                                                        text = org.phone,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = Color.White
                                                    )
                                                }
                                            }
                                            Surface(
                                                onClick = {
                                                    IntentHelpers.sendEmail(
                                                        context,
                                                        org.email,
                                                        "Super Service Desk Inquiry",
                                                        "Hello Super Service Team,"
                                                    )
                                                },
                                                color = Color.White.copy(alpha = 0.18f),
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.testTag("hero_email_company_btn")
                                            ) {
                                                Box(modifier = Modifier.padding(6.dp)) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Email,
                                                        contentDescription = "Email Super Service",
                                                        tint = Color.White,
                                                        modifier = Modifier.size(16.dp)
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
            }

            if (permissions.isAdmin && pendingEnrollmentCount > 0) {
                item {
                    Card(
                        onClick = onNavigateToStaff,
                        colors = CardDefaults.cardColors(containerColor = AmberSoft),
                        border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dashboard_pending_enrollments_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                color = AmberWarning.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Schedule,
                                        contentDescription = "Pending staff approvals",
                                        tint = AmberWarning,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "$pendingEnrollmentCount Staff Self-Enrollment Request${if (pendingEnrollmentCount == 1) "" else "s"} Pending",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Tap to review credentials and approve or decline access.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(text = "REVIEW", tone = "warning")
                        }
                    }
                }
            }

            if ((permissions.isAdmin || permissions.permBookings) && openComplaintsCount > 0) {
                item {
                    Card(
                        onClick = { onNavigateToOperations(4) },
                        colors = CardDefaults.cardColors(containerColor = CrimsonSoft),
                        border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dashboard_open_complaints_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                color = CrimsonAlert.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.ReportProblem,
                                        contentDescription = "Open service complaints",
                                        tint = CrimsonAlert,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "$openComplaintsCount Open Service Work Complaint${if (openComplaintsCount == 1) "" else "s"}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Tap to inspect guest/client complaints and log resolution.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(text = "ACTION", tone = "danger")
                        }
                    }
                }
            }

            // 2. Integrated Dashboard Billing & Payment Processing Hub
            if (permissions.isAdmin || permissions.permBilling) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, CyanLotus.copy(alpha = 0.35f)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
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
                                            Icon(
                                                imageVector = Icons.Filled.Payment,
                                                contentDescription = null,
                                                tint = IndigoBrand
                                            )
                                        }
                                    }
                                    Column {
                                        Text(
                                            text = "Billing & Payment Desk",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${invoicesList.size} invoices • ${paymentsList.size} payments logged",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                FilledTonalButton(
                                    onClick = { showNewInvoiceDialog = true },
                                    modifier = Modifier
                                        .height(40.dp)
                                        .testTag("dashboard_new_invoice_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Invoice")
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                BillingMiniStat(
                                    label = "Total Billed",
                                    amount = formatInr(totalBilled),
                                    color = IndigoBrand,
                                    modifier = Modifier.weight(1f)
                                )
                                BillingMiniStat(
                                    label = "Collected",
                                    amount = formatInr(totalCollected),
                                    color = EmeraldSuccess,
                                    modifier = Modifier.weight(1f)
                                )
                                BillingMiniStat(
                                    label = "Due",
                                    amount = formatInr(totalOutstanding),
                                    color = if (totalOutstanding > 0) AmberWarning else EmeraldSuccess,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            if (totalBilled > 0) {
                                val progress = (totalCollected / totalBilled).toFloat().coerceIn(0f, 1f)
                                LinearProgressIndicator(
                                    progress = { progress },
                                    color = EmeraldSuccess,
                                    trackColor = IndigoSoft,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(7.dp)
                                        .clip(RoundedCornerShape(50.dp))
                                )
                            }

                            if (unpaidInvoices.isEmpty()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.CheckCircle,
                                            contentDescription = null,
                                            tint = EmeraldSuccess,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = if (invoicesList.isEmpty())
                                                "Create a GST invoice to start collecting payments directly from your dashboard."
                                            else
                                                "All generated invoices are settled in full.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            } else {
                                HorizontalDivider()
                                Text(
                                    text = "Ready for Payment Collection",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = IndigoBrand
                                )
                                unpaidInvoices.take(3).forEach { inv ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${inv.invoiceNumber} • ${inv.clientName}",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "Balance: ${formatInr(inv.balanceDue)} • Due ${inv.dueDateKey}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Button(
                                                onClick = { paymentTargetInvoice = inv },
                                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                                modifier = Modifier
                                                    .height(40.dp)
                                                    .testTag("dashboard_pay_invoice_${inv.id}")
                                            ) {
                                                Text("Pay", style = MaterialTheme.typography.labelLarge)
                                            }
                                        }
                                    }
                                }
                                OutlinedButton(
                                    onClick = onNavigateToBilling,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp)
                                        .testTag("dashboard_open_billing_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Open Full Billing & Payment Ledger")
                                }
                            }
                        }
                    }
                }
            }

            // 3. Operations KPI Grid (2x2)
            item {
                SectionHeaderRow(title = "Operations Overview")
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricTile(
                            title = "Staff & GPS Logs",
                            value = "$todayAttendanceCount / $activeStaffCount",
                            subtitle = "Today",
                            icon = Icons.Filled.MyLocation,
                            accentColor = CyanLotus,
                            containerColor = CyanSoft,
                            onClick = onNavigateToStaff,
                            testTag = "kpi_staff_gps",
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            title = "Debt Outstanding",
                            value = formatInr(openDebtsTotal),
                            subtitle = "Rec: ${formatInr(recoveredDebtsTotal)}",
                            icon = Icons.Filled.AccountBalanceWallet,
                            accentColor = AmberWarning,
                            containerColor = AmberSoft,
                            onClick = { onNavigateToOperations(0) },
                            testTag = "kpi_debts",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricTile(
                            title = "Bookings & Requests",
                            value = "${pendingBookingsCount + openRequestsCount}",
                            subtitle = "$openRequestsCount open req",
                            icon = Icons.Filled.SupportAgent,
                            accentColor = IndigoBrand,
                            containerColor = IndigoSoft,
                            onClick = { onNavigateToOperations(1) },
                            testTag = "kpi_bookings_requests",
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            title = "Tasks Due Today",
                            value = "$todayTasksCount",
                            subtitle = "${tasksList.size} total",
                            icon = Icons.Filled.CalendarMonth,
                            accentColor = EmeraldSuccess,
                            containerColor = EmeraldSoft,
                            onClick = { onNavigateToOperations(3) },
                            testTag = "kpi_tasks",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 4. Today's GPS Attendance Snapshot
            item {
                SectionHeaderRow(
                    title = "Field Attendance Today",
                    actionLabel = "Log GPS",
                    onActionClick = onNavigateToStaff,
                    actionTestTag = "dashboard_log_gps_btn"
                )
            }
            val todayLogs = attendanceList.filter { it.dateKey == todayKey }.sortedByDescending { it.checkInTimeMs }
            if (todayLogs.isEmpty()) {
                item {
                    EmptyModuleCard(
                        icon = Icons.Filled.Groups,
                        title = "No field check-ins logged today",
                        description = "Track field personnel with live GPS coordinates and automated monthly attendance reports.",
                        actionLabel = "Open Staff & GPS Check-In",
                        onActionClick = onNavigateToStaff,
                        actionTestTag = "dashboard_empty_attendance_btn"
                    )
                }
            } else {
                items(todayLogs.take(4), key = { it.id }) { rec ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                color = CyanSoft,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Engineering,
                                        contentDescription = null,
                                        tint = IndigoBrand
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = rec.staffName,
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = rec.addressLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Schedule,
                                        contentDescription = null,
                                        tint = CyanLotus,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "In ${formatShortTimeMs(rec.checkInTimeMs)}" +
                                            if (rec.checkOutTimeMs != null) " • Out ${formatShortTimeMs(rec.checkOutTimeMs)}" else " • On Duty",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            StatusPill(text = rec.status, tone = rec.status)
                        }
                    }
                }
            }
        }
    }

    if (showNewInvoiceDialog) {
        CreateInvoiceDialog(
            onDismiss = { showNewInvoiceDialog = false },
            onConfirm = { invoice ->
                onCreateInvoice(invoice)
                showNewInvoiceDialog = false
            }
        )
    }

    paymentTargetInvoice?.let { target ->
        ProcessPaymentDialog(
            invoice = target,
            onDismiss = { paymentTargetInvoice = null },
            onConfirm = { amt, method, ref, notes ->
                onProcessPayment(target, amt, method, ref, notes)
                paymentTargetInvoice = null
            }
        )
    }
}

@Composable
private fun BillingMiniStat(
    label: String,
    amount: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = amount,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
