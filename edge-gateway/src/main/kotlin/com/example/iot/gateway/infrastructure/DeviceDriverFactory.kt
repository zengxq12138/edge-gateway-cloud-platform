package com.example.iot.gateway.infrastructure

import com.example.iot.gateway.config.ModbusDeviceSettings
import com.example.iot.gateway.domain.DeviceDriver
import com.example.iot.gateway.infrastructure.modbus.ModbusRelayDriver
import com.example.iot.gateway.infrastructure.modbus.ModbusTcpClient
import io.vertx.core.Vertx

class DeviceDriverFactory(
    private val vertx: Vertx,
) {
    fun create(gatewayId: String, settings: ModbusDeviceSettings): DeviceDriver =
        when (settings.driver) {
            "modbus-tcp-relay" -> ModbusRelayDriver(
                gatewayId = gatewayId,
                settings = settings,
                client = ModbusTcpClient(
                    vertx = vertx,
                    host = settings.host,
                    port = settings.port,
                    timeoutMs = settings.requestTimeoutMs,
                ),
            )

            else -> error("Unsupported driver: ${settings.driver}")
        }
}
