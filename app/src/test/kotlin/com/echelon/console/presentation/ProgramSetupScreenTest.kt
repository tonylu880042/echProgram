package com.echelon.console.presentation

import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.echelon.console.MainActivity
import com.echelon.console.data.StaticProgramCatalog
import com.echelon.console.domain.EquipmentConnection
import com.echelon.console.domain.EquipmentReadState
import com.echelon.console.domain.DeviceCapabilities
import com.echelon.console.domain.DurationLimits
import com.echelon.console.domain.DurationMinutes
import com.echelon.console.domain.InclineRange
import com.echelon.console.domain.InclineTenths
import com.echelon.console.domain.PlanFocus
import com.echelon.console.domain.PlanIntensity
import com.echelon.console.domain.PlanSettings
import com.echelon.console.domain.ProgramDetail
import com.echelon.console.domain.ProgramId
import com.echelon.console.domain.ProgramPreviewMode
import com.echelon.console.domain.ProgramSegmentSummary
import com.echelon.console.domain.SpeedRange
import com.echelon.console.domain.SpeedTenths
import com.echelon.console.domain.SurpriseWorkoutEffort
import com.echelon.console.domain.SurpriseWorkoutGenerationResult
import com.echelon.console.domain.SurpriseWorkoutGenerator
import com.echelon.console.domain.SurpriseWorkoutGeneratorInput
import com.echelon.console.domain.ValidatedWorkoutPlan
import com.echelon.console.domain.ValidatedWorkoutPlanResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ProgramSetupScreenTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `loading and terminal states are visible and terminal back emits action`() {
        val actions = mutableListOf<ProgramSetupAction>()
        setContent(ProgramSetupUiState.Loading(ProgramId("FAT_BURN")), actions::add)
        composeTestRule.onNodeWithText("LOADING PROGRAM DETAIL").assertIsDisplayed()

        setContent(ProgramSetupUiState.Unavailable(ProgramId("MISSING")), actions::add)
        composeTestRule.onNodeWithText("PROGRAM UNAVAILABLE").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Back").performClick()

        setContent(ProgramSetupUiState.DeviceUnavailable, actions::add)
        composeTestRule.onNodeWithText("TREADMILL UNAVAILABLE").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Back").performClick()

        setContent(ProgramSetupUiState.Error("Unable to load program detail"), actions::add)
        composeTestRule.onNodeWithText("Unable to load program detail").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Back").performClick()

        assertEquals(
            listOf(ProgramSetupAction.Back, ProgramSetupAction.Back, ProgramSetupAction.Back),
            actions,
        )
    }

    @Test
    fun `ready routes detail actions and personalizing routes personalization actions`() {
        val actions = mutableListOf<ProgramSetupAction>()
        setContent(ProgramSetupUiState.Ready(detail()), actions::add)

        composeTestRule.onNodeWithText("FAT BURN").assertIsDisplayed()
        composeTestRule.onNodeWithText("Make It Yours").performScrollTo().performClick()
        composeTestRule.onNodeWithText("Start Workout").performScrollTo().performClick()
        composeTestRule.onNodeWithContentDescription("Back").performClick()

        assertEquals(
            listOf(
                ProgramSetupAction.MakeItYours,
                ProgramSetupAction.StartDefault,
                ProgramSetupAction.Back,
            ),
            actions,
        )

        setContent(
            ProgramSetupUiState.Personalizing(detail(), detail().defaultSettings),
            actions::add,
        )
        composeTestRule.onNodeWithText("MAKE IT YOURS").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Start Workout").performScrollTo().performClick()
        assertEquals(ProgramSetupAction.StartCustomized, actions.last())
    }

    @Test
    fun `started state shows exact selected settings without pretending to be live workout`() {
        val capabilities = DeviceCapabilities(
            duration = DurationLimits(DurationMinutes(10), DurationMinutes(60), DurationMinutes(5)),
            speed = SpeedRange(SpeedTenths(20), SpeedTenths(120)),
            incline = InclineRange(InclineTenths(0), InclineTenths(150)),
        )
        val plan = (ValidatedWorkoutPlan.create(
            plan = com.echelon.console.domain.WorkoutPlan(ProgramId("FAT_BURN"), detail().defaultSettings),
            capabilities = capabilities,
        ) as ValidatedWorkoutPlanResult.Valid).plan

        setContent(ProgramSetupUiState.Started(plan), onAction = {})

        composeTestRule.onNodeWithText("WORKOUT READY").assertIsDisplayed()
        composeTestRule.onNodeWithText("30 MIN").assertIsDisplayed()
        composeTestRule.onNodeWithText("5.5 MPH").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("12.0%").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `non fixed preview is disclosed on detail personalization and ready states`() {
        val detail = requireNotNull(StaticProgramCatalog().findProgramDetail(ProgramId("ZONE_2")))
        setContent(ProgramSetupUiState.Ready(detail), onAction = {})
        composeTestRule.onNodeWithText("GUIDED WORKOUT").assertIsDisplayed()
        composeTestRule.onNodeWithText("Heart rate is for guidance. It does not change speed or incline.").assertIsDisplayed()

        setContent(ProgramSetupUiState.Personalizing(detail, detail.defaultSettings), onAction = {})
        composeTestRule.onNodeWithText("GUIDED WORKOUT").assertIsDisplayed()

        val capabilities = DeviceCapabilities(
            duration = DurationLimits(DurationMinutes(10), DurationMinutes(60), DurationMinutes(5)),
            speed = SpeedRange(SpeedTenths(20), SpeedTenths(120)),
            incline = InclineRange(InclineTenths(0), InclineTenths(150)),
        )
        val plan = (ValidatedWorkoutPlan.create(
            plan = com.echelon.console.domain.WorkoutPlan(detail.programId, detail.defaultSettings),
            capabilities = capabilities,
        ) as ValidatedWorkoutPlanResult.Valid).plan
        setContent(
            ProgramSetupUiState.Started(plan, ProgramPreviewMode.HEART_RATE_PREVIEW),
            onAction = {},
        )
        composeTestRule.onNodeWithText("GUIDED WORKOUT").assertIsDisplayed()
    }

    @Test
    fun `library state exposes root library callback`() {
        var showLibraryCount = 0
        setContent(
            state = ProgramSetupUiState.Library,
            onAction = {},
            onShowLibrary = { showLibraryCount++ },
        )

        composeTestRule.onNodeWithText("PROGRAM LIBRARY").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Back to Library").performClick()

        assertEquals(1, showLibraryCount)
    }

    @Test
    fun `surprise configuring and draft preview expose disclosure full profile and typed actions`() {
        val actions = mutableListOf<ProgramSetupAction>()
        val surpriseDetail = requireNotNull(
            StaticProgramCatalog().findProgramDetail(ProgramId("SURPRISE_ME")),
        )
        setContent(
            state = ProgramSetupUiState.Configuring(
                detail = surpriseDetail,
                duration = DurationMinutes(20),
                effort = SurpriseWorkoutEffort.SWEAT,
                regenerationIndex = 0,
                userMaxSpeed = SpeedTenths(80),
                machineMaxSpeed = SpeedTenths(120),
                userMaxIncline = InclineTenths(100),
                machineMaxIncline = InclineTenths(150),
            ),
            onAction = actions::add,
        )

        composeTestRule.onNodeWithText("CONFIGURE SURPRISE ME").assertIsDisplayed()
        composeTestRule.onNodeWithText("DOES NOT USE YOUR WORKOUT HISTORY").assertIsDisplayed()
        composeTestRule.onNodeWithText("LIMIT USED").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Select duration 45 minutes").performScrollTo().performClick()
        composeTestRule.onNodeWithContentDescription("Select effort HARD").performClick()
        composeTestRule.onNodeWithContentDescription("Generate Preview").performScrollTo().performClick()

        assertEquals(
            listOf(
                ProgramSetupAction.SetSurpriseDuration(DurationMinutes(45)),
                ProgramSetupAction.SetSurpriseEffort(SurpriseWorkoutEffort.HARD),
                ProgramSetupAction.GenerateSurprisePreview,
            ),
            actions,
        )

        setContent(
            state = ProgramSetupUiState.DraftPreview(
                detail = surpriseDetail,
                draft = surpriseDraft(),
                userMaxSpeed = SpeedTenths(80),
                machineMaxSpeed = SpeedTenths(120),
                userMaxIncline = InclineTenths(100),
                machineMaxIncline = InclineTenths(150),
            ),
            onAction = actions::add,
        )

        composeTestRule.onNodeWithText("PLAN PREVIEW").assertIsDisplayed()
        composeTestRule.onNodeWithText("GUIDED WORKOUT").assertIsDisplayed()
        composeTestRule.onNodeWithText("WARM UP").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("GRADUAL SPEED AND INCLINE CHANGES").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("TIMES REGENERATED").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Regenerate").performScrollTo().performClick()
        composeTestRule.onNodeWithContentDescription("Accept Plan").performScrollTo().performClick()

        assertEquals(ProgramSetupAction.AcceptSurprisePlan, actions.last())
        assertTrue(
            composeTestRule.onNodeWithContentDescription("Accept Plan")
                .fetchSemanticsNode()
                .boundsInRoot
                .height >= 48f,
        )
    }

    @Test
    fun `a plan that could not be created offers settings or another try`() {
        val detail = requireNotNull(StaticProgramCatalog().findProgramDetail(ProgramId("SURPRISE_ME")))
        val setup = ProgramSetupUiState.Configuring(
            detail = detail,
            duration = DurationMinutes(20),
            effort = SurpriseWorkoutEffort.SWEAT,
            regenerationIndex = 0,
            userMaxSpeed = SpeedTenths(80),
            machineMaxSpeed = SpeedTenths(120),
            userMaxIncline = InclineTenths(100),
            machineMaxIncline = InclineTenths(150),
            generationFailed = true,
        )
        val preview = ProgramSetupUiState.DraftPreview(
            detail = detail,
            draft = surpriseDraft(),
            userMaxSpeed = SpeedTenths(80),
            machineMaxSpeed = SpeedTenths(120),
            userMaxIncline = InclineTenths(100),
            machineMaxIncline = InclineTenths(150),
            generationFailed = true,
        )

        listOf(
            setup to ProgramSetupAction.GenerateSurprisePreview,
            preview to ProgramSetupAction.RegenerateSurprisePreview,
        ).forEach { (state, retry) ->
            val actions = mutableListOf<ProgramSetupAction>()
            setContent(state, actions::add)

            composeTestRule.onNodeWithText("We couldn't create your plan").assertIsDisplayed()
            composeTestRule.onNodeWithText("Try Again").performClick()
            composeTestRule.onNodeWithText("Change Settings").performClick()

            assertEquals(listOf(retry, ProgramSetupAction.ChangeSurpriseSettings), actions)
        }
    }

    private fun setContent(
        state: ProgramSetupUiState,
        onAction: (ProgramSetupAction) -> Unit,
        onShowLibrary: () -> Unit = {},
    ) {
        composeTestRule.activity.setContent {
            ProgramSetupScreen(
                state = state,
                onAction = onAction,
                onShowLibrary = onShowLibrary,
                equipmentState = EquipmentReadState(connection = EquipmentConnection.Ready),
            )
        }
    }

    private fun detail(): ProgramDetail = ProgramDetail(
        programId = ProgramId("FAT_BURN"),
        title = "FAT BURN",
        promise = "Sustained calorie-burning work without requiring hard running.",
        defaultSettings = PlanSettings(
            duration = DurationMinutes(30),
            intensity = PlanIntensity.MEDIUM,
            focus = PlanFocus.BALANCED,
            maxSpeed = SpeedTenths(55),
            maxIncline = InclineTenths(120),
            adaptToYou = false,
        ),
        speedRange = SpeedRange(SpeedTenths(28), SpeedTenths(55)),
        inclineRange = InclineRange(InclineTenths(10), InclineTenths(120)),
        profile = listOf(
            ProgramSegmentSummary("Warm Up", DurationMinutes(5), SpeedTenths(28), InclineTenths(10)),
        ),
    )

    private fun surpriseDraft() = when (
        val result = SurpriseWorkoutGenerator().generate(
            SurpriseWorkoutGeneratorInput(
                durationMinutes = 20,
                effort = SurpriseWorkoutEffort.SWEAT,
                userProfileRevision = "anonymous-baseline-r1",
                regenerationIndex = 0,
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
}
