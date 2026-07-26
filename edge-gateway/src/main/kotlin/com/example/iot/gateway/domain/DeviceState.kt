package com.example.iot.gateway.domain

import java.time.OffsetDateTime

data class DeviceState(
    val deviceId: String,
    val gatewayId: String,
    val online: Boolean,
    val properties: Map<String, DeviceValue>,
    val timestamp: OffsetDateTime = OffsetDateTime.now(),
)

sealed interface DeviceValue {
    data class BooleanValue(val value: Boolean) : DeviceValue

    data class IntegerValue(val value: Long) : DeviceValue

    data class DecimalValue(val value: Double) : DeviceValue

    data class TextValue(val value: String) : DeviceValue
}

