package com.echelon.console.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal enum class ConsoleButtonStyle(val fill: Color, val border: Color, val text: Color) {
    PRIMARY(ActionFill, ActionBorder, Sky),
    SECONDARY(CarbonHigh, ControlRule, PrimaryText),
    DANGER(RedFill, RedBorder, Red),
}

@Composable
internal fun ConsoleButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: ConsoleButtonStyle = ConsoleButtonStyle.SECONDARY,
    sound: ConsoleSoundKind = ConsoleSoundKind.TAP,
) {
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .background(style.fill, ControlShape)
            .border(1.dp, style.border, ControlShape)
            .consoleClickable(sound = sound, onClick = onClick)
            .semantics {
                role = Role.Button
                contentDescription = label
            }
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = style.text,
            fontSize = 16.sp,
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
            .heightIn(min = 48.dp)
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
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
    }
}
