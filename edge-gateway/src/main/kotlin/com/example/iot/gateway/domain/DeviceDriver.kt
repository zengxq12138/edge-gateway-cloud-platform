package com.example.iot.gateway.domain

interface DeviceDriver {
    val deviceId: String

    suspend fun readState(): DeviceState
    suspend fun execute(command: DeviceCommand): DeviceState
}

