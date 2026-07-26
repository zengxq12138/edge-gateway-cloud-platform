package com.example.iot.gateway.config

data class GatewayConfig(
    val gateway: GatewaySettings,
    val mqtt: MqttSettings,
    val connections: List<ConnectionDefinition>,
    val devices: List<DeviceDefinition>,
)

data class GatewaySettings(val id: String)

data class MqttSettings(
    val host: String,
    val port: Int,
    val clientId: String,
)

data class ConnectionDefinition(
    val connectionId: String,
    val protocol: String,
    val settings: ConfigSection,
) {
    init {
        require(connectionId.isNotBlank()) { "connectionId must not be blank" }
        require(protocol.isNotBlank()) { "protocol must not be blank" }
    }
}

data class DeviceDefinition(
    val deviceId: String,
    val productKey: String,
    val driver: String,
    val connectionId: String,
    val pollIntervalMs: Long,
    val reconnectDelayMs: Long,
    val settings: ConfigSection,
) {
    init {
        require(deviceId.isNotBlank()) { "deviceId must not be blank" }
        require(productKey.isNotBlank()) { "productKey must not be blank" }
        require(driver.isNotBlank()) { "driver must not be blank" }
        require(connectionId.isNotBlank()) { "connectionId must not be blank" }
        require(pollIntervalMs > 0) { "pollIntervalMs must be positive" }
        require(reconnectDelayMs > 0) { "reconnectDelayMs must be positive" }
    }
}

class ConfigSection internal constructor(
    private val values: Map<String, Any?>,
) {
    fun string(key: String): String =
        values[key]?.toString()?.takeIf { it.isNotBlank() }
            ?: error("$key must not be blank")

    fun int(key: String, default: Int? = null): Int =
        (values[key] as? Number)?.toInt()
            ?: default
            ?: error("$key must be an integer")

    internal fun withValue(key: String, value: Any?): ConfigSection =
        ConfigSection(values + (key to value))

    companion object {
        internal fun from(value: Any?, key: String): ConfigSection {
            @Suppress("UNCHECKED_CAST")
            val values = value as? Map<String, Any?>
                ?: error("$key must be a YAML object")
            return ConfigSection(values)
        }
    }
}
