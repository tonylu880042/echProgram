package com.echelon.console.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(CarbonLow, RoundedCornerShape(4.dp))
            .border(1.dp, RuleColor, RoundedCornerShape(4.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        Text(
            text = "CALORIE TARGET DETAILS",
            color = Cyan,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
        )
        CaloriePanelPair(
            first = "TARGET" to context.target.target.liveLabel(),
            second = "TARGET TYPE" to context.target.source.liveLabel(),
        )
        CaloriePanelPair(
            first = "WORKOUT LENGTH" to "${context.representativeProfileDuration.value} MIN",
            second = "SUGGESTED MAX TIME" to context.target.proposedMaxTime.minutes.toString() + " MIN",
        )
        CaloriePanelPair(
            first = "MAX TIME NOTE" to "SEPARATE FROM WORKOUT LENGTH",
            second = "MAX TIME TYPE" to context.target.proposedMaxTime.status.liveLabel(),
            secondValueColor = LiveWorkoutAmber,
        )
        CaloriePanelPair(
            first = "CALORIES" to context.estimateStatus.liveLabel(),
            second = "SOURCE" to context.source.liveLabel(),
        )
        CaloriePanelPair(
            first = "VALUE" to context.unitSemantics.liveLabel(),
            second = "STARTING COUNT" to context.sessionResetSemantics.liveLabel(),
        )
        CaloriePanelPair(
            first = "FINISH" to context.completionAuthority.liveLabel(),
            second = "PROGRESS" to context.progressSemantics.liveLabel(),
        )
        CaloriePanelPair(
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
    CaloriePanelPair(
        first = readingLabel to formatCalorieTargetDisplay(reading.displayValue),
        second = "LAST UPDATED" to formatCalorieTargetSampleAge(reading.sampleAgeMillis),
        firstValueColor = if (reading.freshness == CalorieSampleFreshness.STALE) {
            LiveWorkoutAmber
        } else {
            PrimaryText
        },
    )
    CaloriePanelPair(
        first = "DATA STATUS" to reading.freshness.liveLabel(),
        second = "READING" to "TREADMILL",
        firstValueColor = if (reading.freshness == CalorieSampleFreshness.STALE) {
            LiveWorkoutAmber
        } else {
            PrimaryText
        },
    )
}

@Composable
private fun CalorieUnavailableReading(
    reading: LiveCalorieTargetReading.Unavailable,
) {
    Text(
        text = "CALORIES UNAVAILABLE",
        color = LiveWorkoutAmber,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
    )
    Text(
        text = formatLiveCalorieTargetUnavailableReason(reading.reason),
        color = MutedText,
        fontFamily = FontFamily.Monospace,
        fontSize = 10.sp,
        modifier = Modifier.heightIn(min = 20.dp),
    )
}

@Composable
private fun CaloriePanelRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = PrimaryText,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = label, color = MutedText, fontSize = 10.sp)
        Text(text = value, color = valueColor, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
    }
}

@Composable
private fun CaloriePanelPair(
    first: Pair<String, String>,
    second: Pair<String, String>,
    firstValueColor: Color = PrimaryText,
    secondValueColor: Color = PrimaryText,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CaloriePanelRow(
            label = first.first,
            value = first.second,
            modifier = Modifier.weight(1f),
            valueColor = firstValueColor,
        )
        CaloriePanelRow(
            label = second.first,
            value = second.second,
            modifier = Modifier.weight(1f),
            valueColor = secondValueColor,
        )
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

