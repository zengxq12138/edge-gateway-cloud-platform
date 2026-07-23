package com.example.iot.gateway.domain

interface DeviceDriver {
    suspend fun connect()
    suspend fun readState(): DeviceState
    suspend fun execute(command: DeviceCommand): DeviceState
    suspend fun disconnect()
}

