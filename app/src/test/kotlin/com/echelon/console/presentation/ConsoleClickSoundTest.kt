package com.echelon.console.presentation

import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import com.echelon.console.MainActivity
import com.echelon.console.data.StaticProgramCatalog
import com.echelon.console.domain.EquipmentReadState
import com.echelon.console.domain.ProgramId
import com.echelon.console.domain.ProgramPreviewMode
import com.echelon.console.domain.WorkoutTimelineCompileResult
import com.echelon.console.domain.WorkoutTimelineCompiler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-land")
class ConsoleClickSoundTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    private var clicks = 0

    @Test
    fun `library card and filter play the click sound`() {
        setContent {
            ProgramLibraryScreen(
                state = ProgramLibraryUiState.Ready(
                    heroPrograms = StaticProgramCatalog().listHeroPrograms(),
                    visiblePrograms = StaticProgramCatalog().listPrograms(),
                ),
                onAction = {},
            )
        }

        composeTestRule.onNodeWithText("FAT BURN").performClick()
        composeTestRule.onNodeWithText("FILTER").performScrollTo().performClick()

        assertEquals(2, clicks)
    }

    @Test
    fun `detail start and back play the click sound`() {
        val detail = checkNotNull(StaticProgramCatalog().findProgramDetail(ProgramId("FAT_BURN")))
        setContent { ProgramDetailScreen(detail = detail, onBack = {}, onMakeItYours = {}, onStartDefault = {}) }

        composeTestRule.onNodeWithText("START WORKOUT").performScrollTo().performClick()
        composeTestRule.onNodeWithContentDescription("Back").performClick()

        assertEquals(2, clicks)
    }

    @Test
    fun `live controls play the click sound, including a completed hold to skip`() {
        setContent {
            LiveWorkoutScreen(
                state = LiveWorkoutUiState.Active(fatBurnPush()),
                equipmentState = EquipmentReadState(),
                onAction = {},
                onBackToPrograms = {},
            )
        }

        composeTestRule.onNodeWithText("PAUSE").performClick()
        composeTestRule.onNodeWithText("END").performClick()
        composeTestRule.onNodeWithContentDescription("Voice coaching on").performClick()
        composeTestRule.onNodeWithContentDescription("Skip segment, hold for one second")
            .performSemanticsAction(SemanticsActions.OnLongClick)

        assertEquals(4, clicks)
    }

    @Test
    fun `speed incline and end buttons emit distinct corresponding console sound kinds`() {
        val played = mutableListOf<ConsoleSoundKind>()
        composeTestRule.activity.setContent {
            CompositionLocalProvider(LocalConsoleSound provides played::add) {
                LiveWorkoutScreen(
                    state = LiveWorkoutUiState.Active(fatBurnPush().copy(deviceControlEnabled = true)),
                    equipmentState = EquipmentReadState(),
                    onAction = {},
                    onBackToPrograms = {},
                )
            }
        }

        composeTestRule.onNodeWithContentDescription("Increase speed").performClick()
        composeTestRule.onNodeWithContentDescription("Decrease speed").performClick()
        composeTestRule.onNodeWithContentDescription("Increase incline").performClick()
        composeTestRule.onNodeWithContentDescription("Decrease incline").performClick()
        composeTestRule.onNodeWithContentDescription("Set speed to 5.0 MPH").performClick()
        composeTestRule.onNodeWithContentDescription("Set speed to 3.3 MPH").performClick()
        composeTestRule.onNodeWithText("PAUSE").performClick()
        composeTestRule.onNodeWithText("END").performClick()

        assertEquals(
            listOf(
                ConsoleSoundKind.STEP_UP,
                ConsoleSoundKind.STEP_DOWN,
                ConsoleSoundKind.STEP_UP,
                ConsoleSoundKind.STEP_DOWN,
                ConsoleSoundKind.STEP_UP,
                ConsoleSoundKind.STEP_DOWN,
                ConsoleSoundKind.TAP,
                ConsoleSoundKind.END,
            ),
            played,
        )
    }

    @Test
    fun `synthesized console tones are non-silent and fade cleanly without clicks`() {
        ConsoleSoundKind.entries.forEach { kind ->
            val pcm = synthesizeConsoleTone(kind)
            assertTrue("$kind should produce samples", pcm.size >= 400)
            val peak = pcm.maxOf { kotlin.math.abs(it.toInt()) }
            assertTrue("$kind peak $peak should be audible", peak > 3_000)
            assertTrue("$kind should start near zero", kotlin.math.abs(pcm.first().toInt()) < 50)
            assertTrue("$kind should end near zero", kotlin.math.abs(pcm.last().toInt()) < 50)
        }
    }

    private fun setContent(content: @Composable () -> Unit) {
        composeTestRule.activity.setContent {
            CompositionLocalProvider(LocalClickSound provides { clicks++ }, content = content)
        }
    }

    /** FAT BURN in its first Push block: a skippable middle segment. */
    private fun fatBurnPush(): LiveWorkoutReadModel {
        val detail = checkNotNull(StaticProgramCatalog().findProgramDetail(ProgramId("FAT_BURN")))
        val timeline = (WorkoutTimelineCompiler.compile(detail, detail.defaultSettings) as WorkoutTimelineCompileResult.Valid)
            .timeline
        val index = 3
        val segment = timeline.segments[index]
        val next = timeline.segments[index + 1]
        val elapsed = segment.startSecond + 30
        return LiveWorkoutReadModel(
            programId = timeline.programId,
            elapsedSeconds = elapsed,
            remainingSeconds = timeline.totalDurationSeconds - elapsed,
            currentSegment = LiveWorkoutSegment(index, segment.name, effort = segment.effort),
            nextSegment = LiveWorkoutSegment(index + 1, next.name, effort = next.effort),
            secondsUntilNextSegment = segment.endSecond - elapsed,
            targetSpeed = segment.targetSpeed,
            targetIncline = segment.targetIncline,
            isPaused = false,
            programTitle = "FAT BURN",
            previewMode = ProgramPreviewMode.FIXED_PROFILE_PREVIEW,
            plan = timeline.segments,
            canSkipSegment = true,
            isVoiceOn = true,
        )
    }
}
