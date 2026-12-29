package com.echelon.console.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.echelon.console.application.usecase.AnnounceVoiceCues
import com.echelon.console.application.usecase.EquipmentController
import com.echelon.console.application.usecase.EvaluateCalorieTargetEquipmentSnapshot
import com.echelon.console.application.usecase.EvaluateZone2EquipmentHeartRate
import com.echelon.console.application.usecase.GetCurrentFitnessProfile
import com.echelon.console.application.usecase.GetProgramDetail
import com.echelon.console.application.usecase.WorkoutSessionController

class LiveWorkoutViewModelFactory(
    private val controller: WorkoutSessionController,
    private val tickSource: WorkoutSessionTickSource = DefaultWorkoutSessionTickSource,
    private val getProgramDetail: GetProgramDetail,
    private val evaluateZone2EquipmentHeartRate: EvaluateZone2EquipmentHeartRate =
        EvaluateZone2EquipmentHeartRate(),
    private val evaluateCalorieTargetEquipmentSnapshot: EvaluateCalorieTargetEquipmentSnapshot =
        EvaluateCalorieTargetEquipmentSnapshot(),
    /** Called once per ViewModel, so the coach and its player live as long as the ViewModel. */
    private val createVoiceCoach: () -> AnnounceVoiceCues? = { null },
    private val equipmentController: EquipmentController? = null,
    private val getCurrentFitnessProfile: GetCurrentFitnessProfile = GetCurrentFitnessProfile { null },
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(LiveWorkoutViewModel::class.java)) {
            return LiveWorkoutViewModel(
                controller = controller,
                tickSource = tickSource,
                getProgramDetail = getProgramDetail,
                evaluateZone2EquipmentHeartRate = evaluateZone2EquipmentHeartRate,
                evaluateCalorieTargetEquipmentSnapshot = evaluateCalorieTargetEquipmentSnapshot,
                announceVoiceCues = createVoiceCoach(),
                equipmentController = equipmentController,
                getCurrentFitnessProfile = getCurrentFitnessProfile,
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
