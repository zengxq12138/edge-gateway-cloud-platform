package com.example.iot.gateway.infrastructure

import com.example.iot.gateway.config.DeviceDefinition
import com.example.iot.gateway.domain.DeviceDataAccess
import com.example.iot.gateway.domain.DeviceDriver

interface DeviceDriverProvider {
    val driver: String

    fun create(
        gatewayId: String,
        definition: DeviceDefinition,
        dataAccess: DeviceDataAccess,
    ): DeviceDriver
}
