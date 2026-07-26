# Edge Gateway Cloud Platform

当前已完成工程骨架、基础设施配置、四路 Modbus TCP 模拟器，以及边缘网关的
Modbus TCP/RTU 接入、共享连接、轮询和故障恢复。云服务仍是骨架。

## 目录

```text
edge-gateway/       Kotlin + Vert.x 边缘网关
cloud-service/      Kotlin + Vert.x 云服务骨架
infrastructure/     MQTT Broker 与模拟器的 Compose 配置
simulated-device/   四线圈 Modbus TCP 模拟器
```

PostgreSQL 使用宿主机现有服务，不在 Compose 中创建。数据库连接信息将在云服务阶段通过
环境变量注入，密码不提交到仓库。

## 1. 编译与测试

```powershell
$env:JAVA_HOME = "D:\java\java21"
.\gradlew.bat clean test
```

首次运行会下载固定的 Gradle 9.2.0 和项目依赖。

## 2. 在 WSL Docker 中启动基础设施

从 WSL 执行：

```bash
cd /mnt/d/projects/edge-gateway-cloud-platform
docker compose -f infrastructure/compose.yaml up -d --build
docker compose -f infrastructure/compose.yaml ps
```

开放端口：

- MQTT：`localhost:1883`
- Modbus TCP：`localhost:1502`
- PostgreSQL：使用宿主机 `localhost:5432`

关闭服务：

```bash
docker compose -f infrastructure/compose.yaml down
```

## 3. 验证 Modbus TCP 模拟设备

读取当前状态：

```powershell
.\gradlew.bat :edge-gateway:modbusSmoke
```

打开第一路继电器并写后确认：

```powershell
.\gradlew.bat :edge-gateway:modbusSmoke --args="--set 1 on"
```

关闭第一路：

```powershell
.\gradlew.bat :edge-gateway:modbusSmoke --args="--set 1 off"
```

如果 WSL 使用的网络模式不能转发 `localhost`，可以临时指定 WSL 地址：

```powershell
.\gradlew.bat :edge-gateway:modbusSmoke --args="--host <WSL_IP> --set 1 on"
```

## 4. 验证真实 Modbus RTU 设备

Windows 当前使用 `COM4` 作为示例。先复制 RTU 配置，避免修改默认 TCP 配置：

```powershell
Copy-Item `
  edge-gateway/src/main/resources/devices-rtu.example.yaml `
  edge-gateway/src/main/resources/devices-rtu.local.yaml
```

编辑 `devices-rtu.local.yaml`，把以下参数改成 Modbus Poll 已验证的值：

```yaml
serialPort: COM4
baudRate: 9600
dataBits: 8
stopBits: 1
parity: NONE
requestTimeoutMs: 2000

unitId: 1
relayStartAddress: 0
relayQuantity: 4
```

关闭 Modbus Poll。Windows 串口通常不能被两个程序同时打开。

先执行只读验证，不会改变继电器状态：

```powershell
$env:JAVA_HOME = "D:\java\java21"
.\gradlew.bat :edge-gateway:modbusSmoke `
  --args="--config edge-gateway/src/main/resources/devices-rtu.local.yaml --device relay-rtu-001"
```

成功时会输出类似：

```text
Testing relay-rtu-001 through modbus-rtu connection rs485-main
Current state: DeviceState(... properties={relay.1=BooleanValue(...), ...})
```

确认只读通信正常后，再显式执行写入测试。下面的命令会真实控制第一路继电器：

```powershell
.\gradlew.bat :edge-gateway:modbusSmoke `
  --args="--config edge-gateway/src/main/resources/devices-rtu.local.yaml --device relay-rtu-001 --set 1 on"

.\gradlew.bat :edge-gateway:modbusSmoke `
  --args="--config edge-gateway/src/main/resources/devices-rtu.local.yaml --device relay-rtu-001 --set 1 off"
```

写入成功后程序会立即回读，并输出 `Confirmed state`。常见错误：

- `failed to open port`：COM 口错误，或者仍被 Modbus Poll 占用。
- `request timed out`：波特率、校验位、停止位、Unit ID 或接线不一致。
- CRC 错误：串口参数不一致或线路干扰。
- Modbus exception：Coil 地址或设备支持的功能码不匹配。

## 5. 运行边缘网关

```powershell
.\gradlew.bat :edge-gateway:run
```

网关默认每秒读取 Coil 0～3。读取失败时设备变为离线，等待两秒后重新连接。

默认配置位于：

```text
edge-gateway/src/main/resources/devices.yaml
```

使用 RTU 配置运行：

```powershell
$env:GATEWAY_CONFIG = "edge-gateway/src/main/resources/devices-rtu.local.yaml"
.\gradlew.bat :edge-gateway:run
```

`connections` 表示共享物理连接，`devices` 表示逻辑设备。多个不同 Unit ID
可以引用同一个 RTU connection，网关只打开一次串口并串行发送请求。

使用 Modbus Slave GUI 时，先停止仓库自带的模拟器，避免占用同一个 1502 端口：

```bash
docker compose -f infrastructure/compose.yaml stop modbus-simulator
```

然后把 Modbus Slave 配置为：

```text
Modbus TCP: 127.0.0.1:1502
Unit ID: 1
Coil: 0～3
```
