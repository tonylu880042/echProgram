package com.echelon.console.presentation

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.echelon.console.domain.VerticalElevationSource
import com.echelon.console.domain.VerticalProgressStatus
import com.echelon.console.domain.VerticalTarget
import com.echelon.console.domain.VerticalWorkoutDraftControlStatus
import java.util.Locale

@Composable
internal fun LiveVerticalContextPanel(
    context: LiveVerticalWorkoutContext,
) {
    LiveDetailsCard("VERTICAL TARGET DETAILS") {
        Text(
            text = "TARGET ${context.target.liveLabel()}",
            color = PrimaryText,
            fontSize = 22.sp,
            lineHeight = 28.sp,
            fontWeight = FontWeight.SemiBold,
        )
        LiveDetailLine(
            "SUGGESTED MAX TIME ${context.proposedTimeLimit.minutes} MIN · SEPARATE FROM WORKOUT LENGTH",
            PrimaryText,
            FontWeight.Medium,
        )
        LiveDetailLine("FEET CLIMBED ${context.elevationSource.liveLabel()}")
        LiveDetailLine("CLIMB PROGRESS ${context.progressStatus.liveLabel()}")
        LiveDetailLine(
            "${context.controlStatus.liveLabel()} · AUTO ADJUSTS WHEN CONNECTED",
            Amber,
            FontWeight.Medium,
        )
    }
}

private fun VerticalTarget.liveLabel(): String =
    if (this == VerticalTarget.VERTICAL_MILE) {
        "5,280 FT · VERTICAL MILE"
    } else {
        "${String.format(Locale.US, "%,d", feet)} FT"
    }

private fun VerticalElevationSource.liveLabel(): String = when (this) {
    VerticalElevationSource.UNAVAILABLE -> "NOT AVAILABLE"
}

private fun VerticalProgressStatus.liveLabel(): String = when (this) {
    VerticalProgressStatus.NOT_CALCULATED -> "NOT TRACKED"
}

private fun VerticalWorkoutDraftControlStatus.liveLabel(): String = when (this) {
    VerticalWorkoutDraftControlStatus.PREVIEW_ONLY -> "GUIDED WORKOUT"
}
