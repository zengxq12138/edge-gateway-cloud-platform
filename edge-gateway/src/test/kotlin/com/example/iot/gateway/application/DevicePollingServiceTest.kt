package com.example.iot.gateway.application

import com.example.iot.gateway.domain.DeviceCommand
import com.example.iot.gateway.domain.DeviceDriver
import com.example.iot.gateway.domain.DeviceState
import com.example.iot.gateway.domain.DeviceValue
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
        assertTrue(driver.readCalls >= 3)
        service.stop()
    }

    private class RecoveringDriver : DeviceDriver {
        override val deviceId: String = "relay-001"
        var readCalls = 0

        override suspend fun readState(): DeviceState {
            readCalls++
            if (readCalls == 2) error("simulated disconnect")
            return DeviceState(
                deviceId = "relay-001",
                gatewayId = "gateway-001",
                online = true,
                properties = mapOf("relay.1" to DeviceValue.BooleanValue(false)),
            )
        }

        override suspend fun execute(command: DeviceCommand): DeviceState = error("not used")
    }
}
