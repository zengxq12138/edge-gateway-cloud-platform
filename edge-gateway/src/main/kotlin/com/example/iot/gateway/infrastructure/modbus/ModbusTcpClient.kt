package com.example.iot.gateway.infrastructure.modbus

import com.digitalpetri.modbus.client.ModbusTcpClient as DigitalPetriModbusTcpClient
import com.digitalpetri.modbus.pdu.ReadCoilsRequest
import com.digitalpetri.modbus.pdu.WriteSingleCoilRequest
import com.digitalpetri.modbus.tcp.client.NettyTcpClientTransport
import kotlinx.coroutines.future.await
import java.time.Duration

class ModbusTcpClient(
    host: String,
    port: Int,
    timeoutMs: Int,
) : ModbusClient {
    private val client = DigitalPetriModbusTcpClient.create(
        NettyTcpClientTransport.create { transport ->
            transport
                .setHostname(host)
                .setPort(port)
                .setConnectTimeout(Duration.ofMillis(timeoutMs.toLong()))
                .setConnectPersistent(false)
        },
    ) { config ->
        config.setRequestTimeout(Duration.ofMillis(timeoutMs.toLong()))
    }

    override suspend fun connect() {
        if (!client.isConnected) {
            client.connectAsync().await()
        }
    }

    override suspend fun readCoils(
        unitId: Int,
        startAddress: Int,
        quantity: Int,
    ): List<Boolean> {
        require(unitId in 0..247) { "unitId must be between 0 and 247" }
        require(quantity in 1..2000) { "quantity must be between 1 and 2000" }
        require(startAddress in 0..65535 && startAddress + quantity <= 65536) {
            "Invalid coil address range"
        }

        val response = client.readCoilsAsync(
            unitId,
            ReadCoilsRequest(startAddress, quantity),
        ).await()
        val coils = response.coils()

        return List(quantity) { offset ->
            val data = coils[offset / 8].toInt() and 0xff
            data and (1 shl (offset % 8)) != 0
        }
    }

    override suspend fun writeSingleCoil(unitId: Int, address: Int, on: Boolean) {
        require(unitId in 0..247) { "unitId must be between 0 and 247" }
        require(address in 0..65535) { "address must be between 0 and 65535" }
        client.writeSingleCoilAsync(
            unitId,
            WriteSingleCoilRequest(address, on),
        ).await()
    }

    override suspend fun disconnect() {
        if (client.isConnected) {
            client.disconnectAsync().await()
        }
    }
}
