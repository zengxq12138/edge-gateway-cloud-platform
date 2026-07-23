package com.example.iot.gateway.infrastructure.modbus

import com.example.iot.gateway.config.ModbusDeviceSettings
import com.example.iot.gateway.config.RelayMapping
import com.example.iot.gateway.domain.DeviceCommand
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ModbusRelayDriverTest {
    private val settings = ModbusDeviceSettings(
        deviceId = "relay-001",
        productKey = "relay-4ch",
        driver = "modbus-tcp-relay",
        host = "localhost",
        port = 1502,
        unitId = 1,
        pollIntervalMs = 1_000,
        reconnectDelayMs = 2_000,
        requestTimeoutMs = 2_000,
        mapping = RelayMapping(relayStartAddress = 10, relayQuantity = 4),
    )

    @Test
    fun `maps channel one to the configured first coil and confirms the write`() = runTest {
        val client = FakeModbusClient()
        val driver = ModbusRelayDriver("gateway-001", settings, client)

        driver.connect()
        val result = driver.execute(command(channel = 1, on = true))

        assertEquals(Triple(1, 10, true), client.lastWrite)
        assertTrue(result.channels.single { it.channel == 1 }.on)
    }

    @Test
    fun `maps channel four to the fourth configured coil`() = runTest {
        val client = FakeModbusClient()
        val driver = ModbusRelayDriver("gateway-001", settings, client)

        driver.connect()
        driver.execute(command(channel = 4, on = true))

        assertEquals(Triple(1, 13, true), client.lastWrite)
    }

    @Test
    fun `rejects a channel outside the profile`() = runTest {
        val driver = ModbusRelayDriver("gateway-001", settings, FakeModbusClient())

        assertFailsWith<IllegalArgumentException> {
            driver.execute(command(channel = 5, on = true))
        }
    }

    private fun command(channel: Int, on: Boolean) = DeviceCommand(
        commandId = "cmd-test",
        deviceId = "relay-001",
        type = DeviceCommand.Type.SET_RELAY,
        channel = channel,
        on = on,
    )

    private class FakeModbusClient : ModbusClient {
        private val coils = MutableList(32) { false }
        var lastWrite: Triple<Int, Int, Boolean>? = null

        override suspend fun connect() = Unit

        override suspend fun readCoils(
            unitId: Int,
            startAddress: Int,
            quantity: Int,
        ): List<Boolean> = coils.subList(startAddress, startAddress + quantity).toList()

        override suspend fun writeSingleCoil(unitId: Int, address: Int, on: Boolean) {
            coils[address] = on
            lastWrite = Triple(unitId, address, on)
        }

        override suspend fun disconnect() = Unit
    }
}
