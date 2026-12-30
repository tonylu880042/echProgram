package com.echelon.console.presentation

import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.echelon.console.MainActivity
import com.echelon.console.data.StaticProgramCatalog
import com.echelon.console.domain.EquipmentConnection
import com.echelon.console.domain.EquipmentReadState
import com.echelon.console.domain.ProgramId
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Confirmations and notices drawn over a screen (client design PE01–PE03). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-land")
class ConsoleAlertsTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `ending without a treadmill does not promise that the belt stops`() {
        var equipment by mutableStateOf(EquipmentReadState(connection = EquipmentConnection.Ready))
        composeTestRule.activity.setContent {
            LiveWorkoutScreen(LiveWorkoutUiState.Active(fatBurnPush()), equipment, onAction = {}, onBackToPrograms = {})
        }

        composeTestRule.onNodeWithContentDescription("End workout").performClick()
        composeTestRule.onNodeWithText("The belt will slow to a stop.", substring = true).assertIsDisplayed()

        equipment = EquipmentReadState(connection = EquipmentConnection.Disconnected)
        composeTestRule.onNodeWithText("The belt will slow to a stop.", substring = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("Stop the belt on the treadmill yourself.", substring = true).assertIsDisplayed()
    }

    @Test
    fun `ending asks first and only the confirmation stops the workout`() {
        listOf(fatBurnPush(), fatBurnPush().copy(runWalkSummary = LiveWorkoutRunWalkSummary(15, 15))).forEach { workout ->
            val actions = mutableListOf<LiveWorkoutAction>()
            setLive(LiveWorkoutUiState.Active(workout), actions)

            composeTestRule.onNodeWithContentDescription("End workout").performClick()
            composeTestRule.onNodeWithText("End this workout?").assertIsDisplayed()
            composeTestRule.onNodeWithText("Keep Going").performClick()
            composeTestRule.onNodeWithText("End this workout?").assertDoesNotExist()
            assertEquals(emptyList<LiveWorkoutAction>(), actions)

            composeTestRule.onNodeWithContentDescription("End workout").performClick()
            composeTestRule.onNodeWithContentDescription("End Workout").performClick()
            composeTestRule.onNodeWithText("End this workout?").assertDoesNotExist()
            assertEquals(listOf(LiveWorkoutAction.End), actions)
        }
    }

    @Test
    fun `pop-up buttons share the design height and width`() {
        setLive(LiveWorkoutUiState.Active(fatBurnPush()), mutableListOf())
        composeTestRule.onNodeWithContentDescription("End workout").performClick()

        // 640 wide with 28 padding and a 12 gap leaves 286 for each of the two buttons.
        listOf("Keep Going", "End Workout").forEach { label ->
            composeTestRule.onNodeWithContentDescription(label).assertHeightIsEqualTo(58.dp).assertWidthIsEqualTo(286.dp)
        }
    }

    @Test
    fun `an open end question leaves with the session`() {
        var state: LiveWorkoutUiState by mutableStateOf(LiveWorkoutUiState.Active(fatBurnPush()))
        composeTestRule.activity.setContent {
            LiveWorkoutScreen(state, EquipmentReadState(), onAction = {}, onBackToPrograms = {})
        }
        composeTestRule.onNodeWithContentDescription("End workout").performClick()

        state = LiveWorkoutUiState.NoSession
        composeTestRule.onNodeWithText("End this workout?").assertDoesNotExist()

        state = LiveWorkoutUiState.Active(fatBurnPush())
        composeTestRule.onNodeWithText("End this workout?").assertDoesNotExist()
    }

    @Test
    fun `losing the treadmill shows a notice that leaves after four seconds`() {
        var connection: EquipmentConnection by mutableStateOf(EquipmentConnection.Ready)
        composeTestRule.activity.setContent {
            LiveWorkoutScreen(
                state = LiveWorkoutUiState.Active(fatBurnPush()),
                equipmentState = EquipmentReadState(connection = connection),
                onAction = {},
                onBackToPrograms = {},
            )
        }
        composeTestRule.waitForIdle()
        composeTestRule.mainClock.autoAdvance = false

        connection = EquipmentConnection.Stale(ageMillis = 5_000)
        composeTestRule.mainClock.advanceTimeBy(1_000)
        composeTestRule.onNodeWithText("Treadmill connection lost").assertDoesNotExist()

        connection = EquipmentConnection.EquipmentDisconnected(null)
        composeTestRule.mainClock.advanceTimeBy(1_000)
        composeTestRule.onNodeWithText("Treadmill connection lost").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Pause workout").assertIsDisplayed()

        composeTestRule.mainClock.advanceTimeBy(4_000)
        composeTestRule.onNodeWithText("Treadmill connection lost").assertDoesNotExist()
    }

    @Test
    fun `a treadmill that was never connected is not reported as lost`() {
        setLive(LiveWorkoutUiState.Active(fatBurnPush()), mutableListOf())
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.mainClock.advanceTimeBy(1_000)

        composeTestRule.onNodeWithText("Treadmill connection lost").assertDoesNotExist()
    }

    @Test
    fun `starting without a treadmill asks before the guided workout begins`() {
        val actions = mutableListOf<ProgramSetupAction>()
        setSetup(ready("FAT_BURN"), EquipmentConnection.Disconnected, actions)

        composeTestRule.onNodeWithText("Start Workout").performScrollTo().performClick()
        composeTestRule.onNodeWithText("The treadmill isn't connected").assertIsDisplayed()
        composeTestRule.onNodeWithText("Back").performClick()
        composeTestRule.onNodeWithText("The treadmill isn't connected").assertDoesNotExist()
        assertEquals(emptyList<ProgramSetupAction>(), actions)

        composeTestRule.onNodeWithText("Start Workout").performScrollTo().performClick()
        composeTestRule.onNodeWithText("Start Guided Workout").performClick()
        assertEquals(listOf<ProgramSetupAction>(ProgramSetupAction.StartDefault), actions)
    }

    @Test
    fun `a connected treadmill starts without a question`() {
        listOf(EquipmentConnection.Ready, EquipmentConnection.Stale(ageMillis = 5_000)).forEach { connection ->
            val actions = mutableListOf<ProgramSetupAction>()
            setSetup(ready("FAT_BURN"), connection, actions)

            composeTestRule.onNodeWithText("Start Workout").performScrollTo().performClick()

            assertEquals(listOf<ProgramSetupAction>(ProgramSetupAction.StartDefault), actions)
        }
    }

    @Test
    fun `opening a setup page is not a start and needs no treadmill`() {
        listOf("5K_READY", "VERTICAL", "ZONE_2", "CALORIE_TARGET", "SURPRISE_ME").forEach { id ->
            val actions = mutableListOf<ProgramSetupAction>()
            setSetup(ready(id), EquipmentConnection.Disconnected, actions)

            composeTestRule.onNodeWithText("Start Workout").performScrollTo().performClick()

            assertEquals(id, listOf<ProgramSetupAction>(ProgramSetupAction.StartDefault), actions)
        }
    }

    private fun setLive(state: LiveWorkoutUiState, actions: MutableList<LiveWorkoutAction>) {
        composeTestRule.activity.setContent {
            LiveWorkoutScreen(state, EquipmentReadState(), onAction = actions::add, onBackToPrograms = {})
        }
    }

    private fun setSetup(
        state: ProgramSetupUiState,
        connection: EquipmentConnection,
        actions: MutableList<ProgramSetupAction>,
    ) {
        composeTestRule.activity.setContent {
            ProgramSetupScreen(
                state = state,
                onAction = actions::add,
                onShowLibrary = {},
                equipmentState = EquipmentReadState(connection = connection),
            )
        }
    }

    private fun ready(id: String) = ProgramSetupUiState.Ready(
        requireNotNull(StaticProgramCatalog().findProgramDetail(ProgramId(id))),
    )
}
