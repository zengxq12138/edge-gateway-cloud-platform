package com.example.iot.gateway.application

import com.example.iot.gateway.domain.DeviceCommand
import com.example.iot.gateway.domain.DeviceDriver
import com.example.iot.gateway.domain.DeviceState
import com.example.iot.gateway.domain.RelayChannelState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class DevicePollingServiceTest {
    @Test
    fun `marks a failed read offline and reconnects`() = runTest {
        val driver = RecoveringDriver()
        val states = mutableListOf<DeviceState>()
        val service = DevicePollingService(
            deviceId = "relay-001",
            gatewayId = "gateway-001",
            driver = driver,
            pollIntervalMs = 100,
            reconnectDelayMs = 200,
            onState = states::add,
        )

        service.start(backgroundScope)
        runCurrent()
        advanceTimeBy(100)
        runCurrent()
        advanceTimeBy(200)
        runCurrent()

        assertEquals(listOf(true, false, true), states.take(3).map { it.online })
        assertTrue(driver.connectCalls >= 3)
        assertTrue(driver.disconnectCalls >= 1)
        service.stop()
    }

    private class RecoveringDriver : DeviceDriver {
        var connectCalls = 0
        var disconnectCalls = 0
        private var reads = 0

        override suspend fun connect() {
            connectCalls++
        }

        override suspend fun readState(): DeviceState {
            reads++
            if (reads == 2) error("simulated disconnect")
            return DeviceState(
                deviceId = "relay-001",
                gatewayId = "gateway-001",
                online = true,
                channels = listOf(RelayChannelState(1, false)),
            )
        }

        override suspend fun execute(command: DeviceCommand): DeviceState = error("not used")

        override suspend fun disconnect() {
            disconnectCalls++
        }
    }
}
