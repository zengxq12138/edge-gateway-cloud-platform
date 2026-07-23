"""Minimal four-coil Modbus TCP simulator for local development.

Supported function codes:
  0x01 - Read Coils
  0x05 - Write Single Coil
  0x0F - Write Multiple Coils
"""

import asyncio
import logging
import struct


HOST = "0.0.0.0"
PORT = 1502
UNIT_ID = 1
COILS = [False, False, False, False]

logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s %(levelname)s %(message)s",
)
LOGGER = logging.getLogger("modbus-simulator")


def exception_response(function_code: int, exception_code: int) -> bytes:
    return bytes([function_code | 0x80, exception_code])


def handle_pdu(pdu: bytes) -> bytes:
    if not pdu:
        return exception_response(0, 3)

    function_code = pdu[0]

    if function_code == 0x01:
        if len(pdu) != 5:
            return exception_response(function_code, 3)
        start, quantity = struct.unpack(">HH", pdu[1:5])
        if quantity < 1 or start + quantity > len(COILS):
            return exception_response(function_code, 2)
        packed = 0
        for offset in range(quantity):
            if COILS[start + offset]:
                packed |= 1 << offset
        return bytes([function_code, 1, packed])

    if function_code == 0x05:
        if len(pdu) != 5:
            return exception_response(function_code, 3)
        address, value = struct.unpack(">HH", pdu[1:5])
        if address >= len(COILS):
            return exception_response(function_code, 2)
        if value not in (0x0000, 0xFF00):
            return exception_response(function_code, 3)
        COILS[address] = value == 0xFF00
        LOGGER.info("Coil %d set to %s; state=%s", address, COILS[address], COILS)
        return pdu

    if function_code == 0x0F:
        if len(pdu) < 6:
            return exception_response(function_code, 3)
        start, quantity, byte_count = struct.unpack(">HHB", pdu[1:6])
        if quantity < 1 or start + quantity > len(COILS):
            return exception_response(function_code, 2)
        if byte_count != (quantity + 7) // 8 or len(pdu) != 6 + byte_count:
            return exception_response(function_code, 3)
        for offset in range(quantity):
            COILS[start + offset] = bool(pdu[6 + offset // 8] & (1 << (offset % 8)))
        LOGGER.info("Coils %d..%d updated; state=%s", start, start + quantity - 1, COILS)
        return bytes([function_code]) + struct.pack(">HH", start, quantity)

    return exception_response(function_code, 1)


async def handle_client(reader: asyncio.StreamReader, writer: asyncio.StreamWriter) -> None:
    peer = writer.get_extra_info("peername")
    LOGGER.info("Client connected: %s", peer)
    try:
        while True:
            header = await reader.readexactly(7)
            transaction_id, protocol_id, length, unit_id = struct.unpack(">HHHB", header)
            if protocol_id != 0 or length < 2:
                LOGGER.warning("Invalid MBAP header from %s", peer)
                break
            pdu = await reader.readexactly(length - 1)
            response_pdu = (
                handle_pdu(pdu)
                if unit_id == UNIT_ID
                else exception_response(pdu[0] if pdu else 0, 11)
            )
            response_header = struct.pack(">HHHB", transaction_id, 0, len(response_pdu) + 1, unit_id)
            writer.write(response_header + response_pdu)
            await writer.drain()
    except asyncio.IncompleteReadError:
        pass
    except (ConnectionError, OSError) as error:
        LOGGER.warning("Connection error from %s: %s", peer, error)
    finally:
        writer.close()
        await writer.wait_closed()
        LOGGER.info("Client disconnected: %s", peer)


async def main() -> None:
    server = await asyncio.start_server(handle_client, HOST, PORT)
    LOGGER.info("Modbus TCP simulator listening on %s:%d, unitId=%d", HOST, PORT, UNIT_ID)
    async with server:
        await server.serve_forever()


if __name__ == "__main__":
    asyncio.run(main())
