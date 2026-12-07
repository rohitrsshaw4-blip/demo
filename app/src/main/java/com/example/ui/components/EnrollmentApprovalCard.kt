package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.example.data.model.StaffEnrollmentRequest
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CyanLotus
import com.example.ui.theme.EmeraldSuccess

@Composable
fun EnrollmentApprovalCard(
    request: StaffEnrollmentRequest,
    onApprove: (request: StaffEnrollmentRequest, assignedRole: String, permBilling: Boolean) -> Unit,
    onReject: (request: StaffEnrollmentRequest) -> Unit
) {
    val roles = remember {
        listOf("Field Officer", "Facility Supervisor", "Technician", "Accounts", "Recovery Officer")
    }
    var assignedRole by remember(request.id, request.requestedRole) {
        mutableStateOf(
            request.requestedRole.takeUnless { it.equals("Admin", ignoreCase = true) || it.isBlank() }
                ?: "Field Officer"
        )
    }
    var permBilling by remember(request.id) { mutableStateOf(false) }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.2.dp, AmberWarning.copy(alpha = 0.5f)),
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
                    Text(request.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(request.email, style = MaterialTheme.typography.bodySmall, color = CyanLotus)
                }
                StatusPill(text = "Pending", tone = "pending")
            }

            Text(
                text = "Mobile: ${request.phone} • Zone: ${request.zone}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (request.notes.isNotBlank()) {
                Text(
                    text = "Notes: ${request.notes}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider()

            Text("Assign Role Before Approval", style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(roles) { roleOption ->
                    FilterChip(
                        selected = assignedRole == roleOption,
                        onClick = { assignedRole = roleOption },
                        label = { Text(roleOption) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Allow Billing & Payments", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = permBilling, onCheckedChange = { permBilling = it })
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { onReject(request) },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("reject_request_${request.email}")
                ) {
                    Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Decline")
                }
                Button(
                    onClick = { onApprove(request, assignedRole, permBilling) },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                    modifier = Modifier
                        .weight(1.4f)
                        .height(44.dp)
                        .testTag("approve_request_${request.email}")
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Approve & Enroll")
                }
            }
        }
    }
}
