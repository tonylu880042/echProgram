package com.echelon.console.application.usecase

import com.echelon.console.domain.EffortLevel
import com.echelon.console.domain.InclineTenths
import com.echelon.console.domain.ProgramId
import com.echelon.console.domain.SpeedTenths
import com.echelon.console.domain.VoiceCueKind
import com.echelon.console.domain.WorkoutSessionAction
import com.echelon.console.domain.WorkoutSessionResult
import com.echelon.console.domain.WorkoutSessionState
import com.echelon.console.domain.WorkoutSessionStateMachine
import com.echelon.console.domain.WorkoutTimeline
import com.echelon.console.domain.WorkoutTimelineSegment
import com.echelon.console.domain.Zone2HeartRateStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AnnounceVoiceCuesTest {
    private val player = RecordingVoicePlayer()
    private val announce = AnnounceVoiceCues(
        scripts = { cue, _, _ -> "${cue.kind} ${cue.segmentIndex}" },
        player = player,
    )

    private val timeline = WorkoutTimeline(
        programId = ProgramId("VOICE_TEST"),
        totalDurationSeconds = 600,
        segments = listOf(
            segment(0, 200, EffortLevel.EASY),
            segment(200, 400, EffortLevel.HARD),
            segment(400, 600, EffortLevel.EASY),
        ),
    )

    @Test
    fun `required cues interrupt whatever is speaking`() {
        val before = runningAt(189)
        player.speaking = true

        tick(before, 1)

        assertEquals(listOf(Spoken("SEGMENT_PREVIEW 1", interrupt = true)), player.spoken)
    }

    @Test
    fun `an optional cue is dropped while something is speaking`() {
        val before = runningAt(99)
        player.speaking = true

        tick(before, 1)

        assertEquals(emptyList<Spoken>(), player.spoken)
    }

    @Test
    fun `an optional cue waits its turn without interrupting`() {
        val before = runningAt(99)

        tick(before, 1)

        assertEquals(listOf(Spoken("HALFWAY 0", interrupt = false)), player.spoken)
    }

    @Test
    fun `muting stops current speech and silences every later cue`() {
        val started = start()

        announce.setMuted(true)
        var state = started
        while (state is WorkoutSessionState.Running) state = tick(state, 1)

        assertTrue(announce.isMuted)
        assertTrue(player.stopped)
        assertEquals(listOf("WORKOUT_START 0"), player.spoken.map { it.text })
    }

    @Test
    fun `unmuting speaks the next cue again`() {
        announce.setMuted(true)
        announce.setMuted(false)

        tick(runningAt(189), 1)

        assertEquals(listOf("SEGMENT_PREVIEW 1"), player.spoken.map { it.text })
    }

    @Test
    fun `heart-rate advice reaches every halfway but a missing signal is mentioned once per workout`() {
        val coach = AnnounceVoiceCues(
            scripts = { cue, _, heartRate -> "${cue.kind} ${cue.segmentIndex} $heartRate" },
            player = player,
        )
        var state = runningAt(99)

        for (heartRate in listOf(
            Zone2HeartRateStatus.HR_SIGNAL_LOST,
            Zone2HeartRateStatus.HR_SIGNAL_LOST,
            Zone2HeartRateStatus.TOO_HIGH,
        )) {
            val next = advance(state, 1)
            coach(state, next, WorkoutSessionAction.ADVANCE, heartRate)
            state = advance(next, 199)
        }

        assertEquals(
            listOf("HALFWAY 0 HR_SIGNAL_LOST", "HALFWAY 1 null", "HALFWAY 2 TOO_HIGH"),
            player.spoken.filter { it.text.startsWith("HALFWAY") }.map { it.text },
        )
    }

    @Test
    fun `a new workout may mention a missing signal again`() {
        val coach = AnnounceVoiceCues(
            scripts = { cue, _, heartRate -> "${cue.kind} $heartRate" },
            player = player,
        )
        val before = runningAt(99)
        val after = advance(before, 1)
        coach(before, after, WorkoutSessionAction.ADVANCE, Zone2HeartRateStatus.HR_SIGNAL_LOST)

        val notStarted = WorkoutSessionStateMachine.create(timeline).valid()
        coach(notStarted, WorkoutSessionStateMachine.start(notStarted).valid(), WorkoutSessionAction.START)
        coach(before, after, WorkoutSessionAction.ADVANCE, Zone2HeartRateStatus.HR_SIGNAL_LOST)

        assertEquals(
            listOf("HALFWAY HR_SIGNAL_LOST", "WORKOUT_START null", "HALFWAY HR_SIGNAL_LOST"),
            player.spoken.map { it.text },
        )
    }

    @Test
    fun `releasing the coach shuts the player down`() {
        announce.release()

        assertTrue(player.shutDown)
    }

    @Test
    fun `when a clip catalog is configured cues dispatch clip IDs with fallback text`() {
        val clipPlayer = ClipRecordingVoicePlayer()
        val clipCoach = AnnounceVoiceCues(
            scripts = { cue, _, _ -> "text:${cue.kind}" },
            player = clipPlayer,
            clips = { cue, _, _ -> listOf("clip_${cue.kind.name.lowercase()}", "seg_${cue.segmentIndex}") },
        )
        val before = runningAt(189)
        val after = advance(before, 1)

        clipCoach(before, after, WorkoutSessionAction.ADVANCE)

        assertEquals(
            listOf(ClipCall(listOf("clip_segment_preview", "seg_1"), "text:SEGMENT_PREVIEW", interrupt = true)),
            clipPlayer.calls,
        )
    }

    private fun start(target: WorkoutTimeline = timeline): WorkoutSessionState {
        val notStarted = WorkoutSessionStateMachine.create(target).valid()
        val running = WorkoutSessionStateMachine.start(notStarted).valid()
        announce(notStarted, running, WorkoutSessionAction.START)
        return running
    }

    @Test
    fun `speakFeedback plays pre-recorded clip ID with fallback text and respects mute`() {
        val clipPlayer = ClipRecordingVoicePlayer()
        val coach = AnnounceVoiceCues(
            scripts = { _, _, _ -> "" },
            player = clipPlayer,
            clips = { _, _, _ -> emptyList() },
        )

        coach.speakFeedback("coach_suggest_level_up", "Felt easy! Level up next time.")
        assertEquals(
            listOf(ClipCall(listOf("coach_suggest_level_up"), "Felt easy! Level up next time.", interrupt = true)),
            clipPlayer.calls,
        )

        coach.setMuted(true)
        coach.speakFeedback("coach_suggest_sweet_spot", "Right in your sweet spot!")
        assertEquals(1, clipPlayer.calls.size)
    }

    private fun tick(state: WorkoutSessionState, seconds: Int): WorkoutSessionState {
        val next = advance(state, seconds)
        announce(state, next, WorkoutSessionAction.ADVANCE)
        return next
    }

    private fun runningAt(elapsedSeconds: Int): WorkoutSessionState {
        val running = WorkoutSessionStateMachine.start(WorkoutSessionStateMachine.create(timeline).valid()).valid()
        return advance(running, elapsedSeconds)
    }

    private fun advance(state: WorkoutSessionState, seconds: Int) =
        WorkoutSessionStateMachine.advance(state, seconds).valid()

    private fun WorkoutSessionResult.valid(): WorkoutSessionState = (this as WorkoutSessionResult.Valid).state

    private fun segment(start: Int, end: Int, effort: EffortLevel) =
        WorkoutTimelineSegment("Block", start, end, SpeedTenths(30), InclineTenths(10), effort = effort)

    private data class Spoken(val text: String, val interrupt: Boolean)

    private class RecordingVoicePlayer : VoicePlayer {
        val spoken = mutableListOf<Spoken>()
        var speaking = false
        var stopped = false
        var shutDown = false

        override fun speak(text: String, interrupt: Boolean) {
            spoken += Spoken(text, interrupt)
        }

        override fun isSpeaking(): Boolean = speaking

        override fun stop() {
            stopped = true
        }

        override fun shutdown() {
            shutDown = true
        }
    }

    private data class ClipCall(val clipIds: List<String>, val fallbackText: String, val interrupt: Boolean)

    private class ClipRecordingVoicePlayer : VoicePlayer {
        val calls = mutableListOf<ClipCall>()

        override fun speak(text: String, interrupt: Boolean) = Unit

        override fun speakClips(clipIds: List<String>, fallbackText: String, interrupt: Boolean) {
            calls += ClipCall(clipIds, fallbackText, interrupt)
        }

        override fun isSpeaking(): Boolean = false

        override fun stop() = Unit

        override fun shutdown() = Unit
    }
}
