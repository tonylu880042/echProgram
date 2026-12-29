package com.echelon.console.presentation

import com.echelon.console.application.usecase.StartZone2WorkoutPreview
import com.echelon.console.application.usecase.StartZone2WorkoutPreviewRequest
import com.echelon.console.application.usecase.StartZone2WorkoutPreviewResult
import com.echelon.console.domain.DeviceCapabilities
import com.echelon.console.domain.DurationMinutes
import com.echelon.console.domain.FitnessAssessmentProfile
import com.echelon.console.domain.FitnessIntensityAdvisor
import com.echelon.console.domain.HeartRateTargetBound
import com.echelon.console.domain.HeartRateTargetRange
import com.echelon.console.domain.HeartRateTargetRangeFailure
import com.echelon.console.domain.HeartRateTargetRangeResult
import com.echelon.console.domain.ProgramDetail
import com.echelon.console.domain.ProgramPreviewMode
import kotlinx.coroutines.CancellationException

internal class Zone2SetupFlow(
    private val startPreview: StartZone2WorkoutPreview,
    private val capabilities: DeviceCapabilities?,
) {
    fun enter(
        detail: ProgramDetail,
        fitnessProfile: FitnessAssessmentProfile? = null,
        nowEpochMillis: Long = System.currentTimeMillis(),
    ): ProgramSetupUiState {
        val deviceCapabilities = capabilities ?: return ProgramSetupUiState.DeviceUnavailable
        val suggestedTarget = fitnessProfile?.let(FitnessIntensityAdvisor::suggestZone2Target)
        val userMaxSpeed = fitnessProfile?.let {
            FitnessIntensityAdvisor.suggestUserMaxSpeed(
                defaultMaxSpeed = detail.defaultSettings.maxSpeed,
                profile = it,
                capabilities = deviceCapabilities,
                nowEpochMillis = nowEpochMillis,
            )
        } ?: detail.defaultSettings.maxSpeed
        val userMaxIncline = fitnessProfile?.let {
            FitnessIntensityAdvisor.suggestUserMaxIncline(
                defaultMaxIncline = detail.defaultSettings.maxIncline,
                profile = it,
                capabilities = deviceCapabilities,
            )
        } ?: detail.defaultSettings.maxIncline
        return ProgramSetupUiState.Zone2Configuring(
            detail = detail,
            duration = detail.defaultSettings.duration.takeIf {
                it in Zone2DurationOptions
            } ?: zone2DefaultDuration,
            lowerBpmText = suggestedTarget?.first?.toString().orEmpty(),
            upperBpmText = suggestedTarget?.second?.toString().orEmpty(),
            userMaxSpeed = userMaxSpeed,
            machineMaxSpeed = deviceCapabilities.speed.max,
            userMaxIncline = userMaxIncline,
            machineMaxIncline = deviceCapabilities.incline.max,
        )
    }

    fun setDuration(
        current: ProgramSetupUiState.Zone2Configuring,
        duration: DurationMinutes,
    ): ProgramSetupUiState {
        if (duration !in Zone2DurationOptions) return current
        return current.copy(duration = duration, errorMessage = null, invalidBounds = emptySet())
    }

    fun setLowerBpm(
        current: ProgramSetupUiState.Zone2Configuring,
        text: String,
    ): ProgramSetupUiState = current.copy(lowerBpmText = text, errorMessage = null, invalidBounds = emptySet())

    fun setUpperBpm(
        current: ProgramSetupUiState.Zone2Configuring,
        text: String,
    ): ProgramSetupUiState = current.copy(upperBpmText = text, errorMessage = null, invalidBounds = emptySet())

    fun start(current: ProgramSetupUiState.Zone2Configuring): ProgramSetupUiState {
        val deviceCapabilities = capabilities
        if (deviceCapabilities == null) {
            return ProgramSetupUiState.DeviceUnavailable
        }

        val target = when (val targetResult = current.targetRange()) {
            is HeartRateTargetRangeResult.Accepted -> targetResult.target
            is HeartRateTargetRangeResult.Rejected -> {
                return current.copy(
                    errorMessage = zone2TargetError(
                        targetResult.failure,
                        current.lowerBpmText,
                        current.upperBpmText,
                    ),
                    invalidBounds = targetResult.failure.bounds(),
                )
            }
        }

        return try {
            when (
                val result = startPreview(
                    StartZone2WorkoutPreviewRequest(
                        target = target,
                        duration = current.duration,
                        capabilities = deviceCapabilities,
                    ),
                )
            ) {
                is StartZone2WorkoutPreviewResult.Started -> ProgramSetupUiState.Started(
                    plan = result.plan,
                    previewMode = ProgramPreviewMode.HEART_RATE_PREVIEW,
                )

                is StartZone2WorkoutPreviewResult.ProgramNotFound -> current.copy(
                    errorMessage = ZONE_2_PROGRAM_UNAVAILABLE_ERROR,
                )

                is StartZone2WorkoutPreviewResult.UnsupportedDuration -> current.copy(
                    errorMessage = ZONE_2_UNSUPPORTED_DURATION_ERROR,
                )

                is StartZone2WorkoutPreviewResult.CapabilityValidationFailed -> current.copy(
                    errorMessage = ZONE_2_CAPABILITIES_ERROR,
                )

                is StartZone2WorkoutPreviewResult.StarterFailed -> current.copy(
                    errorMessage = ZONE_2_START_ERROR,
                )
            }
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            current.copy(errorMessage = ZONE_2_START_ERROR)
        }
    }
}

internal fun ProgramSetupUiState.Zone2Configuring.targetRange(): HeartRateTargetRangeResult =
    HeartRateTargetRange.createUserConfirmed(
        lowerBpm = lowerBpmText.trim().toIntOrNull(),
        upperBpm = upperBpmText.trim().toIntOrNull(),
    )

private fun HeartRateTargetRangeFailure.bounds(): Set<HeartRateTargetBound> = when (this) {
    HeartRateTargetRangeFailure.MissingLowerBound -> setOf(HeartRateTargetBound.LOWER)
    HeartRateTargetRangeFailure.MissingUpperBound -> setOf(HeartRateTargetBound.UPPER)
    is HeartRateTargetRangeFailure.NonPositiveBound -> setOf(bound)
    is HeartRateTargetRangeFailure.LowerAboveUpper -> HeartRateTargetBound.entries.toSet()
}

private fun zone2TargetError(
    failure: HeartRateTargetRangeFailure,
    lowerBpmText: String,
    upperBpmText: String,
): String = when (failure) {
    HeartRateTargetRangeFailure.MissingLowerBound ->
        if (lowerBpmText.isBlank()) "Enter the lower number." else "Enter a whole number for the lower number."

    HeartRateTargetRangeFailure.MissingUpperBound ->
        if (upperBpmText.isBlank()) "Enter the upper number." else "Enter a whole number for the upper number."

    is HeartRateTargetRangeFailure.NonPositiveBound -> when (failure.bound) {
        HeartRateTargetBound.LOWER -> "The lower number must be above 0."
        HeartRateTargetBound.UPPER -> "The upper number must be above 0."
    }

    is HeartRateTargetRangeFailure.LowerAboveUpper ->
        "The lower number must be below the upper number."
}

private const val ZONE_2_PROGRAM_UNAVAILABLE_ERROR = "ZONE 2 IS UNAVAILABLE"
private const val ZONE_2_UNSUPPORTED_DURATION_ERROR = "SELECT 20, 30, 45, OR 60 MINUTES"
private const val ZONE_2_CAPABILITIES_ERROR = "THIS PLAN DOES NOT FIT YOUR SPEED AND INCLINE LIMITS"
private const val ZONE_2_START_ERROR = "UNABLE TO START ZONE 2"

private val zone2DefaultDuration = DurationMinutes(30)
