package com.echelon.console.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.echelon.console.domain.EffortLevel
import com.echelon.console.domain.ProgramSegmentSummary
import com.echelon.console.domain.peakEffort

private const val HARD_EFFORT_LEVEL = 4
private val BarShape = RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp)

/** Solid effort bars: width follows segment duration, height follows effort level. */
@Composable
internal fun ProgramProfileBars(
    title: String,
    profile: List<ProgramSegmentSummary>,
    modifier: Modifier = Modifier,
) {
    if (profile.isEmpty()) return
    Row(
        modifier = modifier.semantics { contentDescription = profileDescription(title, profile) },
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        profile.forEach { segment ->
            val level = segment.effort?.level ?: EffortLevel.EASY.level
            Box(
                modifier = Modifier
                    .weight(segment.duration.value.toFloat().coerceAtLeast(1f))
                    .fillMaxHeight(level.toFloat() / EffortLevel.entries.size)
                    .background(
                        color = if (level >= HARD_EFFORT_LEVEL) Cyan else Cyan.copy(alpha = 0.62f),
                        shape = BarShape,
                    ),
            )
        }
    }
}

internal fun profileDescription(title: String, profile: List<ProgramSegmentSummary>): String {
    val peak = profile.peakEffort()?.let { ", peak effort ${it.level} of ${EffortLevel.entries.size}" }.orEmpty()
    return "$title intensity profile, ${profile.size} segments$peak"
}
