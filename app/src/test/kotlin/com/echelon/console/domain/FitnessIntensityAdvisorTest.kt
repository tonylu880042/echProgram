package com.echelon.console.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FitnessIntensityAdvisorTest {
    private val nowMillis = 1_750_000_000_000L
    private val recentAssessedAt = nowMillis - 7L * 24 * 60 * 60 * 1000
    private val staleAssessedAt = nowMillis - 120L * 24 * 60 * 60 * 1000

    private val capabilities = DeviceCapabilities(
        duration = DurationLimits(DurationMinutes(10), DurationMinutes(90), DurationMinutes(5)),
        speed = SpeedRange(SpeedTenths(20), SpeedTenths(120)),
        incline = InclineRange(InclineTenths(0), InclineTenths(150)),
    )

    @Test
    fun `ebbeling walk-only test caps max speed to walk-safe envelope and incline to maxSafeIncline`() {
        val profile = FitnessAssessmentProfile(
            protocol = FitnessAssessmentProtocol.EBBELING,
            assessedAtMillis = recentAssessedAt,
            fitLevel = 2,
            vo2Max = 27.5f,
            hrMaxBpm = 175,
            thresholdPaceSecPerKm = 420, // ~5.3 mph if treated as running, which is unsafe for walk-only!
            maxSafeInclineTenths = InclineTenths(60), // 6.0%
        )
        val detail = sampleDetail(
            maxSpeed = SpeedTenths(80),
            maxIncline = InclineTenths(120),
            focus = PlanFocus.MORE_SPEED,
        )

        val suggestion = FitnessIntensityAdvisor.suggestPlanSettings(
            detail = detail,
            profile = profile,
            capabilities = capabilities,
            nowEpochMillis = nowMillis,
        )

        assertFalse(suggestion.isStale)
        assertEquals(PlanIntensity.LOW, suggestion.settings.intensity)
        assertEquals(InclineTenths(60), suggestion.settings.maxIncline)
        assertTrue(
            "Ebbeling should cap suggested maxSpeed to walk-safe 4.5 mph",
            suggestion.settings.maxSpeed.value <= 45,
        )
        assertEquals(PlanFocus.BALANCED, suggestion.settings.focus)
        assertTrue(suggestion.settings.adaptToYou)
    }

    @Test
    fun `ebbeling walk-only test does not auto-suggest a 5k running baseline pace`() {
        val profile = FitnessAssessmentProfile(
            protocol = FitnessAssessmentProtocol.EBBELING,
            assessedAtMillis = recentAssessedAt,
            fitLevel = 5,
            vo2Max = 38.0f,
            hrMaxBpm = 180,
            thresholdPaceSecPerKm = 420,
            maxSafeInclineTenths = InclineTenths(95),
        )

        val baseline = FitnessIntensityAdvisor.suggestFiveKBaselinePace(
            profile = profile,
            effectiveSpeedCap = SpeedTenths(60),
            nowEpochMillis = nowMillis,
        )

        assertNull(baseline)
    }

    @Test
    fun `gerkin high-fitness test suggests high intensity and scales max speed upward within machine cap`() {
        val profile = FitnessAssessmentProfile(
            protocol = FitnessAssessmentProtocol.GERKIN,
            assessedAtMillis = recentAssessedAt,
            fitLevel = 9,
            vo2Max = 56.0f,
            hrMaxBpm = 190,
            thresholdPaceSecPerKm = 270, // ~8.3 mph
            maxSafeInclineTenths = InclineTenths(150),
        )
        val detail = sampleDetail(maxSpeed = SpeedTenths(60), maxIncline = InclineTenths(120))

        val suggestion = FitnessIntensityAdvisor.suggestPlanSettings(
            detail = detail,
            profile = profile,
            capabilities = capabilities,
            nowEpochMillis = nowMillis,
        )

        assertFalse(suggestion.isStale)
        assertEquals(PlanIntensity.HIGH, suggestion.settings.intensity)
        assertTrue(suggestion.settings.maxSpeed.value > detail.defaultSettings.maxSpeed.value)
        assertEquals(InclineTenths(120), suggestion.settings.maxIncline)
    }

    @Test
    fun `cooper test suggests 5k baseline pace with test flow source within safe bounds`() {
        val profile = FitnessAssessmentProfile(
            protocol = FitnessAssessmentProtocol.COOPER_6MIN,
            assessedAtMillis = recentAssessedAt,
            fitLevel = 7,
            vo2Max = null,
            hrMaxBpm = 185,
            thresholdPaceSecPerKm = 360, // 10 km/h = 6.21 mph -> 78% ≈ 4.8 mph
            maxSafeInclineTenths = InclineTenths(125),
        )

        val baseline = FitnessIntensityAdvisor.suggestFiveKBaselinePace(
            profile = profile,
            effectiveSpeedCap = SpeedTenths(60),
            nowEpochMillis = nowMillis,
        )

        assertNotNull(baseline)
        assertEquals(FiveKReadyBaselineSource.TEST_FLOW, baseline!!.source)
        assertTrue(baseline.speed.value in 29..60)
    }

    @Test
    fun `stale assessment over 90 days caps intensity at medium and never scales speed above baseline`() {
        val profile = FitnessAssessmentProfile(
            protocol = FitnessAssessmentProtocol.GERKIN,
            assessedAtMillis = staleAssessedAt,
            fitLevel = 10,
            vo2Max = 62.0f,
            hrMaxBpm = 190,
            thresholdPaceSecPerKm = 240,
            maxSafeInclineTenths = InclineTenths(150),
        )
        val detail = sampleDetail(maxSpeed = SpeedTenths(60), maxIncline = InclineTenths(120))

        val suggestion = FitnessIntensityAdvisor.suggestPlanSettings(
            detail = detail,
            profile = profile,
            capabilities = capabilities,
            nowEpochMillis = nowMillis,
        )

        assertTrue(suggestion.isStale)
        assertEquals(PlanIntensity.MEDIUM, suggestion.settings.intensity)
        assertTrue(suggestion.settings.maxSpeed.value <= detail.defaultSettings.maxSpeed.value)
    }

    @Test
    fun `zone2 target suggestion derives 60 to 70 percent of assessed hrMax`() {
        val profile = FitnessAssessmentProfile(
            protocol = FitnessAssessmentProtocol.GERKIN,
            assessedAtMillis = recentAssessedAt,
            fitLevel = 6,
            vo2Max = 43.0f,
            hrMaxBpm = 180,
            thresholdPaceSecPerKm = 360,
            maxSafeInclineTenths = InclineTenths(110),
        )

        val (lower, upper) = FitnessIntensityAdvisor.suggestZone2Target(profile)

        assertEquals(108, lower)
        assertEquals(126, upper)
    }

    @Test
    fun `scaleProfileSegments scales working blocks while protecting warm up and cool down`() {
        val highProfile = FitnessAssessmentProfile(
            protocol = FitnessAssessmentProtocol.COOPER_6MIN,
            assessedAtMillis = recentAssessedAt,
            fitLevel = 9,
            vo2Max = null,
            hrMaxBpm = 190,
            thresholdPaceSecPerKm = 280,
            maxSafeInclineTenths = InclineTenths(150),
        )
        val segments = listOf(
            ProgramSegmentSummary("Warm Up", DurationMinutes(5), SpeedTenths(30), InclineTenths(10), EffortLevel.EASY),
            ProgramSegmentSummary("Push", DurationMinutes(5), SpeedTenths(50), InclineTenths(40), EffortLevel.HARD),
            ProgramSegmentSummary("Cool Down", DurationMinutes(5), SpeedTenths(28), InclineTenths(0), EffortLevel.EASY),
        )
        val settings = PlanSettings(
            duration = DurationMinutes(15),
            intensity = PlanIntensity.HIGH,
            focus = PlanFocus.BALANCED,
            maxSpeed = SpeedTenths(80),
            maxIncline = InclineTenths(120),
            adaptToYou = true,
        )

        val scaled = FitnessIntensityAdvisor.scaleProfileSegments(
            segments = segments,
            settings = settings,
            profile = highProfile,
            nowEpochMillis = nowMillis,
        )

        assertEquals(3, scaled.size)
        assertTrue("Warm Up must not scale up", scaled[0].speed.value <= 30)
        assertTrue("Push should scale up for fitLevel 9 + HIGH", scaled[1].speed.value > 50)
        assertTrue("Cool Down must not scale up", scaled[2].speed.value <= 28)
        assertTrue(scaled.all { it.speed.value <= settings.maxSpeed.value })
        assertTrue(scaled.all { it.incline.value <= settings.maxIncline.value })
    }

    @Test
    fun `scaleProfileSegments returns original segments when fitness profile is null`() {
        val segments = listOf(
            ProgramSegmentSummary("Push", DurationMinutes(5), SpeedTenths(50), InclineTenths(40), EffortLevel.HARD),
        )
        val settings = PlanSettings(
            duration = DurationMinutes(5),
            intensity = PlanIntensity.HIGH,
            focus = PlanFocus.MORE_SPEED,
            maxSpeed = SpeedTenths(80),
            maxIncline = InclineTenths(120),
            adaptToYou = true,
        )

        val scaled = FitnessIntensityAdvisor.scaleProfileSegments(
            segments = segments,
            settings = settings,
            profile = null,
            nowEpochMillis = nowMillis,
        )

        assertEquals(segments, scaled)
    }

    @Test
    fun `projectProfileSegments clamps targets when adaptToYou is off and scales when on`() {
        val highProfile = FitnessAssessmentProfile(
            protocol = FitnessAssessmentProtocol.GERKIN,
            assessedAtMillis = recentAssessedAt,
            fitLevel = 9,
            vo2Max = 55f,
            hrMaxBpm = 190,
            thresholdPaceSecPerKm = 280,
            maxSafeInclineTenths = InclineTenths(150),
        )
        val segments = listOf(
            ProgramSegmentSummary("Push", DurationMinutes(5), SpeedTenths(50), InclineTenths(80), EffortLevel.HARD),
        )
        val cappedOff = PlanSettings(
            duration = DurationMinutes(5),
            intensity = PlanIntensity.HIGH,
            focus = PlanFocus.BALANCED,
            maxSpeed = SpeedTenths(40),
            maxIncline = InclineTenths(50),
            adaptToYou = false,
        )
        val projectedOff = FitnessIntensityAdvisor.projectProfileSegments(
            segments = segments,
            settings = cappedOff,
            profile = highProfile,
            nowEpochMillis = nowMillis,
        )
        assertEquals(SpeedTenths(40), projectedOff.single().speed)
        assertEquals(InclineTenths(50), projectedOff.single().incline)

        val adaptedOn = cappedOff.copy(maxSpeed = SpeedTenths(80), maxIncline = InclineTenths(120), adaptToYou = true)
        val projectedOn = FitnessIntensityAdvisor.projectProfileSegments(
            segments = segments,
            settings = adaptedOn,
            profile = highProfile,
            nowEpochMillis = nowMillis,
        )
        assertTrue(projectedOn.single().speed.value > 50)
    }

    private fun sampleDetail(
        maxSpeed: SpeedTenths,
        maxIncline: InclineTenths,
        focus: PlanFocus = PlanFocus.BALANCED,
    ): ProgramDetail = ProgramDetail(
        programId = ProgramId("FAT_BURN"),
        title = "FAT BURN",
        promise = "Test promise",
        supportedDurations = listOf(DurationMinutes(20), DurationMinutes(30), DurationMinutes(45)),
        speedRange = SpeedRange(SpeedTenths(28), maxSpeed),
        inclineRange = InclineRange(InclineTenths(10), maxIncline),
        profile = listOf(
            ProgramSegmentSummary("Warm Up", DurationMinutes(5), SpeedTenths(30), InclineTenths(10), EffortLevel.EASY),
            ProgramSegmentSummary("Push", DurationMinutes(20), SpeedTenths(45), InclineTenths(50), EffortLevel.HARD),
            ProgramSegmentSummary("Cool Down", DurationMinutes(5), SpeedTenths(28), InclineTenths(0), EffortLevel.EASY),
        ),
        defaultSettings = PlanSettings(
            duration = DurationMinutes(30),
            intensity = PlanIntensity.MEDIUM,
            focus = focus,
            maxSpeed = maxSpeed,
            maxIncline = maxIncline,
            adaptToYou = true,
        ),
    )
}
