package com.echelon.console.presentation

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import com.echelon.console.MainActivity
import com.echelon.console.domain.ProgramPreviewMode
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ProgramPreviewNoticeTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `setup notice omits fixed mode and renders every special mode`() {
        val specialModes = listOf(
            ProgramPreviewMode.BASELINE_PREVIEW,
            ProgramPreviewMode.ELEVATION_TARGET_PREVIEW,
            ProgramPreviewMode.HISTORY_ADAPTIVE_PREVIEW,
            ProgramPreviewMode.HEART_RATE_PREVIEW,
            ProgramPreviewMode.GENERATED_PREVIEW,
            ProgramPreviewMode.CALORIE_TARGET_PREVIEW,
        )

        composeTestRule.activity.setContent {
            Column {
                ProgramPreviewNotice(ProgramPreviewMode.FIXED_PROFILE_PREVIEW)
                specialModes.forEach { mode ->
                    ProgramPreviewNotice(mode)
                }
            }
        }

        composeTestRule.onAllNodesWithText("GUIDED WORKOUT").assertCountEquals(specialModes.size)
        composeTestRule
            .onNodeWithText(ProgramPreviewMode.FIXED_PROFILE_PREVIEW.disclosureMessage())
            .assertDoesNotExist()
        specialModes.forEach { mode ->
            composeTestRule.onNodeWithText(mode.disclosureMessage()).assertExists()
        }
    }

    @Test
    fun `each preview mode exposes one explicit disclosure`() {
        val expected = mapOf(
            ProgramPreviewMode.FIXED_PROFILE_PREVIEW to
                "Speed and incline follow the plan when the treadmill is connected.",
            ProgramPreviewMode.BASELINE_PREVIEW to
                "Built from the run pace you enter. It does not use your workout history.",
            ProgramPreviewMode.ELEVATION_TARGET_PREVIEW to
                "Your climb target is a goal. Feet climbed are not tracked yet.",
            ProgramPreviewMode.HISTORY_ADAPTIVE_PREVIEW to
                "This workout does not use your past results yet.",
            ProgramPreviewMode.HEART_RATE_PREVIEW to
                "Heart rate is for guidance. It does not change speed or incline.",
            ProgramPreviewMode.GENERATED_PREVIEW to
                "A new plan built from the duration and effort you choose.",
            ProgramPreviewMode.CALORIE_TARGET_PREVIEW to
                "Calories are estimates. The workout ends on time, not on calories.",
        )

        expected.forEach { (mode, message) ->
            assertEquals(message, mode.disclosureMessage())
        }
    }
}
