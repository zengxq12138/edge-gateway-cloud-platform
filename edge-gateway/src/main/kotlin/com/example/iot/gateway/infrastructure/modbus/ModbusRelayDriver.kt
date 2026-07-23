package com.example.iot.gateway.infrastructure.modbus

import com.example.iot.gateway.config.ModbusDeviceSettings
import com.example.iot.gateway.domain.DeviceCommand
import com.example.iot.gateway.domain.DeviceDriver
import com.example.iot.gateway.domain.DeviceState
import com.example.iot.gateway.domain.RelayChannelState

class ModbusRelayDriver(
    private val gatewayId: String,
    private val settings: ModbusDeviceSettings,
    private val client: ModbusClient = ModbusTcpClient(
        host = settings.host,
        port = settings.port,
        timeoutMs = settings.requestTimeoutMs,
    ),
) : DeviceDriver {
    override suspend fun connect() = client.connect()

    override suspend fun readState(): DeviceState {
        val values = client.readCoils(
            unitId = settings.unitId,
            startAddress = settings.mapping.relayStartAddress,
            quantity = settings.mapping.relayQuantity,
        )
        return DeviceState(
            deviceId = settings.deviceId,
            gatewayId = gatewayId,
            online = true,
            channels = values.mapIndexed { index, on -> RelayChannelState(index + 1, on) },
        )
    }

    override suspend fun execute(command: DeviceCommand): DeviceState {
        require(command.deviceId == settings.deviceId) { "Command targets a different device" }
        require(command.type == DeviceCommand.Type.SET_RELAY) { "Unsupported command type: ${command.type}" }
        require(command.channel in 1..settings.mapping.relayQuantity) {
            "channel must be between 1 and ${settings.mapping.relayQuantity}"
        }

        val coilAddress = settings.mapping.relayStartAddress + command.channel - 1
        client.writeSingleCoil(settings.unitId, coilAddress, command.on)
        val confirmedState = readState()
        check(confirmedState.channels[command.channel - 1].on == command.on) {
            "Write confirmation failed for channel ${command.channel}"
        }
        return confirmedState
    }

    override suspend fun disconnect() = client.disconnect()
}

