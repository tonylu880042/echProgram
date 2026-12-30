package com.echelon.console.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echelon.console.domain.EquipmentConnection
import com.echelon.console.domain.EquipmentDistanceUnit
import com.echelon.console.domain.EquipmentReadState
import com.echelon.console.domain.EquipmentSpeedUnit
import com.echelon.console.domain.EquipmentTelemetry
import java.util.Locale

@Composable
fun EquipmentTelemetryPanel(
    state: EquipmentReadState,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .liveSurface()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(ConsoleIcon.PLUG.image, contentDescription = null, Modifier.size(20.dp), tint = Sky)
        when (val connection = state.connection) {
            EquipmentConnection.Connecting -> StatusBody(
                title = "CONNECTING TO TREADMILL",
                message = "Waiting for the treadmill to respond.",
            )

            is EquipmentConnection.ServiceUnavailable -> StatusBody(
                title = "EQUIPMENT UNAVAILABLE",
                message = "The treadmill connection is not available.",
            )

            is EquipmentConnection.UnsupportedApi -> StatusBody(
                title = "TREADMILL UPDATE REQUIRED",
                message = "Update the treadmill software to use this console.",
            )

            EquipmentConnection.Disconnected -> StatusBody(
                title = "EQUIPMENT NOT CONNECTED",
                message = "Connect the treadmill to see live readings.",
            )

            is EquipmentConnection.EquipmentDisconnected -> StatusBody(
                title = "EQUIPMENT DISCONNECTED",
                message = "No treadmill is connected to this console.",
            )

            is EquipmentConnection.Stale -> StatusBody(
                title = "TREADMILL DATA DELAYED",
                message = "Waiting for a new treadmill reading.",
            )

            EquipmentConnection.Ready -> ReadyBody(state.telemetry)
        }
    }
}

@Composable
private fun RowScope.StatusBody(
    title: String,
    message: String,
) {
    ConsoleCardLine(title, Sky, FontWeight.Medium)
    Text(
        text = message,
        color = SecondaryText,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
    )
}

@Composable
private fun RowScope.ReadyBody(telemetry: EquipmentTelemetry?) {
    if (telemetry == null) {
        StatusBody("LIVE READINGS", "Waiting for the first treadmill reading.")
        return
    }
    ConsoleCardLine("LIVE READINGS", Sky, FontWeight.Medium)
    Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceBetween) {
        TelemetryReadout("TIME", telemetry.elapsedTime ?: "--")
        telemetry.speed?.let { speed ->
            val unit = when (speed.unit) {
                EquipmentSpeedUnit.KILOMETERS_PER_HOUR -> "KM/H"
                EquipmentSpeedUnit.MILES_PER_HOUR -> "MPH"
            }
            TelemetryReadout("SPEED", "${speed.displayValue.formatOneDecimal()} $unit")
        }
        telemetry.incline?.let { TelemetryReadout("INCLINE", "${it.value} LEVEL") }
        telemetry.heartRateBpm?.let { TelemetryReadout("HEART RATE", "$it BPM") }
        telemetry.distance?.let { distance ->
            val unit = when (distance.unit) {
                EquipmentDistanceUnit.KILOMETERS -> "KM"
                EquipmentDistanceUnit.MILES -> "MI"
            }
            TelemetryReadout("DISTANCE", "${distance.displayValue.formatOneDecimal()} $unit")
        }
        telemetry.calories?.let { TelemetryReadout("CALORIES", "${it.formatOneDecimal()} KCAL") }
    }
}

@Composable
private fun TelemetryReadout(label: String, value: String) {
    Column {
        Text(text = label, color = MutedText, fontSize = 12.sp, lineHeight = 15.sp, maxLines = 1)
        Text(
            text = value,
            color = PrimaryText,
            fontSize = 14.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}

private fun Double.formatOneDecimal(): String = String.format(Locale.US, "%.1f", this)
