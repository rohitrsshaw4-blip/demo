package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ServiceBooking
import com.example.data.model.ServiceComplaint
import com.example.data.model.ServiceRequest
import com.example.data.model.SuperServiceDefaults
import com.example.ui.components.EmptyModuleCard
import com.example.ui.components.IntentHelpers
import com.example.ui.components.StatusPill
import com.example.ui.components.formatInr
import com.example.ui.theme.CyanLotus
import com.example.ui.theme.CyanSoft
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.IndigoBrand
import com.example.ui.theme.IndigoSoft
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonSoft
import com.example.ui.viewmodel.SuperServiceViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuestPortalScreen(
    guestEmail: String,
    guestName: String,
    bookingsList: List<ServiceBooking>,
    serviceRequests: List<ServiceRequest>,
    complaintsList: List<ServiceComplaint>,
    snackbarHostState: SnackbarHostState,
    onCreateBooking: (ServiceBooking) -> Unit,
    onCancelBooking: (String) -> Unit,
    onCreateServiceRequest: (ServiceRequest) -> Unit,
    onCreateComplaint: (ServiceComplaint) -> Unit,
    onSwitchToStaffPortal: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }

    var showNewBookingDialog by remember { mutableStateOf(false) }
    var showNewRequestDialog by remember { mutableStateOf(false) }
    var showNewComplaintDialog by remember { mutableStateOf(false) }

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
                                text = SuperServiceDefaults.COMPANY_NAME,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Guest & Client Service Desk",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                actions = {
                    StatusPill(text = "GUEST", tone = "info")
                    Spacer(Modifier.width(4.dp))
                    IconButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("guest_sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "Sign out",
                            tint = CrimsonAlert
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                PrimaryTabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Book Service (${bookingsList.size})") },
                        modifier = Modifier.testTag("guest_tab_bookings")
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Requests (${serviceRequests.size})") },
                        modifier = Modifier.testTag("guest_tab_requests")
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = { Text("Complaints (${complaintsList.size})") },
                        modifier = Modifier.testTag("guest_tab_complaints")
                    )
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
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
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Welcome, ${guestName.ifBlank { "Guest" }}",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = guestEmail,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            OutlinedButton(
                                                onClick = { IntentHelpers.dialPhone(context, SuperServiceDefaults.PHONE) },
                                                modifier = Modifier.height(40.dp)
                                            ) {
                                                Icon(Icons.Filled.Call, contentDescription = "Call helpdesk", modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Call")
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    IntentHelpers.sendEmail(
                                                        context,
                                                        SuperServiceDefaults.EMAIL,
                                                        "Service Support Inquiry ($guestEmail)",
                                                        "Hello Super Service Team,\n\n"
                                                    )
                                                },
                                                modifier = Modifier.height(40.dp)
                                            ) {
                                                Icon(Icons.Filled.Email, contentDescription = "Email helpdesk", modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Email")
                                            }
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = {
                                                when (selectedTab) {
                                                    0 -> showNewBookingDialog = true
                                                    1 -> showNewRequestDialog = true
                                                    else -> showNewComplaintDialog = true
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (selectedTab == 2) CrimsonAlert else IndigoBrand
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(46.dp)
                                                .testTag("guest_primary_action_button")
                                        ) {
                                            Icon(Icons.Filled.Add, contentDescription = null)
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                when (selectedTab) {
                                                    0 -> "Book a Service"
                                                    1 -> "Raise Service Request"
                                                    else -> "Lodge Work Complaint"
                                                }
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = onSwitchToStaffPortal,
                                            modifier = Modifier
                                                .height(46.dp)
                                                .testTag("guest_switch_staff_button")
                                        ) {
                                            Icon(Icons.Filled.Badge, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Staff")
                                        }
                                    }
                                }
                            }
                        }

                        when (selectedTab) {
                            0 -> {
                                if (bookingsList.isEmpty()) {
                                    item {
                                        EmptyModuleCard(
                                            icon = Icons.Filled.EventAvailable,
                                            title = "No service bookings yet",
                                            description = "Schedule facility maintenance, housekeeping, security deployment, or debt recovery visits directly with Super Service.",
                                            actionLabel = "Book Your First Service",
                                            onActionClick = { showNewBookingDialog = true },
                                            actionTestTag = "guest_empty_book_btn"
                                        )
                                    }
                                } else {
                                    items(bookingsList.sortedByDescending { it.scheduledDateKey }, key = { it.id }) { booking ->
                                        Card(
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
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
                                                        text = booking.serviceType,
                                                        style = MaterialTheme.typography.titleMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    StatusPill(
                                                        text = booking.status.replace('_', ' ').uppercase(),
                                                        tone = when (booking.status) {
                                                            "completed" -> "success"
                                                            "confirmed", "in_progress" -> "info"
                                                            "cancelled" -> "danger"
                                                            else -> "warning"
                                                        }
                                                    )
                                                }
                                                Text(
                                                    text = "${booking.scheduledDateKey} • ${booking.timeSlot} • ${booking.location}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                if (booking.assignedStaffName.isNotBlank()) {
                                                    Text(
                                                        text = "Assigned Staff: ${booking.assignedStaffName}",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = IndigoBrand
                                                    )
                                                }
                                                if (booking.estimatedAmount > 0) {
                                                    Text(
                                                        text = "Estimated Fee: ${formatInr(booking.estimatedAmount)}",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = EmeraldSuccess
                                                    )
                                                }
                                                if (booking.notes.isNotBlank()) {
                                                    Text(
                                                        text = booking.notes,
                                                        style = MaterialTheme.typography.bodySmall
                                                    )
                                                }
                                                if (booking.status == "pending") {
                                                    OutlinedButton(
                                                        onClick = { onCancelBooking(booking.id) },
                                                        modifier = Modifier.height(40.dp)
                                                    ) {
                                                        Text("Cancel Pending Booking", color = CrimsonAlert)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            1 -> {
                                if (serviceRequests.isEmpty()) {
                                    item {
                                        EmptyModuleCard(
                                            icon = Icons.Filled.SupportAgent,
                                            title = "No service requests yet",
                                            description = "Raise an on-demand service work request for facility upkeep, security, audits, or debt collection follow-ups.",
                                            actionLabel = "Raise Service Request",
                                            onActionClick = { showNewRequestDialog = true },
                                            actionTestTag = "guest_empty_request_btn"
                                        )
                                    }
                                } else {
                                    items(serviceRequests, key = { it.id }) { req ->
                                        Card(
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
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
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = "${req.requestCode} • ${req.title}",
                                                            style = MaterialTheme.typography.titleMedium,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                        Text(
                                                            text = req.category.replace('_', ' ').uppercase(),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = CyanLotus
                                                        )
                                                    }
                                                    StatusPill(
                                                        text = req.status.replace('_', ' ').uppercase(),
                                                        tone = when (req.status) {
                                                            "resolved", "closed" -> "success"
                                                            "assigned", "in_progress" -> "info"
                                                            else -> "warning"
                                                        }
                                                    )
                                                }
                                                Text(
                                                    text = req.description,
                                                    style = MaterialTheme.typography.bodySmall
                                                )
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    StatusPill(
                                                        text = "Priority: ${req.priority.uppercase()}",
                                                        tone = if (req.priority in listOf("high", "urgent")) "danger" else "neutral"
                                                    )
                                                    if (req.assignedStaffName.isNotBlank()) {
                                                        Text(
                                                            text = "Assigned: ${req.assignedStaffName}",
                                                            style = MaterialTheme.typography.labelMedium,
                                                            color = IndigoBrand
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            else -> {
                                if (complaintsList.isEmpty()) {
                                    item {
                                        EmptyModuleCard(
                                            icon = Icons.Filled.ReportProblem,
                                            title = "No service complaints filed",
                                            description = "Report incomplete work, delays, quality issues, or billing discrepancies directly to Super Service management.",
                                            actionLabel = "Lodge Service Complaint",
                                            onActionClick = { showNewComplaintDialog = true },
                                            actionTestTag = "guest_empty_complaint_btn"
                                        )
                                    }
                                } else {
                                    items(complaintsList, key = { it.id }) { complaint ->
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
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = "${complaint.complaintCode} • ${complaint.subject}",
                                                            style = MaterialTheme.typography.titleMedium,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                        Text(
                                                            text = complaint.category.replace('_', ' ').uppercase(),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = CrimsonAlert
                                                        )
                                                    }
                                                    StatusPill(
                                                        text = complaint.status.replace('_', ' ').uppercase(),
                                                        tone = when (complaint.status) {
                                                            "resolved", "closed" -> "success"
                                                            "investigating", "action_taken" -> "info"
                                                            else -> "danger"
                                                        }
                                                    )
                                                }
                                                Text(
                                                    text = complaint.description,
                                                    style = MaterialTheme.typography.bodySmall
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
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    StatusPill(
                                                        text = "Severity: ${complaint.severity.uppercase()}",
                                                        tone = if (complaint.severity in listOf("high", "urgent")) "danger" else "warning"
                                                    )
                                                    if (complaint.assignedStaffName.isNotBlank()) {
                                                        Text(
                                                            text = "Handler: ${complaint.assignedStaffName}",
                                                            style = MaterialTheme.typography.labelMedium,
                                                            color = IndigoBrand
                                                        )
                                                    }
                                                }
                                                if (complaint.resolutionNote.isNotBlank()) {
                                                    HorizontalDivider()
                                                    Surface(
                                                        color = EmeraldSoft,
                                                        shape = RoundedCornerShape(10.dp),
                                                        modifier = Modifier.fillMaxWidth()
                                                    ) {
                                                        Text(
                                                            text = "Resolution Update: ${complaint.resolutionNote}",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurface,
                                                            modifier = Modifier.padding(10.dp)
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
            }
        }
    }

    if (showNewBookingDialog) {
        GuestBookingDialog(
            defaultName = guestName,
            onDismiss = { showNewBookingDialog = false },
            onSubmit = { booking ->
                onCreateBooking(booking)
                showNewBookingDialog = false
            }
        )
    }

    if (showNewRequestDialog) {
        GuestServiceRequestDialog(
            defaultName = guestName,
            onDismiss = { showNewRequestDialog = false },
            onSubmit = { req ->
                onCreateServiceRequest(req)
                showNewRequestDialog = false
            }
        )
    }

    if (showNewComplaintDialog) {
        GuestComplaintDialog(
            defaultName = guestName,
            onDismiss = { showNewComplaintDialog = false },
            onSubmit = { complaint ->
                onCreateComplaint(complaint)
                showNewComplaintDialog = false
            }
        )
    }
}

@Composable
private fun GuestBookingDialog(
    defaultName: String,
    onDismiss: () -> Unit,
    onSubmit: (ServiceBooking) -> Unit
) {
    var clientName by remember { mutableStateOf(defaultName) }
    var clientPhone by remember { mutableStateOf("") }
    var serviceType by remember { mutableStateOf("Facility Deep Cleaning") }
    var dateKey by remember { mutableStateOf(SuperServiceViewModel.currentDateKey()) }
    var timeSlot by remember { mutableStateOf("10:00 AM") }
    var location by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Book Service Appointment", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = clientName,
                    onValueChange = { clientName = it },
                    label = { Text("Your Name / Organization") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = clientPhone,
                    onValueChange = { clientPhone = it },
                    label = { Text("Contact Mobile") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(
                        listOf(
                            "Facility Deep Cleaning",
                            "Electrical & HVAC Audit",
                            "Security Deployment",
                            "Debt Recovery Consultation"
                        )
                    ) { preset ->
                        FilterChip(
                            selected = serviceType == preset,
                            onClick = { serviceType = preset },
                            label = { Text(preset) }
                        )
                    }
                }
                OutlinedTextField(
                    value = serviceType,
                    onValueChange = { serviceType = it },
                    label = { Text("Service Type") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = dateKey,
                        onValueChange = { dateKey = it },
                        label = { Text("Preferred Date") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = timeSlot,
                        onValueChange = { timeSlot = it },
                        label = { Text("Time Slot") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = { Text("Service Address / Site") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Work Instructions (optional)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (clientName.isNotBlank() && clientPhone.trim().length >= 3 && serviceType.isNotBlank()) {
                        onSubmit(
                            ServiceBooking(
                                clientName = clientName.trim(),
                                clientPhone = clientPhone.trim(),
                                serviceType = serviceType.trim(),
                                scheduledDateKey = dateKey.trim().ifBlank { SuperServiceViewModel.currentDateKey() },
                                timeSlot = timeSlot.trim().ifBlank { "10:00 AM" },
                                location = location.trim().ifBlank { "Kolkata" },
                                estimatedAmount = 0.0,
                                status = "pending",
                                notes = notes.trim()
                            )
                        )
                    }
                },
                enabled = clientName.isNotBlank() && clientPhone.trim().length >= 3 && serviceType.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = IndigoBrand),
                modifier = Modifier.testTag("confirm_guest_booking_button")
            ) {
                Text("Submit Booking")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun GuestServiceRequestDialog(
    defaultName: String,
    onDismiss: () -> Unit,
    onSubmit: (ServiceRequest) -> Unit
) {
    var clientName by remember { mutableStateOf(defaultName) }
    var clientPhone by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("facility_maintenance") }
    var priority by remember { mutableStateOf("medium") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Raise Service Request", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = clientName,
                    onValueChange = { clientName = it },
                    label = { Text("Your Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = clientPhone,
                    onValueChange = { clientPhone = it },
                    label = { Text("Contact Mobile") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Service Request Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Work Details & Location") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(
                        listOf(
                            "facility_maintenance",
                            "housekeeping",
                            "security",
                            "debt_recovery",
                            "audit",
                            "other"
                        )
                    ) { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.replace('_', ' ')) }
                        )
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("low", "medium", "high", "urgent")) { p ->
                        FilterChip(
                            selected = priority == p,
                            onClick = { priority = p },
                            label = { Text(p.uppercase()) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (clientName.isNotBlank() && clientPhone.trim().length >= 3 && title.isNotBlank()) {
                        onSubmit(
                            ServiceRequest(
                                requestCode = "SR-${System.currentTimeMillis() % 10000}",
                                clientName = clientName.trim(),
                                clientPhone = clientPhone.trim(),
                                category = category,
                                title = title.trim(),
                                description = description.trim().ifBlank { title.trim() },
                                priority = priority,
                                status = "open"
                            )
                        )
                    }
                },
                enabled = clientName.isNotBlank() && clientPhone.trim().length >= 3 && title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = IndigoBrand),
                modifier = Modifier.testTag("confirm_guest_request_button")
            ) {
                Text("Submit Request")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun GuestComplaintDialog(
    defaultName: String,
    onDismiss: () -> Unit,
    onSubmit: (ServiceComplaint) -> Unit
) {
    var clientName by remember { mutableStateOf(defaultName) }
    var clientPhone by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var relatedReference by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("work_quality") }
    var severity by remember { mutableStateOf("medium") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Complain About Service Work", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = clientName,
                    onValueChange = { clientName = it },
                    label = { Text("Your Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = clientPhone,
                    onValueChange = { clientPhone = it },
                    label = { Text("Contact Mobile") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("Complaint Subject") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = location,
                        onValueChange = { location = it },
                        label = { Text("Site / Address") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = relatedReference,
                        onValueChange = { relatedReference = it },
                        label = { Text("Booking/SR # (opt)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(
                        listOf(
                            "work_quality",
                            "delay",
                            "incomplete_work",
                            "staff_behavior",
                            "billing_issue",
                            "other"
                        )
                    ) { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.replace('_', ' ')) }
                        )
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("low", "medium", "high", "urgent")) { sev ->
                        FilterChip(
                            selected = severity == sev,
                            onClick = { severity = sev },
                            label = { Text(sev.uppercase()) }
                        )
                    }
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Describe the service work issue") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (clientName.isNotBlank() && clientPhone.trim().length >= 3 && subject.isNotBlank() && description.isNotBlank()) {
                        onSubmit(
                            ServiceComplaint(
                                complaintCode = "CMP-${System.currentTimeMillis() % 10000}",
                                clientName = clientName.trim(),
                                clientPhone = clientPhone.trim(),
                                location = location.trim(),
                                relatedReference = relatedReference.trim(),
                                category = category,
                                severity = severity,
                                subject = subject.trim(),
                                description = description.trim(),
                                status = "open"
                            )
                        )
                    }
                },
                enabled = clientName.isNotBlank() && clientPhone.trim().length >= 3 && subject.isNotBlank() && description.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert),
                modifier = Modifier.testTag("confirm_guest_complaint_button")
            ) {
                Text("Submit Complaint")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
