package com.echelon.console.data.fitos

import com.echelon.console.domain.FitnessAssessmentProtocol
import com.echelon.console.domain.InclineTenths
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FitOsFitnessResultAdapterTest {
    @Test
    fun `mapper translates valid gerkin, ebbeling, and cooper payloads into domain profile`() {
        val cooper = FitOsPayloadMapper.mapFitnessResult(
            FitOsFitnessResultPayload(
                protocol = "COOPER_6MIN",
                assessedAtMs = 1_750_000_000_000L,
                fitLevel = 7,
                vo2Max = 0f,
                hrMax = 185,
                thresholdPaceSecPerKm = 350,
                maxSafeInclinePct = 12.5f,
            ),
        )
        assertNotNull(cooper)
        assertEquals(FitnessAssessmentProtocol.COOPER_6MIN, cooper!!.protocol)
        assertEquals(7, cooper.fitLevel)
        assertNull(cooper.vo2Max)
        assertEquals(185, cooper.hrMaxBpm)
        assertEquals(350, cooper.thresholdPaceSecPerKm)
        assertEquals(InclineTenths(125), cooper.maxSafeInclineTenths)

        val ebbeling = FitOsPayloadMapper.mapFitnessResult(
            FitOsFitnessResultPayload(
                protocol = "EBBELING",
                assessedAtMs = 1_750_000_000_000L,
                fitLevel = 3,
                vo2Max = 30.2f,
                hrMax = 170,
                thresholdPaceSecPerKm = 520,
                maxSafeInclinePct = 7.0f,
            ),
        )
        assertNotNull(ebbeling)
        assertEquals(FitnessAssessmentProtocol.EBBELING, ebbeling!!.protocol)
        assertEquals(30.2f, ebbeling.vo2Max)
        assertEquals(InclineTenths(70), ebbeling.maxSafeInclineTenths)
    }

    @Test
    fun `mapper rejects malformed or out-of-range fitness payloads`() {
        val valid = FitOsFitnessResultPayload(
            protocol = "GERKIN",
            assessedAtMs = 1_750_000_000_000L,
            fitLevel = 5,
            vo2Max = 40f,
            hrMax = 180,
            thresholdPaceSecPerKm = 360,
            maxSafeInclinePct = 9.5f,
        )
        assertNull(FitOsPayloadMapper.mapFitnessResult(valid.copy(protocol = "  ")))
        assertNull(FitOsPayloadMapper.mapFitnessResult(valid.copy(assessedAtMs = 0L)))
        assertNull(FitOsPayloadMapper.mapFitnessResult(valid.copy(fitLevel = 0)))
        assertNull(FitOsPayloadMapper.mapFitnessResult(valid.copy(fitLevel = 11)))
        assertNull(FitOsPayloadMapper.mapFitnessResult(valid.copy(vo2Max = 5f)))
        assertNull(FitOsPayloadMapper.mapFitnessResult(valid.copy(hrMax = 90)))
        assertNull(FitOsPayloadMapper.mapFitnessResult(valid.copy(thresholdPaceSecPerKm = 60)))
        assertNull(FitOsPayloadMapper.mapFitnessResult(valid.copy(maxSafeInclinePct = -1f)))
    }

    @Test
    fun `adapter returns null when console api is older than v5`() = runTest {
        val fakeClient = FitnessFakeFitOsClient(
            apiVersion = 4,
            storedFitnessResult = FitOsFitnessResultPayload(
                protocol = "GERKIN",
                assessedAtMs = 1_750_000_000_000L,
                fitLevel = 6,
                vo2Max = 42f,
                hrMax = 185,
                thresholdPaceSecPerKm = 340,
                maxSafeInclinePct = 11f,
            ),
        )
        var capturedCallback: FitOsClientCallback? = null
        val adapter = FitOsEquipmentAdapter(
            clientFactory = FitOsClientFactory { cb ->
                capturedCallback = cb
                fakeClient
            },
            queryDispatcher = StandardTestDispatcher(testScheduler),
            scope = backgroundScope,
            nowElapsedRealtimeMillis = { 1_000L },
        )

        adapter.connect()
        capturedCallback!!.onServiceConnected()
        runCurrent()

        assertNull(adapter.currentFitnessProfile())
        assertEquals(0, fakeClient.fitnessResultCalls)
    }

    @Test
    fun `adapter reads fresh fitness result on each call for api v5 host`() = runTest {
        val fakeClient = FitnessFakeFitOsClient(
            apiVersion = 5,
            storedFitnessResult = FitOsFitnessResultPayload(
                protocol = "GERKIN",
                assessedAtMs = 1_750_000_000_000L,
                fitLevel = 8,
                vo2Max = 52f,
                hrMax = 190,
                thresholdPaceSecPerKm = 300,
                maxSafeInclinePct = 14f,
            ),
        )
        var capturedCallback: FitOsClientCallback? = null
        val adapter = FitOsEquipmentAdapter(
            clientFactory = FitOsClientFactory { cb ->
                capturedCallback = cb
                fakeClient
            },
            queryDispatcher = StandardTestDispatcher(testScheduler),
            scope = backgroundScope,
            nowElapsedRealtimeMillis = { 1_000L },
        )

        adapter.connect()
        capturedCallback!!.onServiceConnected()
        runCurrent()

        val first = adapter.currentFitnessProfile()
        assertNotNull(first)
        assertEquals(8, first!!.fitLevel)
        assertEquals(1, fakeClient.fitnessResultCalls)

        // Member signs out -> host returns null; adapter must not serve stale cached profile.
        fakeClient.storedFitnessResult = null
        assertNull(adapter.currentFitnessProfile())
        assertEquals(2, fakeClient.fitnessResultCalls)
    }

    private class FitnessFakeFitOsClient(
        private val apiVersion: Int,
        var storedFitnessResult: FitOsFitnessResultPayload?,
    ) : FitOsClient {
        var fitnessResultCalls = 0

        override fun connect() = Unit
        override fun disconnect() = Unit
        override fun getApiVersion(): Int = apiVersion
        override fun getConnectionState(): FitOsStatePayload = FitOsStatePayload(
            connectionStatus = "CONNECTED",
            equipmentType = "Run",
            controlState = 0,
        )
        override fun getSnapshot(): FitOsSnapshotPayload? = null
        override fun getLimits(): FitOsLimitsPayload? = null
        override fun getFitnessResult(): FitOsFitnessResultPayload? {
            fitnessResultCalls += 1
            return storedFitnessResult
        }
        override fun startRecordedSession() = Unit
        override fun endRecordedSession(upload: Boolean) = Unit
        override fun startWorkout() = Unit
        override fun stopWorkout() = Unit
        override fun setSpeed(speed: Double) = Unit
        override fun setIncline(level: Int) = Unit
    }
}
