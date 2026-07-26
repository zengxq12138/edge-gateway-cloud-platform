package com.example.iot.gateway.infrastructure.protocol

import com.example.iot.gateway.config.DeviceDefinition
import com.example.iot.gateway.domain.DeviceDataAccess

interface ProtocolConnection {
    val connectionId: String

    fun createDataAccess(device: DeviceDefinition): DeviceDataAccess

    suspend fun close()
}
