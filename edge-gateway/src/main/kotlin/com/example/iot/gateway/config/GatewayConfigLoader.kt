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

        val gateway = root["gateway"].objectValue("gateway")
        val mqtt = root["mqtt"].objectValue("mqtt")
        val connections = root.list("connections").mapIndexed { index, value ->
            val connection = value.objectValue("connections[$index]")
            ConnectionDefinition(
                connectionId = connection.string("connectionId"),
                protocol = connection.string("protocol"),
                settings = ConfigSection.from(connection["settings"], "connections[$index].settings"),
            )
        }
        val devices = root.list("devices").mapIndexed { index, value ->
            val device = value.objectValue("devices[$index]")
            DeviceDefinition(
                deviceId = device.string("deviceId"),
                productKey = device.string("productKey"),
                driver = device.string("driver"),
                connectionId = device.string("connectionId"),
                pollIntervalMs = device.long("pollIntervalMs"),
                reconnectDelayMs = device.long("reconnectDelayMs", 2_000),
                settings = ConfigSection.from(device["settings"], "devices[$index].settings"),
            )
        }

        require(connections.isNotEmpty()) { "At least one connection must be configured" }
        require(devices.isNotEmpty()) { "At least one device must be configured" }
        require(connections.map { it.connectionId }.distinct().size == connections.size) {
            "connectionId values must be unique"
        }
        require(devices.map { it.deviceId }.distinct().size == devices.size) {
            "deviceId values must be unique"
        }
        val connectionIds = connections.mapTo(mutableSetOf()) { it.connectionId }
        devices.forEach { device ->
            require(device.connectionId in connectionIds) {
                "Unknown connectionId '${device.connectionId}' for device '${device.deviceId}'"
            }
        }
        return GatewayConfig(
            gateway = GatewaySettings(gateway.string("id")),
            mqtt = MqttSettings(
                host = mqtt.string("host"),
                port = mqtt.int("port"),
                clientId = mqtt.string("clientId"),
            ),
            connections = connections,
            devices = devices,
        )
    }

    private fun Any?.objectValue(key: String): Map<String, Any?> {
        @Suppress("UNCHECKED_CAST")
        return this as? Map<String, Any?> ?: error("$key must be a YAML object")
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

