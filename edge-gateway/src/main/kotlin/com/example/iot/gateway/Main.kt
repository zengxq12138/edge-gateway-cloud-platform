package com.example.iot.gateway

import com.example.iot.gateway.application.GatewayVerticle
import com.example.iot.gateway.application.VerticleDeploymentLifecycle
import com.example.iot.gateway.application.driver.RelayDeviceDriverProvider
import com.example.iot.gateway.infrastructure.DeviceDriverFactory
import com.example.iot.gateway.infrastructure.DeviceDriverProvider
import com.example.iot.gateway.infrastructure.modbus.ModbusRtuProtocolProvider
import com.example.iot.gateway.infrastructure.modbus.ModbusTcpProtocolProvider
import com.example.iot.gateway.infrastructure.protocol.ProtocolProvider
import io.vertx.core.Deployable
import io.vertx.core.Vertx
import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
import org.springframework.context.annotation.Bean
import java.nio.file.Path

@SpringBootApplication(proxyBeanMethods = false)
class GatewayApplication {
    @Bean(destroyMethod = "")
    fun vertx(): Vertx = Vertx.vertx()

    @Bean
    fun configPath(): Path = Path.of(
        System.getProperty("gateway.config")
            ?: System.getenv("GATEWAY_CONFIG")
            ?: "edge-gateway/src/main/resources/devices.yaml",
    )

    @Bean
    fun modbusTcpProtocolProvider(): ProtocolProvider = ModbusTcpProtocolProvider()

    @Bean
    fun modbusRtuProtocolProvider(): ProtocolProvider = ModbusRtuProtocolProvider()

    @Bean
    fun relayDeviceDriverProvider(): DeviceDriverProvider = RelayDeviceDriverProvider()

    @Bean
    fun deviceDriverFactory(
        protocolProviders: List<ProtocolProvider>,
        driverProviders: List<DeviceDriverProvider>,
    ): DeviceDriverFactory = DeviceDriverFactory(protocolProviders, driverProviders)

    @Bean
    fun gatewayVerticle(configPath: Path, driverFactory: DeviceDriverFactory): GatewayVerticle =
        GatewayVerticle(configPath, driverFactory)

    @Bean
    fun verticleDeploymentLifecycle(
        vertx: Vertx,
        verticles: List<Deployable>,
    ): VerticleDeploymentLifecycle = VerticleDeploymentLifecycle(vertx, verticles)
}

fun main(args: Array<String>) {
    runApplication<GatewayApplication>(*args) {
        setDefaultProperties(
            mapOf(
                "spring.main.web-application-type" to "none",
                "spring.main.banner-mode" to "off",
            ),
        )
    }
}
