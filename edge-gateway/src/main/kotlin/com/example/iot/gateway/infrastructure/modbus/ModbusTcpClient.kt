package com.example.iot.gateway.infrastructure.modbus

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket

class ModbusTcpClient(
    private val host: String,
    private val port: Int,
    private val timeoutMs: Int,
) : ModbusClient {
    private val lock = Any()
    private var socket: Socket? = null
    private var transactionId = 0

    override suspend fun connect(): Unit = withContext(Dispatchers.IO) {
        synchronized(lock) {
            val current = socket
            if (current != null && current.isConnected && !current.isClosed) return@synchronized

            closeInternal()
            socket = Socket().apply {
                tcpNoDelay = true
                soTimeout = timeoutMs
                connect(InetSocketAddress(host, this@ModbusTcpClient.port), timeoutMs)
            }
        }
    }

    override suspend fun readCoils(
        unitId: Int,
        startAddress: Int,
        quantity: Int,
    ): List<Boolean> = withContext(Dispatchers.IO) {
        require(quantity in 1..2000) { "quantity must be between 1 and 2000" }
        require(startAddress in 0..65535 && startAddress + quantity <= 65536) {
            "Invalid coil address range"
        }

        val request = byteArrayOf(
            0x01,
            (startAddress ushr 8).toByte(),
            startAddress.toByte(),
            (quantity ushr 8).toByte(),
            quantity.toByte(),
        )
        val response = exchange(unitId, request)
        requireFunction(response, 0x01)
        check(response.size >= 2) { "Malformed read-coils response" }
        val byteCount = response[1].toInt() and 0xff
        check(response.size == byteCount + 2) { "Unexpected read-coils byte count" }
        check(byteCount >= (quantity + 7) / 8) { "Read-coils response is too short" }

        List(quantity) { offset ->
            val data = response[2 + offset / 8].toInt() and 0xff
            data and (1 shl (offset % 8)) != 0
        }
    }

    override suspend fun writeSingleCoil(unitId: Int, address: Int, on: Boolean): Unit =
        withContext(Dispatchers.IO) {
            require(address in 0..65535) { "address must be between 0 and 65535" }
            val value = if (on) 0xff00 else 0x0000
            val request = byteArrayOf(
                0x05,
                (address ushr 8).toByte(),
                address.toByte(),
                (value ushr 8).toByte(),
                value.toByte(),
            )
            val response = exchange(unitId, request)
            requireFunction(response, 0x05)
            check(response.contentEquals(request)) { "Write-single-coil response did not echo the request" }
        }

    override suspend fun disconnect(): Unit = withContext(Dispatchers.IO) {
        synchronized(lock) {
            closeInternal()
        }
    }

    private fun exchange(unitId: Int, pdu: ByteArray): ByteArray = synchronized(lock) {
        require(unitId in 0..247) { "unitId must be between 0 and 247" }
        val current = socket ?: error("Modbus client is not connected")
        try {
            transactionId = transactionId % 65535 + 1
            val output = DataOutputStream(current.getOutputStream())
            output.writeShort(transactionId)
            output.writeShort(0)
            output.writeShort(pdu.size + 1)
            output.writeByte(unitId)
            output.write(pdu)
            output.flush()

            val input = DataInputStream(current.getInputStream())
            val responseTransactionId = input.readUnsignedShort()
            val protocolId = input.readUnsignedShort()
            val length = input.readUnsignedShort()
            val responseUnitId = input.readUnsignedByte()
            check(responseTransactionId == transactionId) { "Unexpected Modbus transaction id" }
            check(protocolId == 0) { "Unexpected Modbus protocol id: $protocolId" }
            check(responseUnitId == unitId) { "Unexpected Modbus unit id: $responseUnitId" }
            check(length in 2..254) { "Invalid Modbus response length: $length" }
            ByteArray(length - 1).also(input::readFully)
        } catch (error: Exception) {
            closeInternal()
            when (error) {
                is IOException, is EOFException -> throw IOException("Modbus request failed: ${error.message}", error)
                else -> throw error
            }
        }
    }

    private fun requireFunction(response: ByteArray, expectedFunction: Int) {
        check(response.isNotEmpty()) { "Empty Modbus response" }
        val function = response[0].toInt() and 0xff
        if (function == expectedFunction or 0x80) {
            val exceptionCode = response.getOrNull(1)?.toInt()?.and(0xff)
            error("Modbus exception response: function=$expectedFunction code=$exceptionCode")
        }
        check(function == expectedFunction) {
            "Unexpected Modbus function code: expected=$expectedFunction actual=$function"
        }
    }

    private fun closeInternal() {
        runCatching { socket?.close() }
        socket = null
    }
}
