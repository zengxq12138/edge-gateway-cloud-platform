package com.example.iot.gateway.infrastructure.modbus

import com.example.iot.gateway.config.ConfigSection
import com.example.iot.gateway.config.DeviceDefinition
import com.example.iot.gateway.domain.DeviceValue
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import java.util.concurrent.TimeoutException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ModbusProtocolConnectionTest {
    @Test
    fun `serializes requests from devices sharing one connection`() = runTest {
        val client = RecordingModbusClient()
        val connection = ModbusProtocolConnection("rs485-main", client)
        val first = connection.createDataAccess(device("relay-001", unitId = 1))
        val second = connection.createDataAccess(device("relay-002", unitId = 2))

        try {
            coroutineScope {
                listOf(
                    async { first.read(setOf("relay.1")) },
                    async { second.read(setOf("relay.1")) },
                ).awaitAll()
            }

            assertEquals(1, client.maxConcurrentRequests)
            assertEquals(listOf(1, 2), client.readUnitIds.sorted())
        } finally {
            connection.close()
        }
    }

    @Test
    fun `maps a logical relay property to its unit and coil address`() = runTest {
        val client = RecordingModbusClient()
        val connection = ModbusProtocolConnection("rs485-main", client)
        val access = connection.createDataAccess(device("relay-002", unitId = 2))

        try {
            access.write("relay.2", DeviceValue.BooleanValue(true))

            assertEquals(Triple(2, 11, true), client.lastWrite)
        } finally {
            connection.close()
        }
    }

    @Test
    fun `does not close a shared connection when one slave times out`() = runTest {
        val client = RecordingModbusClient()
        val connection = ModbusProtocolConnection("rs485-main", client)
        val access = connection.createDataAccess(device("relay-001", unitId = 1))
        client.nextReadFailure = TimeoutException("slave did not respond")

        assertFailsWith<TimeoutException> {
            access.read(setOf("relay.1"))
        }
        assertEquals(0, client.disconnectCalls)

        connection.close()
        assertEquals(1, client.disconnectCalls)
    }

    private fun device(deviceId: String, unitId: Int) = DeviceDefinition(
        deviceId = deviceId,
        productKey = "relay-4ch",
        driver = "relay",
        connectionId = "rs485-main",
        pollIntervalMs = 1_000,
        reconnectDelayMs = 2_000,
        settings = ConfigSection.from(
            mapOf(
                "unitId" to unitId,
                "relayStartAddress" to 10,
                "relayQuantity" to 4,
            ),
            "settings",
        ),
    )

    private class RecordingModbusClient : ModbusClient {
        var maxConcurrentRequests = 0
        val readUnitIds = mutableListOf<Int>()
        var lastWrite: Triple<Int, Int, Boolean>? = null
        var nextReadFailure: Exception? = null
        var disconnectCalls = 0
        private var concurrentRequests = 0
        private var connected = false

        override suspend fun connect() {
            connected = true
        }

        override suspend fun readCoils(
            unitId: Int,
            startAddress: Int,
            quantity: Int,
        ): List<Boolean> {
            check(connected)
            concurrentRequests++
            maxConcurrentRequests = maxOf(maxConcurrentRequests, concurrentRequests)
            return try {
                nextReadFailure?.let { failure ->
                    nextReadFailure = null
                    throw failure
                }
                readUnitIds += unitId
                delay(10)
                List(quantity) { false }
            } finally {
                concurrentRequests--
            }
        }

        override suspend fun writeSingleCoil(unitId: Int, address: Int, on: Boolean) {
            check(connected)
            lastWrite = Triple(unitId, address, on)
        }

        override suspend fun disconnect() {
            connected = false
            disconnectCalls++
        }
    }
}
