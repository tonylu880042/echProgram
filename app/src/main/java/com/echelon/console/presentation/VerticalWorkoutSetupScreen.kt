package com.echelon.console.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echelon.console.domain.InclineTenths
import com.echelon.console.domain.SpeedTenths
import com.echelon.console.domain.VerticalProfileSegmentRole
import com.echelon.console.domain.VerticalTarget
import com.echelon.console.domain.VerticalWorkoutDraft
import java.util.Locale

@Composable
internal fun VerticalWorkoutConfiguringScreen(
    state: ProgramSetupUiState.VerticalConfiguring,
    onAction: (ProgramSetupAction) -> Unit,
    onBack: () -> Unit,
) {
    ConsoleScaffold(
        onBack = onBack,
        title = "CONFIGURE VERTICAL",
        subtitle = state.detail.title,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(text = state.detail.promise, color = PrimaryText, fontSize = 16.sp)
            VerticalDisclosure()
            VerticalTargetCard(state, onAction)
            VerticalCapsCard(
                userMaxSpeed = state.userMaxSpeed,
                machineMaxSpeed = state.machineMaxSpeed,
                userMaxIncline = state.userMaxIncline,
                machineMaxIncline = state.machineMaxIncline,
            )
            state.errorMessage?.let { message ->
                Text(text = message, color = Red, fontSize = 14.sp)
            }
            ConsoleButton(
                label = "Generate Vertical Preview",
                onClick = { onAction(ProgramSetupAction.GenerateVerticalPreview) },
                modifier = Modifier.fillMaxWidth(),
                style = ConsoleButtonStyle.PRIMARY,
            )
        }
    }
}

@Composable
internal fun VerticalWorkoutDraftPreviewScreen(
    state: ProgramSetupUiState.VerticalDraftPreview,
    onAction: (ProgramSetupAction) -> Unit,
    onBack: () -> Unit,
) {
    ConsoleScaffold(
        onBack = onBack,
        title = "VERTICAL PLAN PREVIEW",
        subtitle = state.detail.title,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            VerticalDisclosure()
            VerticalPreviewMetadata(state.draft)
            VerticalProfileCard(state.draft)
            state.errorMessage?.let { message ->
                Text(text = message, color = Red, fontSize = 14.sp)
            }
            ConsoleButton(
                label = "Back to Vertical Settings",
                onClick = onBack,
                modifier = Modifier.fillMaxWidth(),
                style = ConsoleButtonStyle.SECONDARY,
            )
            ConsoleButton(
                label = "Accept Vertical Plan",
                onClick = { onAction(ProgramSetupAction.AcceptVerticalPlan) },
                modifier = Modifier.fillMaxWidth(),
                style = ConsoleButtonStyle.PRIMARY,
            )
        }
    }
}

@Composable
private fun VerticalDisclosure() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = CardShape,
        border = BorderStroke(1.dp, AmberBorder),
        colors = CardDefaults.cardColors(containerColor = AmberWell),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "50-MIN WORKOUT",
                color = Amber,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(text = "GUIDED WORKOUT", color = PrimaryText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(text = "AUTO ADJUSTS WHEN CONNECTED", color = MutedText, fontSize = 12.sp)
            Text(text = "FEET CLIMBED NOT AVAILABLE", color = MutedText, fontSize = 12.sp)
            Text(text = "CLIMB PROGRESS NOT TRACKED", color = MutedText, fontSize = 12.sp)
            Text(text = "TARGET IS A GOAL, NOT A MEASUREMENT", color = MutedText, fontSize = 12.sp)
        }
    }
}

@Composable
private fun VerticalTargetCard(
    state: ProgramSetupUiState.VerticalConfiguring,
    onAction: (ProgramSetupAction) -> Unit,
) {
    ConsoleSetupCard(label = "TARGET") {
        Text(
            text = state.target.verticalLabel(),
            color = Sky,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = "SUGGESTED MAX TIME ${state.target.proposedTimeLimit.minutes} MIN · SEPARATE FROM WORKOUT LENGTH",
            color = Amber,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            VerticalTargetOptions.forEach { target ->
                ConsoleChoiceButton(
                    label = target.buttonLabel(),
                    description = target.selectionDescription(),
                    selected = target == state.target,
                    modifier = Modifier.weight(1f),
                    onClick = { onAction(ProgramSetupAction.SetVerticalTarget(target)) },
                )
            }
        }
    }
}

@Composable
private fun VerticalCapsCard(
    userMaxSpeed: SpeedTenths,
    machineMaxSpeed: SpeedTenths,
    userMaxIncline: InclineTenths,
    machineMaxIncline: InclineTenths,
) {
    val effectiveSpeed = SpeedTenths(minOf(userMaxSpeed.value, machineMaxSpeed.value))
    val effectiveIncline = InclineTenths(minOf(userMaxIncline.value, machineMaxIncline.value))
    ConsoleSetupCard(label = "SPEED AND INCLINE LIMITS") {
        ConsoleSetupReadoutRow("YOUR LIMIT", "${userMaxSpeed.verticalSpeed()} MPH / ${userMaxIncline.verticalIncline()}%")
        ConsoleSetupReadoutRow("TREADMILL LIMIT", "${machineMaxSpeed.verticalSpeed()} MPH / ${machineMaxIncline.verticalIncline()}%")
        ConsoleSetupReadoutRow("LIMIT USED", "${effectiveSpeed.verticalSpeed()} MPH / ${effectiveIncline.verticalIncline()}%")
    }
}

@Composable
private fun VerticalPreviewMetadata(draft: VerticalWorkoutDraft) {
    ConsoleSetupCard(label = "PLAN SUMMARY") {
        Text(
            text = "TARGET ${draft.metadata.target.verticalLabel()}",
            color = PrimaryText,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = "SUGGESTED MAX TIME ${draft.metadata.proposedTimeLimit.minutes} MIN · SEPARATE FROM WORKOUT LENGTH",
            color = Amber,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
        )
        ConsoleSetupReadoutRow("WORKOUT TYPE", "GUIDED WORKOUT")
        ConsoleSetupReadoutRow("CONTROL", "AUTO WHEN CONNECTED")
        ConsoleSetupReadoutRow("FEET CLIMBED", "NOT AVAILABLE")
        ConsoleSetupReadoutRow("CLIMB PROGRESS", "NOT TRACKED")
        ConsoleSetupReadoutRow(
            "LIMIT USED",
            "${draft.metadata.effectiveSpeedCap.verticalSpeed()} MPH / " +
                "${draft.metadata.effectiveInclineCap.verticalIncline()}%",
        )
        if (draft.metadata.wasClamped) {
            Text(
                text = "TARGETS ADJUSTED TO YOUR LIMITS",
                color = Amber,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
            )
            draft.metadata.clampDisclosure.forEach { disclosure ->
                Text(
                    text = "SEGMENT ${disclosure.segmentIndex + 1} ${disclosure.role.displayLabel()} · " +
                        disclosure.dimensions.joinToString(" / ") { it.name },
                    color = MutedText,
                    fontSize = 11.sp,
                )
            }
        } else {
            Text(text = "ALL TARGETS WITHIN YOUR LIMITS", color = MutedText, fontSize = 12.sp)
        }
        Text(
            text = "AUTO ADJUSTS WHEN CONNECTED",
            color = Amber,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = "TARGET IS A GOAL, NOT A MEASUREMENT",
            color = Amber,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun VerticalProfileCard(draft: VerticalWorkoutDraft) {
    ConsoleSetupCard(label = "PROFILE · ${draft.segments.size} SEGMENTS") {
        draft.segments.forEach { segment ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .border(1.dp, RuleColor, ControlShape)
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1.6f)) {
                    Text(
                        text = segment.role.displayLabel(),
                        color = Sky,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(text = segment.summary.name, color = PrimaryText, fontSize = 12.sp)
                }
                Text(
                    text = "${segment.summary.duration.value} MIN",
                    modifier = Modifier.weight(0.7f),
                    color = MutedText,
                    fontSize = 11.sp,
                )
                Text(
                    text = "${segment.summary.speed.verticalSpeed()} MPH / " +
                        "${segment.summary.incline.verticalIncline()}%",
                    modifier = Modifier.weight(1.2f),
                    color = PrimaryText,
                    fontSize = 11.sp,
                )
            }
        }
    }
}

private fun VerticalTarget.buttonLabel(): String = when (this) {
    VerticalTarget.FIVE_HUNDRED_FEET -> "500 FT"
    VerticalTarget.ONE_THOUSAND_FEET -> "1,000 FT"
    VerticalTarget.TWO_THOUSAND_FEET -> "2,000 FT"
    VerticalTarget.VERTICAL_MILE -> "5,280 FT · VERTICAL MILE"
}

private fun VerticalTarget.selectionDescription(): String =
    "Select vertical target ${String.format(Locale.US, "%,d", feet)} feet"

private fun VerticalTarget.verticalLabel(): String = buttonLabel()

private fun VerticalProfileSegmentRole.displayLabel(): String = name.replace('_', ' ')

private fun SpeedTenths.verticalSpeed(): String = String.format(Locale.US, "%.1f", value / 10f)

private fun InclineTenths.verticalIncline(): String = String.format(Locale.US, "%.1f", value / 10f)
