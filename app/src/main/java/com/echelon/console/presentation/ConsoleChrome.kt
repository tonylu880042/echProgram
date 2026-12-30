package com.echelon.console.presentation

import android.util.TypedValue
import android.widget.TextClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import java.util.Locale

// Client palette (Zeplin "HIIT", style guide page SG1). Roles are described in DESIGN.md.
internal val ConsoleCanvas = Color(0xFF0F1115)
internal val CarbonLow = Color(0xFF1A1D22)
internal val CarbonHigh = Color(0xFF21252C)
internal val RuleColor = Color(0xFF282C34)
internal val ControlRule = Color(0xFF313640)
internal val TrackFill = Color(0xFF252931)
internal val DisabledFill = Color(0xFF16191E)
internal val DisabledRule = Color(0xFF242831)
internal val PrimaryText = Color(0xFFFFFFFF)
internal val SecondaryText = Color(0xFFB5BCC8)
internal val MutedText = Color(0xFF8A929E)
internal val DisabledText = Color(0xFF565D68)

/** Blue fills chart marks and progress; Sky is the same accent for text on dark surfaces. */
internal val Blue = Color(0xFF1282F6)
internal val Sky = Color(0xFF7CB9F5)
internal val ActionFill = Color(0xFF1D4368)
internal val BarFill = Color(0xFF1E4469)
internal val ActionBorder = Color(0xFF2A6296)
internal val SelectedFill = Color(0xFF1A3A59)

internal val Green = Color(0xFF4ADE80)
internal val Amber = Color(0xFFF4C779)
internal val AmberBorder = Color(0xFF8F6524)
internal val AmberWell = Color(0xFF332613)
internal val Red = Color(0xFFE06C65)
internal val RedFill = Color(0xFF3A2224)
internal val RedBorder = Color(0xFF593135)

internal val CardShape = RoundedCornerShape(13.dp)
internal val ControlShape = RoundedCornerShape(9.dp)

internal const val CONSOLE_CLOCK_TAG = "console-clock"

/**
 * Full-screen console frame. The header appears when a screen has a [title] or somewhere to return
 * to; [status] colours the dot beside the title and [trailing] fills the right corner.
 */
@Composable
internal fun ConsoleScaffold(
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    title: String? = null,
    subtitle: String? = null,
    status: Color = Blue,
    trailing: @Composable () -> Unit = { ConsoleClock() },
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxSize(),
        color = ConsoleCanvas,
        contentColor = PrimaryText,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
        ) {
            if (title != null || onBack != null) {
                ConsoleHeader(title, subtitle, status, onBack, trailing)
            }
            Column(modifier = Modifier.weight(1f).fillMaxSize()) {
                // Equal-width digits keep changing values from shifting without a monospace face.
                ProvideTextStyle(TextStyle(letterSpacing = 0.sp, fontFeatureSettings = "tnum")) { content() }
            }
        }
    }
}

@Composable
private fun ConsoleHeader(
    title: String?,
    subtitle: String?,
    status: Color,
    onBack: (() -> Unit)?,
    trailing: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, top = 16.dp, end = 20.dp)
            .heightIn(min = 44.dp),
    ) {
        onBack?.let { ConsoleBackButton(it, Modifier.align(Alignment.CenterStart)) }
        if (title != null) {
            Column(
                // Clears the back button and clock equally, so the title stays centred on the screen.
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 72.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ConsoleStatusDot(status)
                    Text(
                        text = title,
                        color = PrimaryText,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.7.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                subtitle?.let { ConsoleLabel(it) }
            }
        }
        Box(Modifier.align(Alignment.CenterEnd)) { trailing() }
    }
}

/** Pulses while the screen is live; [MutedText] marks a paused workout and stays still. */
@Composable
internal fun ConsoleStatusDot(color: Color) {
    Box(Modifier.livePulse(active = color != MutedText).size(10.dp).background(color, CircleShape))
}

@Composable
private fun ConsoleBackButton(onBack: () -> Unit, modifier: Modifier) {
    Box(
        modifier = modifier
            .size(44.dp)
            .consoleClickable(onClick = onBack)
            .background(CarbonHigh, ControlShape)
            .border(1.dp, ControlRule, ControlShape)
            .semantics {
                role = Role.Button
                contentDescription = "Back"
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(width = 6.dp, height = 12.dp)) {
            val tip = Offset(0f, size.height / 2)
            drawLine(PrimaryText, Offset(size.width, 0f), tip, 2.dp.toPx(), StrokeCap.Round)
            drawLine(PrimaryText, tip, Offset(size.width, size.height), 2.dp.toPx(), StrokeCap.Round)
        }
    }
}

/** The platform clock follows time, time-zone and 12/24-hour changes by itself. */
@Composable
internal fun ConsoleClock() {
    // A View reads the system density, so convert with the console's scaled one.
    val textSizePx = with(LocalDensity.current) { 16.sp.toPx() }
    AndroidView(
        modifier = Modifier.testTag(CONSOLE_CLOCK_TAG),
        factory = { context ->
            TextClock(context).apply {
                format12Hour = "h:mm"
                format24Hour = "H:mm"
                setTextColor(SecondaryText.toArgb())
            }
        },
        update = { it.setTextSize(TypedValue.COMPLEX_UNIT_PX, textSizePx) },
    )
}

/** Small letter-spaced caption used above values and as a card title. */
@Composable
internal fun ConsoleLabel(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MutedText,
) {
    Text(
        text = text,
        modifier = modifier,
        color = color,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 1.1.sp,
    )
}

/** "RUN 1 OF 3" reads "Run 1 of 3"; HIIT and words with digits keep their capitals. */
internal fun String.toTitleCase(): String = Regex("[A-Za-z0-9]+").replace(this) { match ->
    val word = match.value
    when {
        word == "HIIT" || word.any(Char::isDigit) -> word
        word == "OF" -> "of"
        else -> word.lowercase(Locale.US).replaceFirstChar(Char::uppercaseChar)
    }
}
