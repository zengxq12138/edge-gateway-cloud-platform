package com.example.iot.gateway.application

import io.vertx.core.Vertx
import io.vertx.kotlin.coroutines.CoroutineVerticle
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VerticleDeploymentLifecycleTest {
    @Test
    fun `deploys and stops managed verticles`() {
        val vertx = Vertx.vertx()
        val starts = AtomicInteger()
        val stops = AtomicInteger()
        val verticle = object : CoroutineVerticle() {
            override suspend fun start() {
                starts.incrementAndGet()
            }

            override suspend fun stop() {
                stops.incrementAndGet()
            }
        }
        val lifecycle = VerticleDeploymentLifecycle(vertx, listOf(verticle))

        lifecycle.start()

        assertTrue(lifecycle.isRunning)
        assertEquals(1, starts.get())

        lifecycle.stop()

        assertFalse(lifecycle.isRunning)
        assertEquals(1, stops.get())
    }
}
