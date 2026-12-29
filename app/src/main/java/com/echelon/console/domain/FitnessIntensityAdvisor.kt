package com.echelon.console.domain

import kotlin.math.roundToInt

data class FitnessSettingsSuggestion(
    val settings: PlanSettings,
    val profile: FitnessAssessmentProfile,
    val isStale: Boolean,
    val summaryLabel: String,
    val guidanceMessage: String,
)

/**
 * Pure domain policy translating a member's [FitnessAssessmentProfile] into safe
 * setup defaults and scaled workout segments.
 *
 * Key safety invariants:
 * - EBBELING (walk-only test) never auto-suggests running speeds or 5K run baselines.
 * - Assessments older than 90 days are marked stale, capped at MEDIUM intensity,
 *   and never scale targets above the catalog baseline.
 * - Warm-up and cool-down segments are never scaled upward.
 * - Every target is clamped within user/device safety envelopes.
 */
object FitnessIntensityAdvisor {
    const val EBBELING_WALK_MAX_SPEED_TENTHS = 45
    private const val MIN_SCALED_SPEED_TENTHS = 20
    private const val FIVE_K_MIN_BASELINE_SPEED_TENTHS = 29
    private const val FIVE_K_MAX_BASELINE_SPEED_TENTHS = 60
    private const val FIVE_K_FRESH_THRESHOLD_RATIO = 0.78
    private const val FIVE_K_STALE_THRESHOLD_RATIO = 0.72

    /** Level 1..10 baseline scaling factors centered at Fit Level 6 = 1.00. */
    private val LEVEL_SPEED_FACTORS = doubleArrayOf(
        0.75, 0.80, 0.85, 0.90, 0.95, 1.00, 1.05, 1.10, 1.15, 1.20,
    )

    fun suggestPlanSettings(
        detail: ProgramDetail,
        profile: FitnessAssessmentProfile,
        capabilities: DeviceCapabilities,
        nowEpochMillis: Long,
    ): FitnessSettingsSuggestion {
        val stale = profile.isStale(nowEpochMillis)
        val defaults = detail.defaultSettings
        val rawIntensity = profile.recommendedIntensity
        val intensity = if (stale && rawIntensity == PlanIntensity.HIGH) {
            PlanIntensity.MEDIUM
        } else {
            rawIntensity
        }

        val speedFactor = levelSpeedFactor(profile.fitLevel, stale)
        val suggestedMaxSpeed = if (profile.isWalkOnlyProtocol) {
            minOf(
                defaults.maxSpeed.value,
                EBBELING_WALK_MAX_SPEED_TENTHS,
                capabilities.speed.max.value,
            ).coerceAtLeast(capabilities.speed.min.value)
        } else {
            (defaults.maxSpeed.value * speedFactor)
                .roundToInt()
                .coerceIn(capabilities.speed.min.value, capabilities.speed.max.value)
        }

        val suggestedMaxIncline = minOf(
            defaults.maxIncline.value,
            profile.maxSafeInclineTenths.value,
            capabilities.incline.max.value,
        ).coerceAtLeast(capabilities.incline.min.value)

        val suggestedFocus = if (profile.isWalkOnlyProtocol && defaults.focus == PlanFocus.MORE_SPEED) {
            PlanFocus.BALANCED
        } else {
            defaults.focus
        }

        val settings = defaults.copy(
            intensity = intensity,
            focus = suggestedFocus,
            maxSpeed = SpeedTenths(suggestedMaxSpeed),
            maxIncline = InclineTenths(suggestedMaxIncline),
            adaptToYou = true,
        )

        return FitnessSettingsSuggestion(
            settings = settings,
            profile = profile,
            isStale = stale,
            summaryLabel = buildSummaryLabel(profile, stale),
            guidanceMessage = buildGuidanceMessage(profile, settings, stale),
        )
    }

    fun suggestFiveKBaselinePace(
        profile: FitnessAssessmentProfile,
        effectiveSpeedCap: SpeedTenths,
        nowEpochMillis: Long,
    ): FiveKReadyBaselinePace? {
        if (profile.isWalkOnlyProtocol) return null
        val upperBound = minOf(FIVE_K_MAX_BASELINE_SPEED_TENTHS, effectiveSpeedCap.value)
        if (upperBound < FIVE_K_MIN_BASELINE_SPEED_TENTHS) return null
        val ratio = if (profile.isStale(nowEpochMillis)) {
            FIVE_K_STALE_THRESHOLD_RATIO
        } else {
            FIVE_K_FRESH_THRESHOLD_RATIO
        }
        val suggestedTenths = (profile.thresholdSpeedMphTenths.value * ratio)
            .roundToInt()
            .coerceIn(FIVE_K_MIN_BASELINE_SPEED_TENTHS, upperBound)
        return FiveKReadyBaselinePace(
            speed = SpeedTenths(suggestedTenths),
            source = FiveKReadyBaselineSource.TEST_FLOW,
        )
    }

    fun suggestZone2Target(profile: FitnessAssessmentProfile): Pair<Int, Int> =
        profile.recommendedZone2Range

    fun suggestUserMaxSpeed(
        defaultMaxSpeed: SpeedTenths,
        profile: FitnessAssessmentProfile,
        capabilities: DeviceCapabilities,
        nowEpochMillis: Long,
    ): SpeedTenths {
        val speed = if (profile.isWalkOnlyProtocol) {
            minOf(defaultMaxSpeed.value, EBBELING_WALK_MAX_SPEED_TENTHS, capabilities.speed.max.value)
                .coerceAtLeast(capabilities.speed.min.value)
        } else {
            val factor = levelSpeedFactor(profile.fitLevel, profile.isStale(nowEpochMillis))
            (defaultMaxSpeed.value * factor)
                .roundToInt()
                .coerceIn(capabilities.speed.min.value, capabilities.speed.max.value)
        }
        return SpeedTenths(speed)
    }

    fun suggestUserMaxIncline(
        defaultMaxIncline: InclineTenths,
        profile: FitnessAssessmentProfile,
        capabilities: DeviceCapabilities,
    ): InclineTenths = InclineTenths(
        minOf(
            defaultMaxIncline.value,
            profile.maxSafeInclineTenths.value,
            capabilities.incline.max.value,
        ).coerceAtLeast(capabilities.incline.min.value),
    )

    fun projectProfileSegments(
        segments: List<ProgramSegmentSummary>,
        settings: PlanSettings,
        profile: FitnessAssessmentProfile?,
        nowEpochMillis: Long,
    ): List<ProgramSegmentSummary> {
        val effective = if (settings.adaptToYou && profile != null) {
            scaleProfileSegments(segments, settings, profile, nowEpochMillis)
        } else {
            segments
        }
        return effective.map { segment ->
            segment.copy(
                speed = SpeedTenths(minOf(segment.speed.value, settings.maxSpeed.value).coerceAtLeast(0)),
                incline = InclineTenths(minOf(segment.incline.value, settings.maxIncline.value).coerceAtLeast(0)),
            )
        }
    }

    fun scaleProfileSegments(
        segments: List<ProgramSegmentSummary>,
        settings: PlanSettings,
        profile: FitnessAssessmentProfile?,
        nowEpochMillis: Long,
    ): List<ProgramSegmentSummary> {
        if (profile == null) return segments

        val stale = profile.isStale(nowEpochMillis)
        val baseLevelFactor = levelSpeedFactor(profile.fitLevel, stale)
        val intensityFactor = when (settings.intensity) {
            PlanIntensity.LOW -> 0.92
            PlanIntensity.MEDIUM -> 1.00
            PlanIntensity.HIGH -> if (stale) 1.00 else 1.08
        }
        val focusSpeedFactor = when (settings.focus) {
            PlanFocus.MORE_INCLINE -> 0.95
            PlanFocus.BALANCED -> 1.00
            PlanFocus.MORE_SPEED -> 1.05
        }
        val focusInclineFactor = when (settings.focus) {
            PlanFocus.MORE_INCLINE -> 1.10
            PlanFocus.BALANCED -> 1.00
            PlanFocus.MORE_SPEED -> 0.90
        }

        val workingSpeedFactor = (baseLevelFactor * intensityFactor * focusSpeedFactor)
            .let { if (stale) minOf(it, 1.0) else it }
        val workingInclineFactor = (baseLevelFactor * intensityFactor * focusInclineFactor)
            .let { if (stale) minOf(it, 1.0) else it }

        return segments.map { segment ->
            val isWarmOrCool = isProtectedRecoverySegment(segment)
            val segSpeedFactor = if (isWarmOrCool) minOf(1.0, workingSpeedFactor) else workingSpeedFactor
            val segInclineFactor = if (isWarmOrCool) minOf(1.0, workingInclineFactor) else workingInclineFactor

            val minSpeed = minOf(MIN_SCALED_SPEED_TENTHS, settings.maxSpeed.value)
            val scaledSpeed = (segment.speed.value * segSpeedFactor)
                .roundToInt()
                .coerceIn(minSpeed, settings.maxSpeed.value)
            val scaledIncline = (segment.incline.value * segInclineFactor)
                .roundToInt()
                .coerceIn(0, settings.maxIncline.value)

            segment.copy(
                speed = SpeedTenths(scaledSpeed),
                incline = InclineTenths(scaledIncline),
            )
        }
    }

    private fun levelSpeedFactor(fitLevel: Int, stale: Boolean): Double {
        val raw = LEVEL_SPEED_FACTORS[(fitLevel - 1).coerceIn(0, LEVEL_SPEED_FACTORS.lastIndex)]
        return if (stale) minOf(raw, 1.0) else raw
    }

    private fun isProtectedRecoverySegment(segment: ProgramSegmentSummary): Boolean {
        if (segment.effort == EffortLevel.EASY) return true
        val upper = segment.name.uppercase()
        return upper.contains("WARM") || upper.contains("COOL")
    }

    private fun buildSummaryLabel(profile: FitnessAssessmentProfile, stale: Boolean): String = buildString {
        append(profile.protocol.displayLabel.uppercase())
        append(" · FIT LEVEL ")
        append(profile.fitLevel)
        append(" (")
        append(profile.bandLabel.uppercase())
        append(")")
        if (profile.isWalkOnlyProtocol) {
            append(" · WALK-SAFE")
        }
        if (stale) {
            append(" · >90D OLD (CONSERVATIVE)")
        }
    }

    private fun buildGuidanceMessage(
        profile: FitnessAssessmentProfile,
        settings: PlanSettings,
        stale: Boolean,
    ): String {
        val maxSpeedText = "${settings.maxSpeed.value / 10}.${settings.maxSpeed.value % 10}"
        val maxInclineText = "${settings.maxIncline.value / 10}.${settings.maxIncline.value % 10}"
        return when {
            stale ->
                "Your ${profile.protocol.displayLabel} assessment is over 90 days old — " +
                    "we applied conservative targets (up to $maxSpeedText MPH / $maxInclineText%). " +
                    "Retake the Fitness Assessment to refresh your level."

            profile.isWalkOnlyProtocol ->
                "Tailored from your Ebbeling walk test (Fit Level ${profile.fitLevel}) for joint-friendly walking " +
                    "up to $maxSpeedText MPH and $maxInclineText% incline. You can adjust anytime."

            else ->
                "Tailored from your ${profile.protocol.displayLabel} test (Fit Level ${profile.fitLevel} · ${profile.bandLabel}). " +
                    "Speed and incline are scaled to your fitness — adjust anytime."
        }
    }
}
