package com.echelon.console.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal enum class ConsoleButtonStyle(val fill: Color, val border: Color, val text: Color) {
    PRIMARY(ActionFill, ActionBorder, Sky),
    SECONDARY(CarbonHigh, ControlRule, PrimaryText),
    DANGER(RedFill, RedBorder, Red),
    SELECTED(SelectedFill, ActionBorder, Sky),
}

internal enum class ConsoleButtonSize(val minHeight: Dp, val text: TextUnit, val icon: Dp) {
    REGULAR(44.dp, 16.sp, 20.dp),
    POPUP(58.dp, 17.sp, 22.dp),
    MEDIUM(60.dp, 20.sp, 24.dp),
    LARGE(76.dp, 26.sp, 34.dp),
    LIVE(92.dp, 30.sp, 32.dp),
}

/** Material Symbols outlines on a 24-unit grid. */
internal enum class ConsoleIcon(private val pathData: String) {
    PLAY("M8,5v14l11,-7z"),
    CHECK("M9,16.17L4.83,12l-1.42,1.41L9,19 21,7l-1.41,-1.41z"),
    CLOSE("M19,6.41L17.59,5 12,10.59 6.41,5 5,6.41 10.59,12 5,17.59 6.41,19 12,13.41 17.59,19 19,17.59 13.41,12z"),
    PAUSE("M6,19h4V5H6v14zM14,5v14h4V5h-4z"),
    STOP("M5,3h14a2,2 0,0 1,2 2v14a2,2 0,0 1,-2 2H5a2,2 0,0 1,-2 -2V5a2,2 0,0 1,2 -2z"),
    PLUG("M16.01,7L16,3h-2v4h-4V3H8v4h-0.01C7,6.99 6,7.99 6,8.99v5.49L9.5,18v3h5v-3l3.5,-3.51v-5.5c0,-1 -1,-2 -1.99,-1.99z"),
    VOICE_ON(
        "M3,9v6h4l5,5V4L7,9H3zM16.5,12c0,-1.77 -1.02,-3.29 -2.5,-4.03v8.05c1.48,-0.73 2.5,-2.25 2.5,-4.02z" +
            "M14,3.23v2.06c2.89,0.86 5,3.54 5,6.71s-2.11,5.85 -5,6.71v2.06c4.01,-0.91 7,-4.49 7,-8.77s-2.99,-7.86 -7,-8.77z",
    ),
    VOICE_OFF("M3,9v6h4l5,5V4L7,9H3zM22,9.4L20.6,8 18.5,10.1 16.4,8 15,9.4 17.1,11.5 15,13.6 16.4,15 18.5,12.9 20.6,15 22,13.6 19.9,11.5z"),
    TUNE("M3,17v2h6v-2H3zM3,5v2h10V5H3zM13,21v-2h8v-2h-8v-2h-2v6h2zM7,9v2H3v2h4v2h2V9H7zM21,13v-2H11v2h10zM15,9h2V7h4V5h-4V3h-2v6z"),
    REFRESH(
        "M12,4V1L8,5l4,4V6c3.31,0 6,2.69 6,6 0,1.01 -0.25,1.97 -0.7,2.8l1.46,1.46C19.54,15.03 20,13.57 20,12" +
            "c0,-4.42 -3.58,-8 -8,-8zM12,18c-3.31,0 -6,-2.69 -6,-6 0,-1.01 0.25,-1.97 0.7,-2.8L5.24,7.74" +
            "C4.46,8.97 4,10.43 4,12c0,4.42 3.58,8 8,8v3l4,-4 -4,-4v3z",
    ),
    STOP_CIRCLE(
        "M12,2C6.48,2 2,6.48 2,12s4.48,10 10,10 10,-4.48 10,-10S17.52,2 12,2zM12,20c-4.42,0 -8,-3.58 -8,-8" +
            "s3.58,-8 8,-8 8,3.58 8,8 -3.58,8 -8,8zM8,8h8v8H8z",
    ),
    UNPLUGGED(
        "M18,14.49V9c0,-1 -1.01,-2.01 -2,-2V3h-2v4h-4V3H8v2.48l9.51,9.5 0.49,-0.49zM16.24,16.26L7.2,7.2l-0.01,0.01" +
            "L3.98,4 2.71,5.25l3.36,3.36C6.04,8.74 6,8.87 6,9v5.48L9.5,18v3h5v-3l0.48,-0.48L19.45,22l1.26,-1.28 -4.47,-4.46z",
    ),
    CLOUD_OFF(
        "M19.35,10.04C18.67,6.59 15.64,4 12,4c-1.48,0 -2.85,0.43 -4.01,1.17l1.46,1.46C10.21,6.23 11.08,6 12,6" +
            "c3.04,0 5.5,2.46 5.5,5.5v0.5H19c1.66,0 3,1.34 3,3 0,1.13 -0.64,2.11 -1.56,2.62l1.45,1.45" +
            "C23.16,18.16 24,16.68 24,15c0,-2.64 -2.05,-4.78 -4.65,-4.96zM3,5.27l2.75,2.74C2.56,8.15 0,10.77 0,14" +
            "c0,3.31 2.69,6 6,6h11.73l2,2L21,20.73 4.27,4 3,5.27zM7.73,10l8,8H6c-2.21,0 -4,-1.79 -4,-4s1.79,-4 4,-4h1.73z",
    ),
    ALERT(
        "M11,15h2v2h-2zM11,7h2v6h-2zM11.99,2C6.47,2 2,6.48 2,12s4.47,10 9.99,10C17.52,22 22,17.52 22,12" +
            "S17.52,2 11.99,2zM12,20c-4.42,0 -8,-3.58 -8,-8s3.58,-8 8,-8 8,3.58 8,8 -3.58,8 -8,8z",
    ),
    NO_MATCH(
        "M15.5,14h-0.79l-0.28,-0.27C15.41,12.59 16,11.11 16,9.5 16,5.91 13.09,3 9.5,3S3,5.91 3,9.5 5.91,16 9.5,16" +
            "c1.61,0 3.09,-0.59 4.23,-1.57l0.27,0.28v0.79l5,4.99L20.49,19l-4.99,-5zM9.5,14C7.01,14 5,11.99 5,9.5" +
            "S7.01,5 9.5,5 14,7.01 14,9.5 11.99,14 9.5,14zM11.27,6.79L9.5,8.56 7.73,6.79 6.79,7.73 8.56,9.5" +
            " 6.79,11.27 7.73,12.21 9.5,10.44 11.27,12.21 12.21,11.27 10.44,9.5 12.21,7.73z",
    ),
    ;

    val image: ImageVector by lazy {
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
            .addPath(addPathNodes(pathData), fill = SolidColor(Color.Black))
            .build()
    }
}

@Composable
internal fun ConsoleButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: ConsoleButtonStyle = ConsoleButtonStyle.SECONDARY,
    sound: ConsoleSoundKind = ConsoleSoundKind.TAP,
    size: ConsoleButtonSize = ConsoleButtonSize.REGULAR,
    icon: ConsoleIcon? = null,
    description: String = label,
    enabled: Boolean = true,
) {
    val textColor = if (enabled) style.text else DisabledText
    val shape = if (size <= ConsoleButtonSize.POPUP) ControlShape else CardShape
    Row(
        modifier = modifier
            .heightIn(min = size.minHeight)
            .then(if (enabled) Modifier.consoleClickable(sound = sound, onClick = onClick) else Modifier)
            .background(if (enabled) style.fill else DisabledFill, shape)
            .border(1.dp, if (enabled) style.border else DisabledRule, shape)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = description
                if (!enabled) disabled()
            }
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon?.let { Icon(it.image, contentDescription = null, Modifier.size(size.icon), tint = textColor) }
        Text(
            text = label,
            color = textColor,
            fontSize = size.text,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
    }
}

/** One option in a pick-one row. */
@Composable
internal fun ConsoleChoiceButton(
    label: String,
    selected: Boolean,
    description: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .heightIn(min = 56.dp)
            .consoleClickable(onClick = onClick)
            .background(if (selected) SelectedFill else CarbonHigh, ControlShape)
            .border(1.dp, if (selected) ActionBorder else ControlRule, ControlShape)
            .semantics {
                role = Role.Button
                contentDescription = description
                this.selected = selected
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (selected) Sky else PrimaryText,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
    }
}
