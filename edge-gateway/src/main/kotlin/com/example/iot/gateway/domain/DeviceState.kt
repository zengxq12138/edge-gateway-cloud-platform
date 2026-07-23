package com.example.iot.gateway.domain

import java.time.OffsetDateTime

data class RelayChannelState(
    val channel: Int,
    val on: Boolean,
)

data class DeviceState(
    val deviceId: String,
    val gatewayId: String,
    val online: Boolean,
    val channels: List<RelayChannelState>,
    val timestamp: OffsetDateTime = OffsetDateTime.now(),
)

