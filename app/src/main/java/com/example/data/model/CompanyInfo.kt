package com.example.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp

object SuperServiceDefaults {
    const val ORG_ID = "super_service_kolkata"
    const val ADMIN_EMAIL = "superservice.kolkata@gmail.com"
    const val COMPANY_NAME = "Super Service"
    const val TAGLINE = "Debt and Facility Management"
    const val REGISTERED_OFFICE = "2/H/26, Bipra Das Street, Kolkata-700009"
    const val GSTIN = "19GOAPS4314R1Z7"
    const val PHONE = "6290242480"
    const val EMAIL = "superservice.kolkata@gmail.com"

    fun isAdminEmail(email: String?): Boolean =
        email?.trim()?.equals(ADMIN_EMAIL, ignoreCase = true) == true
}

@IgnoreExtraProperties
data class UserSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val activeOrgId: String = "",
    val portalMode: String = "admin",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class Organization(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val companyName: String = SuperServiceDefaults.COMPANY_NAME,
    val tagline: String = SuperServiceDefaults.TAGLINE,
    val registeredOffice: String = SuperServiceDefaults.REGISTERED_OFFICE,
    val gstin: String = SuperServiceDefaults.GSTIN,
    val phone: String = SuperServiceDefaults.PHONE,
    val email: String = SuperServiceDefaults.EMAIL,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class OrgMember(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val memberUid: String = "",
    val email: String = "",
    val displayName: String = "",
    val role: String = "staff",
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
) {
    @get:Exclude
    val isAdmin: Boolean get() = role == "admin"
}

@IgnoreExtraProperties
data class StaffEnrollment(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val staffId: String = "",
    val email: String = "",
    val name: String = "",
    val phone: String = "",
    val role: String = "Field Officer",
    val zone: String = "Kolkata Central",
    @get:PropertyName("isActive")
    @field:PropertyName("isActive")
    val isActive: Boolean = true,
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
data class StaffEnrollmentRequest(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val requesterUid: String = "",
    val email: String = "",
    val name: String = "",
    val phone: String = "",
    val requestedRole: String = "Field Officer",
    val zone: String = "Kolkata Central",
    val notes: String = "",
    val status: String = "pending",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

sealed interface SessionAccessState {
    data object Loading : SessionAccessState

    data class Authorized(
        val session: UserSession,
        val organization: Organization,
        val isSuperAdmin: Boolean,
        val enrollment: StaffEnrollment? = null
    ) : SessionAccessState

    data class GuestAuthorized(
        val session: UserSession,
        val organization: Organization
    ) : SessionAccessState

    data class AdminRestricted(val email: String) : SessionAccessState

    data class StaffNotEnrolled(
        val email: String,
        val displayName: String = "",
        val enrollmentRequest: StaffEnrollmentRequest? = null
    ) : SessionAccessState

    data class StaffInactive(val email: String) : SessionAccessState
}
