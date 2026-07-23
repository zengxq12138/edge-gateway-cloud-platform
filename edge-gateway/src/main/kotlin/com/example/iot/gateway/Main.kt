package com.example.iot.gateway

import com.example.iot.gateway.application.GatewayVerticle
import io.vertx.core.Vertx
import java.nio.file.Path
import java.util.concurrent.CountDownLatch

fun main() {
    val configPath = Path.of(
        System.getProperty("gateway.config")
            ?: System.getenv("GATEWAY_CONFIG")
            ?: "edge-gateway/src/main/resources/devices.yaml",
    )
    val vertx = Vertx.vertx()
    val stopped = CountDownLatch(1)

    vertx.deployVerticle(GatewayVerticle(configPath))
        .toCompletionStage()
        .toCompletableFuture()
        .join()

    Runtime.getRuntime().addShutdownHook(Thread {
        vertx.close().toCompletionStage().toCompletableFuture().join()
        stopped.countDown()
    })
    stopped.await()
}

