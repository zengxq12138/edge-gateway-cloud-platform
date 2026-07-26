package com.example.iot.gateway.infrastructure.protocol

import com.example.iot.gateway.config.ConnectionDefinition

interface ProtocolProvider {
    val protocol: String

    fun createConnection(definition: ConnectionDefinition): ProtocolConnection
}
