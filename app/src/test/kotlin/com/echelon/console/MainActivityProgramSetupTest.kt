package com.echelon.console

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.echelon.console.application.usecase.GenerateFiveKReadySessionDraft
import com.echelon.console.application.usecase.GenerateFiveKReadySessionDraftRequest
import com.echelon.console.application.usecase.GenerateVerticalWorkoutDraft
import com.echelon.console.application.usecase.GenerateVerticalWorkoutDraftRequest
import com.echelon.console.domain.FiveKReadyBaselinePace
import com.echelon.console.domain.FiveKReadyBaselineSource
import com.echelon.console.domain.FiveKReadySessionGenerationResult
import com.echelon.console.domain.InclineTenths
import com.echelon.console.domain.SpeedTenths
import com.echelon.console.domain.SurpriseWorkoutEffort
import com.echelon.console.domain.SurpriseWorkoutGenerationResult
import com.echelon.console.domain.SurpriseWorkoutGenerator
import com.echelon.console.domain.SurpriseWorkoutGeneratorInput
import com.echelon.console.domain.VerticalTarget
import com.echelon.console.domain.VerticalWorkoutGenerationResult
import com.echelon.console.domain.WorkoutSessionState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w1280dp-h720dp-land")
class MainActivityProgramSetupTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `fat burn customized workout starts live preview`() {
        waitForText("What do you want today?")
        composeTestRule.onNodeWithText("FAT BURN").performClick()

        waitForText("Make It Yours")
        composeTestRule.onNodeWithText("Make It Yours").performScrollTo().performClick()

        waitForText("PROJECTED TRAJECTORY")
        composeTestRule.onNodeWithContentDescription("Select duration 45 minutes").performScrollTo().performClick()
        composeTestRule.onNodeWithText("Start Workout").performScrollTo().performClick()
        startWithoutTreadmill()

        waitForText("NOT CONNECTED")
        composeTestRule.onNodeWithText("WORKOUT READY").assertDoesNotExist()
        composeTestRule.onNodeWithText("FAT BURN").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("3.0 miles per hour", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("45 MIN TOTAL").assertIsDisplayed()
        assertTrue(
            composeTestRule.activity.workoutSessionCoordinator.currentState()
                is WorkoutSessionState.Running,
        )
    }

    @Test
    fun `fat burn default workout controls live session and returns to library`() {
        waitForText("What do you want today?")
        composeTestRule.onNodeWithText("FAT BURN").performClick()

        waitForText("Start Workout")
        composeTestRule.onNodeWithText("Start Workout").performScrollTo().performClick()
        startWithoutTreadmill()

        waitForText("NOT CONNECTED")
        composeTestRule.onNodeWithText("WORKOUT READY").assertDoesNotExist()
        composeTestRule.onNodeWithText("FAT BURN").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("3.0 miles per hour", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("30 MIN TOTAL").assertIsDisplayed()
        assertTrue(
            composeTestRule.activity.workoutSessionCoordinator.currentState()
                is WorkoutSessionState.Running,
        )

        composeTestRule.onNodeWithText("Pause").performClick()
        waitForText("Resume")
        assertTrue(
            composeTestRule.activity.workoutSessionCoordinator.currentState()
                is WorkoutSessionState.Paused,
        )

        composeTestRule.onNodeWithContentDescription("Resume workout").performClick()
        waitForText("Pause")
        assertTrue(
            composeTestRule.activity.workoutSessionCoordinator.currentState()
                is WorkoutSessionState.Running,
        )

        composeTestRule.onNodeWithContentDescription("End workout").performClick()
        composeTestRule.onNodeWithContentDescription("End Workout").performClick()
        waitForText("WORKOUT STOPPED")
        assertTrue(
            composeTestRule.activity.workoutSessionCoordinator.currentState()
                is WorkoutSessionState.Stopped,
        )

        composeTestRule.onNodeWithText("Done").performClick()
        waitForText("What do you want today?")

        composeTestRule.onNodeWithText("FAT BURN").performClick()
        waitForText("Start Workout")
        composeTestRule.onNodeWithText("Start Workout").performScrollTo().performClick()
        startWithoutTreadmill()

        waitForText("NOT CONNECTED")
        composeTestRule.onNodeWithText("WORKOUT STOPPED").assertDoesNotExist()
        composeTestRule.onNodeWithText("Pause").assertIsDisplayed()
        assertTrue(
            composeTestRule.activity.workoutSessionCoordinator.currentState()
                is WorkoutSessionState.Running,
        )
    }

    @Test
    fun `glute blast default workout starts live preview`() {
        waitForText("What do you want today?")
        composeTestRule.onNodeWithText("GLUTE BLAST").performClick()

        waitForText("Start Workout")
        composeTestRule.onNodeWithText("Start Workout").performScrollTo().performClick()
        startWithoutTreadmill()

        waitForText("NOT CONNECTED")
        composeTestRule.onNodeWithText("WORKOUT READY").assertDoesNotExist()
        composeTestRule.onNodeWithText("GLUTE BLAST").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("2.7 miles per hour", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("30 MIN TOTAL").assertIsDisplayed()
        assertTrue(
            composeTestRule.activity.workoutSessionCoordinator.currentState()
                is WorkoutSessionState.Running,
        )
    }

    @Test
    fun `endurance offers and starts the reviewed 90 minute preview`() {
        waitForText("What do you want today?")
        composeTestRule.onNodeWithContentDescription("Open ENDURANCE")
            .performScrollTo()
            .performClick()

        waitForText("Start Workout")
        composeTestRule.onNodeWithText("Make It Yours").performScrollTo().performClick()
        composeTestRule.onNodeWithContentDescription("Select duration 90 minutes")
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithText("Start Workout").performScrollTo().performClick()
        startWithoutTreadmill()

        waitForText("NOT CONNECTED")
        composeTestRule.onNodeWithText("90 MIN TOTAL").assertIsDisplayed()
        val running = composeTestRule.activity.workoutSessionCoordinator.currentState()
            as WorkoutSessionState.Running
        assertEquals(5_400, running.timeline.totalDurationSeconds)
    }

    @Test
    fun `5K ready enters user pace preview and accepts exact draft into live route`() {
        waitForText("What do you want today?")
        composeTestRule.onNodeWithText("5K READY").performScrollTo().performClick()

        waitForText("Start Workout")
        composeTestRule.onNodeWithText("Start Workout").performScrollTo().performClick()

        waitForText("SET YOUR RUN PACE")
        assertNull(composeTestRule.activity.workoutSessionCoordinator.currentState())
        composeTestRule.onNodeWithContentDescription("RUN PACE (MPH)").performTextInput("4.0")
        composeTestRule.onNodeWithContentDescription("Generate 5K Preview")
            .performScrollTo()
            .performClick()

        waitForText("5K READY PREVIEW")
        composeTestRule.onNodeWithText("SINGLE SESSION").performScrollTo().assertIsDisplayed()
        assertTrue(composeTestRule.onAllNodesWithText("GUIDED WORKOUT").fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeTestRule.onAllNodesWithText("AUTO ADJUSTS WHEN CONNECTED").fetchSemanticsNodes().isNotEmpty())
        composeTestRule.onNodeWithText("YOUR RUN PACE")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("RUN 1 OF 3").performScrollTo().assertIsDisplayed()
        assertNull(composeTestRule.activity.workoutSessionCoordinator.currentState())

        composeTestRule.onNodeWithContentDescription("Accept 5K Plan")
            .performScrollTo()
            .performClick()
        startWithoutTreadmill()

        waitForText("LIVE WORKOUT")
        composeTestRule.onNodeWithText("WORKOUT READY").assertDoesNotExist()
        composeTestRule.onNodeWithText("5K READY").assertIsDisplayed()
        composeTestRule.onNodeWithText("Warm Up Walk").assertIsDisplayed()
        composeTestRule.onNodeWithText("Run 1 of 3").assertIsDisplayed()
        composeTestRule.onNodeWithText("PLANNED RUN").assertIsDisplayed()
        composeTestRule.onNodeWithText("PLANNED WALK").assertIsDisplayed()
        assertTrue(
            composeTestRule.activity.workoutSessionCoordinator.currentState()
                is WorkoutSessionState.Running,
        )

        val expectedDraft = when (
            val result = GenerateFiveKReadySessionDraft()(
                GenerateFiveKReadySessionDraftRequest(
                    durationMinutes = 30,
                    baselinePace = FiveKReadyBaselinePace(
                        speed = SpeedTenths(40),
                        source = FiveKReadyBaselineSource.USER_ENTERED,
                    ),
                    userMaxSpeed = SpeedTenths(60),
                    machineMaxSpeed = SpeedTenths(120),
                    userMaxIncline = InclineTenths(60),
                    machineMaxIncline = InclineTenths(150),
                ),
            )
        ) {
            is FiveKReadySessionGenerationResult.Generated -> result.draft
            is FiveKReadySessionGenerationResult.Rejected -> error("Expected generated 5K draft")
        }
        val running = composeTestRule.activity.workoutSessionCoordinator.currentState()
            as WorkoutSessionState.Running
        assertEquals(
            expectedDraft.profile.map { it.name },
            running.timeline.segments.map { it.name },
        )
        assertEquals(
            expectedDraft.profile.map { it.duration.value * 60 },
            running.timeline.segments.map { it.durationSeconds },
        )
        assertEquals(
            expectedDraft.profile.map { it.speed.value },
            running.timeline.segments.map { it.targetSpeed.value },
        )
        assertEquals(
            expectedDraft.profile.map { it.incline.value },
            running.timeline.segments.map { it.targetIncline.value },
        )
    }

    @Test
    fun `vertical target preview accepts exact profile into live route with safe context`() {
        waitForText("What do you want today?")
        composeTestRule.onNodeWithText("VERTICAL").performClick()

        waitForText("Start Workout")
        composeTestRule.onNodeWithText("Start Workout").performScrollTo().performClick()

        waitForText("CONFIGURE VERTICAL")
        composeTestRule.onNodeWithContentDescription("Select vertical target 2,000 feet")
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithContentDescription("Generate Vertical Preview")
            .performScrollTo()
            .performClick()

        waitForText("VERTICAL PLAN PREVIEW")
        composeTestRule.onNodeWithText("50-MIN WORKOUT").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("SUGGESTED MAX TIME 120 MIN · SEPARATE FROM WORKOUT LENGTH")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("FEET CLIMBED NOT AVAILABLE").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("CLIMB PROGRESS NOT TRACKED").performScrollTo().assertIsDisplayed()
        assertTrue(composeTestRule.onAllNodesWithText("TARGET IS A GOAL, NOT A MEASUREMENT").fetchSemanticsNodes().isNotEmpty())
        assertNull(composeTestRule.activity.workoutSessionCoordinator.currentState())

        composeTestRule.onNodeWithContentDescription("Accept Vertical Plan")
            .performScrollTo()
            .performClick()
        startWithoutTreadmill()

        waitForText("LIVE WORKOUT")
        composeTestRule.onNodeWithText("TARGET 2,000 FT").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("SUGGESTED MAX TIME 120 MIN · SEPARATE FROM WORKOUT LENGTH").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("FEET CLIMBED NOT AVAILABLE").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("CLIMB PROGRESS NOT TRACKED").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("GUIDED WORKOUT · AUTO ADJUSTS WHEN CONNECTED").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("0 FT").assertDoesNotExist()

        val expectedDraft = when (
            val result = GenerateVerticalWorkoutDraft()(
                GenerateVerticalWorkoutDraftRequest(
                    target = VerticalTarget.TWO_THOUSAND_FEET,
                    userMaxSpeed = SpeedTenths(40),
                    machineMaxSpeed = SpeedTenths(120),
                    userMaxIncline = InclineTenths(150),
                    machineMaxIncline = InclineTenths(150),
                ),
            )
        ) {
            is VerticalWorkoutGenerationResult.Generated -> result.draft
            is VerticalWorkoutGenerationResult.Rejected -> error("Expected generated VERTICAL draft")
        }
        val running = composeTestRule.activity.workoutSessionCoordinator.currentState()
            as WorkoutSessionState.Running
        assertEquals(expectedDraft.profile.map { it.name }, running.timeline.segments.map { it.name })
        assertEquals(expectedDraft.profile.map { it.duration.value * 60 }, running.timeline.segments.map { it.durationSeconds })
        assertEquals(expectedDraft.profile.map { it.speed.value }, running.timeline.segments.map { it.targetSpeed.value })
        assertEquals(expectedDraft.profile.map { it.incline.value }, running.timeline.segments.map { it.targetIncline.value })
    }

    @Test
    fun `surprise me default start opens a draft preview before live workout`() {
        waitForText("What do you want today?")
        composeTestRule.onNodeWithText("SURPRISE ME").performClick()

        waitForText("Start Workout")
        composeTestRule.onNodeWithText("Start Workout").performScrollTo().performClick()

        waitForText("PLAN PREVIEW")
        assertNull(composeTestRule.activity.workoutSessionCoordinator.currentState())
    }

    @Test
    fun `surprise customized draft regenerates and accepts exact profile into live`() {
        waitForText("What do you want today?")
        composeTestRule.onNodeWithText("SURPRISE ME").performClick()

        waitForText("Make It Yours")
        composeTestRule.onNodeWithText("Make It Yours").performScrollTo().performClick()
        waitForText("CONFIGURE SURPRISE ME")

        composeTestRule.onNodeWithContentDescription("Select duration 45 minutes").performScrollTo().performClick()
        composeTestRule.onNodeWithContentDescription("Select effort HARD").performScrollTo().performClick()
        composeTestRule.onNodeWithContentDescription("Generate Preview").performScrollTo().performClick()

        waitForText("PLAN PREVIEW")
        composeTestRule.onNodeWithText("GUIDED WORKOUT").assertIsDisplayed()
        composeTestRule.onNodeWithText("BASED ON").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("GRADUAL SPEED AND INCLINE CHANGES").performScrollTo().assertIsDisplayed()

        composeTestRule.onNodeWithContentDescription("Regenerate").performScrollTo().performClick()
        composeTestRule.onNodeWithText("1").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Accept Plan").performScrollTo().performClick()
        startWithoutTreadmill()

        waitForText("INTENSITY PLAN", substring = true)
        composeTestRule.onNodeWithText("SURPRISE ME").assertIsDisplayed()
        composeTestRule.onNodeWithText("NOT CONNECTED").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("2.8 miles per hour", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("45 MIN TOTAL").assertIsDisplayed()
        assertTrue(
            composeTestRule.activity.workoutSessionCoordinator.currentState()
                is WorkoutSessionState.Running,
        )

        val expectedDraft = when (
            val result = SurpriseWorkoutGenerator().generate(
                SurpriseWorkoutGeneratorInput(
                    durationMinutes = 45,
                    effort = SurpriseWorkoutEffort.HARD,
                    userProfileRevision = "anonymous-baseline-r1",
                    regenerationIndex = 1,
                    generatorVersion = "v1",
                    userMaxSpeed = SpeedTenths(80),
                    machineMaxSpeed = SpeedTenths(120),
                    userMaxIncline = InclineTenths(100),
                    machineMaxIncline = InclineTenths(150),
                ),
            )
        ) {
            is SurpriseWorkoutGenerationResult.Generated -> result.draft
            is SurpriseWorkoutGenerationResult.Rejected -> error("Expected generated draft")
        }
        val running = composeTestRule.activity.workoutSessionCoordinator.currentState() as WorkoutSessionState.Running
        assertEquals(
            expectedDraft.profile.map { it.name },
            running.timeline.segments.map { it.name },
        )
        assertEquals(
            expectedDraft.profile.map { it.speed.value },
            running.timeline.segments.map { it.targetSpeed.value },
        )
        assertEquals(
            expectedDraft.profile.map { it.incline.value },
            running.timeline.segments.map { it.targetIncline.value },
        )

        composeTestRule.onNodeWithContentDescription("End workout").performClick()
        composeTestRule.onNodeWithContentDescription("End Workout").performClick()
        waitForText("WORKOUT STOPPED")
        composeTestRule.onNodeWithText("Done").performClick()
        waitForText("What do you want today?")
    }

    private fun startWithoutTreadmill() {
        waitForText("The treadmill isn't connected")
        assertNotRunning()
        composeTestRule.onNodeWithText("Start Guided Workout").performClick()
    }

    private fun assertNotRunning() = assertTrue(
        composeTestRule.activity.workoutSessionCoordinator.currentState() !is WorkoutSessionState.Running,
    )

    private fun waitForText(text: String, substring: Boolean = false) {
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().isNotEmpty()
        }
    }
}
