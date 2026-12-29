package com.echelon.console.data.fitos

import android.content.Context
import com.ucare.fitosequipmentsdk.EquipmentLimits
import com.ucare.fitosequipmentsdk.EquipmentServiceClient
import com.ucare.fitosequipmentsdk.EquipmentSnapshot
import com.ucare.fitosequipmentsdk.EquipmentState
import com.ucare.fitosequipmentsdk.FitnessResult

internal class AndroidFitOsClientFactory(
    private val context: Context,
) : FitOsClientFactory {
    override fun create(callback: FitOsClientCallback): FitOsClient =
        AndroidFitOsClient(context, callback)
}

private class AndroidFitOsClient(
    context: Context,
    callback: FitOsClientCallback,
) : FitOsClient {
    private val serviceClient = EquipmentServiceClient(
        context,
        object : EquipmentServiceClient.Callback() {
            override fun onServiceConnected() = callback.onServiceConnected()

            override fun onServiceDisconnected() = callback.onServiceDisconnected()

            override fun onServiceUnavailable(reason: Int) = callback.onServiceUnavailable(reason)

            override fun onConnectionStateChanged(state: EquipmentState) {
                callback.onConnectionStateChanged(state.toPayload())
            }

            override fun onEquipmentDataChanged(snapshot: EquipmentSnapshot) {
                callback.onEquipmentDataChanged(snapshot.toPayload())
            }

            override fun onControlStateChanged(controlState: Int) {
                callback.onControlStateChanged(controlState)
            }
        },
    )

    override fun connect() = serviceClient.connect()

    override fun disconnect() = serviceClient.disconnect()

    override fun getApiVersion(): Int = serviceClient.getApiVersion()

    override fun getConnectionState(): FitOsStatePayload? = serviceClient.getConnectionState()?.toPayload()

    override fun getSnapshot(): FitOsSnapshotPayload? = serviceClient.getSnapshot()?.toPayload()

    override fun getLimits(): FitOsLimitsPayload? = serviceClient.getLimits()?.toPayload()

    override fun getFitnessResult(): FitOsFitnessResultPayload? =
        serviceClient.fitnessResult?.toPayload()

    override fun startRecordedSession() = serviceClient.startRecordedSession()

    override fun endRecordedSession(upload: Boolean) = serviceClient.endRecordedSession(upload)

    override fun startWorkout() = serviceClient.startWorkout()

    override fun stopWorkout() = serviceClient.stopWorkout()

    override fun setSpeed(speed: Double) = serviceClient.setSpeed(speed)

    override fun setIncline(level: Int) = serviceClient.setIncline(level)
}

private fun EquipmentState.toPayload(): FitOsStatePayload = FitOsStatePayload(
    connectionStatus = connectionStatus,
    equipmentType = equipmentType,
    runType = runType,
    deviceName = deviceName,
    controlState = controlState,
    isMetric = isMetric,
    isBindDevice = isBindDevice,
)

private fun EquipmentSnapshot.toPayload(): FitOsSnapshotPayload = FitOsSnapshotPayload(
    timeElapsed = timeElapsed,
    speed = speed,
    hr = hr,
    distance = distance,
    calories = calories,
    incline = incline,
    elapsedRealtimeMillis = elapsedRealtimeMillis,
)

private fun EquipmentLimits.toPayload(): FitOsLimitsPayload = FitOsLimitsPayload(
    runInclineMin = runInclineMin,
    runInclineMax = runInclineMax,
    runSpeedMinKmh = runSpeedMinKmh,
    runSpeedMaxKmh = runSpeedMaxKmh,
)

private fun FitnessResult.toPayload(): FitOsFitnessResultPayload = FitOsFitnessResultPayload(
    protocol = protocol,
    assessedAtMs = assessedAtMs,
    fitLevel = fitLevel,
    vo2Max = vo2Max,
    hrMax = hrMax,
    thresholdPaceSecPerKm = thresholdPaceSecPerKm,
    maxSafeInclinePct = maxSafeInclinePct,
)
