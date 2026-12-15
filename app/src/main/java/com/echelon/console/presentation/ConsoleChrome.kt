package com.echelon.console.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal val ConsoleCanvas = Color(0xFF071016)
internal val CarbonLow = Color(0xFF0C171E)
internal val CarbonHigh = Color(0xFF12232C)
internal val RuleColor = Color(0xFF253842)
internal val Cyan = Color(0xFF28A8FF)
internal val PrimaryText = Color(0xFFE5EDF2)
internal val MutedText = Color(0xFFA4B3BD)

/** Full-screen console frame. A back bar appears only on screens that have somewhere to return to. */
@Composable
internal fun ConsoleScaffold(
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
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
            onBack?.let { ConsoleBackBar(it) }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize(),
                content = content,
            )
        }
    }
}

@Composable
private fun ConsoleBackBar(onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .background(CarbonLow)
            .border(width = 1.dp, color = RuleColor),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .padding(start = 8.dp)
                .size(48.dp)
                .clickable(onClick = onBack)
                .semantics {
                    role = Role.Button
                    contentDescription = "Back"
                },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "<",
                color = PrimaryText,
                fontFamily = FontFamily.Monospace,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
