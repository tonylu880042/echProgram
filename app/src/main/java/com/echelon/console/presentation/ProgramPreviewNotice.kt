package com.echelon.console.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echelon.console.domain.ProgramPreviewMode

private val PreviewNoticeColor = Color(0xFFFFC857)

@Composable
internal fun ProgramPreviewNotice(
    previewMode: ProgramPreviewMode,
    modifier: Modifier = Modifier,
) {
    if (previewMode == ProgramPreviewMode.FIXED_PROFILE_PREVIEW) {
        return
    }
    val message = previewMode.disclosureMessage()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(CarbonLow, RoundedCornerShape(4.dp))
            .border(BorderStroke(1.dp, PreviewNoticeColor), RoundedCornerShape(4.dp))
            .semantics { contentDescription = "GUIDED WORKOUT" }
            .padding(12.dp),
    ) {
        Text(
            text = "GUIDED WORKOUT",
            color = PreviewNoticeColor,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = message,
            color = MutedText,
            fontSize = 14.sp,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

internal fun ProgramPreviewMode.disclosureMessage(): String = when (this) {
    ProgramPreviewMode.FIXED_PROFILE_PREVIEW ->
        "Speed and incline follow the plan when the treadmill is connected."
    ProgramPreviewMode.BASELINE_PREVIEW ->
        "Built from the run pace you enter. It does not use your workout history."
    ProgramPreviewMode.ELEVATION_TARGET_PREVIEW ->
        "Your climb target is a goal. Feet climbed are not tracked yet."
    ProgramPreviewMode.HISTORY_ADAPTIVE_PREVIEW ->
        "This workout does not use your past results yet."
    ProgramPreviewMode.HEART_RATE_PREVIEW ->
        "Heart rate is for guidance. It does not change speed or incline."
    ProgramPreviewMode.GENERATED_PREVIEW ->
        "A new plan built from the duration and effort you choose."
    ProgramPreviewMode.CALORIE_TARGET_PREVIEW ->
        "Calories are estimates. The workout ends on time, not on calories."
}
