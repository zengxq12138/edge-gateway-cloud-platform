package com.example.iot.gateway.application.driver

import com.example.iot.gateway.domain.DeviceCommand
import com.example.iot.gateway.domain.DeviceDataAccess
import com.example.iot.gateway.domain.DeviceDriver
import com.example.iot.gateway.domain.DeviceState
import com.example.iot.gateway.domain.DeviceValue
import com.example.iot.gateway.domain.RelayProperties
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class RelayDeviceDriver(
    override val deviceId: String,
    private val gatewayId: String,
    relayQuantity: Int,
    private val dataAccess: DeviceDataAccess,
) : DeviceDriver {
    private val operationMutex = Mutex()
    private val properties = (1..relayQuantity).mapTo(linkedSetOf(), RelayProperties::channel)

    init {
        require(relayQuantity > 0) { "relayQuantity must be positive" }
    }

    override suspend fun readState(): DeviceState = operationMutex.withLock {
        readStateUnlocked()
    }

    override suspend fun execute(command: DeviceCommand): DeviceState = operationMutex.withLock {
        require(command.deviceId == deviceId) { "Command targets a different device" }
        require(command.action == DeviceCommand.SET_RELAY) {
            "Unsupported command action: ${command.action}"
        }
        val channel = (command.parameters[DeviceCommand.CHANNEL_PARAMETER] as? DeviceValue.IntegerValue)
            ?.value
            ?.toInt()
            ?: error("${DeviceCommand.CHANNEL_PARAMETER} must be an integer")
        val on = (command.parameters[DeviceCommand.ON_PARAMETER] as? DeviceValue.BooleanValue)
            ?.value
            ?: error("${DeviceCommand.ON_PARAMETER} must be a boolean")
        val property = RelayProperties.channel(channel)
        require(property in properties) { "channel must be between 1 and ${properties.size}" }

        dataAccess.write(property, DeviceValue.BooleanValue(on))
        val confirmedState = readStateUnlocked()
        val confirmed = confirmedState.properties[property] as? DeviceValue.BooleanValue
        check(confirmed?.value == on) { "Write confirmation failed for channel $channel" }
        confirmedState
    }

    private suspend fun readStateUnlocked(): DeviceState {
        val values = dataAccess.read(properties)
        require(values.keys.containsAll(properties)) { "Device response is missing relay properties" }
        properties.forEach { property ->
            require(values[property] is DeviceValue.BooleanValue) {
                "$property must be a boolean"
            }
        }
        return DeviceState(
            deviceId = deviceId,
            gatewayId = gatewayId,
            online = true,
            properties = values,
        )
    }
}
