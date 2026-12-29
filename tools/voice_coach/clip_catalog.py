"""Voice-coach clip catalog and style profiles for Echelon treadmill programs."""

from __future__ import annotations

from dataclasses import dataclass
import re


@dataclass(frozen=True)
class VoiceClipSpec:
    """One pre-recorded coaching clip with its exact transcript and Gemini TTS style."""

    clip_id: str
    text: str
    style: str

    @property
    def filename(self) -> str:
        return f"{self.clip_id}.wav"


# Curated male Studio Voices from Gemini 3.8 Flash TTS for energetic fitness coaching.
AUDITION_VOICES: tuple[str, ...] = (
    "Fenrir",   # Excitable — high-energy, hyped coach (selected)
    "Puck",     # Upbeat — bright, rhythmic, encouraging
    "Orus",     # Firm — strong, commanding, athletic
    "Alnilam",  # Firm — deep, grounded, punchy
)

DEFAULT_MODEL = "gemini-3.8-flash-tts"
DEFAULT_VOICE = "Fenrir"

DEFAULT_DESIGN_VOICE_PROMPT = (
    "An athletic, passionate American male treadmill fitness coach in his early 30s. "
    "Strong resonant baritone with crisp articulation, genuine warmth, and infectious energy. "
    "Sounds like a motivating studio running coach leading a high-energy class — never robotic, "
    "never yelling painfully, always clear over treadmill noise."
)

STYLE_ENERGETIC_COACH = (
    "energetic, passionate American male treadmill coach in his early 30s, "
    "motivating, confident, crisp diction, brisk athletic rhythm, clear projection, "
    "warm smile in voice, no robotic pauses"
)

STYLE_INTENSE_PEAK = (
    "high-energy, fired-up American male fitness coach pushing runners through the peak block, "
    "punchy, driving, encouraging, strong projection without shouting or clipping"
)

STYLE_STEADY_DIRECTIVE = (
    "clear, upbeat, confident American male treadmill coach delivering a crisp workout cue, "
    "consistent pitch and steady energetic pacing so short phrases join cleanly together"
)

STYLE_COOLDOWN_COACH = (
    "warm, grounded, encouraging American male fitness coach guiding recovery and cool down, "
    "relaxed steady pace, proud and supportive tone"
)

STYLE_PLAYFUL_COACH = (
    "upbeat, playful, charismatic American male fitness coach with infectious enthusiasm, "
    "lighthearted and motivating, crisp natural pacing"
)

# Three audition scenarios per voice: energetic intro, passionate peak, and stitched cue preview.
AUDITION_SAMPLES: tuple[VoiceClipSpec, ...] = (
    VoiceClipSpec(
        clip_id="01_start",
        text=(
            "Let's start Quick ten! Ten minutes today. "
            "First up, Warm Up: set your speed to 2.5 miles per hour and your incline to 1 percent. "
            "Short and focused. Let's make it count!"
        ),
        style=STYLE_ENERGETIC_COACH,
    ),
    VoiceClipSpec(
        clip_id="02_peak",
        text=(
            "Finish! Very hard. Just a few words at a time. "
            "Last push before you cool down — stay tall and drive it home!"
        ),
        style=STYLE_INTENSE_PEAK,
    ),
)

AUDITION_STITCH_PARTS: tuple[VoiceClipSpec, ...] = (
    VoiceClipSpec(
        clip_id="03_stitch_a",
        text="Ten seconds. Next up, Build two.",
        style=STYLE_STEADY_DIRECTIVE,
    ),
    VoiceClipSpec(
        clip_id="03_stitch_b",
        text="Raise your speed to 5 miles per hour",
        style=STYLE_STEADY_DIRECTIVE,
    ),
    VoiceClipSpec(
        clip_id="03_stitch_c",
        text="and your incline to 3 percent.",
        style=STYLE_STEADY_DIRECTIVE,
    ),
)

# Spoken program names matching StaticCoachScriptCatalog.kt (22 catalog programs).
PROGRAM_SPOKEN_NAMES: dict[str, str] = {
    "FAT_BURN": "Fat Burn",
    "GLUTE_BLAST": "Glute Blast",
    "VERTICAL": "Vertical",
    "SURPRISE_ME": "Surprise Me",
    "SUMMIT": "Summit",
    "HIIT_20": "hit twenty",
    "SWEAT_30": "Sweat thirty",
    "SPEED_LAB": "Speed Lab",
    "BOOTY_BURN_15": "Booty Burn fifteen",
    "5K_READY": "five K Ready",
    "ECHELON_CHALLENGE": "Echelon Challenge",
    "TWELVE_3_30": "twelve three thirty",
    "POWER_WALK": "Power Walk",
    "ROLLING_HILLS": "Rolling Hills",
    "ZONE_2": "Zone two",
    "WALK_RUN": "Walk and Run",
    "ENDURANCE": "Endurance",
    "PYRAMID": "Pyramid",
    "RECOVERY_WALK": "Recovery Walk",
    "QUICK_10": "Quick ten",
    "CALORIE_TARGET": "Calorie Target",
    "ECHELON_HYBRID_RUN": "Echelon Hybrid Run",
}

# Per-program start, peak, and halfway lines + Fenrir delivery styles (docs/VOICE_COACH.md section 4.2).
PROGRAM_PERSONAS: dict[str, tuple[str, str, str, str]] = {
    # program_id: (start, peak, halfway, primary_style)
    "FAT_BURN": (
        "Steady work today: climbs and pushes, no sprints.",
        "This is the big climb. Shorter steps, stay tall.",
        "Halfway. Stay tall and keep your steps steady.",
        STYLE_ENERGETIC_COACH,
    ),
    "GLUTE_BLAST": (
        "Hands off the rails if you can. Let your legs do the work.",
        "Push through your heels. Squeeze at the top of each step.",
        "Halfway. Keep your hands light on the rails, or off them.",
        STYLE_ENERGETIC_COACH,
    ),
    "VERTICAL": (
        "One long climb. Pace yourself for the top.",
        "Steepest part. Small steps, steady breathing.",
        "Halfway through this block. Find a rhythm you can keep.",
        STYLE_ENERGETIC_COACH,
    ),
    "SURPRISE_ME": (
        "Let's see what we got today.",
        "Here's the twist. You've got this.",
        "Halfway there. Stay loose.",
        STYLE_PLAYFUL_COACH,
    ),
    "SUMMIT": (
        "We're heading for the summit, one block at a time.",
        "Summit push. Lean in slightly, keep your chest up.",
        "Halfway. Keep your chest up.",
        STYLE_ENERGETIC_COACH,
    ),
    "TWELVE_3_30": (
        "Steep and steady walking. Simple, and no rush.",
        "Stay off the rails. Find your rhythm.",
        "Halfway. Stay off the rails if you can.",
        STYLE_ENERGETIC_COACH,
    ),
    "HIIT_20": (
        "Work hard, recover fully.",
        "All out. Short and sharp.",
        "Halfway. Shake out your hands.",
        STYLE_INTENSE_PEAK,
    ),
    "SWEAT_30": (
        "Mixed work today. Let's get sweaty.",
        "Keep moving. Shake out your arms.",
        "Halfway. Loose shoulders, steady breathing.",
        STYLE_ENERGETIC_COACH,
    ),
    "PYRAMID": (
        "We build up, hit the top, then come back down.",
        "Top of the pyramid. From here it gets easier.",
        "Halfway through this step of the pyramid.",
        STYLE_ENERGETIC_COACH,
    ),
    "SPEED_LAB": (
        "Speed work today. Quick feet, relaxed shoulders.",
        "Fastest block. Light, quick steps.",
        "Halfway. Relax your shoulders.",
        STYLE_INTENSE_PEAK,
    ),
    "BOOTY_BURN_15": (
        "Steep and focused today.",
        "Steepest block. Drive from your glutes.",
        "Halfway. Stay upright and push through your heels.",
        STYLE_ENERGETIC_COACH,
    ),
    "5K_READY": (
        "One session toward your 5K. Run your own pace.",
        "Run tall, relax your hands.",
        "Halfway. Relax your hands and your jaw.",
        STYLE_ENERGETIC_COACH,
    ),
    "WALK_RUN": (
        "We'll mix walking and running. Every run counts.",
        "Run block. Easy breathing, you can walk again soon.",
        "Halfway through this block. Keep your breathing easy.",
        STYLE_ENERGETIC_COACH,
    ),
    "ECHELON_CHALLENGE": (
        "A tougher session today. Take it block by block.",
        "Hardest block. Stay with it.",
        "Halfway. Take it one minute at a time.",
        STYLE_INTENSE_PEAK,
    ),
    "POWER_WALK": (
        "Brisk walking. Swing your arms.",
        "Pick up the pace. Strong arms.",
        "Halfway. Keep those arms swinging.",
        STYLE_ENERGETIC_COACH,
    ),
    "ROLLING_HILLS": (
        "Rolling hills ahead: up, down, and up again.",
        "Top of this hill. Easier ground is coming.",
        "Halfway. Shorten your stride when it gets steep.",
        STYLE_ENERGETIC_COACH,
    ),
    "ENDURANCE": (
        "A long, steady session. Settle into a pace you can hold.",
        "Stay relaxed. Check your shoulders.",
        "Halfway. Settle in and breathe steadily.",
        STYLE_COOLDOWN_COACH,
    ),
    "ZONE_2": (
        "Easy and steady. Stay in the range you set.",
        "Keep it conversational.",
        "Halfway. Nice and easy.",
        STYLE_COOLDOWN_COACH,
    ),
    "RECOVERY_WALK": (
        "Easy recovery today. Nothing to prove.",
        "Loosen your shoulders. Breathe out slowly.",
        "Halfway. Breathe out slowly.",
        STYLE_COOLDOWN_COACH,
    ),
    "QUICK_10": (
        "Short and focused. Let's make it count.",
        "Last push before you cool down.",
        "Halfway. Keep it tidy.",
        STYLE_ENERGETIC_COACH,
    ),
    "CALORIE_TARGET": (
        "We're working toward your calorie goal. Calories are estimates.",
        "Keep a pace you can hold.",
        "Halfway through this block. Stay consistent.",
        STYLE_ENERGETIC_COACH,
    ),
    "ECHELON_HYBRID_RUN": (
        "Running blocks with steady work in between.",
        "Strong finish on this block.",
        "Halfway. Stay light on your feet.",
        STYLE_INTENSE_PEAK,
    ),
}

# Every normalized segment name across all 22 static programs + Surprise Me, 5K Ready, Vertical.
SEGMENT_SPOKEN_NAMES: dict[str, str] = {
    "12_3_20_core": "twelve three twenty Core.",
    "activate": "Activate.",
    "base": "Base.",
    "base_camp": "Base Camp.",
    "base_climb": "Base Climb.",
    "base_match": "Base Match.",
    "base_walk": "Base Walk.",
    "big_climb": "Big Climb.",
    "build": "Build.",
    "build_1": "Build one.",
    "build_2": "Build two.",
    "build_3": "Build three.",
    "build_4": "Build four.",
    "build_5": "Build five.",
    "build_6": "Build six.",
    "build_7": "Build seven.",
    "build_8": "Build eight.",
    "build_9": "Build nine.",
    "build_10": "Build ten.",
    "burn": "Burn.",
    "challenge_block": "Challenge Block.",
    "check": "Check.",
    "climb": "Climb.",
    "cool_down": "Cool Down.",
    "descent_cool_down": "Descent and Cool Down.",
    "easy_run": "Easy Run.",
    "easy_walk": "Easy Walk.",
    "fall_1": "Fall one.",
    "fall_2": "Fall two.",
    "fall_3": "Fall three.",
    "final_ascent": "Final Ascent.",
    "final_climb": "Final Climb.",
    "final_hill": "Final Hill.",
    "final_interval": "Final Interval.",
    "final_push": "Final Push.",
    "final_sprint": "Final Sprint.",
    "finish": "Finish.",
    "finish_push": "Finish Push.",
    "form_drill": "Form Drill.",
    "gentle_start": "Gentle Start.",
    "hill_1": "Hill one.",
    "hill_2": "Hill two.",
    "hill_3": "Hill three.",
    "hold": "Hold.",
    "interval_1": "Interval one.",
    "interval_2": "Interval two.",
    "interval_3": "Interval three.",
    "lower_slope": "Lower Slope.",
    "maintain": "Maintain.",
    "mid_climb": "Mid Climb.",
    "peak": "Peak.",
    "power": "Power.",
    "power_block": "Power Block.",
    "power_walk": "Power Walk.",
    "push": "Push.",
    "recover_1": "Recover one.",
    "recover_2": "Recover two.",
    "recover_3": "Recover three.",
    "recovery_1": "Recovery one.",
    "recovery_2": "Recovery two.",
    "recovery_3": "Recovery three.",
    "recovery_4": "Recovery four.",
    "recovery_5": "Recovery five.",
    "recovery_6": "Recovery six.",
    "recovery_7": "Recovery seven.",
    "recovery_8": "Recovery eight.",
    "recovery_9": "Recovery nine.",
    "rise_1": "Rise one.",
    "rise_2": "Rise two.",
    "rise_3": "Rise three.",
    "round_1_activate": "Round one Activate.",
    "round_2_build": "Round two Build.",
    "round_3_burn": "Round three Burn.",
    "round_4_power": "Round four Power.",
    "run": "Run.",
    "run_1": "Run one.",
    "run_2": "Run two.",
    "run_3": "Run three.",
    "settle": "Settle.",
    "sprint": "Sprint.",
    "sprint_1": "Sprint one.",
    "sprint_2": "Sprint two.",
    "sprint_3": "Sprint three.",
    "steady": "Steady.",
    "steady_1": "Steady one.",
    "steady_2": "Steady two.",
    "steady_run": "Steady Run.",
    "steep_block": "Steep Block.",
    "summit_push": "Summit Push.",
    "upper_climb": "Upper Climb.",
    "valley_1": "Valley one.",
    "valley_2": "Valley two.",
    "valley_3": "Valley three.",
    "walk_recovery": "Walk Recovery.",
    "walk_recovery_1": "Walk Recovery one.",
    "walk_recovery_2": "Walk Recovery two.",
    "walk_recovery_3": "Walk Recovery three.",
    "warm_up": "Warm Up.",
    "warm_up_walk": "Warm Up Walk.",
}


def slugify_segment_name(name: str) -> str:
    return re.sub(r"[^a-z0-9]+", "_", name.lower()).strip("_")


def spoken_tenths(tenths: int) -> str:
    return f"{tenths // 10}" if tenths % 10 == 0 else f"{tenths // 10}.{tenths % 10}"


def full_clips() -> tuple[VoiceClipSpec, ...]:
    """Complete 22-program + dynamic-value Fenrir voice pack (493 clips)."""
    clips: list[VoiceClipSpec] = [
        # Shared lifecycle & status cues
        VoiceClipSpec("common_paused", "Paused. Take your time.", STYLE_COOLDOWN_COACH),
        VoiceClipSpec("common_ended", "Workout ended. Good effort.", STYLE_COOLDOWN_COACH),
        VoiceClipSpec("common_complete_0", "That's the workout! Nice work today.", STYLE_ENERGETIC_COACH),
        VoiceClipSpec("common_complete_1", "Done! Thanks for showing up.", STYLE_ENERGETIC_COACH),
        VoiceClipSpec("common_halfway_0", "Halfway through this block.", STYLE_ENERGETIC_COACH),
        VoiceClipSpec("common_halfway_1", "Half done. Keep your breathing steady.", STYLE_ENERGETIC_COACH),
        VoiceClipSpec(
            "common_final_suffix",
            "Last block. Bring it down and let your breathing settle.",
            STYLE_COOLDOWN_COACH,
        ),
        VoiceClipSpec(
            "common_peak_fallback",
            "This is the hardest block today.",
            STYLE_INTENSE_PEAK,
        ),
        # ZONE 2 heart-rate advisory cues (no numbers)
        VoiceClipSpec("zone2_too_high", "You're above your range. Ease off a little.", STYLE_COOLDOWN_COACH),
        VoiceClipSpec("zone2_too_low", "You're below your range. You can pick it up a little.", STYLE_COOLDOWN_COACH),
        VoiceClipSpec("zone2_in_zone", "You're in your range. Hold this effort.", STYLE_COOLDOWN_COACH),
        VoiceClipSpec("zone2_signal_lost", "Heart rate isn't available. Go by feel.", STYLE_COOLDOWN_COACH),
        # Effort talk-test (full for SEGMENT_START, short for PEAK_START)
        VoiceClipSpec(
            "effort_1_full",
            "Easy pace. You should be able to hold a full conversation.",
            STYLE_COOLDOWN_COACH,
        ),
        VoiceClipSpec(
            "effort_2_full",
            "Moderate. You can still talk in full sentences.",
            STYLE_ENERGETIC_COACH,
        ),
        VoiceClipSpec("effort_3_full", "Hard now. Short phrases only.", STYLE_ENERGETIC_COACH),
        VoiceClipSpec("effort_4_full", "Very hard. Just a few words at a time.", STYLE_INTENSE_PEAK),
        VoiceClipSpec("effort_5_full", "Max effort. Give it everything you have!", STYLE_INTENSE_PEAK),
        VoiceClipSpec("effort_1_short", "Easy pace.", STYLE_COOLDOWN_COACH),
        VoiceClipSpec("effort_2_short", "Moderate.", STYLE_ENERGETIC_COACH),
        VoiceClipSpec("effort_3_short", "Hard now.", STYLE_ENERGETIC_COACH),
        VoiceClipSpec("effort_4_short", "Very hard.", STYLE_INTENSE_PEAK),
        VoiceClipSpec("effort_5_short", "Max effort!", STYLE_INTENSE_PEAK),
        # Clause-level stitching connectors
        VoiceClipSpec("conn_first_up", "First up:", STYLE_STEADY_DIRECTIVE),
        VoiceClipSpec("conn_ten_seconds_next", "Ten seconds. Next is:", STYLE_STEADY_DIRECTIVE),
        VoiceClipSpec("conn_get_ready_ten", "Get ready in ten. Next up:", STYLE_STEADY_DIRECTIVE),
        VoiceClipSpec("conn_hold_pace", "Hold your pace.", STYLE_STEADY_DIRECTIVE),
        VoiceClipSpec("conn_back_at_it", "Back at it.", STYLE_ENERGETIC_COACH),
        VoiceClipSpec("conn_skipping_ahead", "Skipping ahead.", STYLE_ENERGETIC_COACH),
        VoiceClipSpec("conn_set_speed", "Set your speed to", STYLE_STEADY_DIRECTIVE),
        VoiceClipSpec("conn_raise_speed", "Raise your speed to", STYLE_STEADY_DIRECTIVE),
        VoiceClipSpec("conn_lower_speed", "Lower your speed to", STYLE_STEADY_DIRECTIVE),
        VoiceClipSpec("conn_speed", "Speed:", STYLE_STEADY_DIRECTIVE),
        VoiceClipSpec("conn_and_incline", "and your incline to", STYLE_STEADY_DIRECTIVE),
        VoiceClipSpec("conn_raise_incline", "Raise your incline to", STYLE_STEADY_DIRECTIVE),
        VoiceClipSpec("conn_lower_incline", "Lower your incline to", STYLE_STEADY_DIRECTIVE),
        VoiceClipSpec("conn_incline", "Incline:", STYLE_STEADY_DIRECTIVE),
        # Fallback program intro
        VoiceClipSpec("prog_start_default", "Let's start your workout.", STYLE_ENERGETIC_COACH),
        # Post-workout adherence, peak praise & 1-tap RPE interactive coaching cues
        VoiceClipSpec(
            "coach_strong_complete",
            "You nailed every single block today! That consistency is paying off.",
            STYLE_ENERGETIC_COACH,
        ),
        VoiceClipSpec(
            "coach_peak_conquered",
            "You crushed the hardest block of the session! Strong finish from here.",
            STYLE_INTENSE_PEAK,
        ),
        VoiceClipSpec(
            "coach_suggest_level_up",
            "Felt easy and you hit every target! Next time, bump the intensity up or retake your fitness assessment to level up.",
            STYLE_ENERGETIC_COACH,
        ),
        VoiceClipSpec(
            "coach_suggest_sweet_spot",
            "Right in your sweet spot! Keep this rhythm going and your endurance will keep climbing.",
            STYLE_ENERGETIC_COACH,
        ),
        VoiceClipSpec(
            "coach_suggest_consolidate",
            "Tough session, and you stayed with it! Lock in this level for a couple more workouts, and take a recovery walk tomorrow.",
            STYLE_COOLDOWN_COACH,
        ),
        VoiceClipSpec(
            "coach_suggest_rebuild",
            "Every minute counts! Next time, start with a lighter intensity or a recovery walk to build momentum.",
            STYLE_COOLDOWN_COACH,
        ),
    ]

    # 22 programs: spoken start title + start/peak/halfway persona lines
    for program_id, spoken_name in PROGRAM_SPOKEN_NAMES.items():
        slug = program_id.lower()
        start_line, peak_line, halfway_line, primary_style = PROGRAM_PERSONAS[program_id]
        peak_style = STYLE_COOLDOWN_COACH if primary_style == STYLE_COOLDOWN_COACH else STYLE_INTENSE_PEAK
        clips.append(VoiceClipSpec(f"prog_start_{slug}", f"Let's start {spoken_name}.", primary_style))
        clips.append(VoiceClipSpec(f"persona_start_{slug}", start_line, primary_style))
        clips.append(VoiceClipSpec(f"persona_peak_{slug}", peak_line, peak_style))
        clips.append(VoiceClipSpec(f"persona_halfway_{slug}", halfway_line, primary_style))

    # Supported durations: 10..90 minutes in 5-minute steps (DeviceCapabilities)
    for minutes in range(10, 95, 5):
        clips.append(VoiceClipSpec(f"dur_{minutes}", f"{minutes} minutes today.", STYLE_STEADY_DIRECTIVE))

    # All 99 segment names across static + generated programs
    for slug, spoken in sorted(SEGMENT_SPOKEN_NAMES.items()):
        clips.append(VoiceClipSpec(f"seg_{slug}", spoken, STYLE_STEADY_DIRECTIVE))

    # Speed targets: 2.0..6.0 mph in 0.1 steps (41) + 6.5..12.0 mph in 0.5 steps (12) = 53 clips
    for tenths in list(range(20, 61)) + list(range(65, 121, 5)):
        clips.append(
            VoiceClipSpec(
                f"spd_{tenths}",
                f"{spoken_tenths(tenths)} miles per hour.",
                STYLE_STEADY_DIRECTIVE,
            )
        )

    # Incline targets: 0.0..15.0% in 0.5% treadmill hardware steps (31 clips)
    for tenths in range(0, 151, 5):
        clips.append(
            VoiceClipSpec(
                f"inc_{tenths}",
                f"{spoken_tenths(tenths)} percent.",
                STYLE_STEADY_DIRECTIVE,
            )
        )

    return tuple(clips)


# Pilot set covering an entire QUICK_10 workout end-to-end (for quick smoke recording).
QUICK10_PILOT_CLIPS: tuple[VoiceClipSpec, ...] = (
    VoiceClipSpec("common_paused", "Paused. Take your time.", STYLE_COOLDOWN_COACH),
    VoiceClipSpec("common_ended", "Workout ended. Good effort.", STYLE_COOLDOWN_COACH),
    VoiceClipSpec("common_complete_0", "That's the workout! Nice work today.", STYLE_ENERGETIC_COACH),
    VoiceClipSpec("common_complete_1", "Done! Thanks for showing up.", STYLE_ENERGETIC_COACH),
    VoiceClipSpec("common_halfway_0", "Halfway through this block.", STYLE_ENERGETIC_COACH),
    VoiceClipSpec("common_halfway_1", "Half done. Keep your breathing steady.", STYLE_ENERGETIC_COACH),
    VoiceClipSpec(
        "common_final_suffix",
        "Last block. Bring it down and let your breathing settle.",
        STYLE_COOLDOWN_COACH,
    ),
    VoiceClipSpec("effort_1_full", "Easy pace. You should be able to hold a full conversation.", STYLE_COOLDOWN_COACH),
    VoiceClipSpec("effort_2_full", "Moderate. You can still talk in full sentences.", STYLE_ENERGETIC_COACH),
    VoiceClipSpec("effort_3_full", "Hard now. Short phrases only.", STYLE_ENERGETIC_COACH),
    VoiceClipSpec("effort_4_full", "Very hard. Just a few words at a time.", STYLE_INTENSE_PEAK),
    VoiceClipSpec("effort_5_full", "Max effort. Give it everything you have!", STYLE_INTENSE_PEAK),
    VoiceClipSpec("effort_4_short", "Very hard.", STYLE_INTENSE_PEAK),
    VoiceClipSpec("prog_start_quick_10", "Let's start Quick ten.", STYLE_ENERGETIC_COACH),
    VoiceClipSpec("dur_10", "10 minutes today.", STYLE_STEADY_DIRECTIVE),
    VoiceClipSpec("persona_start_quick_10", "Short and focused. Let's make it count.", STYLE_ENERGETIC_COACH),
    VoiceClipSpec("persona_peak_quick_10", "Last push before you cool down.", STYLE_INTENSE_PEAK),
    VoiceClipSpec("persona_halfway_quick_10", "Halfway. Keep it tidy.", STYLE_ENERGETIC_COACH),
    VoiceClipSpec("seg_warm_up", "Warm Up.", STYLE_STEADY_DIRECTIVE),
    VoiceClipSpec("seg_build_1", "Build one.", STYLE_STEADY_DIRECTIVE),
    VoiceClipSpec("seg_build_2", "Build two.", STYLE_STEADY_DIRECTIVE),
    VoiceClipSpec("seg_finish", "Finish.", STYLE_STEADY_DIRECTIVE),
    VoiceClipSpec("seg_cool_down", "Cool Down.", STYLE_STEADY_DIRECTIVE),
    VoiceClipSpec("conn_first_up", "First up:", STYLE_STEADY_DIRECTIVE),
    VoiceClipSpec("conn_ten_seconds_next", "Ten seconds. Next is:", STYLE_STEADY_DIRECTIVE),
    VoiceClipSpec("conn_get_ready_ten", "Get ready in ten. Next up:", STYLE_STEADY_DIRECTIVE),
    VoiceClipSpec("conn_hold_pace", "Hold your pace.", STYLE_STEADY_DIRECTIVE),
    VoiceClipSpec("conn_back_at_it", "Back at it.", STYLE_ENERGETIC_COACH),
    VoiceClipSpec("conn_skipping_ahead", "Skipping ahead.", STYLE_ENERGETIC_COACH),
)


def pilot_clips(name: str) -> tuple[VoiceClipSpec, ...]:
    if name == "quick10":
        return QUICK10_PILOT_CLIPS
    if name == "full":
        return full_clips()
    raise ValueError(f"Unknown clip pack: {name!r} (supported: 'quick10', 'full')")
