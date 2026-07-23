package com.example.iot.gateway.domain

data class DeviceCommand(
    val commandId: String,
    val deviceId: String,
    val type: Type,
    val channel: Int,
    val on: Boolean,
) {
    enum class Type {
        SET_RELAY,
    }
}

