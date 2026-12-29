package com.echelon.console.presentation

import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.echelon.console.MainActivity
import com.echelon.console.application.usecase.AnnounceVoiceCues
import com.echelon.console.application.usecase.GetProgramDetail
import com.echelon.console.application.usecase.InMemoryWorkoutSessionCoordinator
import com.echelon.console.application.usecase.VoicePlayer
import com.echelon.console.data.StaticProgramCatalog
import com.echelon.console.domain.EquipmentReadState
import com.echelon.console.domain.InclineTenths
import com.echelon.console.domain.ProgramId
import com.echelon.console.domain.ProgramPreviewMode
import com.echelon.console.domain.SpeedTenths
import com.echelon.console.domain.WorkoutTimelineCompileResult
import com.echelon.console.domain.WorkoutTimelineCompiler
import kotlinx.coroutines.flow.emptyFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-land")
class LiveWorkoutIntensityScreenTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `running fat burn shows a full screen intensity plan with nine bars`() {
        setContent(fatBurnAt(PUSH_RUNNING_SECOND))

        composeTestRule.onAllNodesWithTag(INTENSITY_PLAN_BAR_TAG).assertCountEquals(9)
        composeTestRule.onAllNodesWithText("NOW").assertCountEquals(3)
        composeTestRule.onNodeWithText("FAT BURN").assertIsDisplayed()
        composeTestRule.onNodeWithText("SEGMENT 4 OF 9").assertIsDisplayed()
        composeTestRule.onNodeWithText("TIME LEFT IN PUSH").assertIsDisplayed()
        composeTestRule.onNodeWithText("01:32").assertIsDisplayed()
        composeTestRule.onNodeWithText("NEXT · CLIMB").assertIsDisplayed()
        composeTestRule.onAllNodesWithContentDescription("Dashboard").assertCountEquals(0)
        composeTestRule.onAllNodesWithText("GET READY", substring = true).assertCountEquals(0)
    }

    @Test
    fun `ten seconds before a change the card switches to get ready with before and after`() {
        setContent(fatBurnAt(PUSH_END_SECOND - 8))

        composeTestRule.onNodeWithText("GET READY · CLIMB IN").assertIsDisplayed()
        composeTestRule.onNodeWithText("0:08").assertIsDisplayed()
        composeTestRule.onNodeWithText("SPEED 4.5 → 3.2 MPH ↓").assertIsDisplayed()
        composeTestRule.onNodeWithText("INCLINE 3.0 → 10.0 % ↑").assertIsDisplayed()
        composeTestRule.onNodeWithText("NEXT 0:08").assertIsDisplayed()
    }

    @Test
    fun `final segment never shows get ready`() {
        setContent(fatBurnAt(FAT_BURN_TOTAL_SECONDS - 5))

        composeTestRule.onNodeWithText("FINAL SEGMENT").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("GET READY", substring = true).assertCountEquals(0)
    }

    @Test
    fun `paused state makes resume the cyan action and marks resume targets`() {
        val actions = mutableListOf<LiveWorkoutAction>()
        setContent(fatBurnAt(PUSH_RUNNING_SECOND, paused = true), onAction = actions::add)

        composeTestRule.onNodeWithText("PAUSED · BELT STOPPED").assertIsDisplayed()
        composeTestRule.onNodeWithText("WHEN YOU RESUME").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("RESUME").assertCountEquals(2)
        composeTestRule.onNodeWithContentDescription("Resume workout").performClick()

        assertEquals(listOf(LiveWorkoutAction.PauseResume), actions)
    }

    @Test
    fun `end is visible as a large action that needs one confirmation`() {
        val actions = mutableListOf<LiveWorkoutAction>()
        setContent(fatBurnAt(PUSH_RUNNING_SECOND), onAction = actions::add)

        composeTestRule.onNodeWithTag(LIVE_ACTION_BAR_TAG).assertHeightIsEqualTo(96.dp)
        composeTestRule.onNodeWithContentDescription("End workout")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(64.dp)
            .performClick()
        composeTestRule.onNodeWithContentDescription("End Workout").performClick()

        assertEquals(listOf(LiveWorkoutAction.End), actions)
    }

    @Test
    @Config(qualifiers = "w1280dp-h720dp-land")
    fun `end stays visible at the shortest supported landscape height`() {
        setContent(fatBurnAt(PUSH_RUNNING_SECOND))

        composeTestRule.onNodeWithContentDescription("End workout").assertIsDisplayed()
    }

    @Test
    fun `preview ladders are display only with no click action`() {
        setContent(fatBurnAt(PUSH_RUNNING_SECOND))

        listOf("Increase speed", "Decrease speed", "Increase incline", "Decrease incline").forEach { label ->
            composeTestRule.onNodeWithContentDescription(label, substring = true)
                .assertIsNotEnabled()
                .assert(SemanticsMatcher.keyNotDefined(SemanticsActions.OnClick))
                .assertHeightIsAtLeast(64.dp)
        }
        composeTestRule.onAllNodesWithText("SET ON TREADMILL").assertCountEquals(2)
        composeTestRule.onAllNodes(hasClickAction()).assertCountEquals(2)
    }

    @Test
    fun `device control enabled makes speed and incline ladders and step buttons clickable`() {
        val actions = mutableListOf<LiveWorkoutAction>()
        setContent(fatBurnAt(PUSH_RUNNING_SECOND).copy(deviceControlEnabled = true), onAction = actions::add)

        composeTestRule.onNodeWithContentDescription("Increase speed").assertIsEnabled().performClick()
        composeTestRule.onNodeWithContentDescription("Decrease speed").assertIsEnabled().performClick()
        composeTestRule.onNodeWithContentDescription("Increase incline").assertIsEnabled().performClick()
        composeTestRule.onNodeWithContentDescription("Decrease incline").assertIsEnabled().performClick()
        composeTestRule.onNodeWithContentDescription("Set speed to 5.0 MPH").assertIsEnabled().performClick()
        composeTestRule.onNodeWithContentDescription("Set incline to 10.0 %").assertIsEnabled().performClick()

        assertEquals(
            listOf(
                LiveWorkoutAction.AdjustSpeed(1),
                LiveWorkoutAction.AdjustSpeed(-1),
                LiveWorkoutAction.AdjustIncline(10),
                LiveWorkoutAction.AdjustIncline(-10),
                LiveWorkoutAction.SetTargetSpeed(SpeedTenths(50)),
                LiveWorkoutAction.SetTargetIncline(InclineTenths(100)),
            ),
            actions,
        )
    }

    @Test
    fun `skip segment fires only after a one second hold`() {
        val actions = mutableListOf<LiveWorkoutAction>()
        setContent(fatBurnAt(PUSH_RUNNING_SECOND), onAction = actions::add)
        val skip = composeTestRule.onNodeWithContentDescription(SKIP_LABEL)

        skip.assertIsEnabled().assertHeightIsAtLeast(64.dp)
        // Waiting for idle would otherwise run the hold animation to its end.
        composeTestRule.mainClock.autoAdvance = false
        skip.performTouchInput { down(center) }
        composeTestRule.mainClock.advanceTimeBy(400)
        skip.performTouchInput { up() }
        composeTestRule.waitForIdle()
        assertEquals(emptyList<LiveWorkoutAction>(), actions)

        skip.performTouchInput { down(center) }
        composeTestRule.mainClock.advanceTimeBy(1_100)
        skip.performTouchInput { up() }
        composeTestRule.waitForIdle()
        assertEquals(listOf(LiveWorkoutAction.SkipSegment), actions)
    }

    @Test
    fun `skip segment offers an accessible long press action`() {
        val actions = mutableListOf<LiveWorkoutAction>()
        setContent(fatBurnAt(PUSH_RUNNING_SECOND), onAction = actions::add)

        composeTestRule.onNodeWithContentDescription(SKIP_LABEL).performSemanticsAction(SemanticsActions.OnLongClick)

        assertEquals(listOf(LiveWorkoutAction.SkipSegment), actions)
    }

    @Test
    fun `skip segment is disabled on warm up and while paused`() {
        setContent(fatBurnAt(60))
        composeTestRule.onNodeWithContentDescription(SKIP_LABEL).assertIsNotEnabled()

        setContent(fatBurnAt(PUSH_RUNNING_SECOND, paused = true))
        composeTestRule.onNodeWithContentDescription(SKIP_LABEL).assertIsNotEnabled()
    }

    @Test
    fun `voice button shows the voice state and toggles it`() {
        val actions = mutableListOf<LiveWorkoutAction>()
        setContent(fatBurnAt(PUSH_RUNNING_SECOND).copy(isVoiceOn = true), onAction = actions::add)

        composeTestRule.onNodeWithText("VOICE ON").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Voice coaching on").assertHeightIsAtLeast(48.dp)
            .performClick()
        assertEquals(listOf(LiveWorkoutAction.ToggleVoice), actions)

        setContent(fatBurnAt(PUSH_RUNNING_SECOND).copy(isVoiceOn = false))
        composeTestRule.onNodeWithText("VOICE OFF").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Voice coaching off").assertIsDisplayed()
    }

    @Test
    fun `no voice button without a voice coach`() {
        setContent(fatBurnAt(PUSH_RUNNING_SECOND))

        composeTestRule.onAllNodesWithText("VOICE ON").assertCountEquals(0)
        composeTestRule.onAllNodesWithText("VOICE OFF").assertCountEquals(0)
    }

    @Test
    fun `missing telemetry shows dashes instead of numbers`() {
        setContent(fatBurnAt(PUSH_RUNNING_SECOND))

        composeTestRule.onAllNodesWithText("--").assertCountEquals(3)
    }

    @Test
    fun `typed context programs keep their dedicated layout`() {
        val workout = fatBurnAt(PUSH_RUNNING_SECOND)
            .copy(runWalkSummary = LiveWorkoutRunWalkSummary(runMinutes = 1, walkMinutes = 1))
        setContent(workout)

        composeTestRule.onNodeWithText("PLANNED RUN").assertIsDisplayed()
        composeTestRule.onAllNodesWithTag(INTENSITY_PLAN_BAR_TAG).assertCountEquals(0)
    }

    @Test
    fun `typed context programs also offer the voice button`() {
        val actions = mutableListOf<LiveWorkoutAction>()
        val workout = fatBurnAt(PUSH_RUNNING_SECOND)
            .copy(runWalkSummary = LiveWorkoutRunWalkSummary(runMinutes = 1, walkMinutes = 1), isVoiceOn = true)
        setContent(workout, onAction = actions::add)

        composeTestRule.onNodeWithContentDescription("Voice coaching on").performClick()
        assertEquals(listOf(LiveWorkoutAction.ToggleVoice), actions)
    }

    @Test
    fun `leaving live workout route stops queued or active voice playback`() {
        val catalog = StaticProgramCatalog()
        val coordinator = InMemoryWorkoutSessionCoordinator(catalog)
        var stopCalls = 0
        val player = object : VoicePlayer {
            override fun speak(text: String, interrupt: Boolean) = Unit
            override fun isSpeaking(): Boolean = false
            override fun stop() {
                stopCalls += 1
            }
            override fun shutdown() = Unit
        }
        val viewModel = LiveWorkoutViewModel(
            controller = coordinator,
            tickSource = WorkoutSessionTickSource { emptyFlow() },
            getProgramDetail = GetProgramDetail(catalog),
            announceVoiceCues = AnnounceVoiceCues({ _, _, _ -> "line" }, player),
        )
        var showRoute by mutableStateOf(true)
        composeTestRule.activity.setContent {
            if (showRoute) {
                LiveWorkoutRoute(
                    viewModel = viewModel,
                    onBackToPrograms = { showRoute = false },
                )
            }
        }
        composeTestRule.waitForIdle()
        assertEquals(0, stopCalls)

        composeTestRule.runOnIdle { showRoute = false }
        composeTestRule.waitForIdle()
        assertEquals(1, stopCalls)
    }

    private fun setContent(
        workout: LiveWorkoutReadModel,
        onAction: (LiveWorkoutAction) -> Unit = {},
    ) {
        composeTestRule.activity.setContent {
            LiveWorkoutScreen(
                state = LiveWorkoutUiState.Active(workout),
                equipmentState = EquipmentReadState(),
                onAction = onAction,
                onBackToPrograms = {},
            )
        }
    }

    private fun fatBurnAt(elapsed: Int, paused: Boolean = false): LiveWorkoutReadModel {
        val detail = checkNotNull(StaticProgramCatalog().findProgramDetail(ProgramId("FAT_BURN")))
        val timeline = when (val result = WorkoutTimelineCompiler.compile(detail, detail.defaultSettings)) {
            is WorkoutTimelineCompileResult.Valid -> result.timeline
            is WorkoutTimelineCompileResult.Invalid -> error("Expected a valid timeline, got $result")
        }
        val plan = timeline.segments
        val index = plan.indexOfFirst { elapsed < it.endSecond }
        val segment = plan[index]
        val next = plan.getOrNull(index + 1)
        return LiveWorkoutReadModel(
            programId = timeline.programId,
            elapsedSeconds = elapsed,
            remainingSeconds = timeline.totalDurationSeconds - elapsed,
            currentSegment = LiveWorkoutSegment(index, segment.name, effort = segment.effort),
            nextSegment = next?.let { LiveWorkoutSegment(index + 1, it.name, effort = it.effort) },
            secondsUntilNextSegment = next?.let { segment.endSecond - elapsed },
            targetSpeed = segment.targetSpeed,
            targetIncline = segment.targetIncline,
            isPaused = paused,
            programTitle = "FAT BURN",
            previewMode = ProgramPreviewMode.FIXED_PROFILE_PREVIEW,
            plan = plan,
            canSkipSegment = !paused && index in 1 until plan.lastIndex,
        )
    }

    private companion object {
        // FAT BURN 30 min: Warm Up 0-300, Climb 300-480, Climb 480-660, Push 660-840.
        const val PUSH_END_SECOND = 840
        const val PUSH_RUNNING_SECOND = 748
        const val FAT_BURN_TOTAL_SECONDS = 1_800
        const val SKIP_LABEL = "Skip segment, hold for one second"
    }
}
