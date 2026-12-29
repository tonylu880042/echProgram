package com.echelon.console.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echelon.console.domain.InclineTenths
import com.echelon.console.domain.SpeedTenths
import com.echelon.console.domain.SurpriseWorkoutDraft
import com.echelon.console.domain.SurpriseWorkoutEffort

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
        ConsoleSetupBody(intro = state.detail.promise) {
            ConsoleNoticeCard(
                lead = "DOES NOT USE YOUR WORKOUT HISTORY",
                details = listOf("This plan uses standard settings and is not personalized to you."),
            )
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                if (maxWidth >= 900.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        SurpriseDurationCard(state, onAction, Modifier.weight(1f).fillMaxHeight())
                        SurpriseEffortCard(state, onAction, Modifier.weight(1f).fillMaxHeight())
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        SurpriseDurationCard(state, onAction)
                        SurpriseEffortCard(state, onAction)
                    }
                }
            }
            ConsoleLimitsCard(
                userMaxSpeed = state.userMaxSpeed,
                machineMaxSpeed = state.machineMaxSpeed,
                userMaxIncline = state.userMaxIncline,
                machineMaxIncline = state.machineMaxIncline,
                footer = "BASED ON STANDARD SETTINGS",
            )
            state.errorMessage?.let { message ->
                Text(text = message, color = Red, fontSize = 14.sp)
            }
            ConsoleButton(
                label = "Generate Preview",
                onClick = { onAction(ProgramSetupAction.GenerateSurprisePreview) },
                modifier = Modifier.fillMaxWidth(),
                style = ConsoleButtonStyle.PRIMARY,
                size = ConsoleButtonSize.LARGE,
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
        ConsoleSetupBody(intro = state.detail.title) {
            GuidedWorkoutBanner()
            state.errorMessage?.let { message ->
                Text(text = message, color = Red, fontSize = 14.sp)
            }
            SurpriseDraftMetadataCard(state.detail.title, state.draft)
            SurpriseProfileCard(state.draft)
            PlanActions(
                secondaryLabel = "Regenerate",
                onSecondary = { onAction(ProgramSetupAction.RegenerateSurprisePreview) },
                primaryLabel = "Accept Plan",
                onPrimary = { onAction(ProgramSetupAction.AcceptSurprisePlan) },
                secondaryIcon = ConsoleIcon.REFRESH,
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
                        label = effort.optionLabel(),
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
                        label = effort.optionLabel(),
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
private fun SurpriseDraftMetadataCard(title: String, draft: SurpriseWorkoutDraft) {
    val speeds = draft.profile.map { it.speed.value }
    val inclines = draft.profile.map { it.incline.value }
    PlanSummaryCard(title = title, profile = draft.profile) {
        ConsoleSetupReadoutRow("DURATION", "${draft.metadata.durationMinutes} MIN")
        ConsoleSetupReadoutRow("EFFORT", draft.metadata.effort.name)
        ConsoleSetupReadoutRow("TIMES REGENERATED", draft.metadata.regenerationIndex.toString())
        ConsoleSetupReadoutRow("SEGMENTS", draft.profile.size.toString())
        ConsoleSetupReadoutRow("PLAN CODE", draft.metadata.stableSeed.toString())
        ConsoleSetupReadoutRow("BASED ON", "STANDARD SETTINGS")
        ConsoleSetupReadoutRow(
            "PLAN RANGE",
            "${SpeedTenths(speeds.min()).oneDecimal()}–${SpeedTenths(speeds.max()).oneDecimal()} MPH / " +
                "${InclineTenths(inclines.min()).oneDecimal()}–${InclineTenths(inclines.max()).oneDecimal()}%",
        )
        ConsoleSetupReadoutRow(
            "LIMIT USED",
            "${targetText(draft.effectiveSpeedCap, draft.effectiveInclineCap)} MAX",
        )
        ConsoleCardLine("GRADUAL SPEED AND INCLINE CHANGES", Amber, FontWeight.Medium)
        ConsoleCardLine("Speed and incline adjust automatically when the treadmill is connected.")
    }
}

@Composable
private fun SurpriseProfileCard(draft: SurpriseWorkoutDraft) {
    ConsoleSetupCard(label = "YOUR PLAN · ${draft.profile.size} SEGMENTS") {
        draft.profile.forEach { PlanSegmentRow(it) }
    }
}
