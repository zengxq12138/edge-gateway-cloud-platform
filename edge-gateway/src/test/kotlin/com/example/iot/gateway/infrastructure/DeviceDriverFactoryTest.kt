package com.example.iot.gateway.infrastructure

import com.example.iot.gateway.config.ModbusDeviceSettings
import com.example.iot.gateway.config.RelayMapping
import com.example.iot.gateway.infrastructure.modbus.ModbusRelayDriver
import io.vertx.core.Vertx
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

class DeviceDriverFactoryTest {
    @Test
    fun `creates a driver from the configured protocol`() {
        val vertx = Vertx.vertx()
        try {
            val driver = DeviceDriverFactory(vertx).create("gateway-001", settings())

            assertIs<ModbusRelayDriver>(driver)
        } finally {
            vertx.close().toCompletionStage().toCompletableFuture().join()
        }
    }

    @Test
    fun `rejects an unsupported driver`() {
        val vertx = Vertx.vertx()
        try {
            assertFailsWith<IllegalStateException> {
                DeviceDriverFactory(vertx).create(
                    "gateway-001",
                    settings().copy(driver = "unsupported"),
                )
            }
        } finally {
            vertx.close().toCompletionStage().toCompletableFuture().join()
        }
    }

    private fun settings() = ModbusDeviceSettings(
        deviceId = "relay-001",
        productKey = "relay-4ch",
        driver = "modbus-tcp-relay",
        host = "127.0.0.1",
        port = 1502,
        unitId = 1,
        pollIntervalMs = 1_000,
        reconnectDelayMs = 2_000,
        requestTimeoutMs = 2_000,
        mapping = RelayMapping(relayStartAddress = 0, relayQuantity = 4),
    )
}
