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
            devices:
              - deviceId: relay-test
                productKey: relay-4ch
                driver: modbus-tcp-relay
                host: 127.0.0.1
                port: 1502
                unitId: 1
                pollIntervalMs: 1000
                mapping:
                  relayStartAddress: 10
                  relayQuantity: 4
            """.trimIndent(),
        )

        val config = GatewayConfigLoader.load(configFile)

        assertEquals("gateway-test", config.gateway.id)
        assertEquals("relay-test", config.devices.single().deviceId)
        assertEquals(10, config.devices.single().mapping.relayStartAddress)
        assertEquals(4, config.devices.single().mapping.relayQuantity)
        assertEquals(2_000, config.devices.single().requestTimeoutMs)
    }
}

