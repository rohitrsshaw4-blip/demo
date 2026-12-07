package com.example.ui.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import com.example.data.model.AttendanceRecord
import com.example.data.model.StaffMember
import com.example.data.model.SuperServiceDefaults
import com.example.ui.theme.SuperServiceTheme
import com.example.ui.viewmodel.ActivePermissions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StaffAttendanceReviewRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun staffView_allowsMarkingOwnAttendanceAndShowsAdminRemarksWithoutEditControls() {
        val bobRecord = AttendanceRecord(
            id = "att_bob_1",
            staffId = "s_bob",
            staffName = "Bob Field",
            staffUid = "uid_bob",
            dateKey = "2026-11-12",
            monthKey = "2026-11",
            checkInTimeMs = 1794500000000L,
            latitude = 22.5867,
            longitude = 88.3687,
            locationAccuracyMeters = 10.0,
            addressLabel = "Bipra Das Street",
            status = "present",
            reviewStatus = "edited",
            reviewedBy = SuperServiceDefaults.ADMIN_EMAIL,
            adminRemarks = "Confirmed with supervisor"
        )

        composeRule.setContent {
            SuperServiceTheme {
                StaffAndAttendanceScreen(
                    permissions = ActivePermissions(isAdmin = false, permAttendance = true),
                    currentUserId = "uid_bob",
                    currentUserDisplayName = "Bob Field",
                    staffList = listOf(
                        StaffMember(
                            id = "s_bob",
                            name = "Bob Field",
                            phone = "9830011223",
                            email = "bob@superservice.in",
                            role = "Field Officer",
                            linkedUid = "uid_bob"
                        )
                    ),
                    attendanceList = listOf(bobRecord),
                    selectedMonthKey = "2026-11",
                    monthlyReport = emptyList(),
                    onSelectMonthKey = {},
                    onSaveStaff = {},
                    onDeleteStaff = {},
                    onLogCheckIn = { _, _, _, _, _ -> },
                    onLogCheckOut = { _, _ -> }
                )
            }
        }

        composeRule.onNodeWithTag("tab_gps_attendance").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Mark My GPS Attendance").assertIsDisplayed()
        composeRule.onNodeWithText("Select Staff Member").assertDoesNotExist()
        composeRule.onNodeWithTag("edit_attendance_att_bob_1").assertDoesNotExist()
        composeRule.onNodeWithTag("approve_attendance_att_bob_1").assertDoesNotExist()
        composeRule.onNodeWithTag("attendance_lazy_list")
            .performScrollToNode(hasTestTag("attendance_card_att_bob_1"))
        composeRule.onNodeWithText("Admin Remarks: Confirmed with supervisor").assertIsDisplayed()
    }

    @Test
    fun adminView_filtersPendingAttendance_andSavesEditedStatusAndRemarks() {
        var editedRecord: AttendanceRecord? = null
        var savedReviewStatus = ""
        var savedRemarks = ""

        val pendingRecord = AttendanceRecord(
            id = "att_pending_1",
            staffId = "s_bob",
            staffName = "Bob Field",
            staffUid = "uid_bob",
            dateKey = "2026-11-12",
            monthKey = "2026-11",
            checkInTimeMs = 1794500000000L,
            latitude = 22.5867,
            longitude = 88.3687,
            locationAccuracyMeters = 10.0,
            addressLabel = "Salt Lake Sector V",
            status = "present",
            reviewStatus = "pending_review"
        )
        val approvedRecord = AttendanceRecord(
            id = "att_approved_2",
            staffId = "s_alice",
            staffName = "Alice Supervisor",
            staffUid = "uid_alice",
            dateKey = "2026-11-12",
            monthKey = "2026-11",
            checkInTimeMs = 1794500100000L,
            latitude = 22.57,
            longitude = 88.36,
            locationAccuracyMeters = 8.0,
            addressLabel = "HQ Bipra Das Street",
            status = "field_visit",
            reviewStatus = "approved",
            reviewedBy = SuperServiceDefaults.ADMIN_EMAIL
        )

        composeRule.setContent {
            SuperServiceTheme {
                StaffAndAttendanceScreen(
                    permissions = ActivePermissions(isAdmin = true, permAttendance = true, permStaff = true),
                    currentUserId = "uid_admin",
                    currentUserDisplayName = "Super Service Admin",
                    staffList = listOf(
                        StaffMember(id = "s_bob", name = "Bob Field", phone = "9830011223", email = "bob@superservice.in", role = "Field Officer"),
                        StaffMember(id = "s_alice", name = "Alice Supervisor", phone = "9830022334", email = "alice@superservice.in", role = "Facility Supervisor")
                    ),
                    attendanceList = listOf(pendingRecord, approvedRecord),
                    selectedMonthKey = "2026-11",
                    monthlyReport = emptyList(),
                    onSelectMonthKey = {},
                    onSaveStaff = {},
                    onDeleteStaff = {},
                    onLogCheckIn = { _, _, _, _, _ -> },
                    onLogCheckOut = { _, _ -> },
                    onAdminUpdateAttendance = { record, reviewStatus, remarks ->
                        editedRecord = record
                        savedReviewStatus = reviewStatus
                        savedRemarks = remarks
                    }
                )
            }
        }

        composeRule.onNodeWithTag("tab_gps_attendance").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("attendance_lazy_list")
            .performScrollToNode(hasTestTag("attendance_review_filter_pending_review"))
        composeRule.onNodeWithTag("attendance_review_filter_pending_review").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("attendance_card_att_approved_2").assertDoesNotExist()
        composeRule.onNodeWithTag("attendance_lazy_list")
            .performScrollToNode(hasTestTag("edit_attendance_att_pending_1"))
        composeRule.onNodeWithTag("approve_attendance_att_pending_1").assertIsDisplayed()
        composeRule.onNodeWithTag("edit_attendance_att_pending_1").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("admin_att_status_late").performClick()
        composeRule.onNodeWithTag("admin_att_review_edited").performClick()
        composeRule.onNodeWithTag("admin_att_remarks_input").performTextReplacement("Adjusted after call log check")
        composeRule.onNodeWithTag("save_admin_attendance_btn").performClick()
        composeRule.waitForIdle()

        assertNotNull(editedRecord)
        assertEquals("late", editedRecord?.status)
        assertEquals("edited", savedReviewStatus)
        assertEquals("Adjusted after call log check", savedRemarks)
    }
}
