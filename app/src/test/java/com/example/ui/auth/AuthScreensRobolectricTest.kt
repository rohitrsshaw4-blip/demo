package com.example.ui.auth

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.data.model.StaffEnrollmentRequest
import com.example.ui.theme.SuperServiceTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuthScreensRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun loginScreen_displaysAdminAndStaffPortals_andNavigatesToRegistration() {
        var portalMode by mutableStateOf("admin")
        var navigatedToRegistration = false

        composeRule.setContent {
            SuperServiceTheme {
                LoginScreen(
                    selectedPortalMode = portalMode,
                    onPortalModeChanged = { portalMode = it },
                    onNavigateToRegistration = { navigatedToRegistration = true },
                    onAuthSuccess = {},
                    enableAutoSignIn = false
                )
            }
        }

        composeRule.onNodeWithTag("login_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("portal_admin_chip").assertIsDisplayed()
        composeRule.onNodeWithTag("portal_staff_chip").performClick()
        assertEquals("staff", portalMode)

        composeRule.onNodeWithTag("login_google_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("go_to_registration_button").performScrollTo().performClick()
        assertTrue(navigatedToRegistration)
    }

    @Test
    fun registrationScreen_preAuth_allowsNavigatingBackToLogin() {
        var returnedToLogin = false

        composeRule.setContent {
            SuperServiceTheme {
                RegistrationScreen(
                    onNavigateToLogin = { returnedToLogin = true }
                )
            }
        }

        composeRule.onNodeWithTag("registration_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("register_with_google_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("back_to_login_button").performScrollTo().performClick()
        assertTrue(returnedToLogin)
    }

    @Test
    fun registrationScreen_postAuth_submitsStaffSelfEnrollment() {
        var submittedName = ""
        var submittedPhone = ""
        var submittedRole = ""

        composeRule.setContent {
            SuperServiceTheme {
                RegistrationScreen(
                    signedInEmail = "new.staff@gmail.com",
                    initialDisplayName = "",
                    existingRequest = null,
                    isSubmitting = false,
                    errorMessage = null,
                    onSubmitRequest = { name, phone, role, _, _ ->
                        submittedName = name
                        submittedPhone = phone
                        submittedRole = role
                    }
                )
            }
        }

        composeRule.onNodeWithTag("self_enroll_name_input").performTextInput("Ramesh Mondal")
        composeRule.onNodeWithTag("self_enroll_phone_input").performTextInput("9830011223")
        composeRule.onNodeWithTag("submit_self_enrollment_button").performScrollTo().performClick()

        assertEquals("Ramesh Mondal", submittedName)
        assertEquals("9830011223", submittedPhone)
        assertEquals("Field Officer", submittedRole)
    }

    @Test
    fun registrationScreen_pendingStatus_displaysAwaitingApprovalAndChecksStatus() {
        var checkedStatus = false
        val pendingReq = StaffEnrollmentRequest(
            id = "pending.staff@gmail.com",
            email = "pending.staff@gmail.com",
            name = "Sourav Das",
            phone = "9831122334",
            requestedRole = "Technician",
            zone = "Salt Lake",
            status = "pending"
        )

        composeRule.setContent {
            SuperServiceTheme {
                RegistrationScreen(
                    signedInEmail = "pending.staff@gmail.com",
                    existingRequest = pendingReq,
                    onRetryAccessCheck = { checkedStatus = true }
                )
            }
        }

        composeRule.onNodeWithText("Awaiting Admin Approval").assertIsDisplayed()
        composeRule.onNodeWithTag("check_approval_status_button").performScrollTo().performClick()
        assertTrue(checkedStatus)
    }
}
