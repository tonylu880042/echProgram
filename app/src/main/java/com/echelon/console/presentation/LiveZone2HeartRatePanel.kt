package com.echelon.console.presentation

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import com.echelon.console.domain.EquipmentType
import com.echelon.console.domain.Zone2HeartRateAdvice
import com.echelon.console.domain.Zone2HeartRateAdviceMode
import com.echelon.console.domain.Zone2HeartRateHysteresisStatus
import com.echelon.console.domain.Zone2HeartRateIntendedSource
import com.echelon.console.domain.Zone2HeartRatePreviewStatus
import com.echelon.console.domain.Zone2HeartRateStatus
import com.echelon.console.domain.Zone2HeartRateThresholdMode
import java.util.Locale

@Composable
internal fun LiveZone2HeartRatePanel(
    context: LiveZone2HeartRateContext,
) {
    LiveDetailsCard("ZONE 2 HEART RATE") {
        LiveDetailPair(
            first = "TARGET" to "${context.target.lowerBpm}–${context.target.upperBpm} BPM",
            second = "SOURCE" to context.intendedSource.liveLabel(),
        )
        LiveDetailPair(
            first = "TARGET TYPE" to "YOUR CONFIRMED TARGET",
            second = "WORKOUT TYPE" to context.previewStatus.liveLabel(),
        )
        LiveDetailPair(
            first = "COACHING" to context.adviceMode.liveLabel(),
            second = "ZONE CHECK" to context.thresholdMode.liveLabel(),
        )
        LiveDetailPair(
            first = "STATUS UPDATES" to context.hysteresisStatus.liveLabel(),
            second = "TREADMILL" to "AUTO ADJUSTS WHEN CONNECTED",
            secondValueColor = Amber,
        )
        when (val reading = context.reading) {
            is LiveZone2HeartRateReading.Evaluated -> Zone2EvaluatedReading(reading)
            is LiveZone2HeartRateReading.Unavailable -> Zone2UnavailableReading(reading)
        }
    }
}

@Composable
private fun Zone2EvaluatedReading(
    reading: LiveZone2HeartRateReading.Evaluated,
) {
    LiveDetailPair(
        first = (
            if (reading.status == Zone2HeartRateStatus.HR_SIGNAL_LOST) {
                "LAST HEART RATE"
            } else {
                "CURRENT HEART RATE"
            }
        ) to "${reading.currentBpm} BPM",
        firstValueColor = reading.status.liveColor(),
        second = "LAST UPDATED" to formatZone2SampleAge(reading.sampleAgeMillis),
    )
    LiveDetailPair(
        first = "STATUS" to reading.status.liveLabel(),
        firstValueColor = reading.status.liveColor(),
        second = "ADVICE" to reading.advice.liveLabel(),
        secondValueColor = Amber,
    )
}

@Composable
private fun Zone2UnavailableReading(
    reading: LiveZone2HeartRateReading.Unavailable,
) {
    LiveDetailLine("HEART RATE UNAVAILABLE", Amber, FontWeight.Medium)
    LiveDetailLine(formatZone2UnavailableReason(reading.reason))
}

internal fun formatZone2SampleAge(sampleAgeMillis: Long): String =
    String.format(Locale.US, "%.1f SEC AGO", sampleAgeMillis / 1000.0)

internal fun formatZone2UnavailableReason(
    reason: LiveZone2HeartRateUnavailableReason,
): String = when (reason) {
    is LiveZone2HeartRateUnavailableReason.SourceUnavailable -> reason.reason.liveLabel()

    LiveZone2HeartRateUnavailableReason.MissingEquipmentDescriptor,
    LiveZone2HeartRateUnavailableReason.MissingTelemetry,
    -> "WAITING FOR TREADMILL DATA"

    is LiveZone2HeartRateUnavailableReason.UnsupportedEquipment ->
        "NOT SUPPORTED ON THIS EQUIPMENT: ${reason.equipmentType.liveLabel()}"

    is LiveZone2HeartRateUnavailableReason.EvaluationSnapshotMismatch,
    is LiveZone2HeartRateUnavailableReason.ContextContractMismatch,
    is LiveZone2HeartRateUnavailableReason.InvalidHeartRateSample,
    is LiveZone2HeartRateUnavailableReason.EvaluatorFailure,
    -> "WAITING FOR A VALID HEART RATE READING"
}

private fun LiveZone2HeartRateSourceReason.liveLabel(): String = when (this) {
    LiveZone2HeartRateSourceReason.Connecting -> "CONNECTING TO TREADMILL"
    LiveZone2HeartRateSourceReason.Disconnected -> "TREADMILL NOT CONNECTED"
    is LiveZone2HeartRateSourceReason.ServiceUnavailable -> "TREADMILL CONNECTION UNAVAILABLE"
    is LiveZone2HeartRateSourceReason.UnsupportedApi -> "TREADMILL SOFTWARE UPDATE REQUIRED"
    is LiveZone2HeartRateSourceReason.EquipmentDisconnected -> "TREADMILL DISCONNECTED"
    LiveZone2HeartRateSourceReason.Ready -> "TREADMILL CONNECTED"
    is LiveZone2HeartRateSourceReason.Stale -> "TREADMILL DATA DELAYED"
}

private fun EquipmentType.liveLabel(): String = when (this) {
    EquipmentType.RUN -> "RUN"
    EquipmentType.BIKE -> "BIKE"
    EquipmentType.ROW -> "ROW"
    EquipmentType.STAIR_MILL -> "STAIR MILL"
    EquipmentType.UNKNOWN -> "UNKNOWN"
}

private fun Zone2HeartRateIntendedSource.liveLabel(): String = when (this) {
    Zone2HeartRateIntendedSource.FITOS_EQUIPMENT_SNAPSHOT -> "TREADMILL READING"
}

private fun Zone2HeartRatePreviewStatus.liveLabel(): String = when (this) {
    Zone2HeartRatePreviewStatus.PREVIEW_ONLY -> "GUIDED WORKOUT"
}

private fun Zone2HeartRateAdviceMode.liveLabel(): String = when (this) {
    Zone2HeartRateAdviceMode.ADVISORY_ONLY -> "GUIDANCE ONLY"
}

private fun Zone2HeartRateThresholdMode.liveLabel(): String = when (this) {
    Zone2HeartRateThresholdMode.DIRECT_THRESHOLD_PREVIEW -> "COMPARED TO YOUR RANGE"
}

private fun Zone2HeartRateHysteresisStatus.liveLabel(): String = when (this) {
    Zone2HeartRateHysteresisStatus.NO_HYSTERESIS_APPROVED -> "IMMEDIATE"
}

private fun Zone2HeartRateStatus.liveLabel(): String = when (this) {
    Zone2HeartRateStatus.TOO_LOW -> "TOO LOW"
    Zone2HeartRateStatus.IN_ZONE -> "IN ZONE"
    Zone2HeartRateStatus.TOO_HIGH -> "TOO HIGH"
    Zone2HeartRateStatus.HR_SIGNAL_LOST -> "HR SIGNAL LOST"
}

private fun Zone2HeartRateStatus.liveColor(): Color = when (this) {
    Zone2HeartRateStatus.TOO_LOW -> Amber
    Zone2HeartRateStatus.IN_ZONE -> Sky
    Zone2HeartRateStatus.TOO_HIGH -> Red
    Zone2HeartRateStatus.HR_SIGNAL_LOST -> Amber
}

private fun Zone2HeartRateAdvice.liveLabel(): String = when (this) {
    Zone2HeartRateAdvice.SUGGEST_INCLINE -> "SUGGEST INCLINE MANUALLY"
    Zone2HeartRateAdvice.HOLD -> "HOLD CURRENT EFFORT MANUALLY"
    Zone2HeartRateAdvice.SUGGEST_REDUCE_MANUAL_STOP_AVAILABLE ->
        "REDUCE EFFORT MANUALLY · MANUAL STOP AVAILABLE"

    Zone2HeartRateAdvice.NO_ADJUSTMENT_MANUAL_MODE -> "NO ADJUSTMENT · USE MANUAL MODE"
}
