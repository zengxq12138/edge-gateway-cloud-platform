package com.example.iot.cloud

import io.vertx.core.Vertx
import kotlin.test.Test
import kotlin.test.assertNotNull

class CloudServiceSmokeTest {
    @Test
    fun `vertx can be created`() {
        val vertx = Vertx.vertx()
        try {
            assertNotNull(vertx)
        } finally {
            vertx.close().toCompletionStage().toCompletableFuture().join()
        }
    }
}

