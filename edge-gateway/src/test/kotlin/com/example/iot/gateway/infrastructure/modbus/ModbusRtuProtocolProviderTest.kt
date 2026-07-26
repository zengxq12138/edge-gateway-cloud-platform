package com.example.iot.gateway.infrastructure.modbus

import com.example.iot.gateway.config.ConfigSection
import com.example.iot.gateway.config.ConnectionDefinition
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertIs

class ModbusRtuProtocolProviderTest {
    @Test
    fun `creates and closes an RTU connection without opening the serial port`() = runTest {
        val definition = ConnectionDefinition(
            connectionId = "rs485-main",
            protocol = "modbus-rtu",
            settings = ConfigSection.from(
                mapOf(
                    "serialPort" to "COM-NOT-PRESENT",
                    "baudRate" to 9_600,
                    "dataBits" to 8,
                    "stopBits" to 1,
                    "parity" to "NONE",
                    "requestTimeoutMs" to 2_000,
                ),
                "settings",
            ),
        )

        val connection = ModbusRtuProtocolProvider().createConnection(definition)

        assertIs<ModbusProtocolConnection>(connection)
        connection.close()
    }
}
