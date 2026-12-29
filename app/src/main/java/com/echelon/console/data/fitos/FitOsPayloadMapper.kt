package com.echelon.console.data.fitos

import com.echelon.console.domain.EquipmentConnection
import com.echelon.console.domain.EquipmentControlState
import com.echelon.console.domain.EquipmentDescriptor
import com.echelon.console.domain.EquipmentDistance
import com.echelon.console.domain.EquipmentDistanceUnit
import com.echelon.console.domain.EquipmentInclineLevel
import com.echelon.console.domain.EquipmentInclineRange
import com.echelon.console.domain.EquipmentLimits
import com.echelon.console.domain.EquipmentSpeed
import com.echelon.console.domain.EquipmentSpeedRangeKmh
import com.echelon.console.domain.EquipmentSpeedUnit
import com.echelon.console.domain.EquipmentTelemetry
import com.echelon.console.domain.EquipmentType
import com.echelon.console.domain.FitnessAssessmentProfile
import com.echelon.console.domain.FitnessAssessmentProtocol
import com.echelon.console.domain.InclineTenths
import com.echelon.console.domain.SpeedKmh
import java.util.Locale
import kotlin.math.roundToInt

internal object FitOsPayloadMapper {
    private const val MPH_TO_KMH = 1.60934

    fun mapState(payload: FitOsStatePayload): EquipmentDescriptor = EquipmentDescriptor(
        connectionStatus = payload.connectionStatus.cleanText(),
        equipmentType = payload.equipmentType.toEquipmentType(),
        runType = payload.runType.cleanText(),
        deviceName = payload.deviceName.cleanText(),
        isMetric = payload.isMetric,
        isBindDevice = payload.isBindDevice,
        controlState = payload.controlState.toControlState(),
    )

    fun mapConnection(state: EquipmentDescriptor): EquipmentConnection {
        val status = state.connectionStatus
        return when (status?.uppercase(Locale.ROOT)) {
            "CONNECTED", "READY", "ONLINE", "BOUND", "ACTIVE" -> EquipmentConnection.Ready
            else -> EquipmentConnection.EquipmentDisconnected(status)
        }
    }

    fun mapTelemetry(
        payload: FitOsSnapshotPayload,
        state: EquipmentDescriptor,
    ): EquipmentTelemetry? {
        val timestamp = payload.elapsedRealtimeMillis.takeIf { it >= 0L } ?: return null
        val displayUnit = if (state.isMetric) {
            EquipmentSpeedUnit.KILOMETERS_PER_HOUR
        } else {
            EquipmentSpeedUnit.MILES_PER_HOUR
        }
        // FitOS v5: Row reports m/s and metres, Stairmill climb speed and floors, regardless of isMetric.
        val hasTreadmillUnits = state.equipmentType != EquipmentType.ROW && state.equipmentType != EquipmentType.STAIR_MILL
        val displaySpeed = payload.speed.parseNonNegativeDouble()?.takeIf { hasTreadmillUnits }
        val speed = displaySpeed?.let { value ->
            val kmh = if (state.isMetric) value else value * MPH_TO_KMH
            kmh.takeIf { it.isFinite() }?.let { canonicalKmh ->
                EquipmentSpeed(
                    canonicalKmh = SpeedKmh(canonicalKmh),
                    displayValue = value,
                    unit = displayUnit,
                )
            }
        }

        return EquipmentTelemetry(
            elapsedRealtimeMillis = timestamp,
            elapsedTime = payload.timeElapsed.cleanText(),
            speed = speed,
            incline = payload.incline.parseNonNegativeInt()?.let(::EquipmentInclineLevel),
            // FitOS v5: "0" means no heart rate (no source, or none for 5 s), never 0 bpm.
            heartRateBpm = payload.hr.parseNonNegativeInt()?.takeIf { it > 0 },
            distance = payload.distance.parseNonNegativeDouble()?.takeIf { hasTreadmillUnits }?.let { value ->
                EquipmentDistance(
                    displayValue = value,
                    unit = if (state.isMetric) {
                        EquipmentDistanceUnit.KILOMETERS
                    } else {
                        EquipmentDistanceUnit.MILES
                    },
                )
            },
            calories = payload.calories.parseNonNegativeDouble(),
        )
    }

    fun mapLimits(payload: FitOsLimitsPayload): EquipmentLimits? {
        val speed = validSpeedRange(payload.runSpeedMinKmh, payload.runSpeedMaxKmh)
        val incline = validInclineRange(payload.runInclineMin, payload.runInclineMax)
        return if (speed == null && incline == null) null else EquipmentLimits(speed, incline)
    }

    fun mapControlState(controlState: Int): EquipmentControlState = controlState.toControlState()

    fun mapFitnessResult(payload: FitOsFitnessResultPayload): FitnessAssessmentProfile? {
        val protocol = FitnessAssessmentProtocol.fromWireName(payload.protocol) ?: return null
        if (payload.assessedAtMs <= 0L) return null
        if (payload.fitLevel !in FitnessAssessmentProfile.MIN_FIT_LEVEL..FitnessAssessmentProfile.MAX_FIT_LEVEL) {
            return null
        }
        val vo2Max = when {
            payload.vo2Max == 0f -> null
            payload.vo2Max.isFinite() &&
                payload.vo2Max in FitnessAssessmentProfile.MIN_VO2_MAX..FitnessAssessmentProfile.MAX_VO2_MAX ->
                payload.vo2Max
            else -> return null
        }
        if (payload.hrMax !in FitnessAssessmentProfile.MIN_HR_MAX_BPM..FitnessAssessmentProfile.MAX_HR_MAX_BPM) {
            return null
        }
        if (payload.thresholdPaceSecPerKm !in
            FitnessAssessmentProfile.MIN_PACE_SEC_PER_KM..FitnessAssessmentProfile.MAX_PACE_SEC_PER_KM
        ) {
            return null
        }
        if (!payload.maxSafeInclinePct.isFinite() || payload.maxSafeInclinePct < 0f) return null
        val inclineTenths = (payload.maxSafeInclinePct * 10f).roundToInt()
        if (inclineTenths !in 0..FitnessAssessmentProfile.MAX_SAFE_INCLINE_TENTHS) return null

        return FitnessAssessmentProfile(
            protocol = protocol,
            assessedAtMillis = payload.assessedAtMs,
            fitLevel = payload.fitLevel,
            vo2Max = vo2Max,
            hrMaxBpm = payload.hrMax,
            thresholdPaceSecPerKm = payload.thresholdPaceSecPerKm,
            maxSafeInclineTenths = InclineTenths(inclineTenths),
        )
    }

    private fun validSpeedRange(min: Double?, max: Double?): EquipmentSpeedRangeKmh? {
        if (min == null || max == null || !min.isFinite() || !max.isFinite() || min < 0.0 || min > max) {
            return null
        }
        return EquipmentSpeedRangeKmh(min, max)
    }

    private fun validInclineRange(min: Int?, max: Int?): EquipmentInclineRange? {
        if (min == null || max == null || min < 0 || min > max) return null
        return EquipmentInclineRange(EquipmentInclineLevel(min), EquipmentInclineLevel(max))
    }

    private fun String?.cleanText(): String? = this?.trim()?.takeIf(String::isNotEmpty)

    private fun String?.parseNonNegativeDouble(): Double? = cleanText()
        ?.toDoubleOrNull()
        ?.takeIf { it.isFinite() && it >= 0.0 }

    private fun String?.parseNonNegativeInt(): Int? = cleanText()
        ?.toIntOrNull()
        ?.takeIf { it >= 0 }

    private fun String?.toEquipmentType(): EquipmentType = when (cleanText()?.uppercase(Locale.ROOT)) {
        "RUN", "TREADMILL" -> EquipmentType.RUN
        "BIKE" -> EquipmentType.BIKE
        "ROW" -> EquipmentType.ROW
        "STAIRMILL", "STAIR_MILL", "STAIR-MILL" -> EquipmentType.STAIR_MILL
        else -> EquipmentType.UNKNOWN
    }

    private fun Int.toControlState(): EquipmentControlState = when (this) {
        0 -> EquipmentControlState.STOPPED
        1 -> EquipmentControlState.STARTED
        2 -> EquipmentControlState.PAUSED
        else -> EquipmentControlState.UNKNOWN
    }
}
