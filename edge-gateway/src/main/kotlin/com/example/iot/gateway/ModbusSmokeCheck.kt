package com.example.iot.gateway

import com.example.iot.gateway.config.GatewayConfigLoader
import com.example.iot.gateway.domain.DeviceCommand
import com.example.iot.gateway.infrastructure.DeviceDriverFactory
import io.vertx.core.Vertx
import kotlinx.coroutines.runBlocking
import java.nio.file.Path
import java.util.UUID

fun main(args: Array<String>) = runBlocking {
    val options = SmokeOptions.parse(args)
    val config = GatewayConfigLoader.load(options.configPath)
    val device = config.devices.first().let { configured ->
        options.host?.let { configured.copy(host = it) } ?: configured
    }
    val vertx = Vertx.vertx()
    val driver = DeviceDriverFactory(vertx).create(config.gateway.id, device)

    try {
        println("Connecting to Modbus TCP ${device.host}:${device.port}, unitId=${device.unitId}")
        driver.connect()
        println("Current state: ${driver.readState()}")
        if (options.channel != null && options.on != null) {
            val confirmed = driver.execute(
                DeviceCommand(
                    commandId = "smoke-${UUID.randomUUID()}",
                    deviceId = device.deviceId,
                    type = DeviceCommand.Type.SET_RELAY,
                    channel = options.channel,
                    on = options.on,
                ),
            )
            println("Confirmed state: $confirmed")
        }
    } finally {
        driver.disconnect()
        vertx.close().toCompletionStage().toCompletableFuture().join()
    }
}

private data class SmokeOptions(
    val configPath: Path,
    val host: String?,
    val channel: Int?,
    val on: Boolean?,
) {
    companion object {
        fun parse(args: Array<String>): SmokeOptions {
            var configPath = Path.of("edge-gateway/src/main/resources/devices.yaml")
            var host: String? = null
            var channel: Int? = null
            var on: Boolean? = null
            var index = 0
            while (index < args.size) {
                when (args[index]) {
                    "--config" -> {
                        configPath = Path.of(args.getOrNull(++index) ?: error("--config requires a path"))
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
            return SmokeOptions(configPath, host, channel, on)
        }
    }
}
