package com.echelon.console.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echelon.console.domain.InclineTenths
import com.echelon.console.domain.ProgramSegmentSummary
import com.echelon.console.domain.SpeedTenths
import java.util.Locale

/** Scrolling body shared by the setup and preview screens, opening with a line under the header. */
@Composable
internal fun ConsoleSetupBody(intro: String, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, top = 15.dp, end = 20.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(text = intro, color = SecondaryText, fontSize = 16.sp, lineHeight = 24.sp)
        content()
    }
}

@Composable
internal fun ConsoleSetupCard(
    label: String?,
    modifier: Modifier = Modifier,
    notice: Boolean = false,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = CardShape,
        border = BorderStroke(1.dp, if (notice) AmberBorder else RuleColor),
        colors = CardDefaults.cardColors(containerColor = if (notice) AmberWell else CarbonLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            label?.let { ConsoleLabel(it, color = if (notice) SecondaryText else MutedText) }
            content()
        }
    }
}

/** Amber disclosure: one [lead] line, then [strong] facts, then quieter [details]. */
@Composable
internal fun ConsoleNoticeCard(
    lead: String,
    details: List<String>,
    strong: List<String> = emptyList(),
    label: String? = null,
) {
    ConsoleSetupCard(label = label, notice = true) {
        ConsoleCardLine(lead, Amber, FontWeight.Medium)
        strong.forEach { ConsoleCardLine(it, PrimaryText, FontWeight.Medium) }
        details.forEach { ConsoleCardLine(it, SecondaryText) }
    }
}

@Composable
internal fun ConsoleCardLine(text: String, color: Color = MutedText, weight: FontWeight = FontWeight.Normal) {
    Text(text = text, color = color, fontSize = 15.sp, lineHeight = 22.5.sp, fontWeight = weight)
}

/** One-line entry. A rejected value turns the border red and shakes the field once. */
@Composable
internal fun ConsoleEntryField(
    text: String,
    onTextChange: (String) -> Unit,
    placeholder: String,
    description: String,
    invalid: Boolean,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
) {
    BasicTextField(
        value = text,
        onValueChange = onTextChange,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .shakeWhen(invalid)
            .background(CarbonHigh, ControlShape)
            .border(if (invalid) 2.dp else 1.dp, if (invalid) Red else ControlRule, ControlShape)
            .padding(horizontal = 14.dp, vertical = 14.dp)
            .semantics { contentDescription = description },
        textStyle = TextStyle(
            color = PrimaryText,
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 24.sp,
        ),
        keyboardOptions = keyboardOptions,
        singleLine = true,
        cursorBrush = SolidColor(Sky),
        decorationBox = { innerTextField ->
            if (text.isEmpty()) {
                Text(text = placeholder, color = MutedText, fontSize = 18.sp, lineHeight = 24.sp)
            }
            innerTextField()
        },
    )
}

/** What to fix, right under the field it belongs to. */
@Composable
internal fun ConsoleEntryError(message: String) {
    Text(
        text = message,
        color = Red,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Composable
internal fun ConsoleSetupReadoutRow(label: String, value: String, valueColor: Color = PrimaryText) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 34.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ConsoleCardLine(label)
        Text(text = value, color = valueColor, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}

/** The rider's limit, the treadmill's, and the lower of the two, which the plan uses. */
@Composable
internal fun ConsoleLimitsCard(
    userMaxSpeed: SpeedTenths,
    machineMaxSpeed: SpeedTenths,
    userMaxIncline: InclineTenths,
    machineMaxIncline: InclineTenths,
    modifier: Modifier = Modifier,
    footer: String? = null,
) {
    ConsoleSetupCard(label = "SPEED AND INCLINE LIMITS", modifier = modifier) {
        Column {
            ConsoleSetupReadoutRow("YOUR LIMIT", targetText(userMaxSpeed, userMaxIncline))
            ConsoleSetupReadoutRow("TREADMILL LIMIT", targetText(machineMaxSpeed, machineMaxIncline))
            ConsoleSetupReadoutRow(
                label = "LIMIT USED",
                value = targetText(
                    SpeedTenths(minOf(userMaxSpeed.value, machineMaxSpeed.value)),
                    InclineTenths(minOf(userMaxIncline.value, machineMaxIncline.value)),
                ),
                valueColor = Sky,
            )
        }
        footer?.let { ConsoleCardLine(it) }
    }
}

@Composable
internal fun GuidedWorkoutBanner() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(AmberWell, ControlShape)
            .border(1.dp, AmberBorder, ControlShape)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ConsoleCardLine("GUIDED WORKOUT", Amber, FontWeight.Medium)
        ConsoleCardLine("AUTO ADJUSTS WHEN CONNECTED", SecondaryText)
    }
}

/** Plan facts, with the shape of the generated plan in the corner. */
@Composable
internal fun PlanSummaryCard(
    title: String,
    profile: List<ProgramSegmentSummary>,
    content: @Composable () -> Unit,
) {
    ConsoleSetupCard(label = null) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            ConsoleLabel("PLAN SUMMARY")
            PlanShapeBars(title, profile, Modifier.size(width = 230.dp, height = 40.dp))
        }
        Column { content() }
    }
}

@Composable
internal fun PlanSegmentRow(segment: ProgramSegmentSummary, role: String? = null, note: String? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 46.dp)
            .background(CarbonHigh, ControlShape)
            .border(1.dp, ControlRule, ControlShape)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            role?.let { Text(it, color = Sky, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, letterSpacing = 1.sp) }
            ConsoleCardLine(segment.name, PrimaryText, FontWeight.Medium)
            note?.let { Text(it, color = Amber, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium) }
        }
        Text(
            text = "${segment.duration.value} MIN",
            modifier = Modifier.weight(0.5f),
            color = SecondaryText,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
        )
        Text(
            text = targetText(segment.speed, segment.incline),
            modifier = Modifier.weight(0.5f),
            color = Sky,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.End,
        )
    }
}

/** Closing actions of a preview: accepting is the wider, primary choice. */
@Composable
internal fun PlanActions(
    secondaryLabel: String,
    onSecondary: () -> Unit,
    primaryLabel: String,
    onPrimary: () -> Unit,
    secondaryIcon: ConsoleIcon? = null,
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        ConsoleButton(
            label = secondaryLabel,
            onClick = onSecondary,
            modifier = Modifier.weight(1f).heightIn(min = ConsoleButtonSize.LARGE.minHeight),
            size = ConsoleButtonSize.MEDIUM,
            icon = secondaryIcon,
        )
        ConsoleButton(
            label = primaryLabel,
            onClick = onPrimary,
            modifier = Modifier.weight(2f),
            style = ConsoleButtonStyle.PRIMARY,
            size = ConsoleButtonSize.LARGE,
            icon = ConsoleIcon.CHECK,
        )
    }
}

internal fun targetText(speed: SpeedTenths, incline: InclineTenths): String =
    "${speed.oneDecimal()} MPH / ${incline.oneDecimal()}%"

internal fun SpeedTenths.oneDecimal(): String = String.format(Locale.US, "%.1f", value / 10f)

internal fun InclineTenths.oneDecimal(): String = String.format(Locale.US, "%.1f", value / 10f)

/** MORE_INCLINE reads "More Incline" on an option button. */
internal fun Enum<*>.optionLabel(): String =
    name.split('_').joinToString(" ") { it.lowercase(Locale.US).replaceFirstChar(Char::uppercaseChar) }
