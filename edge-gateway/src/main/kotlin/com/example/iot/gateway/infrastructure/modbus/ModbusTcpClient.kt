package com.example.iot.gateway.infrastructure.modbus

import io.vertx.core.Vertx
import io.vertx.core.buffer.Buffer
import io.vertx.core.net.NetClientOptions
import io.vertx.core.net.NetSocket
import io.vertx.kotlin.coroutines.coAwait
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import java.io.EOFException
import java.io.IOException

class ModbusTcpClient(
    vertx: Vertx,
    private val host: String,
    private val port: Int,
    private val timeoutMs: Int,
) : ModbusClient {
    private val operationMutex = Mutex()
    private val client = vertx.createNetClient(
        NetClientOptions()
            .setConnectTimeout(timeoutMs)
            .setTcpNoDelay(true),
    )

    @Volatile
    private var socket: NetSocket? = null
    private var transactionId = 0

    override suspend fun connect() {
        operationMutex.withLock {
            if (socket != null) return
            val connected = client.connect(port, host).coAwait()
            socket = connected
            connected.closeHandler {
                if (socket === connected) socket = null
            }
        }
    }

    override suspend fun readCoils(
        unitId: Int,
        startAddress: Int,
        quantity: Int,
    ): List<Boolean> {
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

        return List(quantity) { offset ->
            val data = response[2 + offset / 8].toInt() and 0xff
            data and (1 shl (offset % 8)) != 0
        }
    }

    override suspend fun writeSingleCoil(unitId: Int, address: Int, on: Boolean) {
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

    override suspend fun disconnect() {
        operationMutex.withLock {
            closeInternal()
        }
    }

    private suspend fun exchange(unitId: Int, pdu: ByteArray): ByteArray = operationMutex.withLock {
        require(unitId in 0..247) { "unitId must be between 0 and 247" }
        val current = socket ?: error("Modbus client is not connected")
        try {
            transactionId = transactionId % 65535 + 1
            val request = Buffer.buffer(7 + pdu.size)
                .appendUnsignedShort(transactionId)
                .appendUnsignedShort(0)
                .appendUnsignedShort(pdu.size + 1)
                .appendUnsignedByte(unitId.toShort())
                .appendBytes(pdu)
            val response = readResponse(current, request)
            val responseTransactionId = response.getUnsignedShort(0)
            val protocolId = response.getUnsignedShort(2)
            val length = response.getUnsignedShort(4)
            val responseUnitId = response.getUnsignedByte(6).toInt()
            check(responseTransactionId == transactionId) { "Unexpected Modbus transaction id" }
            check(protocolId == 0) { "Unexpected Modbus protocol id: $protocolId" }
            check(responseUnitId == unitId) { "Unexpected Modbus unit id: $responseUnitId" }
            check(length in 2..254) { "Invalid Modbus response length: $length" }
            response.getBytes(7, response.length())
        } catch (timeout: TimeoutCancellationException) {
            closeInternal()
            throw IOException("Modbus request timed out after ${timeoutMs}ms", timeout)
        } catch (cancelled: CancellationException) {
            closeInternal()
            throw cancelled
        } catch (error: IOException) {
            closeInternal()
            throw IOException("Modbus request failed: ${error.message}", error)
        } catch (error: IllegalStateException) {
            closeInternal()
            throw error
        } catch (error: Exception) {
            closeInternal()
            throw IOException("Modbus request failed: ${error.message}", error)
        }
    }

    private suspend fun readResponse(current: NetSocket, request: Buffer): Buffer {
        val result = CompletableDeferred<Buffer>()
        var received = Buffer.buffer()

        current.handler { chunk ->
            if (!result.isCompleted) {
                received = received.appendBuffer(chunk)
                if (received.length() >= MBAP_PREFIX_LENGTH) {
                    val length = received.getUnsignedShort(4)
                    if (length !in 2..254) {
                        result.completeExceptionally(
                            IllegalStateException("Invalid Modbus response length: $length"),
                        )
                    } else {
                        val frameLength = MBAP_PREFIX_LENGTH + length
                        if (received.length() >= frameLength) {
                            result.complete(received.getBuffer(0, frameLength))
                        }
                    }
                }
            }
        }
        current.exceptionHandler(result::completeExceptionally)
        current.closeHandler {
            if (socket === current) socket = null
            result.completeExceptionally(EOFException("Modbus connection closed"))
        }

        return try {
            withTimeout(timeoutMs.toLong()) {
                current.write(request).coAwait()
                result.await()
            }
        } finally {
            current.handler(null)
            current.exceptionHandler(null)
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

    private suspend fun closeInternal() {
        val current = socket
        socket = null
        if (current != null) {
            try {
                current.close().coAwait()
            } catch (_: Exception) {
                // The connection is already unusable; there is nothing else to release here.
            }
        }
    }

    private companion object {
        const val MBAP_PREFIX_LENGTH = 6
    }
}
