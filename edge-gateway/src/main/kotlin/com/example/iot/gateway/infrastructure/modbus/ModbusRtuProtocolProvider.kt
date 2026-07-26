package com.example.iot.gateway.infrastructure.modbus

import com.example.iot.gateway.config.ConnectionDefinition
import com.example.iot.gateway.infrastructure.protocol.ProtocolConnection
import com.example.iot.gateway.infrastructure.protocol.ProtocolProvider

class ModbusRtuProtocolProvider : ProtocolProvider {
    override val protocol: String = "modbus-rtu"

    override fun createConnection(definition: ConnectionDefinition): ProtocolConnection {
        val serialPort = definition.settings.string("serialPort")
        val baudRate = definition.settings.int("baudRate", 9_600)
        val dataBits = definition.settings.int("dataBits", 8)
        val stopBits = definition.settings.int("stopBits", 1)
        val parity = SerialParity.valueOf(definition.settings.string("parity").uppercase())
        val requestTimeoutMs = definition.settings.int("requestTimeoutMs", 2_000)
        require(baudRate > 0) { "baudRate must be positive" }
        require(dataBits in 5..8) { "dataBits must be between 5 and 8" }
        require(stopBits == 1 || stopBits == 2) { "stopBits must be 1 or 2" }
        require(requestTimeoutMs > 0) { "requestTimeoutMs must be positive" }

        return ModbusProtocolConnection(
            connectionId = definition.connectionId,
            client = ModbusRtuClient(
                serialPort = serialPort,
                baudRate = baudRate,
                dataBits = dataBits,
                stopBits = stopBits,
                parity = parity,
                timeoutMs = requestTimeoutMs,
            ),
        )
    }
}

enum class SerialParity {
    NONE,
    ODD,
    EVEN,
}
