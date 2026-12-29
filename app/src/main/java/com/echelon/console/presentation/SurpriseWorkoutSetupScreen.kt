package com.echelon.console.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echelon.console.domain.InclineTenths
import com.echelon.console.domain.SpeedTenths
import com.echelon.console.domain.SurpriseWorkoutDraft
import com.echelon.console.domain.SurpriseWorkoutEffort
import java.util.Locale

@Composable
internal fun SurpriseWorkoutConfiguringScreen(
    state: ProgramSetupUiState.Configuring,
    onAction: (ProgramSetupAction) -> Unit,
    onBack: () -> Unit,
) {
    ConsoleScaffold(
        onBack = onBack,
        title = "CONFIGURE SURPRISE ME",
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
            SurpriseDisclosure()
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                if (maxWidth >= 900.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        SurpriseDurationCard(state, onAction, Modifier.weight(1f))
                        SurpriseEffortCard(state, onAction, Modifier.weight(1f))
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        SurpriseDurationCard(state, onAction)
                        SurpriseEffortCard(state, onAction)
                    }
                }
            }
            SurpriseCapsCard(state)
            state.errorMessage?.let { message ->
                Text(text = message, color = Red, fontSize = 14.sp)
            }
            ConsoleButton(
                label = "Generate Preview",
                onClick = { onAction(ProgramSetupAction.GenerateSurprisePreview) },
                modifier = Modifier.fillMaxWidth(),
                style = ConsoleButtonStyle.PRIMARY,
            )
        }
    }
}

@Composable
internal fun SurpriseWorkoutDraftPreviewScreen(
    state: ProgramSetupUiState.DraftPreview,
    onAction: (ProgramSetupAction) -> Unit,
    onBack: () -> Unit,
) {
    ConsoleScaffold(
        onBack = onBack,
        title = "PLAN PREVIEW",
        subtitle = state.detail.title,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            PreviewOnlyBanner()
            state.errorMessage?.let { message ->
                Text(text = message, color = Red, fontSize = 14.sp)
            }
            SurpriseDraftMetadataCard(state.draft)
            SurpriseProfileCard(state.draft)
            ConsoleButton(
                label = "Regenerate",
                onClick = { onAction(ProgramSetupAction.RegenerateSurprisePreview) },
                modifier = Modifier.fillMaxWidth(),
                style = ConsoleButtonStyle.SECONDARY,
            )
            ConsoleButton(
                label = "Accept Plan",
                onClick = { onAction(ProgramSetupAction.AcceptSurprisePlan) },
                modifier = Modifier.fillMaxWidth(),
                style = ConsoleButtonStyle.PRIMARY,
            )
        }
    }
}

@Composable
private fun SurpriseDisclosure() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = CardShape,
        border = androidx.compose.foundation.BorderStroke(1.dp, AmberBorder),
        colors = CardDefaults.cardColors(containerColor = AmberWell),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "DOES NOT USE YOUR WORKOUT HISTORY",
                color = Amber,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "This plan uses standard settings and is not personalized to you.",
                color = MutedText,
                fontSize = 12.sp,
            )
        }
    }
}

@Composable
private fun SurpriseDurationCard(
    state: ProgramSetupUiState.Configuring,
    onAction: (ProgramSetupAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    ConsoleSetupCard(label = "DURATION", modifier = modifier) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SurpriseWorkoutDurationOptions.forEach { duration ->
                ConsoleChoiceButton(
                    label = "${duration.value} MIN",
                    selected = duration == state.duration,
                    description = "Select duration ${duration.value} minutes",
                    modifier = Modifier.weight(1f),
                    onClick = { onAction(ProgramSetupAction.SetSurpriseDuration(duration)) },
                )
            }
        }
    }
}

@Composable
private fun SurpriseEffortCard(
    state: ProgramSetupUiState.Configuring,
    onAction: (ProgramSetupAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    ConsoleSetupCard(label = "EFFORT", modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SurpriseWorkoutEffort.entries.take(2).forEach { effort ->
                    ConsoleChoiceButton(
                        label = effort.name,
                        selected = effort == state.effort,
                        description = "Select effort ${effort.name}",
                        modifier = Modifier.weight(1f),
                        onClick = { onAction(ProgramSetupAction.SetSurpriseEffort(effort)) },
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SurpriseWorkoutEffort.entries.drop(2).forEach { effort ->
                    ConsoleChoiceButton(
                        label = effort.name,
                        selected = effort == state.effort,
                        description = "Select effort ${effort.name}",
                        modifier = Modifier.weight(1f),
                        onClick = { onAction(ProgramSetupAction.SetSurpriseEffort(effort)) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SurpriseCapsCard(state: ProgramSetupUiState.Configuring) {
    val effectiveSpeed = SpeedTenths(minOf(state.userMaxSpeed.value, state.machineMaxSpeed.value))
    val effectiveIncline = InclineTenths(minOf(state.userMaxIncline.value, state.machineMaxIncline.value))
    ConsoleSetupCard(label = "SPEED AND INCLINE LIMITS") {
        CapRow("YOUR LIMIT", "${state.userMaxSpeed.asDecimal()} MPH / ${state.userMaxIncline.asDecimal()}%")
        CapRow("TREADMILL LIMIT", "${state.machineMaxSpeed.asDecimal()} MPH / ${state.machineMaxIncline.asDecimal()}%")
        CapRow("LIMIT USED", "${effectiveSpeed.asDecimal()} MPH / ${effectiveIncline.asDecimal()}%")
        Text(
            text = "BASED ON STANDARD SETTINGS",
            color = MutedText,
            fontSize = 11.sp,
        )
    }
}

@Composable
private fun SurpriseDraftMetadataCard(draft: SurpriseWorkoutDraft) {
    val profileMinSpeed = draft.profile.minOf { it.speed.value }
    val profileMaxSpeed = draft.profile.maxOf { it.speed.value }
    val profileMinIncline = draft.profile.minOf { it.incline.value }
    val profileMaxIncline = draft.profile.maxOf { it.incline.value }
    ConsoleSetupCard(label = "PLAN SUMMARY") {
        CapRow("DURATION", "${draft.metadata.durationMinutes} MIN")
        CapRow("EFFORT", draft.metadata.effort.name)
        CapRow("TIMES REGENERATED", draft.metadata.regenerationIndex.toString())
        CapRow("SEGMENTS", draft.profile.size.toString())
        CapRow("PLAN CODE", draft.metadata.stableSeed.toString())
        CapRow("BASED ON", "STANDARD SETTINGS")
        CapRow(
            "PLAN RANGE",
            "${SpeedTenths(profileMinSpeed).asDecimal()}–${SpeedTenths(profileMaxSpeed).asDecimal()} MPH / " +
                "${InclineTenths(profileMinIncline).asDecimal()}–${InclineTenths(profileMaxIncline).asDecimal()}%",
        )
        CapRow(
            "LIMIT USED",
            "${draft.effectiveSpeedCap.asDecimal()} MPH / ${draft.effectiveInclineCap.asDecimal()}% MAX",
        )
        Text(text = "GRADUAL SPEED AND INCLINE CHANGES", color = Amber, fontSize = 12.sp)
        Text(
            text = "Speed and incline adjust automatically when the treadmill is connected.",
            color = MutedText,
            fontSize = 12.sp,
        )
    }
}

@Composable
private fun SurpriseProfileCard(draft: SurpriseWorkoutDraft) {
    ConsoleSetupCard(label = "YOUR PLAN · ${draft.profile.size} SEGMENTS") {
        draft.profile.forEach { segment ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .border(1.dp, RuleColor, ControlShape)
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = segment.name,
                    modifier = Modifier.weight(1.4f),
                    color = PrimaryText,
                    fontSize = 12.sp,
                )
                Text(
                    text = "${segment.duration.value} MIN",
                    modifier = Modifier.weight(0.7f),
                    color = MutedText,
                    fontSize = 11.sp,
                )
                Text(
                    text = "${segment.speed.asDecimal()} MPH / ${segment.incline.asDecimal()}%",
                    modifier = Modifier.weight(1.2f),
                    color = Sky,
                    fontSize = 11.sp,
                )
            }
        }
    }
}

@Composable
private fun PreviewOnlyBanner() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(AmberWell, ControlShape)
            .border(1.dp, AmberBorder, ControlShape)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = "GUIDED WORKOUT", color = Amber, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.weight(1f))
        Text(text = "AUTO ADJUSTS WHEN CONNECTED", color = MutedText, fontSize = 11.sp)
    }
}

@Composable
private fun CapRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = label, color = MutedText, fontSize = 11.sp)
        Text(text = value, color = PrimaryText, fontSize = 12.sp)
    }
}

private fun SpeedTenths.asDecimal(): String = String.format(Locale.US, "%.1f", value / 10f)

private fun InclineTenths.asDecimal(): String = String.format(Locale.US, "%.1f", value / 10f)
