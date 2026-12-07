package com.example.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp

@IgnoreExtraProperties
data class StaffMember(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val name: String = "",
    val phone: String = "",
    val email: String = "",
    val role: String = "Field Officer",
    val zone: String = "Kolkata Central",
    @get:PropertyName("isActive")
    @field:PropertyName("isActive")
    val isActive: Boolean = true,
    val linkedUid: String = "",
    val permStaff: Boolean = false,
    val permAttendance: Boolean = true,
    val permClients: Boolean = true,
    val permBookings: Boolean = true,
    val permDebts: Boolean = true,
    val permTasks: Boolean = true,
    val permBilling: Boolean = false,
    val permSettings: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class AttendanceRecord(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val staffId: String = "",
    val staffName: String = "",
    val staffUid: String = "",
    val dateKey: String = "",
    val monthKey: String = "",
    val checkInTimeMs: Long = 0L,
    val checkOutTimeMs: Long? = null,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val locationAccuracyMeters: Double = 0.0,
    val addressLabel: String = "",
    val status: String = "present",
    val notes: String = "",
    val reviewStatus: String = "pending_review",
    val reviewedBy: String = "",
    val reviewedAtMs: Long? = null,
    val adminRemarks: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class ClientProfile(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val name: String = "",
    val companyName: String = "",
    val phone: String = "",
    val email: String = "",
    val address: String = "",
    val serviceCategory: String = "Facility Management",
    val projectStatus: String = "active",
    val lastUpdateNote: String = "",
    val lastContactedAtMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class ClientUpdateLog(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val clientId: String = "",
    val clientName: String = "",
    val channel: String = "email",
    val subject: String = "",
    val message: String = "",
    val sentByUid: String = "",
    val sentByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class ServiceBooking(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val requesterUid: String = "",
    val requesterEmail: String = "",
    val clientName: String = "",
    val clientPhone: String = "",
    val serviceType: String = "",
    val scheduledDateKey: String = "",
    val timeSlot: String = "",
    val location: String = "",
    val assignedStaffId: String = "",
    val assignedStaffName: String = "",
    val estimatedAmount: Double = 0.0,
    val status: String = "pending",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class ServiceRequest(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val requesterUid: String = "",
    val requesterEmail: String = "",
    val requestCode: String = "",
    val clientName: String = "",
    val clientPhone: String = "",
    val category: String = "facility_maintenance",
    val title: String = "",
    val description: String = "",
    val priority: String = "medium",
    val status: String = "open",
    val assignedStaffId: String = "",
    val assignedStaffName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class ServiceComplaint(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val complaintCode: String = "",
    val requesterUid: String = "",
    val requesterEmail: String = "",
    val clientName: String = "",
    val clientPhone: String = "",
    val location: String = "",
    val relatedReference: String = "",
    val category: String = "work_quality",
    val severity: String = "medium",
    val subject: String = "",
    val description: String = "",
    val status: String = "open",
    val assignedStaffId: String = "",
    val assignedStaffName: String = "",
    val resolutionNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class DebtCase(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val caseCode: String = "",
    val debtorName: String = "",
    val debtorPhone: String = "",
    val clientCreditorName: String = "",
    val principalAmount: Double = 0.0,
    val recoveredAmount: Double = 0.0,
    val dueDateKey: String = "",
    val assignedStaffId: String = "",
    val assignedStaffName: String = "",
    val priority: String = "normal",
    val status: String = "open",
    val lastFollowUpNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val balanceAmount: Double get() = (principalAmount - recoveredAmount).coerceAtLeast(0.0)
}

@IgnoreExtraProperties
data class WorkTask(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val title: String = "",
    val description: String = "",
    val dueDateKey: String = "",
    val dueTime: String = "",
    val category: String = "facility_audit",
    val priority: String = "medium",
    val assignedStaffId: String = "",
    val assignedStaffName: String = "",
    val status: String = "todo",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class Invoice(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val invoiceNumber: String = "",
    val clientName: String = "",
    val clientGstin: String = "",
    val description: String = "",
    val subtotalAmount: Double = 0.0,
    val gstPercent: Double = 18.0,
    val totalAmount: Double = 0.0,
    val paidAmount: Double = 0.0,
    val dueDateKey: String = "",
    val status: String = "sent",
    val paymentMethod: String = "",
    val paymentReference: String = "",
    val paidAtMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val balanceDue: Double get() = (totalAmount - paidAmount).coerceAtLeast(0.0)
}

@IgnoreExtraProperties
data class PaymentRecord(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val invoiceId: String = "",
    val invoiceNumber: String = "",
    val clientName: String = "",
    val amount: Double = 0.0,
    val method: String = "upi",
    val referenceNumber: String = "",
    val recordedByUid: String = "",
    val recordedByName: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class MonthlyStaffAttendanceSummary(
    val staffName: String,
    val staffId: String,
    val totalDaysLogged: Int,
    val presentDays: Int,
    val lateDays: Int,
    val fieldVisits: Int,
    val halfDays: Int,
    val totalHoursWorked: Double
)
