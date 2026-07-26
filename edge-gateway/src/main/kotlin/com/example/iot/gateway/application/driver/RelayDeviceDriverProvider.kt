package com.example.iot.gateway.application.driver

import com.example.iot.gateway.config.DeviceDefinition
import com.example.iot.gateway.domain.DeviceDataAccess
import com.example.iot.gateway.domain.DeviceDriver
import com.example.iot.gateway.infrastructure.DeviceDriverProvider

class RelayDeviceDriverProvider : DeviceDriverProvider {
    override val driver: String = "relay"

    override fun create(
        gatewayId: String,
        definition: DeviceDefinition,
        dataAccess: DeviceDataAccess,
    ): DeviceDriver = RelayDeviceDriver(
        deviceId = definition.deviceId,
        gatewayId = gatewayId,
        relayQuantity = definition.settings.int("relayQuantity"),
        dataAccess = dataAccess,
    )
}
