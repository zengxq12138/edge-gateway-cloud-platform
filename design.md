# Modbus 设备接入、边缘网关与云平台设计概要

## 1. 项目目标

构建一个小型工业物联网系统，先使用 **Modbus Slave 模拟四路 Modbus 继电器**，完成以下完整控制链路： 

```text
Web 控制台
    ↓ HTTP
云平台
    ↓ MQTT
边缘网关
    ↓ Modbus TCP
虚拟继电器设备
```

真实继电器到货后，将设备通信从 Modbus TCP 切换为 Modbus RTU，云平台、MQTT协议和业务模型原则上不需要修改。

------

## 2. 系统范围

第一阶段系统包含四个核心组件：

```text
┌──────────────────────────────────────────┐
│                Web 控制台                 │
│       查看设备状态、控制四路继电器         │
└───────────────────┬──────────────────────┘
                    │ HTTP / WebSocket
                    ▼
┌──────────────────────────────────────────┐
│                云平台服务                 │
│  设备管理、命令管理、设备影子、MQTT通信     │
└───────────────────┬──────────────────────┘
                    │ MQTT
                    ▼
┌──────────────────────────────────────────┐
│                边缘网关                   │
│ MQTT客户端、设备驱动、状态轮询、协议转换    │
└───────────────────┬──────────────────────┘
                    │ Modbus TCP
                    ▼
┌──────────────────────────────────────────┐
│             Modbus Slave                 │
│         模拟四路 Modbus 继电器设备          │
└──────────────────────────────────────────┘
```

此外：

- **Modbus Poll**：仅作为测试和排障工具
- **MQTT Broker**：负责云平台与网关之间的消息转发
- **PostgreSQL**：保存设备、状态和命令记录

------

## 3. 组件职责

### 3.1 Modbus Slave

模拟真实四路继电器。

建议配置：

```yaml
protocol: Modbus TCP
host: 127.0.0.1
port: 1502
unitId: 1
```

线圈映射：

| Modbus Coil地址 | 设备功能 |
| --------------- | -------- |
| 0               | 继电器1  |
| 1               | 继电器2  |
| 2               | 继电器3  |
| 3               | 继电器4  |

支持的核心功能码：

| 功能码 | 用途             |
| ------ | ---------------- |
| 01     | 读取多个线圈状态 |
| 05     | 写单个线圈       |
| 0F     | 写多个线圈       |

------

### 3.2 Modbus Poll

Modbus Poll 不属于最终运行系统，仅用于：

- 验证 Modbus Slave 是否正常
- 测试线圈地址
- 手动读写设备状态
- 排查网关与设备之间的通信问题
- 对照原始 Modbus 请求和响应

正常运行链路中，应由边缘网关替代 Modbus Poll。

------

### 3.3 边缘网关

边缘网关采用 Kotlin + Vert.x 开发。

核心职责：

1. 管理设备连接
2. 定时读取 Modbus 状态
3. 将 Modbus数据转换为统一设备模型
4. 通过 MQTT 上报设备状态
5. 接收云端控制命令
6. 将控制命令转换为 Modbus写操作
7. 写入后重新读取设备实际状态
8. 返回命令执行结果
9. 处理设备断线、重连和超时

网关逻辑：

```text
MQTT命令
   ↓
命令校验
   ↓
查找目标设备
   ↓
转换为Modbus写线圈操作
   ↓
执行写入
   ↓
重新读取设备状态
   ↓
发布状态和命令结果
```

------

### 3.4 MQTT Broker

MQTT Broker 用于连接云平台和边缘网关。

开发阶段可使用：

```text
Mosquitto
```

主要传输：

- 云端控制命令
- 设备状态
- 命令执行结果
- 网关在线状态
- 设备在线状态

------

### 3.5 云平台

云平台采用 Kotlin + Vert.x 开发，第一版使用单体服务，不提前拆分微服务。

核心职责：

- 设备注册和查询
- 网关管理
- 设备状态管理
- MQTT命令发布
- MQTT状态订阅
- 命令生命周期管理
- 设备影子维护
- 对外提供 HTTP API
- 保存操作记录

------

### 3.6 Web控制台

第一版只需要实现：

- 显示设备在线状态
- 显示四路继电器状态
- 控制每一路开关
- 显示命令执行状态
- 显示最后更新时间

界面示意：

```text
设备：relay-001          状态：在线

继电器1    [开]
继电器2    [关]
继电器3    [关]
继电器4    [开]

最后上报：2026-07-22 16:30:00
```

------

## 4. 统一设备模型

云平台不直接感知 Modbus寄存器、功能码等底层细节。

统一设备状态：

```json
{
  "deviceId": "relay-001",
  "gatewayId": "gateway-001",
  "online": true,
  "channels": [
    {
      "channel": 1,
      "on": true
    },
    {
      "channel": 2,
      "on": false
    },
    {
      "channel": 3,
      "on": false
    },
    {
      "channel": 4,
      "on": false
    }
  ],
  "timestamp": "2026-07-22T16:30:00+08:00"
}
```

统一控制命令：

```json
{
  "commandId": "cmd-001",
  "deviceId": "relay-001",
  "type": "SET_RELAY",
  "channel": 1,
  "on": true,
  "timestamp": "2026-07-22T16:30:00+08:00"
}
```

底层转换关系：

```text
channel = 1
    ↓
Coil地址 = channel - 1
    ↓
写 Coil 0 = ON
```

------

## 5. MQTT Topic设计

统一使用版本前缀：

```text
iot/v1
```

### 5.1 云端下发命令

```text
iot/v1/devices/{deviceId}/command
```

示例：

```text
iot/v1/devices/relay-001/command
```

消息：

```json
{
  "commandId": "cmd-001",
  "type": "SET_RELAY",
  "channel": 1,
  "on": true
}
```

------

### 5.2 网关上报状态

```text
iot/v1/devices/{deviceId}/state
```

示例：

```text
iot/v1/devices/relay-001/state
```

------

### 5.3 命令执行结果

```text
iot/v1/devices/{deviceId}/command-reply
```

消息：

```json
{
  "commandId": "cmd-001",
  "deviceId": "relay-001",
  "success": true,
  "channel": 1,
  "on": true,
  "message": "Command executed"
}
```

------

### 5.4 网关状态

```text
iot/v1/gateways/{gatewayId}/status
```

示例：

```json
{
  "gatewayId": "gateway-001",
  "online": true,
  "timestamp": "2026-07-22T16:30:00+08:00"
}
```

------

## 6. HTTP API设计

### 查询设备

```http
GET /api/devices/relay-001
```

### 查询设备实时状态

```http
GET /api/devices/relay-001/state
```

### 控制单路继电器

```http
PUT /api/devices/relay-001/channels/1
Content-Type: application/json
{
  "on": true
}
```

建议返回异步命令：

```json
{
  "commandId": "cmd-001",
  "status": "PENDING"
}
```

### 查询命令结果

```http
GET /api/commands/cmd-001
```

返回：

```json
{
  "commandId": "cmd-001",
  "deviceId": "relay-001",
  "status": "SUCCESS",
  "result": {
    "channel": 1,
    "on": true
  }
}
```

------

## 7. 设备影子设计

设备影子用于保存云端期望状态和设备实际状态。

```json
{
  "deviceId": "relay-001",
  "desired": {
    "channels": {
      "1": true
    }
  },
  "reported": {
    "channels": {
      "1": true,
      "2": false,
      "3": false,
      "4": false
    }
  }
}
```

含义：

- `desired`：云端期望设备达到的状态
- `reported`：网关实际上报的状态

只有 `reported` 与 `desired` 一致，命令才能认为真正执行成功。

------

## 8. 数据库概要

第一版建议建立四张表。

### 8.1 网关表

```sql
create table gateway (
    gateway_id varchar(64) primary key,
    name varchar(128) not null,
    online boolean not null default false,
    last_online_at timestamptz,
    created_at timestamptz not null default now()
);
```

### 8.2 设备表

```sql
create table device (
    device_id varchar(64) primary key,
    gateway_id varchar(64),
    product_key varchar(64) not null,
    name varchar(128) not null,
    protocol varchar(32) not null,
    online boolean not null default false,
    last_online_at timestamptz,
    created_at timestamptz not null default now()
);
```

### 8.3 设备影子表

```sql
create table device_shadow (
    device_id varchar(64) primary key,
    desired jsonb not null default '{}'::jsonb,
    reported jsonb not null default '{}'::jsonb,
    updated_at timestamptz not null default now()
);
```

### 8.4 设备命令表

```sql
create table device_command (
    command_id varchar(64) primary key,
    device_id varchar(64) not null,
    command_type varchar(32) not null,
    payload jsonb not null,
    status varchar(32) not null,
    result jsonb,
    created_at timestamptz not null default now(),
    completed_at timestamptz
);
```

命令状态：

```text
PENDING
SENT
SUCCESS
FAILED
TIMEOUT
```

------

## 9. 网关项目结构

```text
edge-gateway/
├── application/
│   ├── driver/
│   │   └── RelayDeviceDriver.kt
│   ├── GatewayVerticle.kt
│   └── DevicePollingService.kt
│
├── domain/
│   ├── Device.kt
│   ├── DeviceState.kt
│   ├── DeviceCommand.kt
│   ├── DeviceDataAccess.kt
│   └── DeviceDriver.kt
│
├── infrastructure/
│   ├── protocol/
│   │   ├── ProtocolConnection.kt
│   │   └── ProtocolProvider.kt
│   ├── modbus/
│   │   ├── ModbusClient.kt
│   │   ├── ModbusTcpClient.kt
│   │   ├── ModbusRtuClient.kt
│   │   └── ModbusProtocolConnection.kt
│   └── DeviceDriverFactory.kt
│
├── config/
│   └── devices.yaml
│
└── Main.kt
```

核心接口：

```kotlin
interface DeviceDriver {
    val deviceId: String
    suspend fun readState(): DeviceState
    suspend fun execute(command: DeviceCommand): DeviceState
}
```

这个接口将具体通信协议与上层业务隔离。物理连接由 `ProtocolConnection`
单独管理，避免多个逻辑设备重复打开同一个串口或 OPC UA Session。

未来可以增加：

```text
ModbusTcpProtocolProvider
ModbusRtuProtocolProvider
OpcUaProtocolProvider
```

------

## 10. 云平台项目结构

```text
cloud-service/
├── api/
│   ├── DeviceApi.kt
│   └── CommandApi.kt
│
├── application/
│   ├── DeviceService.kt
│   ├── CommandService.kt
│   └── DeviceShadowService.kt
│
├── domain/
│   ├── Device.kt
│   ├── DeviceCommand.kt
│   └── DeviceShadow.kt
│
├── infrastructure/
│   ├── mqtt/
│   │   └── CloudMqttClient.kt
│   └── repository/
│       ├── DeviceRepository.kt
│       └── CommandRepository.kt
│
└── Main.kt
```

------

## 11. 核心业务流程

### 11.1 状态采集流程

```text
网关定时器触发
    ↓
读取 Coil 0～3
    ↓
转换为统一设备状态
    ↓
与上次状态比较
    ↓
发布 MQTT state
    ↓
云平台接收状态
    ↓
更新 device 和 device_shadow
    ↓
推送到 Web 控制台
```

------

### 11.2 控制流程

```text
用户点击“打开继电器1”
    ↓
Web调用云平台API
    ↓
云平台创建PENDING命令
    ↓
更新设备影子desired
    ↓
发布MQTT command
    ↓
网关接收命令
    ↓
写入Modbus Coil 0
    ↓
重新读取实际状态
    ↓
发布state和command-reply
    ↓
云平台更新reported
    ↓
命令状态改为SUCCESS
    ↓
Web显示最终状态
```

------

### 11.3 离线流程

```text
Modbus读取超时
    ↓
网关标记设备离线
    ↓
发布设备离线状态
    ↓
云平台更新设备状态
    ↓
新控制命令拒绝或进入等待状态
```

------

## 12. 可靠性设计

### 命令幂等

MQTT QoS 1可能重复投递，每条命令必须携带唯一：

```text
commandId
```

网关保存近期已处理命令，重复命令直接返回上一次结果，不再次执行。

### 写后确认

不能把“Modbus写请求成功”直接视为设备状态改变。

正确流程：

```text
写入线圈
   ↓
重新读取线圈
   ↓
读取结果符合期望
   ↓
命令成功
```

### 超时处理

命令可设置：

```text
5秒或10秒超时
```

超过时间没有收到网关回复时，将状态更新为：

```text
TIMEOUT
```

### 重连

网关应分别处理：

- MQTT断线重连
- Modbus断线重连
- Broker重启
- 模拟设备重启

------

## 13. 配置示例

```yaml
gateway:
  id: gateway-001

mqtt:
  host: localhost
  port: 1883
  clientId: gateway-001

devices:
  - deviceId: relay-001
    productKey: modbus-relay-4ch
    driver: relay
    connectionId: modbus-simulator
    pollIntervalMs: 1000
    settings:
      unitId: 1
      relayStartAddress: 0
      relayQuantity: 4
```

其中 TCP 连接单独定义为：

```yaml
connections:
  - connectionId: modbus-simulator
    protocol: modbus-tcp
    settings:
      host: 127.0.0.1
      port: 1502
      requestTimeoutMs: 2000
```

真实 RTU 设备使用共享串口连接：

```yaml
connections:
  - connectionId: rs485-main
    protocol: modbus-rtu
    settings:
      serialPort: COM4
      baudRate: 9600
      dataBits: 8
      stopBits: 1
      parity: NONE
      requestTimeoutMs: 2000
```

------

## 14. 开发阶段规划

### 第一阶段：虚拟设备

完成 Modbus Slave 配置：

```text
127.0.0.1:1502
Unit ID 1
Coil 0～3
```

使用 Modbus Poll 验证。

### 第二阶段：Modbus网关

实现：

- 连接 Modbus Slave
- 读取四路状态
- 写单路线圈
- 断线重连
- 状态轮询

### 第三阶段：MQTT接入

实现：

- 网关订阅控制命令
- 网关发布设备状态
- 发布命令执行结果
- 发布在线状态

### 第四阶段：云平台API

实现：

- 查询设备
- 查询状态
- 控制继电器
- 查询命令状态

### 第五阶段：数据库和设备影子

实现：

- 设备持久化
- 命令记录
- `desired/reported`
- 在线状态管理

### 第六阶段：Web控制台

实现四路继电器控制页面。

### 第七阶段：接入真实设备

将：

```text
Modbus TCP + Modbus Slave
```

替换为：

```text
Modbus RTU + USB-RS485 + 真实继电器
```

------

## 15. 第一版验收标准

系统应完成以下闭环：

```text
调用控制API
    ↓
云平台生成命令
    ↓
通过MQTT下发
    ↓
网关收到命令
    ↓
写入Modbus Slave线圈
    ↓
Modbus Slave状态变化
    ↓
网关读取实际状态
    ↓
通过MQTT上报
    ↓
云平台更新设备影子
    ↓
API查询到最新状态
```

具体测试：

```http
PUT /api/devices/relay-001/channels/1
{
  "on": true
}
```

预期结果：

```text
Modbus Slave中的Coil 0从0变为1
设备影子reported.channel1变为true
命令状态变为SUCCESS
Web页面显示继电器1已开启
```

------

## 16. 核心设计原则

1. **云平台不感知Modbus细节**
   云平台只处理统一设备模型。
2. **设备协议封装在网关驱动中**
   Modbus地址、功能码和串口参数不进入业务层。
3. **实际状态以设备上报为准**
   API调用成功不等于设备执行成功。
4. **模拟设备与真实设备可替换**
   Modbus Slave和真实继电器共用同一设备模型。
5. **第一版保持单体和最小闭环**
   暂不拆微服务，不引入Kafka、时序数据库或复杂规则引擎。

最终项目边界：

```text
iot-platform/
├── cloud-service
├── edge-gateway
├── web-console
├── infrastructure
│   ├── mosquitto
│   └── postgresql
└── simulated-device
    └── Modbus Slave
```
