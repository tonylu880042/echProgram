package com.echelon.console.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echelon.console.domain.InclineTenths
import com.echelon.console.domain.SpeedTenths
import java.util.Locale

@Composable
internal fun LiveWorkoutPanel(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = CardShape,
        border = BorderStroke(1.dp, RuleColor),
        colors = CardDefaults.cardColors(containerColor = CarbonLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            content()
        }
    }
}

@Composable
internal fun LiveWorkoutMetric(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueSize: TextUnit = 18.sp,
) {
    Column(modifier = modifier) {
        ConsoleLabel(label)
        Text(
            text = value,
            color = PrimaryText,
            fontSize = valueSize,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
internal fun LiveWorkoutActionBar(
    isPaused: Boolean,
    onAction: (LiveWorkoutAction) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ConsoleButton(
            label = if (isPaused) "Resume" else "Pause",
            onClick = { onAction(LiveWorkoutAction.PauseResume) },
            modifier = Modifier.weight(1f),
        )
        ConsoleButton(
            label = "End Workout",
            onClick = { onAction(LiveWorkoutAction.End) },
            modifier = Modifier.weight(1f),
            style = ConsoleButtonStyle.DANGER,
            sound = ConsoleSoundKind.END,
        )
    }
}

internal fun formatSpeed(speed: SpeedTenths): String =
    String.format(Locale.US, "%.1f", speed.value / 10.0)

internal fun formatIncline(incline: InclineTenths): String =
    String.format(Locale.US, "%.1f", incline.value / 10.0)
