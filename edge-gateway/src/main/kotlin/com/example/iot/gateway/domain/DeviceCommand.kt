package com.example.iot.gateway.domain

data class DeviceCommand(
    val commandId: String,
    val deviceId: String,
    val action: String,
    val parameters: Map<String, DeviceValue>,
) {
    companion object {
        const val SET_RELAY = "set-relay"
        const val CHANNEL_PARAMETER = "channel"
        const val ON_PARAMETER = "on"

        fun setRelay(
            commandId: String,
            deviceId: String,
            channel: Int,
            on: Boolean,
        ): DeviceCommand = DeviceCommand(
            commandId = commandId,
            deviceId = deviceId,
            action = SET_RELAY,
            parameters = mapOf(
                CHANNEL_PARAMETER to DeviceValue.IntegerValue(channel.toLong()),
                ON_PARAMETER to DeviceValue.BooleanValue(on),
            ),
        )
    }
}

