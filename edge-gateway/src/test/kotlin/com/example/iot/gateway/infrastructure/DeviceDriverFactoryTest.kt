package com.example.iot.gateway.infrastructure

import com.example.iot.gateway.application.driver.RelayDeviceDriver
import com.example.iot.gateway.config.GatewayConfigLoader
import kotlinx.coroutines.test.runTest
import kotlin.io.path.createTempFile
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

class DeviceDriverFactoryTest {
    @Test
    fun `creates one relay driver from the configured protocol`() = runTest {
        val runtime = DeviceDriverFactory.builtIn().create(config())

        try {
            assertIs<RelayDeviceDriver>(runtime.driver("relay-001"))
        } finally {
            runtime.close()
        }
    }

    @Test
    fun `rejects an unsupported driver`() {
        val config = config().let { loaded ->
            loaded.copy(devices = loaded.devices.map { it.copy(driver = "unsupported") })
        }

        assertFailsWith<IllegalStateException> {
            DeviceDriverFactory.builtIn().create(config)
        }
    }

    private fun config() = createTempFile(suffix = ".yaml").let { file ->
        file.writeText(
            """
            gateway:
              id: gateway-001
            mqtt:
              host: localhost
              port: 1883
              clientId: gateway-001
            connections:
              - connectionId: tcp-test
                protocol: modbus-tcp
                settings:
                  host: 127.0.0.1
                  port: 1502
            devices:
              - deviceId: relay-001
                productKey: relay-4ch
                driver: relay
                connectionId: tcp-test
                pollIntervalMs: 1000
                settings:
                  unitId: 1
                  relayStartAddress: 0
                  relayQuantity: 4
            """.trimIndent(),
        )
        GatewayConfigLoader.load(file)
    }
}
