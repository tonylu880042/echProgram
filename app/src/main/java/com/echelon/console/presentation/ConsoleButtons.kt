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
    REGULAR(48.dp, 16.sp, 20.dp),
    MEDIUM(60.dp, 20.sp, 24.dp),
    LARGE(76.dp, 26.sp, 34.dp),
}

/** Material Symbols outlines on a 24-unit grid. */
internal enum class ConsoleIcon(private val pathData: String) {
    PLAY("M8,5v14l11,-7z"),
    CHECK("M9,16.17L4.83,12l-1.42,1.41L9,19 21,7l-1.41,-1.41z"),
    CLOSE("M19,6.41L17.59,5 12,10.59 6.41,5 5,6.41 10.59,12 5,17.59 6.41,19 12,13.41 17.59,19 19,17.59 13.41,12z"),
    TUNE("M3,17v2h6v-2H3zM3,5v2h10V5H3zM13,21v-2h8v-2h-8v-2h-2v6h2zM7,9v2H3v2h4v2h2V9H7zM21,13v-2H11v2h10zM15,9h2V7h4V5h-4V3h-2v6z"),
    REFRESH(
        "M12,4V1L8,5l4,4V6c3.31,0 6,2.69 6,6 0,1.01 -0.25,1.97 -0.7,2.8l1.46,1.46C19.54,15.03 20,13.57 20,12" +
            "c0,-4.42 -3.58,-8 -8,-8zM12,18c-3.31,0 -6,-2.69 -6,-6 0,-1.01 0.25,-1.97 0.7,-2.8L5.24,7.74" +
            "C4.46,8.97 4,10.43 4,12c0,4.42 3.58,8 8,8v3l4,-4 -4,-4v3z",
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
) {
    val shape = if (size == ConsoleButtonSize.REGULAR) ControlShape else CardShape
    Row(
        modifier = modifier
            .heightIn(min = size.minHeight)
            .background(style.fill, shape)
            .border(1.dp, style.border, shape)
            .consoleClickable(sound = sound, onClick = onClick)
            .semantics {
                role = Role.Button
                contentDescription = description
            }
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon?.let { Icon(it.image, contentDescription = null, Modifier.size(size.icon), tint = style.text) }
        Text(
            text = label,
            color = style.text,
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
            .background(if (selected) SelectedFill else CarbonHigh, ControlShape)
            .border(1.dp, if (selected) ActionBorder else ControlRule, ControlShape)
            .consoleClickable(onClick = onClick)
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
