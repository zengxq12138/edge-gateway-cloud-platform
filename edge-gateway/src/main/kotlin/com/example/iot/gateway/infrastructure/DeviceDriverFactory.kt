package com.example.iot.gateway.infrastructure

import com.example.iot.gateway.application.driver.RelayDeviceDriverProvider
import com.example.iot.gateway.config.GatewayConfig
import com.example.iot.gateway.domain.DeviceDriver
import com.example.iot.gateway.infrastructure.modbus.ModbusRtuProtocolProvider
import com.example.iot.gateway.infrastructure.modbus.ModbusTcpProtocolProvider
import com.example.iot.gateway.infrastructure.protocol.ProtocolConnection
import com.example.iot.gateway.infrastructure.protocol.ProtocolProvider

class DeviceDriverFactory(
    protocolProviders: List<ProtocolProvider>,
    driverProviders: List<DeviceDriverProvider>,
) {
    private val protocolProviders = protocolProviders.associateUniqueBy(
        key = ProtocolProvider::protocol,
        description = "protocol",
    )
    private val driverProviders = driverProviders.associateUniqueBy(
        key = DeviceDriverProvider::driver,
        description = "driver",
    )

    fun create(config: GatewayConfig): DeviceRuntime {
        val connections = config.connections.associate { definition ->
            val provider = protocolProviders[definition.protocol]
                ?: error("Unsupported protocol: ${definition.protocol}")
            definition.connectionId to provider.createConnection(definition)
        }
        val drivers = config.devices.associate { definition ->
            val connection = connections.getValue(definition.connectionId)
            val provider = driverProviders[definition.driver]
                ?: error("Unsupported driver: ${definition.driver}")
            definition.deviceId to provider.create(
                gatewayId = config.gateway.id,
                definition = definition,
                dataAccess = connection.createDataAccess(definition),
            )
        }

        return DeviceRuntime(drivers, connections.values.toList())
    }

    companion object {
        fun builtIn(): DeviceDriverFactory = DeviceDriverFactory(
            protocolProviders = listOf(
                ModbusTcpProtocolProvider(),
                ModbusRtuProtocolProvider(),
            ),
            driverProviders = listOf(RelayDeviceDriverProvider()),
        )
    }
}

class DeviceRuntime internal constructor(
    private val drivers: Map<String, DeviceDriver>,
    private val connections: List<ProtocolConnection>,
) {
    fun driver(deviceId: String): DeviceDriver =
        drivers[deviceId] ?: error("Unknown device: $deviceId")

    suspend fun close() {
        var firstFailure: Throwable? = null
        connections.asReversed().forEach { connection ->
            runCatching { connection.close() }
                .onFailure { error -> if (firstFailure == null) firstFailure = error }
        }
        firstFailure?.let { throw it }
    }
}

private fun <T, K> List<T>.associateUniqueBy(
    key: (T) -> K,
    description: String,
): Map<K, T> {
    val result = associateBy(key)
    require(result.size == size) { "$description provider values must be unique" }
    return result
}
