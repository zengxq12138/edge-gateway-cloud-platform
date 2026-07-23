# Edge Gateway Cloud Platform

当前已完成设计文档的第 1～4 步：工程骨架、基础设施配置、四路 Modbus TCP
模拟器，以及边缘网关的 Modbus 驱动和轮询重连。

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

## 3. 验证四路 Modbus 继电器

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

## 4. 运行边缘网关

```powershell
.\gradlew.bat :edge-gateway:run
```

网关默认每秒读取 Coil 0～3。读取失败时设备变为离线，等待两秒后重新连接。

默认配置位于：

```text
edge-gateway/src/main/resources/devices.yaml
```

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
