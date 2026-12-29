package com.echelon.console.domain

import kotlin.math.roundToInt

/** Assessment protocol recorded by the console's FitOS v5 FitnessResult. */
enum class FitnessAssessmentProtocol(
    val wireName: String,
    val displayLabel: String,
) {
    GERKIN("GERKIN", "Gerkin"),
    EBBELING("EBBELING", "Ebbeling"),
    COOPER_6MIN("COOPER_6MIN", "Cooper 6-Min"),
    OTHER("OTHER", "Fitness Test"),
    ;

    companion object {
        fun fromWireName(raw: String?): FitnessAssessmentProtocol? {
            val normalized = raw?.trim()?.uppercase()?.takeIf { it.isNotEmpty() } ?: return null
            return entries.firstOrNull { it.wireName == normalized } ?: OTHER
        }
    }
}

/**
 * Validated, immutable snapshot of a member's latest treadmill fitness test.
 * Pure domain model — never holds Android/FitOS Parcelable types.
 */
data class FitnessAssessmentProfile(
    val protocol: FitnessAssessmentProtocol,
    val assessedAtMillis: Long,
    val fitLevel: Int,
    val vo2Max: Float?,
    val hrMaxBpm: Int,
    val thresholdPaceSecPerKm: Int,
    val maxSafeInclineTenths: InclineTenths,
) {
    init {
        require(assessedAtMillis > 0L) { "assessedAtMillis must be positive" }
        require(fitLevel in MIN_FIT_LEVEL..MAX_FIT_LEVEL) { "fitLevel $fitLevel must be in 1..10" }
        require(vo2Max == null || (vo2Max.isFinite() && vo2Max in MIN_VO2_MAX..MAX_VO2_MAX)) {
            "vo2Max $vo2Max must be null or in 10..90"
        }
        require(hrMaxBpm in MIN_HR_MAX_BPM..MAX_HR_MAX_BPM) {
            "hrMaxBpm $hrMaxBpm must be in 100..220"
        }
        require(thresholdPaceSecPerKm in MIN_PACE_SEC_PER_KM..MAX_PACE_SEC_PER_KM) {
            "thresholdPaceSecPerKm $thresholdPaceSecPerKm must be in 120..7200"
        }
        require(maxSafeInclineTenths.value in 0..MAX_SAFE_INCLINE_TENTHS) {
            "maxSafeInclineTenths ${maxSafeInclineTenths.value} out of range"
        }
    }

    /** Ebbeling is a walk-only assessment designed for beginners, older adults, or joint-sensitive users. */
    val isWalkOnlyProtocol: Boolean
        get() = protocol == FitnessAssessmentProtocol.EBBELING

    /** Shared five-band scale matching the assessment app (two Fit Levels per band). */
    val bandLabel: String
        get() = BAND_LABELS[(fitLevel - 1) / 2]

    /** Threshold speed derived from thresholdPaceSecPerKm, in tenths of mph. */
    val thresholdSpeedMphTenths: SpeedTenths
        get() {
            val kmh = SECONDS_PER_HOUR / thresholdPaceSecPerKm.toDouble()
            val mph = kmh / KMH_PER_MPH
            return SpeedTenths((mph * 10.0).roundToInt().coerceAtLeast(1))
        }

    val recommendedIntensity: PlanIntensity
        get() = when (fitLevel) {
            in 1..3 -> PlanIntensity.LOW
            in 4..7 -> PlanIntensity.MEDIUM
            else -> PlanIntensity.HIGH
        }

    val recommendedSurpriseEffort: SurpriseWorkoutEffort
        get() = when (fitLevel) {
            in 1..2 -> SurpriseWorkoutEffort.EASY
            in 3..5 -> SurpriseWorkoutEffort.SWEAT
            in 6..8 -> SurpriseWorkoutEffort.BURN
            else -> SurpriseWorkoutEffort.HARD
        }

    /** 60%–70% of assessed hrMax, aligned with the assessment app's hrZone2Min = 60% hrMax. */
    val recommendedZone2Range: Pair<Int, Int>
        get() {
            val lower = (hrMaxBpm * ZONE_2_LOWER_RATIO).roundToInt().coerceAtLeast(1)
            val upper = (hrMaxBpm * ZONE_2_UPPER_RATIO).roundToInt().coerceAtLeast(lower)
            return lower to upper
        }

    fun isStale(
        nowEpochMillis: Long,
        maxAgeMillis: Long = DEFAULT_STALE_AGE_MILLIS,
    ): Boolean = nowEpochMillis - assessedAtMillis > maxAgeMillis

    companion object {
        const val MIN_FIT_LEVEL = 1
        const val MAX_FIT_LEVEL = 10
        const val MIN_VO2_MAX = 10f
        const val MAX_VO2_MAX = 90f
        const val MIN_HR_MAX_BPM = 100
        const val MAX_HR_MAX_BPM = 220
        const val MIN_PACE_SEC_PER_KM = 120
        const val MAX_PACE_SEC_PER_KM = 7200
        const val MAX_SAFE_INCLINE_TENTHS = 400
        const val DEFAULT_STALE_AGE_MILLIS = 90L * 24L * 60L * 60L * 1000L

        private const val SECONDS_PER_HOUR = 3600.0
        private const val KMH_PER_MPH = 1.60934
        private const val ZONE_2_LOWER_RATIO = 0.60
        private const val ZONE_2_UPPER_RATIO = 0.70
        private val BAND_LABELS = listOf("Very Poor", "Below Avg", "Average", "Good", "Excellent")
    }
}
