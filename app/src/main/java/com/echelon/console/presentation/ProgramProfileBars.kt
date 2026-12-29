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
    val clock = rememberBarClock()
    Row(
        modifier = modifier.semantics { contentDescription = profileDescription(title, profile) },
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        profile.forEachIndexed { index, segment ->
            val level = segment.effort?.level ?: EffortLevel.EASY.level
            Box(
                modifier = Modifier
                    .weight(segment.duration.value.toFloat().coerceAtLeast(1f))
                    .fillMaxHeight(level.toFloat() / EffortLevel.entries.size)
                    .growBar(clock, index)
                    .background(
                        color = if (level >= HARD_EFFORT_LEVEL) Blue else ActionFill,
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

/** A plan peaking below this load (about 5.4 MPH at 2%) stays visibly low instead of filling the chart. */
private const val FULL_HEIGHT_LOAD = 6.5f

/**
 * Bar heights for a generated plan, which carries no effort rating: speed plus a tenth for every
 * percent of incline, against the plan's peak. It is a drawing of the targets, not an effort level.
 */
internal fun planShape(profile: List<ProgramSegmentSummary>): List<Float> {
    val loads = profile.map { it.speed.value / 10f * (1f + it.incline.value / 100f) }
    val full = maxOf(FULL_HEIGHT_LOAD, loads.maxOrNull() ?: 0f)
    return loads.map { it / full }
}

@Composable
internal fun PlanShapeBars(title: String, profile: List<ProgramSegmentSummary>, modifier: Modifier = Modifier) {
    val shape = planShape(profile)
    val clock = rememberBarClock()
    Row(
        modifier = modifier.semantics { contentDescription = "$title plan shape, ${profile.size} segments" },
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        profile.zip(shape).forEachIndexed { index, (segment, height) ->
            Box(
                modifier = Modifier
                    .weight(segment.duration.value.toFloat().coerceAtLeast(1f))
                    .fillMaxHeight(height.coerceAtLeast(0.1f))
                    .growBar(clock, index)
                    .background(if (height > 0.7f) Blue else ActionFill, RoundedCornerShape(3.dp)),
            )
        }
    }
}
