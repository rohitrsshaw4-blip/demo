package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.DebtCase
import com.example.data.model.ServiceBooking
import com.example.data.model.ServiceComplaint
import com.example.data.model.ServiceRequest
import com.example.data.model.StaffMember
import com.example.data.model.WorkTask
import com.example.ui.components.EmptyModuleCard
import com.example.ui.components.IntentHelpers
import com.example.ui.components.StatusPill
import com.example.ui.components.formatInr
import com.example.ui.theme.CyanLotus
import com.example.ui.theme.CyanSoft
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.IndigoBrand
import com.example.ui.theme.IndigoSoft
import com.example.ui.theme.CrimsonAlert
import com.example.ui.viewmodel.ActivePermissions
import com.example.ui.viewmodel.SuperServiceViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OperationsScreen(
    initialTab: Int = 0,
    permissions: ActivePermissions,
    staffList: List<StaffMember>,
    debtCases: List<DebtCase>,
    bookingsList: List<ServiceBooking>,
    serviceRequests: List<ServiceRequest>,
    complaintsList: List<ServiceComplaint> = emptyList(),
    tasksList: List<WorkTask>,
    selectedDateKey: String,
    onSelectDateKey: (String) -> Unit,
    onSaveDebtCase: (DebtCase) -> Unit,
    onSaveBooking: (ServiceBooking) -> Unit,
    onSaveServiceRequest: (ServiceRequest) -> Unit,
    onSaveComplaint: (ServiceComplaint) -> Unit = {},
    onSaveTask: (WorkTask) -> Unit
) {
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }

    Column(modifier = Modifier.fillMaxSize()) {
        PrimaryScrollableTabRow(
            selectedTabIndex = selectedTab,
            edgePadding = 12.dp
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Debts (${debtCases.size})") },
                modifier = Modifier.testTag("tab_debts")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Bookings (${bookingsList.size})") },
                modifier = Modifier.testTag("tab_bookings")
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text("Service Requests (${serviceRequests.size})") },
                modifier = Modifier.testTag("tab_service_requests")
            )
            Tab(
                selected = selectedTab == 3,
                onClick = { selectedTab = 3 },
                text = { Text("Task Calendar (${tasksList.size})") },
                modifier = Modifier.testTag("tab_task_calendar")
            )
            Tab(
                selected = selectedTab == 4,
                onClick = { selectedTab = 4 },
                text = { Text("Complaints (${complaintsList.size})") },
                modifier = Modifier.testTag("tab_complaints")
            )
        }

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            when (selectedTab) {
                0 -> DebtsTab(permissions, staffList, debtCases, onSaveDebtCase)
                1 -> BookingsTab(permissions, staffList, bookingsList, onSaveBooking)
                2 -> ServiceRequestsTab(permissions, staffList, serviceRequests, onSaveServiceRequest)
                3 -> TaskCalendarTab(
                    permissions = permissions,
                    staffList = staffList,
                    tasksList = tasksList,
                    selectedDateKey = selectedDateKey,
                    onSelectDateKey = onSelectDateKey,
                    onSaveTask = onSaveTask
                )
                4 -> ComplaintsTab(permissions, staffList, complaintsList, onSaveComplaint)
            }
        }
    }
}

@Composable
private fun DebtsTab(
    permissions: ActivePermissions,
    staffList: List<StaffMember>,
    debtCases: List<DebtCase>,
    onSaveDebtCase: (DebtCase) -> Unit
) {
    val context = LocalContext.current
    val canEditDebts = permissions.isAdmin || permissions.permDebts
    var showAddDialog by remember { mutableStateOf(false) }
    var updateTarget by remember { mutableStateOf<DebtCase?>(null) }

    val totalPrincipal = debtCases.sumOf { it.principalAmount }
    val totalRecovered = debtCases.sumOf { it.recoveredAmount }
    val balance = (totalPrincipal - totalRecovered).coerceAtLeast(0.0)

    LazyColumn(
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = IndigoSoft.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Total Portfolio", style = MaterialTheme.typography.labelSmall)
                            Text(formatInr(totalPrincipal), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Column {
                            Text("Recovered", style = MaterialTheme.typography.labelSmall)
                            Text(formatInr(totalRecovered), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = EmeraldSuccess)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Outstanding", style = MaterialTheme.typography.labelSmall)
                            Text(formatInr(balance), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = IndigoBrand)
                        }
                    }
                    if (totalPrincipal > 0) {
                        LinearProgressIndicator(
                            progress = { (totalRecovered / totalPrincipal).toFloat().coerceIn(0f, 1f) },
                            color = EmeraldSuccess,
                            trackColor = Color.White,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50.dp))
                        )
                    }
                    if (canEditDebts) {
                        Button(
                            onClick = { showAddDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = IndigoBrand),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .testTag("add_debt_case_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Add Debt Recovery Case")
                        }
                    }
                }
            }
        }

        if (debtCases.isEmpty()) {
            item {
                EmptyModuleCard(
                    icon = Icons.Filled.AccountBalanceWallet,
                    title = "No active debt recovery cases",
                    description = "Track debtor accounts, creditor principals, recovered amounts, follow-up promises, and assigned recovery officers.",
                    actionLabel = if (canEditDebts) "Add First Debt Case" else null,
                    onActionClick = if (canEditDebts) { { showAddDialog = true } } else null,
                    actionTestTag = "empty_add_debt_btn"
                )
            }
        } else {
            items(debtCases.sortedBy { it.dueDateKey }, key = { it.id }) { debt ->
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
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${debt.caseCode} • ${debt.debtorName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "Creditor: ${debt.clientCreditorName} • Due ${debt.dueDateKey}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(text = debt.status, tone = debt.status)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Principal: ${formatInr(debt.principalAmount)}", style = MaterialTheme.typography.bodySmall)
                            Text("Balance: ${formatInr(debt.balanceAmount)}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = IndigoBrand)
                        }
                        if (debt.lastFollowUpNote.isNotBlank()) {
                            Text("Note: ${debt.lastFollowUpNote}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { IntentHelpers.dialPhone(context, debt.debtorPhone) },
                                modifier = Modifier.height(40.dp)
                            ) {
                                Icon(Icons.Filled.Call, contentDescription = "Call debtor", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Call")
                            }
                            Spacer(Modifier.weight(1f))
                            if (canEditDebts && (debt.status != "settled" || permissions.isAdmin)) {
                                Button(
                                    onClick = { updateTarget = debt },
                                    colors = ButtonDefaults.buttonColors(containerColor = IndigoBrand),
                                    modifier = Modifier
                                        .height(40.dp)
                                        .testTag("update_debt_${debt.id}")
                                ) {
                                    Text("Log Recovery")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddDebtDialog(
            staffList = staffList,
            onDismiss = { showAddDialog = false },
            onConfirm = { debt ->
                onSaveDebtCase(debt)
                showAddDialog = false
            }
        )
    }

    updateTarget?.let { debt ->
        UpdateDebtDialog(
            debt = debt,
            onDismiss = { updateTarget = null },
            onConfirm = { recoveredAdd, status, note ->
                val newRecovered = (debt.recoveredAmount + recoveredAdd).coerceAtMost(debt.principalAmount)
                val finalStatus = if (newRecovered + 0.01 >= debt.principalAmount) "settled" else status
                onSaveDebtCase(
                    debt.copy(
                        recoveredAmount = newRecovered,
                        status = finalStatus,
                        lastFollowUpNote = note
                    )
                )
                updateTarget = null
            }
        )
    }
}

@Composable
private fun BookingsTab(
    permissions: ActivePermissions,
    staffList: List<StaffMember>,
    bookingsList: List<ServiceBooking>,
    onSaveBooking: (ServiceBooking) -> Unit
) {
    val canBook = permissions.isAdmin || permissions.permBookings
    var showAddDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (canBook) {
            item {
                Button(
                    onClick = { showAddDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = IndigoBrand),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("add_booking_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("New Service Booking")
                }
            }
        }

        if (bookingsList.isEmpty()) {
            item {
                EmptyModuleCard(
                    icon = Icons.Filled.EventAvailable,
                    title = "No service bookings scheduled",
                    description = "Book facility audits, deep cleaning, security deployment, or recovery field visits with time slots and assigned staff.",
                    actionLabel = if (canBook) "Create First Booking" else null,
                    onActionClick = if (canBook) { { showAddDialog = true } } else null,
                    actionTestTag = "empty_add_booking_btn"
                )
            }
        } else {
            items(bookingsList.sortedBy { it.scheduledDateKey }, key = { it.id }) { booking ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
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
                            Text(booking.serviceType, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            StatusPill(text = booking.status, tone = booking.status)
                        }
                        Text("${booking.clientName} (${booking.clientPhone})", style = MaterialTheme.typography.bodySmall)
                        Text("${booking.scheduledDateKey} • ${booking.timeSlot} • ${booking.location}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Est: ${formatInr(booking.estimatedAmount)}" +
                                    if (booking.assignedStaffName.isNotBlank()) " • ${booking.assignedStaffName}" else "",
                                style = MaterialTheme.typography.labelLarge,
                                color = IndigoBrand
                            )
                            if (canBook && (booking.status !in listOf("completed", "cancelled") || permissions.isAdmin)) {
                                val nextStatus = when (booking.status) {
                                    "pending" -> "confirmed"
                                    "confirmed" -> "in_progress"
                                    "in_progress" -> "completed"
                                    else -> "confirmed"
                                }
                                OutlinedButton(
                                    onClick = { onSaveBooking(booking.copy(status = nextStatus)) },
                                    modifier = Modifier
                                        .height(38.dp)
                                        .testTag("advance_booking_${booking.id}")
                                ) {
                                    Text("Mark ${nextStatus.replace('_', ' ')}")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddBookingDialog(
            staffList = staffList,
            onDismiss = { showAddDialog = false },
            onConfirm = { b ->
                onSaveBooking(b)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun ServiceRequestsTab(
    permissions: ActivePermissions,
    staffList: List<StaffMember>,
    serviceRequests: List<ServiceRequest>,
    onSaveServiceRequest: (ServiceRequest) -> Unit
) {
    val canManage = permissions.isAdmin || permissions.permBookings
    var showAddDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (canManage) {
            item {
                Button(
                    onClick = { showAddDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = IndigoBrand),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("add_service_request_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Log Service Request")
                }
            }
        }

        if (serviceRequests.isEmpty()) {
            item {
                EmptyModuleCard(
                    icon = Icons.Filled.SupportAgent,
                    title = "No service requests open",
                    description = "Track maintenance tickets, housekeeping requests, security escalations, and recovery assignments.",
                    actionLabel = if (canManage) "Create Service Request" else null,
                    onActionClick = if (canManage) { { showAddDialog = true } } else null,
                    actionTestTag = "empty_add_request_btn"
                )
            }
        } else {
            items(serviceRequests.sortedByDescending { it.createdAt?.seconds ?: 0L }, key = { it.id }) { req ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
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
                            Text("${req.requestCode} • ${req.title}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            StatusPill(text = req.priority, tone = req.priority)
                        }
                        Text("${req.clientName} (${req.clientPhone}) • ${req.category.replace('_', ' ')}", style = MaterialTheme.typography.bodySmall, color = CyanLotus)
                        if (req.description.isNotBlank()) {
                            Text(req.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(text = req.status, tone = req.status)
                            if (canManage && (req.status !in listOf("resolved", "closed") || permissions.isAdmin)) {
                                val next = when (req.status) {
                                    "open" -> "in_progress"
                                    "assigned" -> "in_progress"
                                    "in_progress" -> "resolved"
                                    else -> "open"
                                }
                                OutlinedButton(
                                    onClick = { onSaveServiceRequest(req.copy(status = next)) },
                                    modifier = Modifier
                                        .height(38.dp)
                                        .testTag("advance_request_${req.id}")
                                ) {
                                    Text("Set ${next.replace('_', ' ')}")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddServiceRequestDialog(
            staffList = staffList,
            onDismiss = { showAddDialog = false },
            onConfirm = { req ->
                onSaveServiceRequest(req)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun TaskCalendarTab(
    permissions: ActivePermissions,
    staffList: List<StaffMember>,
    tasksList: List<WorkTask>,
    selectedDateKey: String,
    onSelectDateKey: (String) -> Unit,
    onSaveTask: (WorkTask) -> Unit
) {
    val canManageTasks = permissions.isAdmin || permissions.permTasks
    var showAddTaskDialog by remember { mutableStateOf(false) }

    // Build 14-day interactive calendar strip starting 2 days ago
    val calendarDays = remember {
        val keyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val dayFmt = SimpleDateFormat("EEE", Locale.US)
        val numFmt = SimpleDateFormat("dd", Locale.US)
        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_MONTH, -2) }
        (0..13).map {
            val date = cal.time
            val triple = Triple(keyFmt.format(date), dayFmt.format(date), numFmt.format(date))
            cal.add(Calendar.DAY_OF_MONTH, 1)
            triple
        }
    }

    val dayTasks = tasksList.filter { it.dueDateKey == selectedDateKey }.sortedBy { it.dueTime }

    LazyColumn(
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Task Schedule • $selectedDateKey", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (canManageTasks) {
                    Button(
                        onClick = { showAddTaskDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = IndigoBrand),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier
                            .height(42.dp)
                            .testTag("add_task_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New Task")
                    }
                }
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(calendarDays) { (dateKey, dayName, dayNum) ->
                    val isSelected = selectedDateKey == dateKey
                    val countForDay = tasksList.count { it.dueDateKey == dateKey && it.status != "done" }
                    Surface(
                        color = if (isSelected) IndigoBrand else MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) IndigoBrand else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier
                            .width(58.dp)
                            .clickable { onSelectDateKey(dateKey) }
                            .testTag("cal_day_$dateKey")
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = dayName.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) Color.White.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = dayNum,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                            )
                            Surface(
                                color = if (countForDay > 0) (if (isSelected) Color.White else CyanLotus) else Color.Transparent,
                                shape = RoundedCornerShape(50.dp),
                                modifier = Modifier.size(6.dp)
                            ) {}
                        }
                    }
                }
            }
        }

        if (dayTasks.isEmpty()) {
            item {
                EmptyModuleCard(
                    icon = Icons.Filled.CalendarMonth,
                    title = "No tasks scheduled for $selectedDateKey",
                    description = "Create field visits, facility audits, client calls, or billing follow-ups and track completion on the calendar.",
                    actionLabel = if (canManageTasks) "Add Task for $selectedDateKey" else null,
                    onActionClick = if (canManageTasks) { { showAddTaskDialog = true } } else null,
                    actionTestTag = "empty_add_task_btn"
                )
            }
        } else {
            items(dayTasks, key = { it.id }) { task ->
                val isDone = task.status == "done"
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        IconButton(
                            onClick = {
                                if (canManageTasks) {
                                    val next = if (isDone) "todo" else "done"
                                    onSaveTask(task.copy(status = next))
                                }
                            },
                            modifier = Modifier.testTag("toggle_task_${task.id}")
                        ) {
                            Icon(
                                imageVector = if (isDone) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                contentDescription = "Toggle task status",
                                tint = if (isDone) EmeraldSuccess else CyanLotus
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = task.title,
                                style = MaterialTheme.typography.titleSmall,
                                textDecoration = if (isDone) TextDecoration.LineThrough else null,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${task.dueTime} • ${task.category.replace('_', ' ')} • ${task.assignedStaffName.ifBlank { "Team" }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(text = task.priority, tone = task.priority)
                    }
                }
            }
        }
    }

    if (showAddTaskDialog) {
        AddTaskDialog(
            defaultDateKey = selectedDateKey,
            staffList = staffList,
            onDismiss = { showAddTaskDialog = false },
            onConfirm = { t ->
                onSaveTask(t)
                showAddTaskDialog = false
            }
        )
    }
}

@Composable
private fun AddDebtDialog(
    staffList: List<StaffMember>,
    onDismiss: () -> Unit,
    onConfirm: (DebtCase) -> Unit
) {
    var caseCode by remember { mutableStateOf("DBT-${System.currentTimeMillis().toString().takeLast(4)}") }
    var debtorName by remember { mutableStateOf("") }
    var debtorPhone by remember { mutableStateOf("") }
    var creditor by remember { mutableStateOf("") }
    var principalStr by remember { mutableStateOf("") }
    var dueDate by remember { mutableStateOf(SuperServiceViewModel.currentDateKey()) }
    var priority by remember { mutableStateOf("high") }
    var selectedStaff by remember { mutableStateOf(staffList.firstOrNull()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Debt Recovery Case") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = caseCode, onValueChange = { caseCode = it }, label = { Text("Case Code*") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = debtorName, onValueChange = { debtorName = it }, label = { Text("Debtor Name*") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = debtorPhone, onValueChange = { debtorPhone = it }, label = { Text("Debtor Phone*") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = creditor, onValueChange = { creditor = it }, label = { Text("Client / Creditor Name*") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = principalStr,
                    onValueChange = { principalStr = it },
                    label = { Text("Principal Amount (₹)*") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(value = dueDate, onValueChange = { dueDate = it }, label = { Text("Due Date (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("normal", "high", "critical")) { p ->
                        FilterChip(selected = priority == p, onClick = { priority = p }, label = { Text(p.uppercase()) })
                    }
                }
                if (staffList.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(staffList) { s ->
                            FilterChip(selected = selectedStaff?.id == s.id, onClick = { selectedStaff = s }, label = { Text(s.name) })
                        }
                    }
                }
            }
        },
        confirmButton = {
            val principal = principalStr.toDoubleOrNull() ?: 0.0
            Button(
                onClick = {
                    onConfirm(
                        DebtCase(
                            caseCode = caseCode.trim(),
                            debtorName = debtorName.trim(),
                            debtorPhone = debtorPhone.trim(),
                            clientCreditorName = creditor.trim(),
                            principalAmount = principal,
                            recoveredAmount = 0.0,
                            dueDateKey = dueDate.trim().take(10).padEnd(10, '0'),
                            assignedStaffId = selectedStaff?.id.orEmpty(),
                            assignedStaffName = selectedStaff?.name.orEmpty(),
                            priority = priority,
                            status = "open"
                        )
                    )
                },
                enabled = debtorName.isNotBlank() && debtorPhone.trim().length >= 3 && creditor.isNotBlank() && principal > 0.0,
                modifier = Modifier.testTag("confirm_add_debt_btn")
            ) { Text("Save Case") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun UpdateDebtDialog(
    debt: DebtCase,
    onDismiss: () -> Unit,
    onConfirm: (recoveredAdded: Double, status: String, note: String) -> Unit
) {
    var recoveredStr by remember { mutableStateOf("0") }
    var status by remember { mutableStateOf(debt.status) }
    var note by remember { mutableStateOf(debt.lastFollowUpNote) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Update ${debt.caseCode}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Remaining Balance: ${formatInr(debt.balanceAmount)}", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = recoveredStr,
                    onValueChange = { recoveredStr = it },
                    label = { Text("Amount Recovered Now (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("in_follow_up", "promise_to_pay", "partial", "settled", "legal")) { st ->
                        FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st.replace('_', ' ')) })
                    }
                }
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Follow-up Remarks") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(recoveredStr.toDoubleOrNull() ?: 0.0, status, note.trim()) },
                modifier = Modifier.testTag("confirm_update_debt_btn")
            ) { Text("Update") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AddBookingDialog(
    staffList: List<StaffMember>,
    onDismiss: () -> Unit,
    onConfirm: (ServiceBooking) -> Unit
) {
    var clientName by remember { mutableStateOf("") }
    var clientPhone by remember { mutableStateOf("") }
    var serviceType by remember { mutableStateOf("Facility Management Audit") }
    var dateKey by remember { mutableStateOf(SuperServiceViewModel.currentDateKey()) }
    var timeSlot by remember { mutableStateOf("10:30 AM") }
    var location by remember { mutableStateOf("") }
    var estAmountStr by remember { mutableStateOf("") }
    var selectedStaff by remember { mutableStateOf(staffList.firstOrNull()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Book Service") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = clientName, onValueChange = { clientName = it }, label = { Text("Client Name*") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = clientPhone, onValueChange = { clientPhone = it }, label = { Text("Client Phone*") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = serviceType, onValueChange = { serviceType = it }, label = { Text("Service Type*") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = dateKey, onValueChange = { dateKey = it }, label = { Text("Date (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.weight(1.2f))
                    OutlinedTextField(value = timeSlot, onValueChange = { timeSlot = it }, label = { Text("Time Slot") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("Service Address*") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = estAmountStr,
                    onValueChange = { estAmountStr = it },
                    label = { Text("Estimated Charge (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (staffList.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(staffList) { s ->
                            FilterChip(selected = selectedStaff?.id == s.id, onClick = { selectedStaff = s }, label = { Text(s.name) })
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        ServiceBooking(
                            clientName = clientName.trim(),
                            clientPhone = clientPhone.trim(),
                            serviceType = serviceType.trim(),
                            scheduledDateKey = dateKey.trim().take(10).padEnd(10, '0'),
                            timeSlot = timeSlot.trim(),
                            location = location.trim(),
                            assignedStaffId = selectedStaff?.id.orEmpty(),
                            assignedStaffName = selectedStaff?.name.orEmpty(),
                            estimatedAmount = estAmountStr.toDoubleOrNull() ?: 0.0,
                            status = "pending"
                        )
                    )
                },
                enabled = clientName.isNotBlank() && clientPhone.trim().length >= 3 && serviceType.isNotBlank() && dateKey.trim().length == 10,
                modifier = Modifier.testTag("confirm_add_booking_btn")
            ) { Text("Confirm Booking") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AddServiceRequestDialog(
    staffList: List<StaffMember>,
    onDismiss: () -> Unit,
    onConfirm: (ServiceRequest) -> Unit
) {
    var code by remember { mutableStateOf("REQ-${System.currentTimeMillis().toString().takeLast(4)}") }
    var clientName by remember { mutableStateOf("") }
    var clientPhone by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("facility_maintenance") }
    var priority by remember { mutableStateOf("medium") }
    var selectedStaff by remember { mutableStateOf(staffList.firstOrNull()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log Service Request") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Request Title*") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = clientName, onValueChange = { clientName = it }, label = { Text("Client Name*") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = clientPhone, onValueChange = { clientPhone = it }, label = { Text("Client Phone*") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Details") }, modifier = Modifier.fillMaxWidth())
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("facility_maintenance", "housekeeping", "security", "debt_recovery", "audit")) { cat ->
                        FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat.replace('_', ' ')) })
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("low", "medium", "high", "urgent")) { pr ->
                        FilterChip(selected = priority == pr, onClick = { priority = pr }, label = { Text(pr.uppercase()) })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        ServiceRequest(
                            requestCode = code,
                            clientName = clientName.trim(),
                            clientPhone = clientPhone.trim(),
                            category = category,
                            title = title.trim(),
                            description = description.trim(),
                            priority = priority,
                            status = "open",
                            assignedStaffId = selectedStaff?.id.orEmpty(),
                            assignedStaffName = selectedStaff?.name.orEmpty()
                        )
                    )
                },
                enabled = title.isNotBlank() && clientName.isNotBlank() && clientPhone.trim().length >= 3,
                modifier = Modifier.testTag("confirm_add_request_btn")
            ) { Text("Submit Request") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AddTaskDialog(
    defaultDateKey: String,
    staffList: List<StaffMember>,
    onDismiss: () -> Unit,
    onConfirm: (WorkTask) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var dateKey by remember { mutableStateOf(defaultDateKey) }
    var dueTime by remember { mutableStateOf("11:00 AM") }
    var category by remember { mutableStateOf("debt_visit") }
    var priority by remember { mutableStateOf("medium") }
    var selectedStaff by remember { mutableStateOf(staffList.firstOrNull()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Scheduled Task") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Task Title*") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = dateKey, onValueChange = { dateKey = it }, label = { Text("Date (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.weight(1.2f))
                    OutlinedTextField(value = dueTime, onValueChange = { dueTime = it }, label = { Text("Time") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("debt_visit", "facility_audit", "client_call", "billing", "admin")) { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c.replace('_', ' ')) })
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("low", "medium", "high")) { p ->
                        FilterChip(selected = priority == p, onClick = { priority = p }, label = { Text(p.uppercase()) })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        WorkTask(
                            title = title.trim(),
                            description = description.trim(),
                            dueDateKey = dateKey.trim().take(10).padEnd(10, '0'),
                            dueTime = dueTime.trim(),
                            category = category,
                            priority = priority,
                            assignedStaffId = selectedStaff?.id.orEmpty(),
                            assignedStaffName = selectedStaff?.name.orEmpty(),
                            status = "todo"
                        )
                    )
                },
                enabled = title.isNotBlank() && dateKey.trim().length == 10,
                modifier = Modifier.testTag("confirm_add_task_btn")
            ) { Text("Save Task") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun ComplaintsTab(
    permissions: ActivePermissions,
    staffList: List<StaffMember>,
    complaintsList: List<ServiceComplaint>,
    onSaveComplaint: (ServiceComplaint) -> Unit
) {
    val canManage = permissions.isAdmin || permissions.permBookings
    var resolveTarget by remember { mutableStateOf<ServiceComplaint?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (canManage) {
            item {
                Button(
                    onClick = { showAddDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("add_complaint_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Log Service Complaint")
                }
            }
        }

        if (complaintsList.isEmpty()) {
            item {
                EmptyModuleCard(
                    icon = Icons.Filled.ReportProblem,
                    title = "No service complaints logged",
                    description = "Guest and client service work complaints appear here for investigation, staff assignment, and resolution.",
                    actionLabel = if (canManage) "Log Complaint" else null,
                    onActionClick = if (canManage) { { showAddDialog = true } } else null,
                    actionTestTag = "empty_add_complaint_btn"
                )
            }
        } else {
            items(complaintsList.sortedByDescending { it.createdAt?.seconds ?: 0L }, key = { it.id }) { complaint ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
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
                                text = "${complaint.complaintCode} • ${complaint.subject}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            StatusPill(text = complaint.severity.uppercase(), tone = complaint.severity)
                        }
                        Text(
                            text = "${complaint.clientName} (${complaint.clientPhone})" +
                                if (complaint.requesterEmail.isNotBlank()) " • ${complaint.requesterEmail}" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = CyanLotus
                        )
                        if (complaint.location.isNotBlank() || complaint.relatedReference.isNotBlank()) {
                            Text(
                                text = listOfNotNull(
                                    complaint.location.takeIf { it.isNotBlank() }?.let { "Site: $it" },
                                    complaint.relatedReference.takeIf { it.isNotBlank() }?.let { "Ref: $it" }
                                ).joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = complaint.description,
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (complaint.resolutionNote.isNotBlank()) {
                            Text(
                                text = "Resolution Note: ${complaint.resolutionNote}",
                                style = MaterialTheme.typography.bodySmall,
                                color = EmeraldSuccess
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(
                                text = complaint.status.replace('_', ' ').uppercase(),
                                tone = when (complaint.status) {
                                    "resolved", "closed" -> "success"
                                    "investigating", "action_taken" -> "info"
                                    else -> "danger"
                                }
                            )
                            if (canManage && (complaint.status !in listOf("resolved", "closed") || permissions.isAdmin)) {
                                OutlinedButton(
                                    onClick = { resolveTarget = complaint },
                                    modifier = Modifier
                                        .height(38.dp)
                                        .testTag("manage_complaint_${complaint.id}")
                                ) {
                                    Text("Update / Resolve")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddComplaintDialog(
            staffList = staffList,
            onDismiss = { showAddDialog = false },
            onConfirm = { c ->
                onSaveComplaint(c)
                showAddDialog = false
            }
        )
    }

    resolveTarget?.let { target ->
        UpdateComplaintDialog(
            complaint = target,
            staffList = staffList,
            onDismiss = { resolveTarget = null },
            onConfirm = { status, staff, note ->
                onSaveComplaint(
                    target.copy(
                        status = status,
                        assignedStaffId = staff?.id ?: target.assignedStaffId,
                        assignedStaffName = staff?.name ?: target.assignedStaffName,
                        resolutionNote = note
                    )
                )
                resolveTarget = null
            }
        )
    }
}

@Composable
private fun AddComplaintDialog(
    staffList: List<StaffMember>,
    onDismiss: () -> Unit,
    onConfirm: (ServiceComplaint) -> Unit
) {
    var clientName by remember { mutableStateOf("") }
    var clientPhone by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("work_quality") }
    var severity by remember { mutableStateOf("medium") }
    var selectedStaff by remember { mutableStateOf(staffList.firstOrNull()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log Service Complaint") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Complaint Subject*") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = clientName, onValueChange = { clientName = it }, label = { Text("Client Name*") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = clientPhone, onValueChange = { clientPhone = it }, label = { Text("Client Phone*") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("Site / Location") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Issue Details*") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("work_quality", "delay", "incomplete_work", "staff_behavior", "billing_issue", "other")) { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c.replace('_', ' ')) })
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("low", "medium", "high", "urgent")) { s ->
                        FilterChip(selected = severity == s, onClick = { severity = s }, label = { Text(s.uppercase()) })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        ServiceComplaint(
                            complaintCode = "CMP-${System.currentTimeMillis() % 10000}",
                            clientName = clientName.trim(),
                            clientPhone = clientPhone.trim(),
                            location = location.trim(),
                            category = category,
                            severity = severity,
                            subject = subject.trim(),
                            description = description.trim(),
                            status = "open",
                            assignedStaffId = selectedStaff?.id.orEmpty(),
                            assignedStaffName = selectedStaff?.name.orEmpty()
                        )
                    )
                },
                enabled = subject.isNotBlank() && clientName.isNotBlank() && clientPhone.trim().length >= 3 && description.isNotBlank(),
                modifier = Modifier.testTag("confirm_add_complaint_btn")
            ) { Text("Log Complaint") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun UpdateComplaintDialog(
    complaint: ServiceComplaint,
    staffList: List<StaffMember>,
    onDismiss: () -> Unit,
    onConfirm: (status: String, staff: StaffMember?, resolutionNote: String) -> Unit
) {
    var status by remember { mutableStateOf(complaint.status) }
    var resolutionNote by remember { mutableStateOf(complaint.resolutionNote) }
    var selectedStaff by remember {
        mutableStateOf(staffList.firstOrNull { it.id == complaint.assignedStaffId })
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Manage ${complaint.complaintCode}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(complaint.subject, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("open", "investigating", "action_taken", "resolved", "closed")) { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.replace('_', ' ')) }
                        )
                    }
                }
                if (staffList.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(staffList) { s ->
                            FilterChip(
                                selected = selectedStaff?.id == s.id,
                                onClick = { selectedStaff = s },
                                label = { Text(s.name) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = resolutionNote,
                    onValueChange = { resolutionNote = it },
                    label = { Text("Action / Resolution Note") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(status, selectedStaff, resolutionNote.trim()) },
                modifier = Modifier.testTag("confirm_update_complaint_btn")
            ) { Text("Save Update") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
