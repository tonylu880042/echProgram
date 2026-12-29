package com.echelon.console.presentation

import com.echelon.console.application.usecase.GenerateFiveKReadySessionDraft
import com.echelon.console.application.usecase.GenerateFiveKReadySessionDraftRequest
import com.echelon.console.application.usecase.StartFiveKReadySessionDraft
import com.echelon.console.application.usecase.StartFiveKReadySessionDraftResult
import com.echelon.console.domain.DeviceCapabilities
import com.echelon.console.domain.DurationMinutes
import com.echelon.console.domain.FitnessAssessmentProfile
import com.echelon.console.domain.FitnessIntensityAdvisor
import com.echelon.console.domain.FiveKReadyBaselinePace
import com.echelon.console.domain.FiveKReadyBaselineSource
import com.echelon.console.domain.FiveKReadySessionGenerationFailure
import com.echelon.console.domain.FiveKReadySessionGenerationResult
import com.echelon.console.domain.ProgramDetail
import com.echelon.console.domain.ProgramPreviewMode
import com.echelon.console.domain.SpeedTenths
import kotlinx.coroutines.CancellationException
import java.util.Locale
import kotlin.math.roundToInt

internal class FiveKReadySetupFlow(
    private val generateDraft: GenerateFiveKReadySessionDraft,
    private val startDraft: StartFiveKReadySessionDraft,
    private val capabilities: DeviceCapabilities?,
) {
    fun enter(
        detail: ProgramDetail,
        fitnessProfile: FitnessAssessmentProfile? = null,
        nowEpochMillis: Long = System.currentTimeMillis(),
    ): ProgramSetupUiState {
        val deviceCapabilities = capabilities ?: return ProgramSetupUiState.DeviceUnavailable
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
        val effectiveSpeedCap = SpeedTenths(minOf(userMaxSpeed.value, deviceCapabilities.speed.max.value))
        val suggestedBaseline = fitnessProfile?.let {
            FitnessIntensityAdvisor.suggestFiveKBaselinePace(
                profile = it,
                effectiveSpeedCap = effectiveSpeedCap,
                nowEpochMillis = nowEpochMillis,
            )
        }
        return ProgramSetupUiState.FiveKReadyConfiguring(
            detail = detail,
            duration = detail.defaultSettings.duration.takeIf {
                it in FiveKReadyDurationOptions
            } ?: fiveKReadyDefaultDuration,
            baselinePaceText = suggestedBaseline?.let {
                String.format(Locale.US, "%.1f", it.speed.value / 10.0)
            }.orEmpty(),
            baselineSource = suggestedBaseline?.source ?: FiveKReadyBaselineSource.USER_ENTERED,
            userMaxSpeed = userMaxSpeed,
            machineMaxSpeed = deviceCapabilities.speed.max,
            userMaxIncline = userMaxIncline,
            machineMaxIncline = deviceCapabilities.incline.max,
        )
    }

    fun setDuration(
        current: ProgramSetupUiState.FiveKReadyConfiguring,
        duration: DurationMinutes,
    ): ProgramSetupUiState {
        if (duration !in FiveKReadyDurationOptions) return current
        return current.copy(duration = duration, errorMessage = null, paceRejected = false)
    }

    fun setBaselinePace(
        current: ProgramSetupUiState.FiveKReadyConfiguring,
        text: String,
    ): ProgramSetupUiState = current.copy(
        baselinePaceText = text,
        baselineSource = FiveKReadyBaselineSource.USER_ENTERED,
        errorMessage = null,
        paceRejected = false,
    )

    fun generatePreview(current: ProgramSetupUiState.FiveKReadyConfiguring): ProgramSetupUiState {
        val baseline = parseFiveKBaseline(current.baselinePaceText, current.baselineSource)
        if (baseline == null) {
            return current.copy(errorMessage = FIVE_K_READY_BASELINE_INPUT_ERROR, paceRejected = true)
        }

        return when (
            val result = generateDraft(
                GenerateFiveKReadySessionDraftRequest(
                    durationMinutes = current.duration.value,
                    baselinePace = baseline,
                    userMaxSpeed = current.userMaxSpeed,
                    machineMaxSpeed = current.machineMaxSpeed,
                    userMaxIncline = current.userMaxIncline,
                    machineMaxIncline = current.machineMaxIncline,
                ),
            )
        ) {
            is FiveKReadySessionGenerationResult.Generated -> ProgramSetupUiState.FiveKReadyDraftPreview(
                detail = current.detail,
                draft = result.draft,
                baselinePaceText = current.baselinePaceText,
                baselineSource = current.baselineSource,
                userMaxSpeed = current.userMaxSpeed,
                machineMaxSpeed = current.machineMaxSpeed,
                userMaxIncline = current.userMaxIncline,
                machineMaxIncline = current.machineMaxIncline,
            )

            is FiveKReadySessionGenerationResult.Rejected -> current.copy(
                errorMessage = fiveKGenerationError(result.failure, current),
                paceRejected = result.failure.isAboutPace(),
            )
        }
    }

    fun accept(current: ProgramSetupUiState.FiveKReadyDraftPreview): ProgramSetupUiState {
        val deviceCapabilities = capabilities
        if (deviceCapabilities == null) {
            return ProgramSetupUiState.DeviceUnavailable
        }
        return try {
            when (val result = startDraft(current.draft, deviceCapabilities)) {
                is StartFiveKReadySessionDraftResult.Started -> ProgramSetupUiState.Started(
                    plan = result.plan,
                    previewMode = ProgramPreviewMode.BASELINE_PREVIEW,
                )

                is StartFiveKReadySessionDraftResult.InvalidDraft,
                is StartFiveKReadySessionDraftResult.CapabilityValidationFailed,
                is StartFiveKReadySessionDraftResult.StarterFailed,
                -> ProgramSetupUiState.Error(FIVE_K_READY_ACCEPT_ERROR)
            }
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            ProgramSetupUiState.Error(FIVE_K_READY_ACCEPT_ERROR)
        }
    }
}

private fun parseFiveKBaseline(
    text: String,
    source: FiveKReadyBaselineSource,
): FiveKReadyBaselinePace? {
    val normalized = text.trim()
    if (!fiveKReadyPacePattern.matches(normalized)) return null
    val value = normalized.toDoubleOrNull() ?: return null
    if (!value.isFinite() || value > Int.MAX_VALUE / 10.0) return null
    return FiveKReadyBaselinePace(
        speed = SpeedTenths((value * 10.0).roundToInt()),
        source = source,
    )
}

private fun FiveKReadySessionGenerationFailure.isAboutPace(): Boolean = when (this) {
    FiveKReadySessionGenerationFailure.BaselineRequired,
    is FiveKReadySessionGenerationFailure.BaselineSourceNotUserEntered,
    is FiveKReadySessionGenerationFailure.BaselineOutsideGlobalEnvelope,
    is FiveKReadySessionGenerationFailure.BaselineExceedsEffectiveSpeedCap,
    is FiveKReadySessionGenerationFailure.BaselineLeavesNoRecoveryMargin,
    -> true

    is FiveKReadySessionGenerationFailure.InvalidSpeedCap,
    is FiveKReadySessionGenerationFailure.SpeedCapsDoNotIntersect,
    is FiveKReadySessionGenerationFailure.InvalidInclineCap,
    is FiveKReadySessionGenerationFailure.InclineCapsDoNotIntersect,
    is FiveKReadySessionGenerationFailure.UnsupportedDuration,
    -> false
}

private fun paceLimitError(limit: SpeedTenths): String =
    "Enter a pace up to ${limit.oneDecimal()} MPH, the limit used for this workout."

private fun fiveKGenerationError(
    failure: FiveKReadySessionGenerationFailure,
    current: ProgramSetupUiState.FiveKReadyConfiguring,
): String = when (failure) {
    FiveKReadySessionGenerationFailure.BaselineRequired -> FIVE_K_READY_BASELINE_INPUT_ERROR
    is FiveKReadySessionGenerationFailure.BaselineSourceNotUserEntered ->
        FIVE_K_READY_BASELINE_INPUT_ERROR
    is FiveKReadySessionGenerationFailure.BaselineOutsideGlobalEnvelope ->
        if (failure.speed.value > FIVE_K_READY_MAX_PACE.value) {
            paceLimitError(SpeedTenths(minOf(FIVE_K_READY_MAX_PACE.value, current.userMaxSpeed.value, current.machineMaxSpeed.value)))
        } else {
            FIVE_K_READY_SLOW_PACE_ERROR
        }
    is FiveKReadySessionGenerationFailure.BaselineExceedsEffectiveSpeedCap ->
        paceLimitError(failure.effectiveCap)
    is FiveKReadySessionGenerationFailure.BaselineLeavesNoRecoveryMargin ->
        FIVE_K_READY_SLOW_PACE_ERROR
    is FiveKReadySessionGenerationFailure.InvalidSpeedCap,
    is FiveKReadySessionGenerationFailure.SpeedCapsDoNotIntersect,
    -> FIVE_K_READY_CAPABILITIES_ERROR
    is FiveKReadySessionGenerationFailure.InvalidInclineCap,
    is FiveKReadySessionGenerationFailure.InclineCapsDoNotIntersect,
    -> FIVE_K_READY_CAPABILITIES_ERROR
    is FiveKReadySessionGenerationFailure.UnsupportedDuration ->
        "SELECT 20, 30, 40, OR 60 MINUTES"
}

private const val FIVE_K_READY_BASELINE_INPUT_ERROR =
    "Enter your run pace in MPH, for example 4.0."
private const val FIVE_K_READY_SLOW_PACE_ERROR =
    "Enter a pace of 2.9 MPH or more, so the recovery walks can be slower."
private const val FIVE_K_READY_CAPABILITIES_ERROR =
    "THIS PLAN DOES NOT FIT YOUR SPEED AND INCLINE LIMITS"
private const val FIVE_K_READY_ACCEPT_ERROR = "Unable to start this plan"

private val FIVE_K_READY_MAX_PACE = SpeedTenths(60)
private val fiveKReadyPacePattern = Regex("""^\d+(?:\.\d)?$""")
private val fiveKReadyDefaultDuration = DurationMinutes(30)
