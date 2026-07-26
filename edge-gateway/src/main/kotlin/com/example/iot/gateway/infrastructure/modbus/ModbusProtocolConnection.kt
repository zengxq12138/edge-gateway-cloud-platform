package com.example.iot.gateway.infrastructure.modbus

import com.digitalpetri.modbus.exceptions.ModbusCrcException
import com.digitalpetri.modbus.exceptions.ModbusResponseException
import com.example.iot.gateway.config.DeviceDefinition
import com.example.iot.gateway.domain.DeviceDataAccess
import com.example.iot.gateway.domain.DeviceValue
import com.example.iot.gateway.domain.RelayProperties
import com.example.iot.gateway.infrastructure.protocol.ProtocolConnection
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.TimeoutException

class ModbusProtocolConnection(
    override val connectionId: String,
    private val client: ModbusClient,
) : ProtocolConnection {
    private val requestMutex = Mutex()
    private var closed = false

    override fun createDataAccess(device: DeviceDefinition): DeviceDataAccess {
        val unitId = device.settings.int("unitId")
        val relayStartAddress = device.settings.int("relayStartAddress")
        val relayQuantity = device.settings.int("relayQuantity")
        require(unitId in 1..247) { "unitId must be between 1 and 247" }
        require(relayStartAddress >= 0) { "relayStartAddress must not be negative" }
        require(relayQuantity > 0) { "relayQuantity must be positive" }
        require(relayStartAddress + relayQuantity <= 65_536) { "Invalid coil address range" }

        return ModbusRelayDataAccess(
            connection = this,
            unitId = unitId,
            relayStartAddress = relayStartAddress,
            relayQuantity = relayQuantity,
        )
    }

    internal suspend fun readCoils(
        unitId: Int,
        startAddress: Int,
        quantity: Int,
    ): List<Boolean> = executeRequest {
        client.readCoils(unitId, startAddress, quantity)
    }

    internal suspend fun writeSingleCoil(
        unitId: Int,
        address: Int,
        on: Boolean,
    ) {
        executeRequest {
            client.writeSingleCoil(unitId, address, on)
        }
    }

    override suspend fun close() {
        requestMutex.withLock {
            if (!closed) {
                closed = true
                client.disconnect()
            }
        }
    }

    private suspend fun <T> executeRequest(block: suspend () -> T): T =
        requestMutex.withLock {
            check(!closed) { "Connection $connectionId is closed" }
            try {
                client.connect()
                block()
            } catch (error: Exception) {
                if (error.requiresReconnect()) {
                    runCatching { client.disconnect() }
                }
                throw error
            }
        }
}

private fun Exception.requiresReconnect(): Boolean =
    this !is TimeoutException &&
        this !is ModbusResponseException &&
        this !is ModbusCrcException

private class ModbusRelayDataAccess(
    private val connection: ModbusProtocolConnection,
    private val unitId: Int,
    private val relayStartAddress: Int,
    private val relayQuantity: Int,
) : DeviceDataAccess {
    private val propertyAddresses = (1..relayQuantity).associate { channel ->
        RelayProperties.channel(channel) to relayStartAddress + channel - 1
    }

    override suspend fun read(properties: Set<String>): Map<String, DeviceValue> {
        require(propertyAddresses.keys.containsAll(properties)) { "Unknown relay property requested" }
        val values = connection.readCoils(unitId, relayStartAddress, relayQuantity)
        return properties.associateWith { property ->
            val address = propertyAddresses.getValue(property)
            DeviceValue.BooleanValue(values[address - relayStartAddress])
        }
    }

    override suspend fun write(property: String, value: DeviceValue) {
        val address = propertyAddresses[property] ?: error("Unknown relay property: $property")
        val on = (value as? DeviceValue.BooleanValue)?.value
            ?: error("$property must be a boolean")
        connection.writeSingleCoil(unitId, address, on)
    }
}
