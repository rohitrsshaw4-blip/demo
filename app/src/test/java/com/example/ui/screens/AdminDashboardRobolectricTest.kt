package com.example.ui.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.example.data.model.StaffEnrollmentRequest
import com.example.data.model.StaffMember
import com.example.data.model.SuperServiceDefaults
import com.example.ui.theme.SuperServiceTheme
import com.example.ui.viewmodel.ActivePermissions
import com.example.ui.viewmodel.UiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AdminDashboardRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun nonAdminCaller_seesRestrictedSecurityGateAndNoStaffList() {
        composeRule.setContent {
            SuperServiceTheme {
                AdminDashboard(
                    currentUserEmail = "staff.member@gmail.com",
                    isSuperAdmin = false,
                    permissions = ActivePermissions(isAdmin = false),
                    staffState = UiState.Success(
                        listOf(
                            StaffMember(
                                id = "s1",
                                name = "Secret Staff",
                                role = "Technician",
                                email = "secret@gmail.com"
                            )
                        )
                    ),
                    enrollmentRequestsState = UiState.Success(emptyList()),
                    onApproveRequest = { _, _, _ -> },
                    onRejectRequest = {}
                )
            }
        }

        composeRule.onNodeWithTag("admin_dashboard_restricted").assertIsDisplayed()
        composeRule.onNodeWithText("Admin Dashboard Restricted").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_dashboard_root").assertDoesNotExist()
    }

    @Test
    fun superAdmin_listsStaffAndRoles_filtersByRole_andApprovesPendingRegistration() {
        var approvedRequest: StaffEnrollmentRequest? = null
        var approvedRole = ""

        val pendingReq = StaffEnrollmentRequest(
            id = "pending.user@gmail.com",
            email = "pending.user@gmail.com",
            name = "Ananya Sen",
            phone = "9830099887",
            requestedRole = "Recovery Officer",
            zone = "Kolkata North",
            status = "pending"
        )
        val staffMembers = listOf(
            StaffMember(
                id = "s1",
                name = "Bikram Paul",
                email = "bikram@gmail.com",
                phone = "9830011111",
                role = "Technician",
                zone = "Salt Lake",
                isActive = true,
                permAttendance = true,
                permTasks = true
            ),
            StaffMember(
                id = "s2",
                name = "Ritu Ghosh",
                email = "ritu@gmail.com",
                phone = "9830022222",
                role = "Accounts",
                zone = "Bipra Das Street",
                isActive = true,
                permBilling = true
            )
        )

        composeRule.setContent {
            SuperServiceTheme {
                AdminDashboard(
                    currentUserEmail = SuperServiceDefaults.ADMIN_EMAIL,
                    isSuperAdmin = true,
                    permissions = ActivePermissions(isAdmin = true),
                    staffState = UiState.Success(staffMembers),
                    enrollmentRequestsState = UiState.Success(listOf(pendingReq)),
                    onApproveRequest = { req, role, _ ->
                        approvedRequest = req
                        approvedRole = role
                    },
                    onRejectRequest = {}
                )
            }
        }

        composeRule.onNodeWithTag("admin_dashboard_root").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_dashboard_list")
            .performScrollToNode(hasTestTag("approve_request_pending.user@gmail.com"))
        composeRule.onNodeWithTag("approve_request_pending.user@gmail.com").performClick()

        assertNotNull(approvedRequest)
        assertEquals("pending.user@gmail.com", approvedRequest?.email)
        assertEquals("Recovery Officer", approvedRole)

        composeRule.onNodeWithTag("admin_dashboard_list")
            .performScrollToNode(hasTestTag("admin_staff_card_s1"))
        composeRule.onNodeWithTag("admin_staff_card_s1").assertIsDisplayed()
        composeRule.onNodeWithText("Role: Technician").assertIsDisplayed()

        composeRule.onNodeWithTag("admin_dashboard_list")
            .performScrollToNode(hasTestTag("admin_staff_card_s2"))
        composeRule.onNodeWithTag("admin_staff_card_s2").assertIsDisplayed()
        composeRule.onNodeWithText("Role: Accounts").assertIsDisplayed()

        composeRule.onNodeWithTag("admin_dashboard_list")
            .performScrollToNode(hasTestTag("role_filter_accounts"))
        composeRule.onNodeWithTag("role_filter_accounts").performClick()
        composeRule.onNodeWithTag("admin_dashboard_list")
            .performScrollToNode(hasTestTag("admin_staff_card_s2"))
        composeRule.onNodeWithTag("admin_staff_card_s2").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_staff_card_s1").assertDoesNotExist()
    }
}
