package com.example.iot.gateway.config

import org.yaml.snakeyaml.Yaml
import java.nio.file.Files
import java.nio.file.Path

object GatewayConfigLoader {
    fun load(path: Path): GatewayConfig {
        require(Files.isRegularFile(path)) { "Gateway config does not exist: ${path.toAbsolutePath()}" }
        val root = Files.newBufferedReader(path).use { reader ->
            @Suppress("UNCHECKED_CAST")
            (Yaml().load<Any>(reader) as? Map<String, Any?>)
                ?: error("Gateway config must contain a YAML object")
        }

        val gateway = root.map("gateway")
        val mqtt = root.map("mqtt")
        val devices = root.list("devices").mapIndexed { index, value ->
            @Suppress("UNCHECKED_CAST")
            val device = value as? Map<String, Any?>
                ?: error("devices[$index] must be a YAML object")
            val mapping = device.map("mapping")
            ModbusDeviceSettings(
                deviceId = device.string("deviceId"),
                productKey = device.string("productKey"),
                driver = device.string("driver"),
                host = device.string("host"),
                port = device.int("port"),
                unitId = device.int("unitId"),
                pollIntervalMs = device.long("pollIntervalMs"),
                reconnectDelayMs = device.long("reconnectDelayMs", 2_000),
                requestTimeoutMs = device.int("requestTimeoutMs", 2_000),
                mapping = RelayMapping(
                    relayStartAddress = mapping.int("relayStartAddress"),
                    relayQuantity = mapping.int("relayQuantity"),
                ),
            )
        }

        require(devices.isNotEmpty()) { "At least one device must be configured" }
        return GatewayConfig(
            gateway = GatewaySettings(gateway.string("id")),
            mqtt = MqttSettings(
                host = mqtt.string("host"),
                port = mqtt.int("port"),
                clientId = mqtt.string("clientId"),
            ),
            devices = devices,
        )
    }

    private fun Map<String, Any?>.map(key: String): Map<String, Any?> {
        @Suppress("UNCHECKED_CAST")
        return this[key] as? Map<String, Any?> ?: error("$key must be a YAML object")
    }

    private fun Map<String, Any?>.list(key: String): List<Any?> =
        this[key] as? List<Any?> ?: error("$key must be a YAML list")

    private fun Map<String, Any?>.string(key: String): String =
        this[key]?.toString()?.takeIf { it.isNotBlank() } ?: error("$key must not be blank")

    private fun Map<String, Any?>.int(key: String, default: Int? = null): Int =
        (this[key] as? Number)?.toInt() ?: default ?: error("$key must be an integer")

    private fun Map<String, Any?>.long(key: String, default: Long? = null): Long =
        (this[key] as? Number)?.toLong() ?: default ?: error("$key must be an integer")
}

