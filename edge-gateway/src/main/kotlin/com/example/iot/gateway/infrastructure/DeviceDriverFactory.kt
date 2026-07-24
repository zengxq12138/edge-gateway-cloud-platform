package com.example.iot.gateway.infrastructure

import com.example.iot.gateway.config.ModbusDeviceSettings
import com.example.iot.gateway.domain.DeviceDriver
import com.example.iot.gateway.infrastructure.modbus.ModbusRelayDriver
import com.example.iot.gateway.infrastructure.modbus.ModbusTcpClient

class DeviceDriverFactory {
    fun create(gatewayId: String, settings: ModbusDeviceSettings): DeviceDriver =
        when (settings.driver) {
            "modbus-tcp-relay" -> ModbusRelayDriver(
                gatewayId = gatewayId,
                settings = settings,
                client = ModbusTcpClient(
                    host = settings.host,
                    port = settings.port,
                    timeoutMs = settings.requestTimeoutMs,
                ),
            )

            else -> error("Unsupported driver: ${settings.driver}")
        }
}
