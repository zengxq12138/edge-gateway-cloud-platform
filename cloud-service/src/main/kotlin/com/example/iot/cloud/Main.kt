package com.example.iot.cloud

import io.vertx.core.Vertx
import org.slf4j.LoggerFactory

private val logger = LoggerFactory.getLogger("CloudService")

fun main() {
    val vertx = Vertx.vertx()
    logger.info("Cloud service skeleton started")
    Runtime.getRuntime().addShutdownHook(Thread {
        vertx.close()
    })
}

