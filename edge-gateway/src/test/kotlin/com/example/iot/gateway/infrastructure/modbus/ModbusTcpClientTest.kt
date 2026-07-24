package com.example.iot.gateway.infrastructure.modbus

import io.vertx.core.Vertx
import io.vertx.core.buffer.Buffer
import io.vertx.core.net.NetSocket
import io.vertx.kotlin.coroutines.coAwait
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals

class ModbusTcpClientTest {
    @Test
    fun `reads and writes coils over a fragmented Vertx TCP response`() = runBlocking {
        val vertx = Vertx.vertx()
        val server = vertx.createNetServer()
            .connectHandler(::handleConnection)
            .listen(0, "127.0.0.1")
            .coAwait()
        val client = ModbusTcpClient(
            vertx = vertx,
            host = "127.0.0.1",
            port = server.actualPort(),
            timeoutMs = 2_000,
        )

        try {
            client.connect()

            assertEquals(listOf(true, false, true), client.readCoils(1, 0, 3))
            client.writeSingleCoil(1, 2, true)
        } finally {
            client.disconnect()
            server.close().coAwait()
            vertx.close().coAwait()
        }
    }

    private fun handleConnection(socket: NetSocket) {
        var received = Buffer.buffer()
        socket.handler { chunk ->
            received.appendBuffer(chunk)
            if (received.length() >= MBAP_PREFIX_LENGTH) {
                val frameLength = MBAP_PREFIX_LENGTH + received.getUnsignedShort(4)
                if (received.length() >= frameLength) {
                    val request = received.getBuffer(0, frameLength)
                    received = received.getBuffer(frameLength, received.length())
                    writeFragmented(socket, responseFor(request))
                }
            }
        }
    }

    private fun responseFor(request: Buffer): Buffer {
        val function = request.getUnsignedByte(7).toInt()
        val pdu = when (function) {
            0x01 -> Buffer.buffer()
                .appendUnsignedByte(0x01)
                .appendUnsignedByte(0x01)
                .appendUnsignedByte(0b00000101)

            0x05 -> request.getBuffer(7, request.length())
            else -> error("Unexpected test function: $function")
        }
        return Buffer.buffer()
            .appendUnsignedShort(request.getUnsignedShort(0))
            .appendUnsignedShort(0)
            .appendUnsignedShort(pdu.length() + 1)
            .appendUnsignedByte(request.getUnsignedByte(6))
            .appendBuffer(pdu)
    }

    private fun writeFragmented(socket: NetSocket, response: Buffer) {
        val splitAt = 5
        socket.write(response.getBuffer(0, splitAt))
            .compose { socket.write(response.getBuffer(splitAt, response.length())) }
    }

    private companion object {
        const val MBAP_PREFIX_LENGTH = 6
    }
}
