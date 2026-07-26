package com.example.iot.gateway.application

import com.example.iot.gateway.config.GatewayConfigLoader
import com.example.iot.gateway.infrastructure.DeviceDriverFactory
import com.example.iot.gateway.infrastructure.DeviceRuntime
import io.vertx.kotlin.coroutines.CoroutineVerticle
import org.slf4j.LoggerFactory
import java.nio.file.Path

class GatewayVerticle(
    private val configPath: Path,
    private val driverFactory: DeviceDriverFactory,
) : CoroutineVerticle() {
    private val logger = LoggerFactory.getLogger(javaClass)
    private val pollingServices = mutableListOf<DevicePollingService>()
    private var deviceRuntime: DeviceRuntime? = null

    override suspend fun start() {
        val config = GatewayConfigLoader.load(configPath)
        val runtime = driverFactory.create(config)
        deviceRuntime = runtime
        config.devices.forEach { device ->
            val service = DevicePollingService(
                deviceId = device.deviceId,
                gatewayId = config.gateway.id,
                driver = runtime.driver(device.deviceId),
                pollIntervalMs = device.pollIntervalMs,
                reconnectDelayMs = device.reconnectDelayMs,
            )
            service.start(this)
            pollingServices += service
        }
        logger.info("Gateway {} started with {} device(s)", config.gateway.id, config.devices.size)
    }

    override suspend fun stop() {
        pollingServices.forEach { it.stop() }
        pollingServices.clear()
        deviceRuntime?.close()
        deviceRuntime = null
        logger.info("Gateway stopped")
    }
}
