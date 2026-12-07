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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Payment
import androidx.compose.material.icons.filled.PeopleAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ClientProfile
import com.example.data.model.ClientUpdateLog
import com.example.data.model.Invoice
import com.example.data.model.Organization
import com.example.data.model.PaymentRecord
import com.example.data.model.SuperServiceDefaults
import com.example.ui.components.EmptyModuleCard
import com.example.ui.components.IntentHelpers
import com.example.ui.components.StatusPill
import com.example.ui.components.formatInr
import com.example.ui.components.formatTimeMs
import com.example.ui.theme.CyanLotus
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.IndigoBrand
import com.example.ui.theme.IndigoSoft
import com.example.ui.viewmodel.ActivePermissions
import com.example.ui.viewmodel.SuperServiceViewModel
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClientsAndBillingScreen(
    initialTab: Int = 0,
    organization: Organization?,
    permissions: ActivePermissions,
    clientsList: List<ClientProfile>,
    clientUpdates: List<ClientUpdateLog>,
    invoicesList: List<Invoice>,
    paymentsList: List<PaymentRecord>,
    onSaveClient: (ClientProfile) -> Unit,
    onSendClientUpdate: (ClientProfile, String, String, String, String) -> Unit,
    onCreateInvoice: (Invoice) -> Unit,
    onProcessPayment: (Invoice, Double, String, String, String) -> Unit
) {
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }

    Column(modifier = Modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Clients & Updates", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.testTag("tab_clients_outreach")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Billing & Payments", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.testTag("tab_billing_ledger")
            )
        }

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            when (selectedTab) {
                0 -> ClientsOutreachTab(
                    permissions = permissions,
                    clientsList = clientsList,
                    clientUpdates = clientUpdates,
                    onSaveClient = onSaveClient,
                    onSendClientUpdate = onSendClientUpdate
                )
                1 -> BillingLedgerTab(
                    organization = organization,
                    permissions = permissions,
                    invoicesList = invoicesList,
                    paymentsList = paymentsList,
                    onCreateInvoice = onCreateInvoice,
                    onProcessPayment = onProcessPayment
                )
            }
        }
    }
}

@Composable
private fun ClientsOutreachTab(
    permissions: ActivePermissions,
    clientsList: List<ClientProfile>,
    clientUpdates: List<ClientUpdateLog>,
    onSaveClient: (ClientProfile) -> Unit,
    onSendClientUpdate: (ClientProfile, String, String, String, String) -> Unit
) {
    val context = LocalContext.current
    val canManageClients = permissions.isAdmin || permissions.permClients
    var showAddClientDialog by remember { mutableStateOf(false) }
    var outreachTarget by remember { mutableStateOf<ClientProfile?>(null) }

    LazyColumn(
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (canManageClients) {
            item {
                Button(
                    onClick = { showAddClientDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = IndigoBrand),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("add_client_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Add Client Account")
                }
            }
        }

        if (clientsList.isEmpty()) {
            item {
                EmptyModuleCard(
                    icon = Icons.Filled.PeopleAlt,
                    title = "No clients registered yet",
                    description = "Reach clients externally via Call, Email, or SMS and record project status updates in one place.",
                    actionLabel = if (canManageClients) "Add First Client" else null,
                    onActionClick = if (canManageClients) { { showAddClientDialog = true } } else null,
                    actionTestTag = "empty_add_client_btn"
                )
            }
        } else {
            items(clientsList.sortedBy { it.name }, key = { it.id }) { client ->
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
                                Text(client.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "${client.companyName.ifBlank { client.serviceCategory }} • ${client.serviceCategory}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CyanLotus
                                )
                            }
                            StatusPill(text = client.projectStatus, tone = client.projectStatus)
                        }

                        Text(
                            text = "${client.phone} • ${client.email}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (client.lastUpdateNote.isNotBlank()) {
                            Surface(
                                color = IndigoSoft.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Last update: ${client.lastUpdateNote}",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { IntentHelpers.dialPhone(context, client.phone) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.height(40.dp)
                            ) {
                                Icon(Icons.Filled.Call, contentDescription = "Call", modifier = Modifier.size(16.dp))
                            }
                            OutlinedButton(
                                onClick = {
                                    IntentHelpers.sendSms(
                                        context,
                                        client.phone,
                                        "Super Service Update: Hello ${client.name}, "
                                    )
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.height(40.dp)
                            ) {
                                Icon(Icons.Filled.Sms, contentDescription = "SMS", modifier = Modifier.size(16.dp))
                            }
                            if (client.email.isNotBlank()) {
                                OutlinedButton(
                                    onClick = {
                                        IntentHelpers.sendEmail(
                                            context,
                                            client.email,
                                            "Project Status Update - Super Service",
                                            "Dear ${client.name},\n\n"
                                        )
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.height(40.dp)
                                ) {
                                    Icon(Icons.Filled.Email, contentDescription = "Email", modifier = Modifier.size(16.dp))
                                }
                            }
                            Spacer(Modifier.weight(1f))
                            if (canManageClients) {
                                Button(
                                    onClick = { outreachTarget = client },
                                    colors = ButtonDefaults.buttonColors(containerColor = IndigoBrand),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .height(40.dp)
                                        .testTag("send_update_${client.id}")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Status Update")
                                }
                            }
                        }
                    }
                }
            }
        }

        if (clientUpdates.isNotEmpty()) {
            item {
                Spacer(Modifier.height(6.dp))
                Text("Recent Client Communications", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            items(clientUpdates.sortedByDescending { it.createdAt?.seconds ?: 0L }.take(10), key = { it.id }) { log ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("${log.clientName} • ${log.subject}", style = MaterialTheme.typography.titleSmall)
                            StatusPill(text = log.channel, tone = "info")
                        }
                        Text(log.message, style = MaterialTheme.typography.bodySmall)
                        Text("Sent by ${log.sentByName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }

    if (showAddClientDialog) {
        AddClientDialog(
            onDismiss = { showAddClientDialog = false },
            onConfirm = { client ->
                onSaveClient(client)
                showAddClientDialog = false
            }
        )
    }

    outreachTarget?.let { client ->
        SendClientUpdateDialog(
            client = client,
            onDismiss = { outreachTarget = null },
            onSend = { channel, subject, message, status, launchExternal ->
                onSendClientUpdate(client, channel, subject, message, status)
                if (launchExternal) {
                    when (channel) {
                        "email" -> IntentHelpers.sendEmail(context, client.email, subject, message)
                        "sms", "whatsapp" -> IntentHelpers.sendSms(context, client.phone, "$subject: $message")
                        "call" -> IntentHelpers.dialPhone(context, client.phone)
                    }
                }
                outreachTarget = null
            }
        )
    }
}

@Composable
private fun BillingLedgerTab(
    organization: Organization?,
    permissions: ActivePermissions,
    invoicesList: List<Invoice>,
    paymentsList: List<PaymentRecord>,
    onCreateInvoice: (Invoice) -> Unit,
    onProcessPayment: (Invoice, Double, String, String, String) -> Unit
) {
    val context = LocalContext.current
    val org = organization ?: Organization()
    val canBill = permissions.isAdmin || permissions.permBilling
    var showCreateDialog by remember { mutableStateOf(false) }
    var payInvoice by remember { mutableStateOf<Invoice?>(null) }

    LazyColumn(
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (canBill) {
            item {
                Button(
                    onClick = { showCreateDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = IndigoBrand),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("billing_create_invoice_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Create GST Invoice")
                }
            }
        }

        if (invoicesList.isEmpty()) {
            item {
                EmptyModuleCard(
                    icon = Icons.AutoMirrored.Filled.ReceiptLong,
                    title = "No GST invoices created yet",
                    description = "Generate GST-compliant invoices under GSTIN ${org.gstin.ifBlank { SuperServiceDefaults.GSTIN }} and process payments via UPI, Bank Transfer, Cash, or Card.",
                    actionLabel = if (canBill) "Create First Invoice" else null,
                    onActionClick = if (canBill) { { showCreateDialog = true } } else null,
                    actionTestTag = "empty_create_invoice_btn"
                )
            }
        } else {
            items(invoicesList.sortedByDescending { it.createdAt?.seconds ?: 0L }, key = { it.id }) { inv ->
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
                                Text("${inv.invoiceNumber} • ${inv.clientName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(inv.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            StatusPill(text = inv.status, tone = inv.status)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Subtotal: ${formatInr(inv.subtotalAmount)} + ${inv.gstPercent.toInt()}% GST", style = MaterialTheme.typography.bodySmall)
                            Text("Total: ${formatInr(inv.totalAmount)}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = IndigoBrand)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Paid: ${formatInr(inv.paidAmount)}", style = MaterialTheme.typography.bodySmall, color = EmeraldSuccess)
                            Text("Due: ${formatInr(inv.balanceDue)} (By ${inv.dueDateKey})", style = MaterialTheme.typography.bodySmall)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val receipt = buildString {
                                        appendLine("${org.companyName} (${org.tagline})")
                                        appendLine("Office: ${org.registeredOffice}")
                                        appendLine("GSTIN: ${org.gstin} | Ph: ${org.phone}")
                                        appendLine("--------------------------------------")
                                        appendLine("Invoice: ${inv.invoiceNumber}")
                                        appendLine("Client: ${inv.clientName}")
                                        if (inv.clientGstin.isNotBlank()) appendLine("Client GSTIN: ${inv.clientGstin}")
                                        appendLine("Particulars: ${inv.description}")
                                        appendLine("Subtotal: ${formatInr(inv.subtotalAmount)}")
                                        appendLine("GST (${inv.gstPercent}%): ${formatInr(inv.totalAmount - inv.subtotalAmount)}")
                                        appendLine("Total: ${formatInr(inv.totalAmount)}")
                                        appendLine("Paid: ${formatInr(inv.paidAmount)} | Balance: ${formatInr(inv.balanceDue)}")
                                        appendLine("Status: ${inv.status.uppercase()}")
                                    }
                                    IntentHelpers.shareText(context, "Invoice ${inv.invoiceNumber}", receipt)
                                },
                                modifier = Modifier.height(40.dp)
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Share")
                            }
                            Spacer(Modifier.weight(1f))
                            if (canBill && inv.status != "paid" && inv.balanceDue > 0.01) {
                                Button(
                                    onClick = { payInvoice = inv },
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                                    modifier = Modifier
                                        .height(40.dp)
                                        .testTag("billing_pay_${inv.id}")
                                ) {
                                    Icon(Icons.Filled.Payment, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Collect Payment")
                                }
                            }
                        }
                    }
                }
            }
        }

        if (paymentsList.isNotEmpty()) {
            item {
                Spacer(Modifier.height(6.dp))
                Text("Payment Transaction Ledger", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            items(paymentsList.sortedByDescending { it.createdAt?.seconds ?: 0L }, key = { it.id }) { p ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${p.invoiceNumber} • ${p.clientName}", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "${p.method.replace('_', ' ').uppercase()} • Ref: ${p.referenceNumber.ifBlank { "N/A" }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "By ${p.recordedByName} • ${formatTimeMs((p.createdAt?.seconds ?: 0L) * 1000L)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "+${formatInr(p.amount)}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldSuccess
                        )
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateInvoiceDialog(
            onDismiss = { showCreateDialog = false },
            onConfirm = { inv ->
                onCreateInvoice(inv)
                showCreateDialog = false
            }
        )
    }

    payInvoice?.let { inv ->
        ProcessPaymentDialog(
            invoice = inv,
            onDismiss = { payInvoice = null },
            onConfirm = { amt, method, ref, notes ->
                onProcessPayment(inv, amt, method, ref, notes)
                payInvoice = null
            }
        )
    }
}

@Composable
private fun AddClientDialog(
    onDismiss: () -> Unit,
    onConfirm: (ClientProfile) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var companyName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Facility Management") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Client Account") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Contact Name*") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = companyName, onValueChange = { companyName = it }, label = { Text("Company / Society Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone Number*") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email Address") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Site Address") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("Facility Management", "Debt Recovery", "Housekeeping", "Security")) { cat ->
                        FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat) })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        ClientProfile(
                            name = name.trim(),
                            companyName = companyName.trim(),
                            phone = phone.trim(),
                            email = email.trim(),
                            address = address.trim(),
                            serviceCategory = category,
                            projectStatus = "active"
                        )
                    )
                },
                enabled = name.isNotBlank() && phone.trim().length >= 3,
                modifier = Modifier.testTag("confirm_add_client_button")
            ) {
                Text("Save Client")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun SendClientUpdateDialog(
    client: ClientProfile,
    onDismiss: () -> Unit,
    onSend: (channel: String, subject: String, message: String, newStatus: String, launchExternal: Boolean) -> Unit
) {
    var channel by remember { mutableStateOf("email") }
    var subject by remember { mutableStateOf("Project Status Update") }
    var message by remember { mutableStateOf("") }
    var status by remember { mutableStateOf(client.projectStatus) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Reach ${client.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Channel", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("email", "sms", "call", "site_visit")) { ch ->
                        FilterChip(selected = channel == ch, onClick = { channel = ch }, label = { Text(ch.uppercase()) })
                    }
                }
                Text("Project Status", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("active", "onboarding", "on_hold", "completed")) { st ->
                        FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st.replace('_', ' ')) })
                    }
                }
                OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Subject*") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = message, onValueChange = { message = it }, label = { Text("Status Update Message*") }, minLines = 3, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { onSend(channel, subject.trim(), message.trim(), status, false) },
                    enabled = subject.isNotBlank() && message.isNotBlank()
                ) {
                    Text("Log Only")
                }
                Button(
                    onClick = { onSend(channel, subject.trim(), message.trim(), status, true) },
                    enabled = subject.isNotBlank() && message.isNotBlank(),
                    modifier = Modifier.testTag("confirm_send_client_update_btn")
                ) {
                    Text("Log & Send")
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun CreateInvoiceDialog(
    onDismiss: () -> Unit,
    onConfirm: (Invoice) -> Unit
) {
    val defaultInvNo = remember { "SS-${System.currentTimeMillis().toString().takeLast(5)}" }
    var invoiceNumber by remember { mutableStateOf(defaultInvNo) }
    var clientName by remember { mutableStateOf("") }
    var clientGstin by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("Monthly Facility & Debt Management Services") }
    var subtotalStr by remember { mutableStateOf("") }
    var gstPercentStr by remember { mutableStateOf("18") }
    var dueDateKey by remember { mutableStateOf(SuperServiceViewModel.currentDateKey(System.currentTimeMillis() + 7 * 86_400_000L)) }

    val subtotal = subtotalStr.toDoubleOrNull() ?: 0.0
    val gst = gstPercentStr.toDoubleOrNull() ?: 18.0
    val total = subtotal * (1.0 + gst / 100.0)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create GST Invoice") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = invoiceNumber, onValueChange = { invoiceNumber = it }, label = { Text("Invoice No.*") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = clientName, onValueChange = { clientName = it }, label = { Text("Client / Company Name*") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = clientGstin, onValueChange = { clientGstin = it }, label = { Text("Client GSTIN (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Service Particulars*") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = subtotalStr,
                        onValueChange = { subtotalStr = it },
                        label = { Text("Subtotal (₹)*") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1.4f)
                    )
                    OutlinedTextField(
                        value = gstPercentStr,
                        onValueChange = { gstPercentStr = it },
                        label = { Text("GST %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = dueDateKey,
                    onValueChange = { dueDateKey = it },
                    label = { Text("Due Date (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                HorizontalDivider()
                Text(
                    text = "Grand Total: ${formatInr(total)}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = IndigoBrand
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        Invoice(
                            invoiceNumber = invoiceNumber.trim(),
                            clientName = clientName.trim(),
                            clientGstin = clientGstin.trim().uppercase(Locale.US),
                            description = description.trim(),
                            subtotalAmount = subtotal,
                            gstPercent = gst,
                            totalAmount = total,
                            paidAmount = 0.0,
                            dueDateKey = dueDateKey.trim().take(10).padEnd(10, '0'),
                            status = "sent"
                        )
                    )
                },
                enabled = invoiceNumber.isNotBlank() && clientName.isNotBlank() && subtotal > 0.0 && dueDateKey.trim().length == 10,
                modifier = Modifier.testTag("confirm_create_invoice_btn")
            ) {
                Text("Generate Invoice")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun ProcessPaymentDialog(
    invoice: Invoice,
    onDismiss: () -> Unit,
    onConfirm: (amount: Double, method: String, referenceNumber: String, notes: String) -> Unit
) {
    var amountStr by remember { mutableStateOf(String.format(Locale.US, "%.2f", invoice.balanceDue)) }
    var method by remember { mutableStateOf("upi") }
    var reference by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    val amount = amountStr.toDoubleOrNull() ?: 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Process Payment • ${invoice.invoiceNumber}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "${invoice.clientName} • Balance Due: ${formatInr(invoice.balanceDue)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it },
                    label = { Text("Payment Amount (₹)*") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Payment Method", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("upi", "bank_transfer", "cash", "card", "cheque")) { m ->
                        FilterChip(
                            selected = method == m,
                            onClick = { method = m },
                            label = { Text(m.replace('_', ' ').uppercase()) }
                        )
                    }
                }
                OutlinedTextField(
                    value = reference,
                    onValueChange = { reference = it },
                    label = { Text("UTR / UPI Ref / Cheque No.") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Payment Notes") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(amount, method, reference.trim(), notes.trim()) },
                enabled = amount > 0.0 && amount <= invoice.balanceDue + 0.01,
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                modifier = Modifier.testTag("confirm_process_payment_btn")
            ) {
                Text("Confirm Payment")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
