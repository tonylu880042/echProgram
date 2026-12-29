package com.echelon.console.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echelon.console.domain.FiveKReadySegmentRole
import com.echelon.console.domain.FiveKReadySessionDraft
import com.echelon.console.domain.InclineTenths
import com.echelon.console.domain.SpeedTenths
import java.util.Locale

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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(text = state.detail.promise, color = PrimaryText, fontSize = 16.sp)
            FiveKDisclosure()
            FiveKBaselineInput(
                text = state.baselinePaceText,
                onTextChange = { onAction(ProgramSetupAction.SetFiveKReadyBaselinePace(it)) },
            )
            FiveKDurationCard(state = state, onAction = onAction)
            FiveKCapCard(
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            FiveKPreviewBanner()
            Text(
                text = "SINGLE WORKOUT · DOES NOT GUARANTEE 5K COMPLETION",
                color = Amber,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
            )
            FiveKPreviewMetadataCard(state.draft)
            if (state.draft.metadata.wasClamped) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = CardShape,
                    border = androidx.compose.foundation.BorderStroke(1.dp, AmberBorder),
                    colors = CardDefaults.cardColors(containerColor = AmberWell),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "TARGETS ADJUSTED TO YOUR LIMITS",
                            color = Amber,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        state.draft.metadata.clampSummary?.let { summary ->
                            val names = (summary.speedSegmentNames + summary.inclineSegmentNames)
                                .distinct()
                            Text(
                                text = "AFFECTED BLOCKS: ${names.joinToString()}",
                                color = MutedText,
                                fontSize = 12.sp,
                            )
                        }
                    }
                }
            }
            FiveKProfileCard(state.draft)
            state.errorMessage?.let { message ->
                Text(text = message, color = Red, fontSize = 14.sp)
            }
            ConsoleButton(
                label = "Back to Settings",
                onClick = onBack,
                modifier = Modifier.fillMaxWidth(),
                style = ConsoleButtonStyle.SECONDARY,
            )
            ConsoleButton(
                label = "Accept 5K Plan",
                onClick = { onAction(ProgramSetupAction.AcceptFiveKReadyPlan) },
                modifier = Modifier.fillMaxWidth(),
                style = ConsoleButtonStyle.PRIMARY,
            )
        }
    }
}

@Composable
private fun FiveKDisclosure() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = CardShape,
        border = androidx.compose.foundation.BorderStroke(1.dp, AmberBorder),
        colors = CardDefaults.cardColors(containerColor = AmberWell),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "SINGLE WORKOUT",
                color = Amber,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(text = "DOES NOT USE YOUR WORKOUT HISTORY", color = MutedText, fontSize = 12.sp)
            Text(text = "DOES NOT GUARANTEE 5K COMPLETION", color = MutedText, fontSize = 12.sp)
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
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = "Enter your usual run pace in MPH.",
            color = MutedText,
            fontSize = 12.sp,
        )
        BasicTextField(
            value = text,
            onValueChange = onTextChange,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .background(CarbonHigh, ControlShape)
                .border(1.dp, ControlRule, ControlShape)
                .padding(horizontal = 12.dp, vertical = 12.dp)
                .semantics {
                    contentDescription = "RUN PACE (MPH)"
                },
            textStyle = TextStyle(
                color = PrimaryText,
                fontSize = 16.sp,
            ),
            singleLine = true,
            decorationBox = { innerTextField ->
                if (text.isEmpty()) {
                    Text(text = "MPH, for example 4.0", color = MutedText, fontSize = 14.sp)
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
private fun FiveKCapCard(
    userMaxSpeed: SpeedTenths,
    machineMaxSpeed: SpeedTenths,
    userMaxIncline: InclineTenths,
    machineMaxIncline: InclineTenths,
) {
    val effectiveSpeed = SpeedTenths(minOf(userMaxSpeed.value, machineMaxSpeed.value))
    val effectiveIncline = InclineTenths(minOf(userMaxIncline.value, machineMaxIncline.value))
    ConsoleSetupCard(label = "SPEED AND INCLINE LIMITS") {
        ConsoleSetupReadoutRow("YOUR LIMIT", "${userMaxSpeed.fiveKSpeed()} MPH / ${userMaxIncline.fiveKIncline()}%")
        ConsoleSetupReadoutRow("TREADMILL LIMIT", "${machineMaxSpeed.fiveKSpeed()} MPH / ${machineMaxIncline.fiveKIncline()}%")
        ConsoleSetupReadoutRow(
            "LIMIT USED",
            "${effectiveSpeed.fiveKSpeed()} MPH / ${effectiveIncline.fiveKIncline()}%",
        )
    }
}

@Composable
private fun FiveKPreviewMetadataCard(draft: FiveKReadySessionDraft) {
    ConsoleSetupCard(label = "PLAN SUMMARY") {
        ConsoleSetupReadoutRow("MODE", "SINGLE SESSION")
        ConsoleSetupReadoutRow("CONTROL", "AUTO WHEN CONNECTED")
        Text(
            text = "YOUR RUN PACE: ${draft.metadata.baselinePace.speed.fiveKSpeed()} MPH",
            color = PrimaryText,
            fontSize = 12.sp,
        )
        ConsoleSetupReadoutRow("DURATION", "${draft.metadata.durationMinutes} MIN")
        ConsoleSetupReadoutRow(
            "LIMIT USED",
            "${draft.effectiveSpeedCap.fiveKSpeed()} MPH / ${draft.effectiveInclineCap.fiveKIncline()}%",
        )
        ConsoleSetupReadoutRow("RUN MINUTES", "${draft.runWalkSummary.runMinutes} MIN")
        ConsoleSetupReadoutRow("WALK MINUTES", "${draft.runWalkSummary.walkMinutes} MIN")
        Text(
            text = "AUTO ADJUSTS WHEN CONNECTED",
            color = Amber,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun FiveKProfileCard(draft: FiveKReadySessionDraft) {
    ConsoleSetupCard(label = "SESSION PROFILE · ${draft.segments.size} SEGMENTS") {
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
                Column(modifier = Modifier.weight(1.4f)) {
                    Text(
                        text = segment.role.displayName(),
                        color = Sky,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(text = segment.summary.name, color = PrimaryText, fontSize = 12.sp)
                    if (segment.role == FiveKReadySegmentRole.RUN) {
                        val ordinal = segment.runOrdinal
                        val total = segment.totalRuns
                        if (ordinal != null && total != null) {
                            Text(
                                text = "RUN $ordinal OF $total",
                                color = Amber,
                                fontSize = 11.sp,
                            )
                        }
                    }
                }
                Text(
                    text = "${segment.summary.duration.value} MIN",
                    modifier = Modifier.weight(0.7f),
                    color = MutedText,
                    fontSize = 11.sp,
                )
                Text(
                    text = "${segment.summary.speed.fiveKSpeed()} MPH / ${segment.summary.incline.fiveKIncline()}%",
                    modifier = Modifier.weight(1.2f),
                    color = PrimaryText,
                    fontSize = 11.sp,
                )
            }
        }
    }
}

@Composable
private fun FiveKPreviewBanner() {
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

private fun FiveKReadySegmentRole.displayName(): String = name.replace('_', ' ')

private fun SpeedTenths.fiveKSpeed(): String = String.format(Locale.US, "%.1f", value / 10f)

private fun InclineTenths.fiveKIncline(): String = String.format(Locale.US, "%.1f", value / 10f)
