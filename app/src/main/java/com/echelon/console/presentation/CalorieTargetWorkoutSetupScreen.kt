package com.echelon.console.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echelon.console.domain.InclineTenths
import com.echelon.console.domain.SpeedTenths
import java.util.Locale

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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(text = state.detail.promise, color = PrimaryText, fontSize = 16.sp)
            CalorieTargetDisclosure(state.representativeProfileDuration.value)
            CalorieTargetChoices(state, onAction)
            CalorieTargetProposal(state)
            CalorieTargetCapabilities(state)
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
            )
        }
    }
}

@Composable
private fun CalorieTargetDisclosure(representativeProfileDurationMinutes: Int) {
    ConsoleSetupCard(label = "HOW IT WORKS", notice = true) {
        Text(
            text = "CALORIES ARE ESTIMATES",
            color = Amber,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = "$representativeProfileDurationMinutes MIN WORKOUT",
            color = PrimaryText,
            fontSize = 12.sp,
        )
        Text(text = "CALORIES COME FROM THE TREADMILL", color = PrimaryText, fontSize = 12.sp)
        Text(text = "SHOWN AS REPORTED BY TREADMILL", color = MutedText, fontSize = 12.sp)
        Text(text = "MAY INCLUDE EARLIER CALORIES", color = MutedText, fontSize = 12.sp)
        Text(text = "WORKOUT ENDS ON TIME, NOT CALORIES", color = MutedText, fontSize = 12.sp)
        Text(text = "CALORIES SHOWN FOR REFERENCE", color = MutedText, fontSize = 12.sp)
        Text(text = "TARGET PROGRESS NOT TRACKED", color = MutedText, fontSize = 12.sp)
        Text(text = "GUIDED WORKOUT", color = MutedText, fontSize = 12.sp)
        Text(text = "AUTO ADJUSTS WHEN CONNECTED", color = MutedText, fontSize = 12.sp)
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
            Text(
                text = "SELECT A TARGET TO SEE ITS SUGGESTED MAX TIME",
                color = MutedText,
                fontSize = 12.sp,
            )
        } else {
            Text(
                text = "${selection.estimatedKcal} CAL TARGET",
                color = Amber,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "SUGGESTED MAX TIME: ${selection.proposedMaxTime.minutes} MIN",
                color = PrimaryText,
                fontSize = 12.sp,
            )
            Text(text = "SEPARATE FROM WORKOUT LENGTH", color = MutedText, fontSize = 12.sp)
            Text(text = "SUGGESTED ONLY", color = MutedText, fontSize = 12.sp)
        }
    }
}

@Composable
private fun CalorieTargetCapabilities(state: ProgramSetupUiState.CalorieTargetConfiguring) {
    val effectiveSpeed = SpeedTenths(minOf(state.userMaxSpeed.value, state.machineMaxSpeed.value))
    val effectiveIncline = InclineTenths(minOf(state.userMaxIncline.value, state.machineMaxIncline.value))
    ConsoleSetupCard(label = "SPEED AND INCLINE LIMITS") {
        CalorieTargetReadoutRow(
            label = "YOUR LIMIT",
            value = "${state.userMaxSpeed.displaySpeed()} MPH / ${state.userMaxIncline.displayIncline()}%",
        )
        CalorieTargetReadoutRow(
            label = "TREADMILL LIMIT",
            value = "${state.machineMaxSpeed.displaySpeed()} MPH / " +
                "${state.machineMaxIncline.displayIncline()}%",
        )
        CalorieTargetReadoutRow(
            label = "LIMIT USED",
            value = "${effectiveSpeed.displaySpeed()} MPH / ${effectiveIncline.displayIncline()}%",
        )
    }
}

@Composable
private fun CalorieTargetReadoutRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 28.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, color = MutedText, fontSize = 11.sp)
        Text(text = value, color = PrimaryText, fontSize = 12.sp)
    }
}

private fun SpeedTenths.displaySpeed(): String = "%.1f".format(Locale.US, value / 10f)

private fun InclineTenths.displayIncline(): String = "%.1f".format(Locale.US, value / 10f)
