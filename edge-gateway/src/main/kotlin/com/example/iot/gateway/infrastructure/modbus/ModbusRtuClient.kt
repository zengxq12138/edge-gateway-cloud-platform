package com.example.iot.gateway.infrastructure.modbus

import com.digitalpetri.modbus.client.ModbusRtuClient as DigitalPetriModbusRtuClient
import com.digitalpetri.modbus.pdu.ReadCoilsRequest
import com.digitalpetri.modbus.pdu.WriteSingleCoilRequest
import com.digitalpetri.modbus.serial.client.SerialPortClientTransport
import com.fazecast.jSerialComm.SerialPort
import kotlinx.coroutines.future.await
import java.time.Duration

class ModbusRtuClient(
    serialPort: String,
    baudRate: Int,
    dataBits: Int,
    stopBits: Int,
    parity: SerialParity,
    timeoutMs: Int,
) : ModbusClient {
    private val client = DigitalPetriModbusRtuClient.create(
        SerialPortClientTransport.create { transport ->
            transport
                .setSerialPort(serialPort)
                .setBaudRate(baudRate)
                .setDataBits(dataBits)
                .setStopBits(stopBits.toLibraryValue())
                .setParity(parity.toLibraryValue())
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
        require(unitId in 1..247) { "unitId must be between 1 and 247" }
        require(quantity in 1..2_000) { "quantity must be between 1 and 2000" }
        require(startAddress in 0..65_535 && startAddress + quantity <= 65_536) {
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
        require(unitId in 1..247) { "unitId must be between 1 and 247" }
        require(address in 0..65_535) { "address must be between 0 and 65535" }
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

private fun Int.toLibraryValue(): Int = when (this) {
    1 -> SerialPort.ONE_STOP_BIT
    2 -> SerialPort.TWO_STOP_BITS
    else -> error("Unsupported stopBits: $this")
}

private fun SerialParity.toLibraryValue(): Int = when (this) {
    SerialParity.NONE -> SerialPort.NO_PARITY
    SerialParity.ODD -> SerialPort.ODD_PARITY
    SerialParity.EVEN -> SerialPort.EVEN_PARITY
}
