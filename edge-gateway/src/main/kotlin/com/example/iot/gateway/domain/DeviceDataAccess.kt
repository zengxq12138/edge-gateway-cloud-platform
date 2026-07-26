package com.example.iot.gateway.domain

interface DeviceDataAccess {
    suspend fun read(properties: Set<String>): Map<String, DeviceValue>

    suspend fun write(property: String, value: DeviceValue)
}
