package com.example.iot.gateway.infrastructure.modbus

import com.example.iot.gateway.config.ConnectionDefinition
import com.example.iot.gateway.infrastructure.protocol.ProtocolConnection
import com.example.iot.gateway.infrastructure.protocol.ProtocolProvider

class ModbusTcpProtocolProvider : ProtocolProvider {
    override val protocol: String = "modbus-tcp"

    override fun createConnection(definition: ConnectionDefinition): ProtocolConnection {
        val host = definition.settings.string("host")
        val port = definition.settings.int("port")
        val requestTimeoutMs = definition.settings.int("requestTimeoutMs", 2_000)
        require(port in 1..65_535) { "port must be between 1 and 65535" }
        require(requestTimeoutMs > 0) { "requestTimeoutMs must be positive" }

        return ModbusProtocolConnection(
            connectionId = definition.connectionId,
            client = ModbusTcpClient(
                host = host,
                port = port,
                timeoutMs = requestTimeoutMs,
            ),
        )
    }
}
