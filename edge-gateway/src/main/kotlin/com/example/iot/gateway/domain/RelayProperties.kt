package com.example.iot.gateway.domain

object RelayProperties {
    fun channel(channel: Int): String {
        require(channel > 0) { "channel must be positive" }
        return "relay.$channel"
    }
}
