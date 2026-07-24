package com.example.iot.gateway.application

import io.vertx.core.Deployable
import io.vertx.core.Vertx
import org.springframework.context.SmartLifecycle

class VerticleDeploymentLifecycle(
    private val vertx: Vertx,
    private val verticles: List<Deployable>,
) : SmartLifecycle {
    private val deploymentIds = mutableListOf<String>()

    @Volatile
    private var running = false

    override fun start() {
        check(!running) { "Verticles are already deployed" }
        verticles.forEach { verticle ->
            deploymentIds += vertx.deployVerticle(verticle)
                .toCompletionStage()
                .toCompletableFuture()
                .join()
        }
        running = true
    }

    override fun stop() {
        deploymentIds.asReversed().forEach { deploymentId ->
            vertx.undeploy(deploymentId)
                .toCompletionStage()
                .toCompletableFuture()
                .join()
        }
        deploymentIds.clear()
        running = false
        vertx.close()
            .toCompletionStage()
            .toCompletableFuture()
            .join()
    }

    override fun isRunning(): Boolean = running
}
