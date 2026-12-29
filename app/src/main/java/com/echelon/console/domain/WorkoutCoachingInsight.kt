package com.echelon.console.domain

import kotlin.math.roundToInt

/** Lightweight 1-tap post-workout perceived effort (RPE) reported by the user. */
enum class PostWorkoutFeeling(val label: String) {
    TOO_EASY("TOO EASY"),
    JUST_RIGHT("JUST RIGHT"),
    VERY_HARD("VERY HARD"),
}

/** Objective session adherence derived strictly from measured session report data. */
enum class AdherenceTier {
    STRONG,
    STEADY,
    PARTIAL,
}

/** Pre-recorded Fenrir voice-coach feedback lines for post-workout adherence & RPE interaction. */
enum class CoachingVoiceFeedback(
    val clipId: String,
    val spokenLine: String,
) {
    STRONG_COMPLETE(
        clipId = "coach_strong_complete",
        spokenLine = "You nailed every single block today! That consistency is paying off.",
    ),
    PEAK_CONQUERED(
        clipId = "coach_peak_conquered",
        spokenLine = "You crushed the hardest block of the session! Strong finish from here.",
    ),
    SUGGEST_LEVEL_UP(
        clipId = "coach_suggest_level_up",
        spokenLine = "Felt easy and you hit every target! Next time, bump the intensity up or retake your fitness assessment to level up.",
    ),
    SUGGEST_SWEET_SPOT(
        clipId = "coach_suggest_sweet_spot",
        spokenLine = "Right in your sweet spot! Keep this rhythm going and your endurance will keep climbing.",
    ),
    SUGGEST_CONSOLIDATE(
        clipId = "coach_suggest_consolidate",
        spokenLine = "Tough session, and you stayed with it! Lock in this level for a couple more workouts, and take a recovery walk tomorrow.",
    ),
    SUGGEST_REBUILD(
        clipId = "coach_suggest_rebuild",
        spokenLine = "Every minute counts! Next time, start with a lighter intensity or a recovery walk to build momentum.",
    ),
}

data class NextProgramRecommendation(
    val programId: ProgramId,
    val title: String,
    val reason: String,
)

data class WorkoutCoachingInsight(
    val adherenceTier: AdherenceTier,
    val adherencePercent: Int,
    val headline: String,
    val recommendation: String,
    val suggestFitnessRetest: Boolean,
    val nextProgram: NextProgramRecommendation,
    val voiceFeedback: CoachingVoiceFeedback,
)

/**
 * Pure domain coach that combines objective session adherence, optional 1-tap post-workout
 * feeling, and the member's fitness assessment profile into actionable next-step guidance.
 */
object WorkoutCoachingAdvisor {
    private const val STRONG_ADHERENCE_PERCENT = 95
    private const val STEADY_ADHERENCE_PERCENT = 70

    fun evaluate(
        report: WorkoutReport,
        feeling: PostWorkoutFeeling?,
        fitnessProfile: FitnessAssessmentProfile?,
        nowEpochMillis: Long,
    ): WorkoutCoachingInsight {
        val adherencePercent = if (report.plannedSeconds <= 0) {
            0
        } else {
            ((report.activeSeconds.toDouble() / report.plannedSeconds) * 100.0)
                .roundToInt()
                .coerceIn(0, 100)
        }
        val skippedCount = report.count(SegmentOutcome.SKIPPED)
        val tier = when {
            report.outcome == WorkoutOutcome.COMPLETED &&
                skippedCount == 0 &&
                adherencePercent >= STRONG_ADHERENCE_PERCENT -> AdherenceTier.STRONG

            report.outcome == WorkoutOutcome.COMPLETED ||
                adherencePercent >= STEADY_ADHERENCE_PERCENT -> AdherenceTier.STEADY

            else -> AdherenceTier.PARTIAL
        }

        val isStaleAssessment = fitnessProfile?.isStale(nowEpochMillis) == true
        val levelLabel = fitnessProfile?.let { "Fit Level ${it.fitLevel}" }
        val suggestRetest = isStaleAssessment || (tier == AdherenceTier.STRONG && feeling == PostWorkoutFeeling.TOO_EASY)

        val voiceFeedback = selectVoiceFeedback(tier, feeling)
        val headline = buildHeadline(tier, adherencePercent, feeling)
        val recommendation = buildRecommendation(tier, feeling, levelLabel, isStaleAssessment)
        val nextProgram = recommendNextProgram(
            currentProgramId = report.programId,
            tier = tier,
            feeling = feeling,
            walkOnly = fitnessProfile?.isWalkOnlyProtocol == true,
        )

        return WorkoutCoachingInsight(
            adherenceTier = tier,
            adherencePercent = adherencePercent,
            headline = headline,
            recommendation = recommendation,
            suggestFitnessRetest = suggestRetest,
            nextProgram = nextProgram,
            voiceFeedback = voiceFeedback,
        )
    }

    private fun selectVoiceFeedback(
        tier: AdherenceTier,
        feeling: PostWorkoutFeeling?,
    ): CoachingVoiceFeedback = when (feeling) {
        PostWorkoutFeeling.TOO_EASY -> when (tier) {
            AdherenceTier.STRONG -> CoachingVoiceFeedback.SUGGEST_LEVEL_UP
            AdherenceTier.STEADY -> CoachingVoiceFeedback.SUGGEST_SWEET_SPOT
            AdherenceTier.PARTIAL -> CoachingVoiceFeedback.SUGGEST_REBUILD
        }

        PostWorkoutFeeling.JUST_RIGHT -> when (tier) {
            AdherenceTier.PARTIAL -> CoachingVoiceFeedback.SUGGEST_REBUILD
            AdherenceTier.STRONG, AdherenceTier.STEADY -> CoachingVoiceFeedback.SUGGEST_SWEET_SPOT
        }

        PostWorkoutFeeling.VERY_HARD -> when (tier) {
            AdherenceTier.PARTIAL -> CoachingVoiceFeedback.SUGGEST_REBUILD
            AdherenceTier.STRONG, AdherenceTier.STEADY -> CoachingVoiceFeedback.SUGGEST_CONSOLIDATE
        }

        null -> when (tier) {
            AdherenceTier.STRONG -> CoachingVoiceFeedback.STRONG_COMPLETE
            AdherenceTier.STEADY -> CoachingVoiceFeedback.SUGGEST_SWEET_SPOT
            AdherenceTier.PARTIAL -> CoachingVoiceFeedback.SUGGEST_REBUILD
        }
    }

    private fun buildHeadline(
        tier: AdherenceTier,
        adherencePercent: Int,
        feeling: PostWorkoutFeeling?,
    ): String = when {
        tier == AdherenceTier.STRONG && feeling == PostWorkoutFeeling.TOO_EASY ->
            "READY TO LEVEL UP · $adherencePercent% ADHERENCE"
        tier == AdherenceTier.STRONG && feeling == PostWorkoutFeeling.VERY_HARD ->
            "STRONG FINISH · $adherencePercent% ADHERENCE"
        tier == AdherenceTier.STRONG ->
            "EVERY BLOCK COMPLETED · $adherencePercent% ADHERENCE"
        tier == AdherenceTier.STEADY ->
            "SOLID EFFORT · $adherencePercent% ADHERENCE"
        else ->
            "GREAT START · $adherencePercent% COMPLETED"
    }

    private fun buildRecommendation(
        tier: AdherenceTier,
        feeling: PostWorkoutFeeling?,
        levelLabel: String?,
        isStaleAssessment: Boolean,
    ): String {
        val base = when {
            tier == AdherenceTier.PARTIAL ->
                "Every minute builds the habit. Next session, try a lighter intensity or Recovery Walk to keep your momentum comfortable."

            feeling == PostWorkoutFeeling.TOO_EASY && tier == AdherenceTier.STRONG ->
                if (levelLabel != null) {
                    "You completed every block comfortably at $levelLabel. Next time, bump intensity up one notch or retake the Fitness Assessment to unlock higher targets."
                } else {
                    "You completed every block with room to spare. Try stepping up one intensity tier or progressing to the next program below."
                }

            feeling == PostWorkoutFeeling.VERY_HARD ->
                "You pushed through a demanding session. Stay at this intensity for 2–3 more workouts to consolidate, and take an easy recovery walk next."

            feeling == PostWorkoutFeeling.JUST_RIGHT ->
                "Right in your sweet spot — challenging without burning out. Keep this rhythm going for steady progress."

            tier == AdherenceTier.STRONG ->
                "Outstanding consistency across every segment. Tell your coach how it felt below to fine-tune your next workout."

            else ->
                "Good work staying moving through the session. Share how today felt so we can tailor your next recommendation."
        }
        return if (isStaleAssessment && feeling != PostWorkoutFeeling.TOO_EASY) {
            "$base Your fitness assessment is over 90 days old — retake it when ready to refresh your level."
        } else {
            base
        }
    }

    private fun recommendNextProgram(
        currentProgramId: ProgramId,
        tier: AdherenceTier,
        feeling: PostWorkoutFeeling?,
        walkOnly: Boolean,
    ): NextProgramRecommendation {
        if (tier == AdherenceTier.PARTIAL || feeling == PostWorkoutFeeling.VERY_HARD) {
            return NextProgramRecommendation(
                programId = ProgramId("RECOVERY_WALK"),
                title = "RECOVERY WALK",
                reason = "Low-impact active recovery to keep your streak alive while your legs recharge.",
            )
        }

        val id = currentProgramId.value
        val progression = if (walkOnly) WALK_PROGRESSION else GENERAL_PROGRESSION
        val next = progression[id]
        if (next != null) return next

        return if (walkOnly) {
            NextProgramRecommendation(
                programId = ProgramId("GLUTE_BLAST"),
                title = "GLUTE BLAST",
                reason = "Build posterior-chain strength with structured walking hills.",
            )
        } else {
            NextProgramRecommendation(
                programId = ProgramId("ZONE_2"),
                title = "ZONE 2",
                reason = "Steady aerobic base work to support your next harder session.",
            )
        }
    }

    private val WALK_PROGRESSION = mapOf(
        "RECOVERY_WALK" to NextProgramRecommendation(
            ProgramId("POWER_WALK"),
            "POWER WALK",
            "Step up to brisk, structured walking intervals.",
        ),
        "QUICK_10" to NextProgramRecommendation(
            ProgramId("POWER_WALK"),
            "POWER WALK",
            "Extend your momentum into a full 30-minute walk.",
        ),
        "POWER_WALK" to NextProgramRecommendation(
            ProgramId("FAT_BURN"),
            "FAT BURN",
            "Add rolling inclines for higher sustained calorie output.",
        ),
        "FAT_BURN" to NextProgramRecommendation(
            ProgramId("GLUTE_BLAST"),
            "GLUTE BLAST",
            "Challenge your legs with progressive hill blocks.",
        ),
        "GLUTE_BLAST" to NextProgramRecommendation(
            ProgramId("SUMMIT"),
            "SUMMIT",
            "Take your hill strength into one signature progressive climb.",
        ),
    )

    private val GENERAL_PROGRESSION = mapOf(
        "RECOVERY_WALK" to NextProgramRecommendation(
            ProgramId("POWER_WALK"),
            "POWER WALK",
            "Ready to pick up the pace with structured walking.",
        ),
        "QUICK_10" to NextProgramRecommendation(
            ProgramId("FAT_BURN"),
            "FAT BURN",
            "Build on your 10-minute win with a full 30-minute session.",
        ),
        "POWER_WALK" to NextProgramRecommendation(
            ProgramId("FAT_BURN"),
            "FAT BURN",
            "Level up from steady walking into incline + push intervals.",
        ),
        "FAT_BURN" to NextProgramRecommendation(
            ProgramId("SWEAT_30"),
            "SWEAT 30",
            "Step into higher-tempo mixed intervals.",
        ),
        "GLUTE_BLAST" to NextProgramRecommendation(
            ProgramId("SUMMIT"),
            "SUMMIT",
            "Turn your hill strength into a sustained progressive climb.",
        ),
        "WALK_RUN" to NextProgramRecommendation(
            ProgramId("5K_READY"),
            "5K READY",
            "Progress from walk-run intervals into structured 5K prep.",
        ),
        "5K_READY" to NextProgramRecommendation(
            ProgramId("ENDURANCE"),
            "ENDURANCE",
            "Extend your steady aerobic running capacity.",
        ),
        "ENDURANCE" to NextProgramRecommendation(
            ProgramId("SPEED_LAB"),
            "SPEED LAB",
            "Sharpen top-end pace with progressive speed intervals.",
        ),
        "SWEAT_30" to NextProgramRecommendation(
            ProgramId("HIIT_20"),
            "HIIT 20",
            "Push peak output in a focused 20-minute sprint session.",
        ),
    )
}
