package com.echelon.console.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.echelon.console.domain.EquipmentConnection
import com.echelon.console.domain.EquipmentReadState
import com.echelon.console.domain.ProgramId
import com.echelon.console.presentation.LiveWorkoutRoute
import com.echelon.console.presentation.LiveWorkoutViewModel
import java.util.Locale
import kotlinx.coroutines.delay

@Composable
fun LiveWorkoutRoute(
    viewModel: LiveWorkoutViewModel,
    onBackToPrograms: () -> Unit,
    onOpenNextProgram: ((ProgramId) -> Unit)? = null,
    equipmentState: EquipmentReadState = EquipmentReadState(),
    modifier: Modifier = Modifier,
) {
    // Until the current session is attached, draw only the canvas so a re-entered
    // route never shows the previous session's terminal state.
    var attached by remember(viewModel) { mutableStateOf(false) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(viewModel, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                viewModel.stopVoice()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.stopVoice()
        }
    }
    LaunchedEffect(viewModel) {
        viewModel.attachCurrentSession()
        attached = true
    }
    LaunchedEffect(viewModel, equipmentState) {
        viewModel.onEquipmentStateChanged(equipmentState)
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    if (!attached) {
        Box(modifier = modifier.fillMaxSize().background(ConsoleCanvas))
        return
    }
    LiveWorkoutScreen(
        state = state,
        equipmentState = equipmentState,
        onAction = viewModel::onAction,
        onBackToPrograms = onBackToPrograms,
        onOpenNextProgram = onOpenNextProgram,
        modifier = modifier,
    )
}

@Composable
fun LiveWorkoutScreen(
    state: LiveWorkoutUiState,
    equipmentState: EquipmentReadState,
    onAction: (LiveWorkoutAction) -> Unit,
    onBackToPrograms: () -> Unit,
    onOpenNextProgram: ((ProgramId) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val active = state is LiveWorkoutUiState.Active
    // Forgotten when the session ends, so an unanswered question never meets the next workout.
    var confirmingEnd by remember(active) { mutableStateOf(false) }
    Box(modifier = modifier.fillMaxSize()) {
        LiveWorkoutStateContent(
            state = state,
            equipmentState = equipmentState,
            onAction = { if (it == LiveWorkoutAction.End) confirmingEnd = true else onAction(it) },
            onBackToPrograms = onBackToPrograms,
            onOpenNextProgram = onOpenNextProgram,
        )
        ConsoleTopMessage(
            visible = active && justLostTreadmill(equipmentState.connection),
            icon = ConsoleIcon.UNPLUGGED,
            title = "Treadmill connection lost",
            message = "Speed and incline stay where they are. Reconnecting…",
        )
        ConsoleDialog(
            visible = confirmingEnd,
            tone = ConsoleAlertTone.DANGER,
            icon = ConsoleIcon.STOP_CIRCLE,
            eyebrow = "END WORKOUT",
            title = "End this workout?",
            // Without a connection the stop command never reaches the belt.
            message = if (equipmentState.connection.isConnected()) {
                "The belt will slow to a stop. You will still get a report for what you finished."
            } else {
                "Stop the belt on the treadmill yourself. You will still get a report for what you finished."
            },
            dismissLabel = "Keep Going",
            onDismiss = { confirmingEnd = false },
            confirmLabel = "End Workout",
            onConfirm = {
                confirmingEnd = false
                onAction(LiveWorkoutAction.End)
            },
            confirmStyle = ConsoleButtonStyle.DANGER,
            confirmSound = ConsoleSoundKind.END,
        )
    }
}

/** True for four seconds after a treadmill that was connected goes away. */
@Composable
private fun justLostTreadmill(connection: EquipmentConnection): Boolean {
    val connected = connection.isConnected()
    var wasConnected by remember { mutableStateOf(connected) }
    var lost by remember { mutableStateOf(false) }
    LaunchedEffect(connected) {
        lost = wasConnected && !connected
        wasConnected = connected
        if (lost) {
            delay(TOP_MESSAGE_MILLIS)
            lost = false
        }
    }
    return lost
}

private const val TOP_MESSAGE_MILLIS = 4_000L

@Composable
private fun LiveWorkoutStateContent(
    state: LiveWorkoutUiState,
    equipmentState: EquipmentReadState,
    onAction: (LiveWorkoutAction) -> Unit,
    onBackToPrograms: () -> Unit,
    onOpenNextProgram: ((ProgramId) -> Unit)?,
) {
    if (state is LiveWorkoutUiState.Active && state.workout.usesIntensityPlanLayout()) {
        LiveWorkoutIntensityContent(
            workout = state.workout,
            equipmentState = equipmentState,
            onAction = onAction,
        )
        return
    }
    val isActiveSession = state is LiveWorkoutUiState.Active
    ConsoleScaffold(
        onBack = if (isActiveSession) null else onBackToPrograms,
        title = when (state) {
            is LiveWorkoutUiState.Completed -> "WORKOUT COMPLETE"
            is LiveWorkoutUiState.Stopped -> "WORKOUT STOPPED"
            is LiveWorkoutUiState.Active -> state.workout.programTitle
            else -> null
        },
        subtitle = when (state) {
            is LiveWorkoutUiState.Completed -> state.summary.programTitle
            is LiveWorkoutUiState.Stopped -> state.summary.programTitle
            is LiveWorkoutUiState.Active -> if (state.workout.isPaused) "PAUSED" else "LIVE WORKOUT"
            else -> null
        },
        status = when {
            state is LiveWorkoutUiState.Stopped -> Red
            state !is LiveWorkoutUiState.Active -> Green
            state.workout.isPaused -> MutedText
            else -> Blue
        },
        trailing = {
            if (state is LiveWorkoutUiState.Active) {
                state.workout.isVoiceOn?.let { LiveVoiceToggle(it, onAction) }
            } else {
                ConsoleClock()
            }
        },
    ) {
        when (state) {
            LiveWorkoutUiState.NoSession -> LiveWorkoutStatusContent(
                title = "NO ACTIVE WORKOUT",
                message = "Start a program before opening the live workout console.",
                actionLabel = "Back to Programs",
                onAction = onBackToPrograms,
            )

            is LiveWorkoutUiState.Error -> LiveWorkoutStatusContent(
                title = "WORKOUT UNAVAILABLE",
                message = state.message,
                actionLabel = "Back to Programs",
                onAction = onBackToPrograms,
                error = true,
            )

            is LiveWorkoutUiState.Active -> LiveWorkoutActiveContent(
                workout = state.workout,
                equipmentState = equipmentState,
                onAction = onAction,
            )

            is LiveWorkoutUiState.Completed -> WorkoutReportContent(
                summary = state.summary,
                onDone = onBackToPrograms,
                onSelectFeeling = { feeling ->
                    onAction(LiveWorkoutAction.SelectPostWorkoutFeeling(feeling))
                },
                onOpenNextProgram = onOpenNextProgram,
            )

            is LiveWorkoutUiState.Stopped -> WorkoutReportContent(
                summary = state.summary,
                onDone = onBackToPrograms,
                onSelectFeeling = { feeling ->
                    onAction(LiveWorkoutAction.SelectPostWorkoutFeeling(feeling))
                },
                onOpenNextProgram = onOpenNextProgram,
            )
        }
    }
}

internal fun formatWorkoutClock(totalSeconds: Int): String {
    val safeSeconds = totalSeconds.coerceAtLeast(0)
    val hours = safeSeconds / 3_600
    val minutes = (safeSeconds % 3_600) / 60
    val seconds = safeSeconds % 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

@Composable
private fun LiveWorkoutStatusContent(
    title: String,
    message: String,
    actionLabel: String,
    onAction: () -> Unit,
    error: Boolean = false,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 16.dp)
            .semantics { contentDescription = "$title. $message" },
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.Start,
    ) {
        Text(
            text = title,
            color = if (error) Red else Sky,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(text = message, color = MutedText, fontSize = 16.sp)
        ConsoleButton(
            label = actionLabel,
            onClick = onAction,
            modifier = Modifier
                .padding(top = 24.dp)
                .widthIn(min = 180.dp),
        )
    }
}
