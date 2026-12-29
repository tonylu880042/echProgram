package com.echelon.console.presentation

import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.echelon.console.MainActivity
import com.echelon.console.domain.EquipmentReadState
import com.echelon.console.domain.InclineTenths
import com.echelon.console.domain.PostWorkoutFeeling
import com.echelon.console.domain.ProgramId
import com.echelon.console.domain.ProgramPreviewMode
import com.echelon.console.domain.SpeedTenths
import com.echelon.console.domain.WorkoutCoachingAdvisor
import com.echelon.console.domain.WorkoutReport
import com.echelon.console.domain.WorkoutSessionResult
import com.echelon.console.domain.WorkoutSessionState
import com.echelon.console.domain.WorkoutSessionStateMachine
import com.echelon.console.domain.WorkoutTimeline
import com.echelon.console.domain.WorkoutTimelineSegment
import com.echelon.console.domain.toReport
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-land")
class WorkoutReportScreenTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `completed report shows measured time, target estimates, and each segment outcome`() {
        var doneCount = 0
        setContent(LiveWorkoutUiState.Completed(summary(skippedPushReport())), onDone = { doneCount++ })

        composeTestRule.onNodeWithText("WORKOUT COMPLETE").assertIsDisplayed()
        composeTestRule.onNodeWithText("04:10").assertIsDisplayed()
        composeTestRule.onNodeWithText("OF 06:00 PLANNED").assertIsDisplayed()
        composeTestRule.onNodeWithText("2 OF 3").assertIsDisplayed()
        composeTestRule.onNodeWithText("1 SKIPPED").assertIsDisplayed()
        // (3.0 x 120 + 5.0 x 10 + 3.0 x 120) mph-seconds
        composeTestRule.onNodeWithText("0.21 MI").assertIsDisplayed()
        composeTestRule.onNodeWithText("12 FT").assertIsDisplayed()
        composeTestRule.onNodeWithText("3.1 MPH").assertIsDisplayed()
        composeTestRule.onNodeWithText("1.0 %").assertIsDisplayed()
        composeTestRule.onNodeWithText(REPORT_ESTIMATE_CAVEAT).assertIsDisplayed()
        composeTestRule.onAllNodesWithText("COMPLETED").assertCountEquals(2)
        composeTestRule.onNodeWithText("SKIPPED").assertIsDisplayed()

        composeTestRule.onNodeWithText("Done").assertIsDisplayed().assertWidthIsAtLeast(1_200.dp).performClick()
        assertEquals(1, doneCount)
    }

    @Test
    fun `stopped report marks where the workout ended and what was not reached`() {
        val stopped = valid(WorkoutSessionStateMachine.stop(advance(start(), 130))) as WorkoutSessionState.Stopped
        setContent(LiveWorkoutUiState.Stopped(summary(stopped.toReport())))

        composeTestRule.onNodeWithText("WORKOUT STOPPED").assertIsDisplayed()
        composeTestRule.onNodeWithText("02:10").assertIsDisplayed()
        composeTestRule.onNodeWithText("1 OF 3").assertIsDisplayed()
        composeTestRule.onNodeWithText("ENDED HERE").assertIsDisplayed()
        composeTestRule.onNodeWithText("NOT REACHED").assertIsDisplayed()
    }

    @Test
    fun `coach insight card exposes 1-tap feeling buttons and recommended next program action`() {
        val completed = (advance(start(), 360) as WorkoutSessionState.Completed).toReport()
        val insight = WorkoutCoachingAdvisor.evaluate(
            report = completed,
            feeling = PostWorkoutFeeling.TOO_EASY,
            fitnessProfile = null,
            nowEpochMillis = 1_750_000_000_000L,
        )
        var pickedFeeling: PostWorkoutFeeling? = null
        var nextProgramOpened: ProgramId? = null

        composeTestRule.activity.setContent {
            LiveWorkoutScreen(
                state = LiveWorkoutUiState.Completed(
                    summary(completed).copy(
                        selectedFeeling = PostWorkoutFeeling.TOO_EASY,
                        coachingInsight = insight,
                    ),
                ),
                equipmentState = EquipmentReadState(),
                onAction = { action ->
                    if (action is LiveWorkoutAction.SelectPostWorkoutFeeling) {
                        pickedFeeling = action.feeling
                    }
                },
                onBackToPrograms = {},
                onOpenNextProgram = { nextProgramOpened = it },
            )
        }

        composeTestRule.onNodeWithText("HOW DID THAT FEEL?").assertIsDisplayed()
        composeTestRule.onNodeWithText("Just Right").assertIsDisplayed().performClick()
        assertEquals(PostWorkoutFeeling.JUST_RIGHT, pickedFeeling)

        composeTestRule.onNodeWithText("Try Sweat 30").assertIsDisplayed().performClick()
        assertEquals(ProgramId("SWEAT_30"), nextProgramOpened)
    }

    private fun setContent(state: LiveWorkoutUiState, onDone: () -> Unit = {}) {
        composeTestRule.activity.setContent {
            LiveWorkoutScreen(
                state = state,
                equipmentState = EquipmentReadState(),
                onAction = {},
                onBackToPrograms = onDone,
            )
        }
    }

    private fun summary(report: WorkoutReport) = LiveWorkoutSummary(
        programId = report.programId,
        elapsedSeconds = report.activeSeconds,
        totalDurationSeconds = report.plannedSeconds,
        programTitle = "FAT BURN",
        previewMode = ProgramPreviewMode.FIXED_PROFILE_PREVIEW,
        report = report,
    )

    /** Warm Up in full, 10 s of Push then skip, Cool Down in full: 250 s of 360. */
    private fun skippedPushReport(): WorkoutReport {
        val inPush = advance(start(), 130)
        val atCoolDown = valid(WorkoutSessionStateMachine.skipSegment(inPush))
        return (advance(atCoolDown, 120) as WorkoutSessionState.Completed).toReport()
    }

    private fun start(): WorkoutSessionState {
        val timeline = WorkoutTimeline(
            programId = ProgramId("FAT_BURN"),
            totalDurationSeconds = 360,
            segments = listOf(
                WorkoutTimelineSegment("Warm Up", 0, 120, SpeedTenths(30), InclineTenths(10)),
                WorkoutTimelineSegment("Push", 120, 240, SpeedTenths(50), InclineTenths(20)),
                WorkoutTimelineSegment("Cool Down", 240, 360, SpeedTenths(30), InclineTenths(10)),
            ),
        )
        return valid(WorkoutSessionStateMachine.start(valid(WorkoutSessionStateMachine.create(timeline))))
    }

    private fun advance(state: WorkoutSessionState, seconds: Int) =
        valid(WorkoutSessionStateMachine.advance(state, seconds))

    private fun valid(result: WorkoutSessionResult): WorkoutSessionState =
        (result as? WorkoutSessionResult.Valid)?.state ?: error("Expected valid result, got $result")
}
