package com.example.iot.gateway

import com.example.iot.gateway.config.GatewayConfigLoader
import com.example.iot.gateway.domain.DeviceCommand
import com.example.iot.gateway.infrastructure.DeviceDriverFactory
import kotlinx.coroutines.runBlocking
import java.nio.file.Path
import java.util.UUID

fun main(args: Array<String>) = runBlocking {
    val options = SmokeOptions.parse(args)
    val loadedConfig = GatewayConfigLoader.load(options.configPath)
    val selectedDevice = options.deviceId
        ?.let { deviceId ->
            loadedConfig.devices.find { it.deviceId == deviceId }
                ?: error("Unknown device: $deviceId")
        }
        ?: loadedConfig.devices.first()
    val config = if (options.host != null) {
        loadedConfig.copy(
            connections = loadedConfig.connections.map { connection ->
                if (connection.connectionId == selectedDevice.connectionId) {
                    require(connection.protocol == "modbus-tcp") {
                        "--host can only override a modbus-tcp connection"
                    }
                    connection.copy(settings = connection.settings.withValue("host", options.host))
                } else {
                    connection
                }
            },
        )
    } else {
        loadedConfig
    }
    val connection = config.connections.single { it.connectionId == selectedDevice.connectionId }
    val runtime = DeviceDriverFactory.builtIn().create(config)
    val driver = runtime.driver(selectedDevice.deviceId)

    try {
        println(
            "Testing ${selectedDevice.deviceId} through " +
                "${connection.protocol} connection ${connection.connectionId}",
        )
        println("Current state: ${driver.readState()}")
        if (options.channel != null && options.on != null) {
            val confirmed = driver.execute(
                DeviceCommand.setRelay(
                    commandId = "smoke-${UUID.randomUUID()}",
                    deviceId = selectedDevice.deviceId,
                    channel = options.channel,
                    on = options.on,
                ),
            )
            println("Confirmed state: $confirmed")
        }
    } finally {
        runtime.close()
    }
}

private data class SmokeOptions(
    val configPath: Path,
    val deviceId: String?,
    val host: String?,
    val channel: Int?,
    val on: Boolean?,
) {
    companion object {
        fun parse(args: Array<String>): SmokeOptions {
            var configPath = Path.of("edge-gateway/src/main/resources/devices.yaml")
            var deviceId: String? = null
            var host: String? = null
            var channel: Int? = null
            var on: Boolean? = null
            var index = 0
            while (index < args.size) {
                when (args[index]) {
                    "--config" -> {
                        configPath = Path.of(args.getOrNull(++index) ?: error("--config requires a path"))
                    }
                    "--device" -> {
                        deviceId = args.getOrNull(++index) ?: error("--device requires an id")
                    }
                    "--host" -> {
                        host = args.getOrNull(++index) ?: error("--host requires an address")
                    }
                    "--set" -> {
                        channel = args.getOrNull(++index)?.toIntOrNull()
                            ?: error("--set requires a numeric channel")
                        on = when (args.getOrNull(++index)?.lowercase()) {
                            "on", "true", "1" -> true
                            "off", "false", "0" -> false
                            else -> error("--set requires on or off")
                        }
                    }
                    else -> error("Unknown argument: ${args[index]}")
                }
                index++
            }
            return SmokeOptions(configPath, deviceId, host, channel, on)
        }
    }
}
