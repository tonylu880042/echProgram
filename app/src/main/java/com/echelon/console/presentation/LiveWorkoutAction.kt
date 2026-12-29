package com.echelon.console.presentation

import com.echelon.console.domain.InclineTenths
import com.echelon.console.domain.PostWorkoutFeeling
import com.echelon.console.domain.SpeedTenths

sealed interface LiveWorkoutAction {
    data object PauseResume : LiveWorkoutAction

    data object SkipSegment : LiveWorkoutAction

    data object End : LiveWorkoutAction

    data object ToggleVoice : LiveWorkoutAction

    data class SetTargetSpeed(val speed: SpeedTenths) : LiveWorkoutAction

    data class SetTargetIncline(val incline: InclineTenths) : LiveWorkoutAction

    data class AdjustSpeed(val deltaTenths: Int) : LiveWorkoutAction

    data class AdjustIncline(val deltaTenths: Int) : LiveWorkoutAction

    data class SelectPostWorkoutFeeling(val feeling: PostWorkoutFeeling) : LiveWorkoutAction
}
