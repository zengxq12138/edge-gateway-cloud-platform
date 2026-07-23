package com.example.iot.gateway.config

data class GatewayConfig(
    val gateway: GatewaySettings,
    val mqtt: MqttSettings,
    val devices: List<ModbusDeviceSettings>,
)

data class GatewaySettings(val id: String)

data class MqttSettings(
    val host: String,
    val port: Int,
    val clientId: String,
)

data class ModbusDeviceSettings(
    val deviceId: String,
    val productKey: String,
    val driver: String,
    val host: String,
    val port: Int,
    val unitId: Int,
    val pollIntervalMs: Long,
    val reconnectDelayMs: Long,
    val requestTimeoutMs: Int,
    val mapping: RelayMapping,
) {
    init {
        require(deviceId.isNotBlank()) { "deviceId must not be blank" }
        require(driver == "modbus-tcp-relay") { "Unsupported driver: $driver" }
        require(port in 1..65535) { "port must be between 1 and 65535" }
        require(unitId in 0..247) { "unitId must be between 0 and 247" }
        require(pollIntervalMs > 0) { "pollIntervalMs must be positive" }
        require(reconnectDelayMs > 0) { "reconnectDelayMs must be positive" }
        require(requestTimeoutMs > 0) { "requestTimeoutMs must be positive" }
    }
}

data class RelayMapping(
    val relayStartAddress: Int,
    val relayQuantity: Int,
) {
    init {
        require(relayStartAddress >= 0) { "relayStartAddress must not be negative" }
        require(relayQuantity > 0) { "relayQuantity must be positive" }
    }
}

