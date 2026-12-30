package com.echelon.console.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
        ConsoleSetupBody(intro = state.detail.promise) {
            VerticalDisclosure()
            VerticalTargetCard(state, onAction)
            ConsoleLimitsCard(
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
                size = ConsoleButtonSize.LARGE,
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
        ConsoleSetupBody(intro = state.detail.title) {
            VerticalDisclosure()
            VerticalPreviewMetadata(state.detail.title, state.draft)
            VerticalProfileCard(state.draft)
            state.errorMessage?.let { message ->
                Text(text = message, color = Red, fontSize = 14.sp)
            }
            PlanActions(
                secondaryLabel = "Back to Vertical Settings",
                onSecondary = onBack,
                primaryLabel = "Accept Vertical Plan",
                onPrimary = { onAction(ProgramSetupAction.AcceptVerticalPlan) },
            )
        }
    }
}

@Composable
private fun VerticalDisclosure() {
    ConsoleNoticeCard(
        lead = "50-MIN WORKOUT",
        strong = listOf("GUIDED WORKOUT"),
        details = listOf(
            "AUTO ADJUSTS WHEN CONNECTED",
            "FEET CLIMBED NOT AVAILABLE",
            "CLIMB PROGRESS NOT TRACKED",
            "TARGET IS A GOAL, NOT A MEASUREMENT",
        ),
    )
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
            fontSize = 34.sp,
            fontWeight = FontWeight.Bold,
        )
        SuggestedMaxTime(state.target.proposedTimeLimit.minutes)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            VerticalTargetOptions.forEach { target ->
                ConsoleChoiceButton(
                    label = target.verticalLabel().replace("VERTICAL MILE", "Vertical Mile"),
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
private fun SuggestedMaxTime(minutes: Int) {
    ConsoleCardLine("SUGGESTED MAX TIME $minutes MIN · SEPARATE FROM WORKOUT LENGTH", Amber, FontWeight.Medium)
}

@Composable
private fun VerticalPreviewMetadata(title: String, draft: VerticalWorkoutDraft) {
    PlanSummaryCard(title = title, profile = draft.segments.map { it.summary }) {
        Text(
            text = "TARGET ${draft.metadata.target.verticalLabel()}",
            color = PrimaryText,
            fontSize = 20.sp,
            fontWeight = FontWeight.Medium,
        )
        SuggestedMaxTime(draft.metadata.proposedTimeLimit.minutes)
        ConsoleSetupReadoutRow("WORKOUT TYPE", "GUIDED WORKOUT")
        ConsoleSetupReadoutRow("CONTROL", "AUTO WHEN CONNECTED")
        ConsoleSetupReadoutRow("FEET CLIMBED", "NOT AVAILABLE")
        ConsoleSetupReadoutRow("CLIMB PROGRESS", "NOT TRACKED")
        ConsoleSetupReadoutRow(
            "LIMIT USED",
            targetText(draft.metadata.effectiveSpeedCap, draft.metadata.effectiveInclineCap),
        )
        if (draft.metadata.wasClamped) {
            ConsoleCardLine("TARGETS ADJUSTED TO YOUR LIMITS", Amber, FontWeight.Medium)
            draft.metadata.clampDisclosure.forEach { disclosure ->
                ConsoleCardLine(
                    "SEGMENT ${disclosure.segmentIndex + 1} ${disclosure.role.displayLabel()} · " +
                        disclosure.dimensions.joinToString(" / ") { it.name },
                )
            }
        } else {
            ConsoleCardLine("ALL TARGETS WITHIN YOUR LIMITS")
        }
        ConsoleCardLine("TARGET IS A GOAL, NOT A MEASUREMENT", Amber, FontWeight.Medium)
    }
}

@Composable
private fun VerticalProfileCard(draft: VerticalWorkoutDraft) {
    ConsoleSetupCard(label = "PROFILE · ${draft.segments.size} SEGMENTS") {
        draft.segments.forEach { PlanSegmentRow(it.summary, role = it.role.displayLabel()) }
    }
}

private fun VerticalTarget.verticalLabel(): String = when (this) {
    VerticalTarget.FIVE_HUNDRED_FEET -> "500 FT"
    VerticalTarget.ONE_THOUSAND_FEET -> "1,000 FT"
    VerticalTarget.TWO_THOUSAND_FEET -> "2,000 FT"
    VerticalTarget.VERTICAL_MILE -> "5,280 FT · VERTICAL MILE"
}

private fun VerticalTarget.selectionDescription(): String =
    "Select vertical target ${String.format(Locale.US, "%,d", feet)} feet"

private fun VerticalProfileSegmentRole.displayLabel(): String = name.replace('_', ' ')
