package com.example.iot.gateway

import com.example.iot.gateway.application.GatewayVerticle
import com.example.iot.gateway.application.VerticleDeploymentLifecycle
import com.example.iot.gateway.infrastructure.DeviceDriverFactory
import io.vertx.core.Vertx
import org.springframework.boot.WebApplicationType
import org.springframework.boot.builder.SpringApplicationBuilder
import kotlin.io.path.createTempFile
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class GatewayApplicationTest {
    @Test
    fun `starts with Spring managed Vertx components`() {
        val previousConfig = System.getProperty("gateway.config")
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
                  port: 1
                  requestTimeoutMs: 100
            devices:
              - deviceId: relay-test
                productKey: relay-4ch
                driver: relay
                connectionId: tcp-test
                pollIntervalMs: 1000
                reconnectDelayMs: 100
                settings:
                  unitId: 1
                  relayStartAddress: 0
                  relayQuantity: 4
            """.trimIndent(),
        )
        System.setProperty("gateway.config", configFile.toString())

        try {
            SpringApplicationBuilder(GatewayApplication::class.java)
                .web(WebApplicationType.NONE)
                .properties("spring.main.banner-mode=off")
                .run()
                .use { context ->
                    assertNotNull(context.getBean(Vertx::class.java))
                    assertNotNull(context.getBean(DeviceDriverFactory::class.java))
                    assertNotNull(context.getBean(GatewayVerticle::class.java))
                    assertTrue(context.getBean(VerticleDeploymentLifecycle::class.java).isRunning)
                }
        } finally {
            if (previousConfig == null) {
                System.clearProperty("gateway.config")
            } else {
                System.setProperty("gateway.config", previousConfig)
            }
        }
    }
}
