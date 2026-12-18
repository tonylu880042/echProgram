package com.echelon.console.application.usecase

import com.echelon.console.domain.InclineTenths
import com.echelon.console.domain.SpeedTenths
import com.echelon.console.domain.WorkoutSessionState

interface WorkoutSessionController {
    fun currentState(): WorkoutSessionState?

    fun advance(elapsedSeconds: Int): WorkoutSessionCommandResult

    fun pause(): WorkoutSessionCommandResult

    fun resume(): WorkoutSessionCommandResult

    fun applyManualOverride(
        speed: SpeedTenths,
        incline: InclineTenths,
    ): WorkoutSessionCommandResult = WorkoutSessionCommandResult.Failed(
        WorkoutSessionCommandFailure.NoSession,
    )

    fun skipSegment(): WorkoutSessionCommandResult

    fun stop(): WorkoutSessionCommandResult
}
