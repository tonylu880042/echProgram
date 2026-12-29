package com.echelon.console.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echelon.console.domain.FiveKReadySegmentRole
import com.echelon.console.domain.FiveKReadySessionDraft

@Composable
internal fun FiveKReadyConfiguringScreen(
    state: ProgramSetupUiState.FiveKReadyConfiguring,
    onAction: (ProgramSetupAction) -> Unit,
    onBack: () -> Unit,
) {
    ConsoleScaffold(
        onBack = onBack,
        title = "CONFIGURE 5K READY",
        subtitle = state.detail.title,
    ) {
        ConsoleSetupBody(intro = state.detail.promise) {
            ConsoleNoticeCard(
                lead = "SINGLE WORKOUT",
                details = listOf("DOES NOT USE YOUR WORKOUT HISTORY", "DOES NOT GUARANTEE 5K COMPLETION"),
            )
            FiveKBaselineInput(
                text = state.baselinePaceText,
                onTextChange = { onAction(ProgramSetupAction.SetFiveKReadyBaselinePace(it)) },
            )
            FiveKDurationCard(state = state, onAction = onAction)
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
                label = "Generate 5K Preview",
                onClick = { onAction(ProgramSetupAction.GenerateFiveKReadyPreview) },
                modifier = Modifier.fillMaxWidth(),
                style = ConsoleButtonStyle.PRIMARY,
                size = ConsoleButtonSize.LARGE,
            )
        }
    }
}

@Composable
internal fun FiveKReadyDraftPreviewScreen(
    state: ProgramSetupUiState.FiveKReadyDraftPreview,
    onAction: (ProgramSetupAction) -> Unit,
    onBack: () -> Unit,
) {
    ConsoleScaffold(
        onBack = onBack,
        title = "5K READY PREVIEW",
        subtitle = state.detail.title,
    ) {
        ConsoleSetupBody(intro = state.detail.title) {
            GuidedWorkoutBanner()
            Text(
                text = "SINGLE WORKOUT · DOES NOT GUARANTEE 5K COMPLETION",
                color = Amber,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
            )
            FiveKPreviewMetadataCard(state.detail.title, state.draft)
            if (state.draft.metadata.wasClamped) {
                val names = state.draft.metadata.clampSummary
                    ?.let { (it.speedSegmentNames + it.inclineSegmentNames).distinct() }
                ConsoleNoticeCard(
                    lead = "TARGETS ADJUSTED TO YOUR LIMITS",
                    details = listOfNotNull(names?.let { "AFFECTED BLOCKS: ${it.joinToString()}" }),
                )
            }
            FiveKProfileCard(state.draft)
            state.errorMessage?.let { message ->
                Text(text = message, color = Red, fontSize = 14.sp)
            }
            PlanActions(
                secondaryLabel = "Back to Settings",
                onSecondary = onBack,
                primaryLabel = "Accept 5K Plan",
                onPrimary = { onAction(ProgramSetupAction.AcceptFiveKReadyPlan) },
            )
        }
    }
}

@Composable
private fun FiveKBaselineInput(
    text: String,
    onTextChange: (String) -> Unit,
) {
    ConsoleSetupCard(label = "YOUR PACE") {
        Text(
            text = "SET YOUR RUN PACE",
            color = Amber,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
        )
        Text(
            text = "Enter your usual run pace in MPH.",
            color = SecondaryText,
            fontSize = 15.sp,
        )
        BasicTextField(
            value = text,
            onValueChange = onTextChange,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .background(CarbonHigh, ControlShape)
                .border(1.dp, ControlRule, ControlShape)
                .padding(horizontal = 14.dp, vertical = 14.dp)
                .semantics {
                    contentDescription = "RUN PACE (MPH)"
                },
            textStyle = TextStyle(
                color = PrimaryText,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 24.sp,
            ),
            singleLine = true,
            cursorBrush = SolidColor(Sky),
            decorationBox = { innerTextField ->
                if (text.isEmpty()) {
                    Text(text = "MPH, for example 4.0", color = MutedText, fontSize = 18.sp, lineHeight = 24.sp)
                }
                innerTextField()
            },
        )
    }
}

@Composable
private fun FiveKDurationCard(
    state: ProgramSetupUiState.FiveKReadyConfiguring,
    onAction: (ProgramSetupAction) -> Unit,
) {
    ConsoleSetupCard(label = "SESSION DURATION") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FiveKReadyDurationOptions.forEach { duration ->
                ConsoleChoiceButton(
                    label = "${duration.value} MIN",
                    selected = duration == state.duration,
                    description = "Select 5K duration ${duration.value} minutes",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onAction(ProgramSetupAction.SetFiveKReadyDuration(duration))
                    },
                )
            }
        }
    }
}

@Composable
private fun FiveKPreviewMetadataCard(title: String, draft: FiveKReadySessionDraft) {
    PlanSummaryCard(title = title, profile = draft.segments.map { it.summary }) {
        ConsoleSetupReadoutRow("MODE", "SINGLE SESSION")
        ConsoleSetupReadoutRow("CONTROL", "AUTO WHEN CONNECTED")
        ConsoleSetupReadoutRow("YOUR RUN PACE", "${draft.metadata.baselinePace.speed.oneDecimal()} MPH")
        ConsoleSetupReadoutRow("DURATION", "${draft.metadata.durationMinutes} MIN")
        ConsoleSetupReadoutRow("LIMIT USED", targetText(draft.effectiveSpeedCap, draft.effectiveInclineCap))
        ConsoleSetupReadoutRow("RUN MINUTES", "${draft.runWalkSummary.runMinutes} MIN")
        ConsoleSetupReadoutRow("WALK MINUTES", "${draft.runWalkSummary.walkMinutes} MIN")
        ConsoleCardLine("AUTO ADJUSTS WHEN CONNECTED", Amber, FontWeight.Medium)
    }
}

@Composable
private fun FiveKProfileCard(draft: FiveKReadySessionDraft) {
    ConsoleSetupCard(label = "SESSION PROFILE · ${draft.segments.size} SEGMENTS") {
        draft.segments.forEach { segment ->
            PlanSegmentRow(
                segment = segment.summary,
                role = segment.role.displayName(),
                note = "RUN ${segment.runOrdinal} OF ${segment.totalRuns}"
                    .takeIf { segment.runOrdinal != null && segment.totalRuns != null },
            )
        }
    }
}

private fun FiveKReadySegmentRole.displayName(): String = name.replace('_', ' ')
