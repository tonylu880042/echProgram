package com.echelon.console.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.echelon.console.domain.CalorieCompletionAuthority
import com.echelon.console.domain.CalorieDeviceCommandStatus
import com.echelon.console.domain.CalorieEstimateStatus
import com.echelon.console.domain.CaloriePreviewStatus
import com.echelon.console.domain.CalorieProgressSemantics
import com.echelon.console.domain.CalorieSampleFreshness
import com.echelon.console.domain.CalorieSessionResetSemantics
import com.echelon.console.domain.CalorieTargetMaxTimeStatus
import com.echelon.console.domain.CalorieTargetOption
import com.echelon.console.domain.CalorieTargetSource
import com.echelon.console.domain.CalorieTelemetrySource
import com.echelon.console.domain.CalorieUnitSemantics
import com.echelon.console.domain.EquipmentType
import java.text.NumberFormat
import java.util.Locale

@Composable
internal fun LiveCalorieTargetPanel(
    context: LiveCalorieTargetContext,
) {
    LiveDetailsCard("CALORIE TARGET DETAILS") {
        LiveDetailPair(
            first = "TARGET" to context.target.target.liveLabel(),
            second = "TARGET TYPE" to context.target.source.liveLabel(),
        )
        LiveDetailPair(
            first = "WORKOUT LENGTH" to "${context.representativeProfileDuration.value} MIN",
            second = "SUGGESTED MAX TIME" to context.target.proposedMaxTime.minutes.toString() + " MIN",
        )
        LiveDetailPair(
            first = "MAX TIME NOTE" to "SEPARATE FROM WORKOUT LENGTH",
            second = "MAX TIME TYPE" to context.target.proposedMaxTime.status.liveLabel(),
            secondValueColor = Amber,
        )
        LiveDetailPair(
            first = "CALORIES" to context.estimateStatus.liveLabel(),
            second = "SOURCE" to context.source.liveLabel(),
        )
        LiveDetailPair(
            first = "VALUE" to context.unitSemantics.liveLabel(),
            second = "STARTING COUNT" to context.sessionResetSemantics.liveLabel(),
        )
        LiveDetailPair(
            first = "FINISH" to context.completionAuthority.liveLabel(),
            second = "PROGRESS" to context.progressSemantics.liveLabel(),
        )
        LiveDetailPair(
            first = "WORKOUT TYPE" to context.previewStatus.liveLabel(),
            second = "TREADMILL" to context.deviceCommandStatus.liveLabel(),
        )
        when (val reading = context.reading) {
            is LiveCalorieTargetReading.Evaluated -> CalorieEvaluatedReading(reading)
            is LiveCalorieTargetReading.Unavailable -> CalorieUnavailableReading(reading)
        }
    }
}

@Composable
private fun CalorieEvaluatedReading(
    reading: LiveCalorieTargetReading.Evaluated,
) {
    val readingLabel = when (reading.freshness) {
        CalorieSampleFreshness.FRESH -> "CURRENT CALORIES"
        CalorieSampleFreshness.STALE -> "LAST CALORIES"
    }
    LiveDetailPair(
        first = readingLabel to formatCalorieTargetDisplay(reading.displayValue),
        second = "LAST UPDATED" to formatCalorieTargetSampleAge(reading.sampleAgeMillis),
        firstValueColor = if (reading.freshness == CalorieSampleFreshness.STALE) {
            Amber
        } else {
            PrimaryText
        },
    )
    LiveDetailPair(
        first = "DATA STATUS" to reading.freshness.liveLabel(),
        second = "READING" to "TREADMILL",
        firstValueColor = if (reading.freshness == CalorieSampleFreshness.STALE) {
            Amber
        } else {
            PrimaryText
        },
    )
}

@Composable
private fun CalorieUnavailableReading(
    reading: LiveCalorieTargetReading.Unavailable,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        LiveDetailLine("CALORIES UNAVAILABLE", Amber, FontWeight.Medium)
        LiveDetailLine(formatLiveCalorieTargetUnavailableReason(reading.reason))
    }
}

internal fun formatCalorieTargetDisplay(displayValue: Double): String =
    NumberFormat.getNumberInstance(Locale.US).apply {
        isGroupingUsed = true
        minimumFractionDigits = 0
        maximumFractionDigits = 2
    }.format(displayValue)

internal fun formatCalorieTargetSampleAge(sampleAgeMillis: Long): String =
    String.format(Locale.US, "%.1f SEC AGO", sampleAgeMillis / 1000.0)

internal fun formatLiveCalorieTargetUnavailableReason(
    reason: LiveCalorieTargetUnavailableReason,
): String = when (reason) {
    is LiveCalorieTargetUnavailableReason.SourceUnavailable -> reason.reason.liveLabel()

    LiveCalorieTargetUnavailableReason.MissingEquipmentDescriptor,
    LiveCalorieTargetUnavailableReason.MissingTelemetry,
    -> "WAITING FOR TREADMILL DATA"

    is LiveCalorieTargetUnavailableReason.UnsupportedEquipment ->
        "NOT SUPPORTED ON THIS EQUIPMENT: ${reason.equipmentType.liveLabel()}"

    is LiveCalorieTargetUnavailableReason.EvaluationSnapshotMismatch,
    is LiveCalorieTargetUnavailableReason.ContextContractMismatch,
    is LiveCalorieTargetUnavailableReason.InvalidCalorieSample,
    is LiveCalorieTargetUnavailableReason.EvaluatorFailure,
    -> "WAITING FOR A VALID CALORIE READING"
}

private fun CalorieTargetOption.liveLabel(): String = "$estimatedKcal CAL EST"

private fun CalorieTargetSource.liveLabel(): String = when (this) {
    CalorieTargetSource.USER_SELECTED -> "SELECTED BY YOU"
}

private fun CalorieTargetMaxTimeStatus.liveLabel(): String = when (this) {
    CalorieTargetMaxTimeStatus.PROPOSED_NOT_CLIENT_APPROVED -> "SUGGESTED ONLY"
}

private fun CalorieEstimateStatus.liveLabel(): String = when (this) {
    CalorieEstimateStatus.ESTIMATED -> "ESTIMATED"
}

private fun CalorieTelemetrySource.liveLabel(): String = when (this) {
    CalorieTelemetrySource.FITOS_EQUIPMENT_SNAPSHOT_CALORIES ->
        "TREADMILL CALORIE READING"
}

private fun CalorieUnitSemantics.liveLabel(): String = when (this) {
    CalorieUnitSemantics.UNIT_SEMANTICS_UNCONFIRMED -> "SHOWN AS REPORTED BY TREADMILL"
}

private fun CalorieSessionResetSemantics.liveLabel(): String = when (this) {
    CalorieSessionResetSemantics.SESSION_RESET_SEMANTICS_UNCONFIRMED ->
        "MAY INCLUDE EARLIER CALORIES"
}

private fun CalorieCompletionAuthority.liveLabel(): String = when (this) {
    CalorieCompletionAuthority.COMPLETION_AUTHORITY_NOT_APPROVED ->
        "WORKOUT ENDS ON TIME, NOT CALORIES"
}

private fun CalorieProgressSemantics.liveLabel(): String = when (this) {
    CalorieProgressSemantics.DISPLAY_ONLY_NO_TARGET_PROGRESS ->
        "TARGET PROGRESS NOT TRACKED"
}

private fun CaloriePreviewStatus.liveLabel(): String = when (this) {
    CaloriePreviewStatus.PREVIEW_ONLY -> "GUIDED WORKOUT"
}

private fun CalorieDeviceCommandStatus.liveLabel(): String = when (this) {
    CalorieDeviceCommandStatus.NO_DEVICE_COMMANDS -> "AUTO ADJUSTS WHEN CONNECTED"
}

private fun CalorieSampleFreshness.liveLabel(): String = when (this) {
    CalorieSampleFreshness.FRESH -> "UP TO DATE"
    CalorieSampleFreshness.STALE -> "DELAYED"
}

private fun LiveCalorieTargetSourceReason.liveLabel(): String = when (this) {
    LiveCalorieTargetSourceReason.Connecting -> "CONNECTING TO TREADMILL"
    LiveCalorieTargetSourceReason.Disconnected -> "TREADMILL NOT CONNECTED"
    is LiveCalorieTargetSourceReason.ServiceUnavailable -> "TREADMILL CONNECTION UNAVAILABLE"
    is LiveCalorieTargetSourceReason.UnsupportedApi -> "TREADMILL SOFTWARE UPDATE REQUIRED"
    is LiveCalorieTargetSourceReason.EquipmentDisconnected -> "TREADMILL DISCONNECTED"
    LiveCalorieTargetSourceReason.Ready -> "TREADMILL CONNECTED"
    is LiveCalorieTargetSourceReason.Stale -> "TREADMILL DATA DELAYED"
}

private fun EquipmentType.liveLabel(): String = when (this) {
    EquipmentType.RUN -> "RUN"
    EquipmentType.BIKE -> "BIKE"
    EquipmentType.ROW -> "ROW"
    EquipmentType.STAIR_MILL -> "STAIR MILL"
    EquipmentType.UNKNOWN -> "UNKNOWN"
}

