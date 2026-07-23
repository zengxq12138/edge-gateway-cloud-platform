package com.example.iot.gateway.infrastructure.modbus

interface ModbusClient {
    suspend fun connect()
    suspend fun readCoils(unitId: Int, startAddress: Int, quantity: Int): List<Boolean>
    suspend fun writeSingleCoil(unitId: Int, address: Int, on: Boolean)
    suspend fun disconnect()
}

