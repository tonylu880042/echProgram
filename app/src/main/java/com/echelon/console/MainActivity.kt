package com.echelon.console

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.echelon.console.application.usecase.AnnounceVoiceCues
import com.echelon.console.application.usecase.EquipmentTelemetrySource
import com.echelon.console.application.usecase.EvaluateCalorieTargetEquipmentSnapshot
import com.echelon.console.application.usecase.EvaluateZone2EquipmentHeartRate
import com.echelon.console.application.usecase.GenerateFiveKReadySessionDraft
import com.echelon.console.application.usecase.GenerateSurpriseWorkoutDraft
import com.echelon.console.application.usecase.GenerateVerticalWorkoutDraft
import com.echelon.console.application.usecase.GetCurrentFitnessProfile
import com.echelon.console.application.usecase.GetProgramDetail
import com.echelon.console.application.usecase.InMemoryWorkoutSessionCoordinator
import com.echelon.console.application.usecase.ListProgramLibrary
import com.echelon.console.application.usecase.StartCalorieTargetPreview
import com.echelon.console.application.usecase.StartFiveKReadySessionDraft
import com.echelon.console.application.usecase.StartSurpriseWorkoutDraft
import com.echelon.console.application.usecase.StartVerticalWorkoutDraft
import com.echelon.console.application.usecase.StartWorkout
import com.echelon.console.application.usecase.StartZone2WorkoutPreview
import com.echelon.console.data.OfflineVoicePlayer
import com.echelon.console.data.RecordedVoicePlayer
import com.echelon.console.data.StaticCoachClipCatalog
import com.echelon.console.data.StaticCoachScriptCatalog
import com.echelon.console.data.StaticProgramCatalog
import com.echelon.console.data.fitos.AndroidFitOsClientFactory
import com.echelon.console.data.fitos.FitOsEquipmentAdapter
import com.echelon.console.domain.DeviceCapabilities
import com.echelon.console.domain.DurationLimits
import com.echelon.console.domain.DurationMinutes
import com.echelon.console.domain.InclineRange
import com.echelon.console.domain.InclineTenths
import com.echelon.console.domain.SpeedRange
import com.echelon.console.domain.SpeedTenths
import com.echelon.console.presentation.EquipmentTelemetryViewModel
import com.echelon.console.presentation.EquipmentTelemetryViewModelFactory
import com.echelon.console.presentation.LiveWorkoutRoute
import com.echelon.console.presentation.LiveWorkoutViewModel
import com.echelon.console.presentation.LiveWorkoutViewModelFactory
import com.echelon.console.presentation.ProgramLibraryRoute
import com.echelon.console.presentation.ProgramLibraryViewModel
import com.echelon.console.presentation.ProgramLibraryViewModelFactory
import com.echelon.console.presentation.ProgramSetupAction
import com.echelon.console.presentation.ProgramSetupRoute
import com.echelon.console.presentation.ProgramSetupUiState
import com.echelon.console.presentation.ProgramSetupViewModel
import com.echelon.console.presentation.ProgramSetupViewModelFactory
import com.echelon.console.presentation.ProvideConsoleDisplayScale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class MainActivity : ComponentActivity() {
    private val programCatalog: StaticProgramCatalog by lazy { StaticProgramCatalog() }

    internal val workoutSessionCoordinator: InMemoryWorkoutSessionCoordinator by lazy {
        InMemoryWorkoutSessionCoordinator(
            catalog = programCatalog,
            fitnessResultSource = fitOsEquipmentAdapter,
        )
    }

    private val fitOsEquipmentAdapter: FitOsEquipmentAdapter by lazy {
        FitOsEquipmentAdapter(
            clientFactory = AndroidFitOsClientFactory(applicationContext),
            queryDispatcher = Dispatchers.IO,
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
        )
    }

    private val equipmentTelemetrySource: EquipmentTelemetrySource
        get() = fitOsEquipmentAdapter

    private val equipmentTelemetryViewModel: EquipmentTelemetryViewModel by viewModels {
        EquipmentTelemetryViewModelFactory(equipmentTelemetrySource)
    }

    private val programLibraryViewModel: ProgramLibraryViewModel by viewModels {
        ProgramLibraryViewModelFactory(
            listProgramLibrary = ListProgramLibrary(programCatalog),
        )
    }

    private val programSetupViewModel: ProgramSetupViewModel by viewModels {
        ProgramSetupViewModelFactory(
            getProgramDetail = GetProgramDetail(programCatalog),
            startWorkout = StartWorkout(workoutSessionCoordinator, programCatalog),
            startSurpriseWorkoutDraft = StartSurpriseWorkoutDraft(workoutSessionCoordinator),
            generateSurpriseWorkoutDraft = GenerateSurpriseWorkoutDraft(),
            startFiveKReadySessionDraft = StartFiveKReadySessionDraft(workoutSessionCoordinator),
            generateFiveKReadySessionDraft = GenerateFiveKReadySessionDraft(),
            startVerticalWorkoutDraft = StartVerticalWorkoutDraft(workoutSessionCoordinator),
            generateVerticalWorkoutDraft = GenerateVerticalWorkoutDraft(),
            startZone2WorkoutPreview = StartZone2WorkoutPreview(
                programCatalog,
                workoutSessionCoordinator,
            ),
            startCalorieTargetPreview = StartCalorieTargetPreview(
                programCatalog,
                workoutSessionCoordinator,
            ),
            capabilities = DeviceCapabilities(
                duration = DurationLimits(
                    min = DurationMinutes(10),
                    max = DurationMinutes(90),
                    step = DurationMinutes(5),
                ),
                speed = SpeedRange(SpeedTenths(20), SpeedTenths(120)),
                incline = InclineRange(InclineTenths(0), InclineTenths(150)),
            ),
            getCurrentFitnessProfile = GetCurrentFitnessProfile(fitOsEquipmentAdapter),
        )
    }

    private val liveWorkoutViewModel: LiveWorkoutViewModel by viewModels {
        LiveWorkoutViewModelFactory(
            controller = workoutSessionCoordinator,
            getProgramDetail = GetProgramDetail(programCatalog),
            evaluateZone2EquipmentHeartRate = EvaluateZone2EquipmentHeartRate(),
            evaluateCalorieTargetEquipmentSnapshot = EvaluateCalorieTargetEquipmentSnapshot(),
            createVoiceCoach = {
                if (RecordedVoicePlayer.hasBundledPack(applicationContext)) {
                    AnnounceVoiceCues(
                        scripts = StaticCoachScriptCatalog(),
                        player = RecordedVoicePlayer.create(applicationContext),
                        clips = StaticCoachClipCatalog(),
                    )
                } else {
                    AnnounceVoiceCues(StaticCoachScriptCatalog(), OfflineVoicePlayer.create(applicationContext))
                }
            },
            equipmentController = fitOsEquipmentAdapter,
            getCurrentFitnessProfile = GetCurrentFitnessProfile(fitOsEquipmentAdapter),
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            ProvideConsoleDisplayScale {
                MaterialTheme {
                    val setupState = programSetupViewModel.state.collectAsStateWithLifecycle().value
                    val equipmentState = equipmentTelemetryViewModel.state.collectAsStateWithLifecycle().value
                    val keepScreenOn = setupState is ProgramSetupUiState.Started
                    DisposableEffect(keepScreenOn) {
                        if (keepScreenOn) {
                            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        } else {
                            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        }
                        onDispose {
                            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        }
                    }
                    when (setupState) {
                        ProgramSetupUiState.Library -> ProgramLibraryRoute(
                            viewModel = programLibraryViewModel,
                            onOpenProgram = { programId ->
                                programSetupViewModel.onAction(ProgramSetupAction.OpenProgram(programId))
                            },
                            onExit = { finish() },
                        )
                        is ProgramSetupUiState.Started -> LiveWorkoutRoute(
                            viewModel = liveWorkoutViewModel,
                            onBackToPrograms = {
                                programSetupViewModel.onAction(ProgramSetupAction.Back)
                            },
                            onOpenNextProgram = { nextProgramId ->
                                programSetupViewModel.onAction(ProgramSetupAction.OpenProgram(nextProgramId))
                            },
                            equipmentState = equipmentState,
                        )

                        else -> ProgramSetupRoute(
                            viewModel = programSetupViewModel,
                            onShowLibrary = {
                                programSetupViewModel.onAction(ProgramSetupAction.Back)
                            },
                            equipmentState = equipmentState,
                        )
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        equipmentTelemetryViewModel.onStart()
    }

    override fun onStop() {
        equipmentTelemetryViewModel.onStop()
        super.onStop()
    }
}
