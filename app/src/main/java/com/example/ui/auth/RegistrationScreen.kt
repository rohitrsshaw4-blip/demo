package com.example.ui.auth

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.model.StaffEnrollmentRequest
import com.example.data.model.SuperServiceDefaults
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.CyanSoft
import com.example.ui.theme.IndigoBrand
import com.example.ui.theme.IndigoDark
import com.example.ui.theme.IndigoSoft

data class PendingStaffRegistration(
    val name: String = "",
    val phone: String = "",
    val requestedRole: String = "Field Officer",
    val zone: String = "Kolkata Central",
    val notes: String = ""
)

/**
 * Staff Registration & Self-Enrollment composable backed by Firebase Auth (Google Sign-In)
 * and Firestore `enrollmentRequests`.
 *
 * Works both:
 * 1) Pre-authentication (`signedInEmail.isBlank()`): captures registration details and verifies
 *    the user's Google account via Firebase Auth (`CredentialManager` / `GetSignInWithGoogleOption`).
 * 2) Post-authentication (`signedInEmail.isNotBlank()`): submits or updates the registration
 *    request and tracks live Admin approval status (`superservice.kolkata@gmail.com`).
 */
@Composable
fun RegistrationScreen(
    signedInEmail: String = "",
    initialDisplayName: String = "",
    initialDraft: PendingStaffRegistration? = null,
    existingRequest: StaffEnrollmentRequest? = null,
    isSubmitting: Boolean = false,
    errorMessage: String? = null,
    onNavigateToLogin: () -> Unit = {},
    onGoogleRegistrationAuthenticated: (PendingStaffRegistration) -> Unit = {},
    onSubmitRequest: (name: String, phone: String, requestedRole: String, zone: String, notes: String) -> Unit = { _, _, _, _, _ -> },
    onRetryAccessCheck: () -> Unit = {},
    onContinueAsGuest: () -> Unit = {},
    onSignOut: () -> Unit = {}
) {
    val isSignedIn = signedInEmail.isNotBlank()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    if (!isSignedIn) {
        BackHandler { onNavigateToLogin() }
    }

    val roles = remember {
        listOf("Field Officer", "Facility Supervisor", "Technician", "Accounts", "Recovery Officer")
    }

    var isEditingForm by remember(existingRequest?.status, isSignedIn) {
        mutableStateOf(!isSignedIn || existingRequest == null)
    }
    var isAuthenticating by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    var name by remember(existingRequest, initialDisplayName, initialDraft) {
        mutableStateOf(
            existingRequest?.name?.takeIf { it.isNotBlank() }
                ?: initialDraft?.name?.takeIf { it.isNotBlank() }
                ?: initialDisplayName
        )
    }
    var phone by remember(existingRequest, initialDraft) {
        mutableStateOf(
            existingRequest?.phone?.takeIf { it.isNotBlank() }
                ?: initialDraft?.phone.orEmpty()
        )
    }
    var requestedRole by remember(existingRequest, initialDraft) {
        mutableStateOf(
            existingRequest?.requestedRole?.takeUnless { it.equals("Admin", ignoreCase = true) }
                ?: initialDraft?.requestedRole?.takeIf { it.isNotBlank() }
                ?: "Field Officer"
        )
    }
    var zone by remember(existingRequest, initialDraft) {
        mutableStateOf(
            existingRequest?.zone?.takeIf { it.isNotBlank() }
                ?: initialDraft?.zone?.takeIf { it.isNotBlank() }
                ?: "Kolkata Central"
        )
    }
    var notes by remember(existingRequest, initialDraft) {
        mutableStateOf(
            existingRequest?.notes?.takeIf { it.isNotBlank() }
                ?: initialDraft?.notes.orEmpty()
        )
    }

    val displayError = authError ?: errorMessage

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(IndigoBrand, IndigoDark, MaterialTheme.colorScheme.background)
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("registration_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(24.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(12.dp),
                        shadowElevation = 2.dp,
                        modifier = Modifier.size(68.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.super_service_logo),
                            contentDescription = stringResource(R.string.cd_company_logo),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(6.dp)
                        )
                    }

                    Text(
                        text = if (isSignedIn) "Staff Self-Enrollment" else "Staff Registration",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = IndigoBrand,
                        textAlign = TextAlign.Center
                    )

                    if (!isSignedIn) {
                        SingleChoiceSegmentedButtonRow(
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            SegmentedButton(
                                selected = false,
                                onClick = onNavigateToLogin,
                                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                                colors = SegmentedButtonDefaults.colors(
                                    inactiveContainerColor = IndigoSoft.copy(alpha = 0.45f),
                                    inactiveContentColor = IndigoBrand
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("login_tab_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.login_tab_label),
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                            SegmentedButton(
                                selected = true,
                                onClick = {},
                                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                                colors = SegmentedButtonDefaults.colors(
                                    activeContainerColor = IndigoBrand,
                                    activeContentColor = Color.White
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("registration_tab_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.registration_tab_label),
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }

                        Surface(
                            color = CyanSoft,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Shield,
                                    contentDescription = null,
                                    tint = IndigoBrand,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Admin (${SuperServiceDefaults.ADMIN_EMAIL}) signs in directly via Login. New staff members enter their profile below and verify their Google account with Firebase Auth for Admin approval.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = IndigoBrand
                                )
                            }
                        }
                    } else {
                        Surface(
                            color = CyanSoft,
                            shape = RoundedCornerShape(50.dp)
                        ) {
                            Text(
                                text = "Firebase Auth: $signedInEmail",
                                style = MaterialTheme.typography.labelMedium,
                                color = IndigoBrand,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }
                    }

                    if (isSignedIn && !isEditingForm && existingRequest != null) {
                        val isRejected = existingRequest.status == "rejected"
                        Surface(
                            color = if (isRejected) CrimsonSoft else AmberSoft,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                1.dp,
                                (if (isRejected) CrimsonAlert else AmberWarning).copy(alpha = 0.35f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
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
                                            imageVector = if (isRejected) Icons.Filled.Badge else Icons.Filled.HourglassTop,
                                            contentDescription = null,
                                            tint = if (isRejected) CrimsonAlert else AmberWarning
                                        )
                                        Text(
                                            text = if (isRejected) "Registration Declined" else "Awaiting Admin Approval",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isRejected) CrimsonAlert else IndigoBrand
                                        )
                                    }
                                    StatusPill(
                                        text = if (isRejected) "Declined" else "Pending",
                                        tone = if (isRejected) "danger" else "pending"
                                    )
                                }

                                Text(
                                    text = if (isRejected) {
                                        "The Admin (${SuperServiceDefaults.ADMIN_EMAIL}) declined your previous registration. Update your details below and resubmit."
                                    } else {
                                        "Your registration request has been sent to Admin (${SuperServiceDefaults.ADMIN_EMAIL}). The Staff Portal unlocks automatically once approved."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                HorizontalDivider()
                                Text("Name: ${existingRequest.name}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                Text("Mobile: ${existingRequest.phone}", style = MaterialTheme.typography.bodySmall)
                                Text("Requested Role: ${existingRequest.requestedRole} • ${existingRequest.zone}", style = MaterialTheme.typography.bodySmall)
                                if (existingRequest.notes.isNotBlank()) {
                                    Text("Notes: ${existingRequest.notes}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }

                        Button(
                            onClick = onRetryAccessCheck,
                            colors = ButtonDefaults.buttonColors(containerColor = IndigoBrand),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("check_approval_status_button")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Check Approval Status")
                        }

                        OutlinedButton(
                            onClick = { isEditingForm = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("edit_self_enrollment_button")
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (isRejected) "Update & Resubmit Registration" else "Edit Registration Details")
                        }
                    } else {
                        if (isSignedIn) {
                            Surface(
                                color = IndigoSoft,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Complete your staff profile below. Once Admin (${SuperServiceDefaults.ADMIN_EMAIL}) approves your registration, you can access the Staff Portal.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = IndigoBrand,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text("Full Name*") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("self_enroll_name_input")
                        )

                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it },
                            label = { Text("Mobile Number*") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("self_enroll_phone_input")
                        )

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("Requested Role", style = MaterialTheme.typography.labelLarge)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(roles) { roleOption ->
                                    FilterChip(
                                        selected = requestedRole == roleOption,
                                        onClick = { requestedRole = roleOption },
                                        label = { Text(roleOption) }
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = zone,
                            onValueChange = { zone = it },
                            label = { Text("Preferred Zone / Branch") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("self_enroll_zone_input")
                        )

                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it },
                            label = { Text("Notes for Admin (optional)") },
                            maxLines = 2,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("self_enroll_notes_input")
                        )

                        if (!displayError.isNullOrBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = displayError,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        if (!isSignedIn) {
                            val draft = PendingStaffRegistration(
                                name = name.trim(),
                                phone = phone.trim(),
                                requestedRole = requestedRole,
                                zone = zone.trim(),
                                notes = notes.trim()
                            )
                            Button(
                                onClick = {
                                    authError = null
                                    isAuthenticating = true
                                    onGoogleSignInClicked(
                                        context = context,
                                        credentialManager = credentialManager,
                                        onAuthSuccess = {
                                            isAuthenticating = false
                                            onGoogleRegistrationAuthenticated(draft)
                                        },
                                        onAuthError = { msg ->
                                            isAuthenticating = false
                                            authError = msg
                                        },
                                        scope = scope,
                                        onAuthCancelled = {
                                            isAuthenticating = false
                                        }
                                    )
                                },
                                enabled = !isAuthenticating,
                                colors = ButtonDefaults.buttonColors(containerColor = IndigoBrand),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("register_with_google_button")
                            ) {
                                if (isAuthenticating) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = Color.White,
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(stringResource(R.string.signing_in_label))
                                } else {
                                    Icon(Icons.Filled.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(stringResource(R.string.register_with_google))
                                }
                            }

                            OutlinedButton(
                                onClick = onNavigateToLogin,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("back_to_login_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.back_to_login_cta))
                            }
                        } else {
                            Button(
                                onClick = {
                                    onSubmitRequest(name, phone, requestedRole, zone, notes)
                                    isEditingForm = false
                                },
                                enabled = !isSubmitting && name.isNotBlank() && phone.trim().length >= 3,
                                colors = ButtonDefaults.buttonColors(containerColor = IndigoBrand),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("submit_self_enrollment_button")
                            ) {
                                if (isSubmitting) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = Color.White,
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text("Submitting Registration…")
                                } else {
                                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Submit Registration Request")
                                }
                            }

                            if (existingRequest != null) {
                                OutlinedButton(
                                    onClick = { isEditingForm = false },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                ) {
                                    Text("Cancel Editing")
                                }
                            }
                        }
                    }

                    if (isSignedIn) {
                        HorizontalDivider()

                        OutlinedButton(
                            onClick = onContinueAsGuest,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("staff_switch_to_guest_button")
                        ) {
                            Icon(Icons.Filled.SupportAgent, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Guest Services (Book / Request / Complain)")
                        }

                        OutlinedButton(
                            onClick = onSignOut,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("restricted_sign_out_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Sign Out & Switch Account")
                        }
                    }
                }
            }
        }
    }
}
