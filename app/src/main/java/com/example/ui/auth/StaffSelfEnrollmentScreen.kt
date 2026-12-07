package com.example.ui.auth

import androidx.compose.runtime.Composable
import com.example.data.model.StaffEnrollmentRequest

@Composable
fun StaffSelfEnrollmentScreen(
    signedInEmail: String,
    initialDisplayName: String,
    existingRequest: StaffEnrollmentRequest?,
    isSubmitting: Boolean,
    errorMessage: String?,
    onSubmitRequest: (name: String, phone: String, requestedRole: String, zone: String, notes: String) -> Unit,
    onRetryAccessCheck: () -> Unit,
    onContinueAsGuest: () -> Unit,
    onSignOut: () -> Unit
) {
    RegistrationScreen(
        signedInEmail = signedInEmail,
        initialDisplayName = initialDisplayName,
        existingRequest = existingRequest,
        isSubmitting = isSubmitting,
        errorMessage = errorMessage,
        onSubmitRequest = onSubmitRequest,
        onRetryAccessCheck = onRetryAccessCheck,
        onContinueAsGuest = onContinueAsGuest,
        onSignOut = onSignOut
    )
}
