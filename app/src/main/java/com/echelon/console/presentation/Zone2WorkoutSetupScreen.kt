package com.echelon.console.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echelon.console.domain.EquipmentConnection
import com.echelon.console.domain.EquipmentReadState
import com.echelon.console.domain.EquipmentType

@Composable
internal fun Zone2WorkoutSetupScreen(
    state: ProgramSetupUiState.Zone2Configuring,
    onAction: (ProgramSetupAction) -> Unit,
    onBack: () -> Unit,
    equipmentState: EquipmentReadState = EquipmentReadState(),
    modifier: Modifier = Modifier,
) {
    ConsoleScaffold(
        onBack = onBack,
        title = "CONFIGURE ZONE 2",
        subtitle = state.detail.title,
        modifier = modifier,
    ) {
        ConsoleSetupBody(intro = state.detail.promise) {
            ConsoleNoticeCard(
                label = "HOW IT WORKS",
                lead = "GUIDED WORKOUT",
                strong = listOf("YOUR CONFIRMED TARGET"),
                details = listOf(
                    "NOT CALCULATED FROM AGE OR MAX HEART RATE",
                    "GUIDANCE ONLY",
                    "AUTO ADJUSTS WHEN CONNECTED",
                    "You choose the target range. It is not set by the treadmill.",
                ),
            )
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                if (maxWidth >= 720.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Zone2TargetCard(state, onAction, Modifier.weight(1f).fillMaxHeight())
                        Zone2DurationCard(state, onAction, Modifier.weight(1f).fillMaxHeight())
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Zone2TargetCard(state, onAction)
                        Zone2DurationCard(state, onAction)
                    }
                }
            }
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                if (maxWidth >= 720.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Zone2SourceCard(equipmentState, Modifier.weight(1f))
                        Zone2LimitsCard(state, Modifier.weight(1f))
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Zone2SourceCard(equipmentState)
                        Zone2LimitsCard(state)
                    }
                }
            }
            state.errorMessage?.let { message ->
                Text(
                    text = message,
                    color = Red,
                    fontSize = 14.sp,
                    modifier = Modifier.semantics { contentDescription = "ZONE 2 SETUP ERROR" },
                )
            }
            ConsoleButton(
                label = "Start Zone 2",
                onClick = { onAction(ProgramSetupAction.StartZone2Preview) },
                modifier = Modifier.fillMaxWidth(),
                style = ConsoleButtonStyle.PRIMARY,
                size = ConsoleButtonSize.LARGE,
                icon = ConsoleIcon.PLAY,
            )
        }
    }
}

@Composable
private fun Zone2LimitsCard(state: ProgramSetupUiState.Zone2Configuring, modifier: Modifier = Modifier) {
    ConsoleLimitsCard(
        userMaxSpeed = state.userMaxSpeed,
        machineMaxSpeed = state.machineMaxSpeed,
        userMaxIncline = state.userMaxIncline,
        machineMaxIncline = state.machineMaxIncline,
        modifier = modifier,
    )
}

@Composable
private fun Zone2TargetCard(
    state: ProgramSetupUiState.Zone2Configuring,
    onAction: (ProgramSetupAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    ConsoleSetupCard(label = "TARGET HEART RATE", modifier = modifier) {
        Text(
            text = "ENTER YOUR TARGET RANGE",
            color = Amber,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Zone2BpmField(
                label = "LOWER TARGET BPM",
                text = state.lowerBpmText,
                onTextChange = { onAction(ProgramSetupAction.SetZone2LowerBpm(it)) },
                modifier = Modifier.weight(1f),
            )
            Zone2BpmField(
                label = "UPPER TARGET BPM",
                text = state.upperBpmText,
                onTextChange = { onAction(ProgramSetupAction.SetZone2UpperBpm(it)) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun Zone2BpmField(
    label: String,
    text: String,
    onTextChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        ConsoleLabel(label)
        BasicTextField(
            value = text,
            onValueChange = onTextChange,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .background(CarbonHigh, ControlShape)
                .border(1.dp, ControlRule, ControlShape)
                .padding(horizontal = 14.dp, vertical = 14.dp)
                .semantics { contentDescription = label },
            textStyle = TextStyle(
                color = PrimaryText,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 24.sp,
            ),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            cursorBrush = SolidColor(Sky),
            decorationBox = { innerTextField ->
                if (text.isEmpty()) {
                    Text(text = "BPM", color = MutedText, fontSize = 18.sp, lineHeight = 24.sp)
                }
                innerTextField()
            },
        )
    }
}

@Composable
private fun Zone2DurationCard(
    state: ProgramSetupUiState.Zone2Configuring,
    onAction: (ProgramSetupAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    ConsoleSetupCard(label = "SESSION DURATION", modifier = modifier) {
        Zone2DurationOptions.chunked(2).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                row.forEach { duration ->
                    ConsoleChoiceButton(
                        label = "${duration.value} MIN",
                        description = "Select Zone 2 duration ${duration.value} minutes",
                        selected = duration == state.duration,
                        modifier = Modifier.weight(1f),
                        onClick = { onAction(ProgramSetupAction.SetZone2Duration(duration)) },
                    )
                }
            }
        }
    }
}

@Composable
private fun Zone2SourceCard(
    equipmentState: EquipmentReadState,
    modifier: Modifier = Modifier,
) {
    ConsoleSetupCard(label = "HEART RATE SOURCE", modifier = modifier) {
        ConsoleSetupReadoutRow(label = "TARGET", value = "SET BY YOU")
        ConsoleSetupReadoutRow(label = "HEART RATE FROM", value = "TREADMILL READING")
        ConsoleSetupReadoutRow(label = "TREADMILL STATUS", value = equipmentState.connection.zone2Status())
        val bpm = equipmentState.telemetry
            ?.heartRateBpm
            ?.takeIf {
                equipmentState.connection == EquipmentConnection.Ready &&
                    equipmentState.equipment?.equipmentType == EquipmentType.RUN &&
                    it > 0
            }
        ConsoleSetupReadoutRow(label = "CURRENT HEART RATE", value = bpm?.let { "$it BPM" } ?: "NOT AVAILABLE")
        Text(
            text = "Heart rate readings do not change your target.",
            color = MutedText,
            fontSize = 14.sp,
        )
    }
}

private fun EquipmentConnection.zone2Status(): String = when (this) {
    EquipmentConnection.Connecting -> "CONNECTING TO TREADMILL"
    EquipmentConnection.Disconnected -> "EQUIPMENT NOT CONNECTED"
    EquipmentConnection.Ready -> "TREADMILL CONNECTED"
    is EquipmentConnection.EquipmentDisconnected -> "EQUIPMENT DISCONNECTED"
    is EquipmentConnection.ServiceUnavailable -> "EQUIPMENT UNAVAILABLE"
    is EquipmentConnection.UnsupportedApi -> "TREADMILL UPDATE REQUIRED"
    is EquipmentConnection.Stale -> "TREADMILL DATA DELAYED"
}
