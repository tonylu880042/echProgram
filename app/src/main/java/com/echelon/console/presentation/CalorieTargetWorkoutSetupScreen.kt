package com.echelon.console.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun CalorieTargetWorkoutSetupScreen(
    state: ProgramSetupUiState.CalorieTargetConfiguring,
    onAction: (ProgramSetupAction) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ConsoleScaffold(
        onBack = onBack,
        title = "CONFIGURE CALORIE TARGET",
        subtitle = state.detail.title,
        modifier = modifier,
    ) {
        ConsoleSetupBody(intro = state.detail.promise) {
            ConsoleNoticeCard(
                label = "HOW IT WORKS",
                lead = "CALORIES ARE ESTIMATES",
                strong = listOf(
                    "${state.representativeProfileDuration.value} MIN WORKOUT",
                    "CALORIES COME FROM THE TREADMILL",
                ),
                details = listOf(
                    "SHOWN AS REPORTED BY TREADMILL",
                    "MAY INCLUDE EARLIER CALORIES",
                    "WORKOUT ENDS ON TIME, NOT CALORIES",
                    "CALORIES SHOWN FOR REFERENCE",
                    "TARGET PROGRESS NOT TRACKED",
                    "GUIDED WORKOUT",
                    "AUTO ADJUSTS WHEN CONNECTED",
                ),
            )
            CalorieTargetChoices(state, onAction)
            CalorieTargetProposal(state)
            ConsoleLimitsCard(
                userMaxSpeed = state.userMaxSpeed,
                machineMaxSpeed = state.machineMaxSpeed,
                userMaxIncline = state.userMaxIncline,
                machineMaxIncline = state.machineMaxIncline,
            )
            state.errorMessage?.let { message ->
                Text(
                    text = message,
                    color = Red,
                    fontSize = 14.sp,
                    modifier = Modifier.semantics {
                        contentDescription = "CALORIE TARGET SETUP ERROR"
                    },
                )
            }
            ConsoleButton(
                label = "Start Calorie Target",
                onClick = { onAction(ProgramSetupAction.StartCalorieTargetPreview) },
                modifier = Modifier.fillMaxWidth(),
                style = ConsoleButtonStyle.PRIMARY,
                size = ConsoleButtonSize.LARGE,
                icon = ConsoleIcon.PLAY,
            )
        }
    }
}

@Composable
private fun CalorieTargetChoices(
    state: ProgramSetupUiState.CalorieTargetConfiguring,
    onAction: (ProgramSetupAction) -> Unit,
) {
    ConsoleSetupCard(label = "SELECT TARGET") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CalorieTargetOptions.forEach { option ->
                ConsoleChoiceButton(
                    label = "${option.estimatedKcal} CAL EST",
                    description = "Select calorie target ${option.estimatedKcal} calories",
                    selected = state.selectedTarget?.target == option,
                    onClick = { onAction(ProgramSetupAction.SelectCalorieTarget(option)) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun CalorieTargetProposal(state: ProgramSetupUiState.CalorieTargetConfiguring) {
    ConsoleSetupCard(label = "YOUR TARGET") {
        val selection = state.selectedTarget
        if (selection == null) {
            ConsoleCardLine("SELECT A TARGET TO SEE ITS SUGGESTED MAX TIME")
        } else {
            Text(
                text = "${selection.estimatedKcal} CAL TARGET",
                color = Amber,
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold,
            )
            ConsoleCardLine(
                "SUGGESTED MAX TIME: ${selection.proposedMaxTime.minutes} MIN",
                PrimaryText,
                FontWeight.Medium,
            )
            ConsoleCardLine("SEPARATE FROM WORKOUT LENGTH")
            ConsoleCardLine("SUGGESTED ONLY")
        }
    }
}
