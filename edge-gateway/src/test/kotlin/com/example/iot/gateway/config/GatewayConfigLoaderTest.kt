package com.example.iot.gateway.config

import kotlin.io.path.createTempFile
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals

class GatewayConfigLoaderTest {
    @Test
    fun `loads relay mapping and connection settings`() {
        val configFile = createTempFile(suffix = ".yaml")
        configFile.writeText(
            """
            gateway:
              id: gateway-test
            mqtt:
              host: localhost
              port: 1883
              clientId: gateway-test
            connections:
              - connectionId: tcp-test
                protocol: modbus-tcp
                settings:
                  host: 127.0.0.1
                  port: 1502
            devices:
              - deviceId: relay-test
                productKey: relay-4ch
                driver: relay
                connectionId: tcp-test
                pollIntervalMs: 1000
                settings:
                  unitId: 1
                  relayStartAddress: 10
                  relayQuantity: 4
            """.trimIndent(),
        )

        val config = GatewayConfigLoader.load(configFile)

        assertEquals("gateway-test", config.gateway.id)
        assertEquals("relay-test", config.devices.single().deviceId)
        assertEquals("modbus-tcp", config.connections.single().protocol)
        assertEquals(10, config.devices.single().settings.int("relayStartAddress"))
        assertEquals(4, config.devices.single().settings.int("relayQuantity"))
        assertEquals(2_000, config.devices.single().reconnectDelayMs)
    }
}

