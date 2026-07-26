package com.example.iot.gateway.application.driver

import com.example.iot.gateway.domain.DeviceCommand
import com.example.iot.gateway.domain.DeviceDataAccess
import com.example.iot.gateway.domain.DeviceValue
import com.example.iot.gateway.domain.RelayProperties
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class RelayDeviceDriverTest {
    @Test
    fun `maps channel one to its logical property and confirms the write`() = runTest {
        val access = FakeDeviceDataAccess()
        val driver = RelayDeviceDriver(
            deviceId = "relay-001",
            gatewayId = "gateway-001",
            relayQuantity = 4,
            dataAccess = access,
        )

        val result = driver.execute(command(channel = 1, on = true))

        assertEquals(
            RelayProperties.channel(1) to DeviceValue.BooleanValue(true),
            access.lastWrite,
        )
        assertEquals(
            DeviceValue.BooleanValue(true),
            result.properties[RelayProperties.channel(1)],
        )
    }

    @Test
    fun `maps channel four to the fourth logical property`() = runTest {
        val access = FakeDeviceDataAccess()
        val driver = RelayDeviceDriver("relay-001", "gateway-001", 4, access)

        driver.execute(command(channel = 4, on = true))

        assertEquals(RelayProperties.channel(4), access.lastWrite?.first)
    }

    @Test
    fun `rejects a channel outside the profile`() = runTest {
        val driver = RelayDeviceDriver("relay-001", "gateway-001", 4, FakeDeviceDataAccess())

        assertFailsWith<IllegalArgumentException> {
            driver.execute(command(channel = 5, on = true))
        }
    }

    private fun command(channel: Int, on: Boolean): DeviceCommand =
        DeviceCommand.setRelay(
            commandId = "cmd-test",
            deviceId = "relay-001",
            channel = channel,
            on = on,
        )

    private class FakeDeviceDataAccess : DeviceDataAccess {
        private val values: MutableMap<String, DeviceValue> = (1..4).associate {
            RelayProperties.channel(it) to DeviceValue.BooleanValue(false)
        }.toMutableMap()
        var lastWrite: Pair<String, DeviceValue>? = null

        override suspend fun read(properties: Set<String>): Map<String, DeviceValue> =
            properties.associateWith(values::getValue)

        override suspend fun write(property: String, value: DeviceValue) {
            values[property] = value
            lastWrite = property to value
        }
    }
}
