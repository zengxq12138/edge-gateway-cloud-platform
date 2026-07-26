package com.example.iot.gateway.application

import com.example.iot.gateway.domain.DeviceDriver
import com.example.iot.gateway.domain.DeviceState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.slf4j.LoggerFactory

class DevicePollingService(
    private val deviceId: String,
    private val gatewayId: String,
    private val driver: DeviceDriver,
    private val pollIntervalMs: Long,
    private val reconnectDelayMs: Long,
    private val onState: (DeviceState) -> Unit = {},
) {
    private val logger = LoggerFactory.getLogger(javaClass)
    private var pollingJob: Job? = null

    fun start(scope: CoroutineScope) {
        check(pollingJob == null) { "Polling service is already running" }
        pollingJob = scope.launch {
            var lastState: DeviceState? = null
            while (isActive) {
                try {
                    val currentState = driver.readState()
                    if (lastState?.online != true || lastState.properties != currentState.properties) {
                        logger.info("Device {} state: {}", deviceId, currentState.properties)
                    }
                    lastState = currentState
                    onState(currentState)
                    delay(pollIntervalMs)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    if (lastState?.online != false) {
                        logger.warn("Device {} is offline: {}", deviceId, error.message)
                    }
                    val offlineState = DeviceState(
                        deviceId = deviceId,
                        gatewayId = gatewayId,
                        online = false,
                        properties = lastState?.properties.orEmpty(),
                    )
                    lastState = offlineState
                    onState(offlineState)
                    delay(reconnectDelayMs)
                }
            }
        }
    }

    suspend fun stop() {
        pollingJob?.cancel()
        pollingJob?.join()
        pollingJob = null
    }
}
