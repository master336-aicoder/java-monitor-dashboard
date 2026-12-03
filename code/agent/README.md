# Monitor Agent

轻量级主机采集 Agent（Go，单静态二进制，无第三方依赖）。属于监控平台"Agent 模式"采集通道，
与"主动检查模式"（SSH / WinRM / JDBC / SNMP / HTTP / JMX 插件）互为补充。

## 1. 能力

| 能力 | 说明 |
| --- | --- |
| 指标采集 | CPU 使用率 / 核数 / 负载、内存与 Swap、根分区容量与 inode、网卡收发字节、运行时长 |
| 断点续传 | 内存环形缓冲（默认 5000 点），推送失败保留，恢复后按批补发 |
| 心跳上报 | 周期上报队列长度与丢弃计数，平台据此更新主机在线状态 |
| 注册上报 | 启动时上报 hostname / IP / OS 类型 / 版本，平台侧建立 agent-host 关联 |
| 单文件部署 | `CGO_ENABLED=0` 静态编译，Linux 免依赖；Windows 通过 PowerShell CIM 采集 |

采集到的指标 key 与 `metric_definition` 种子数据一致：`cpu.usage`、`cpu.cores`、`cpu.load1/5/15`、
`mem.total_mb`、`mem.used_mb`、`mem.available_mb`、`mem.usage_pct`、`swap.usage_pct`、
`disk.usage_pct`、`disk.used_gb`、`disk.total_gb`、`disk.inode_usage_pct`、`net.rx_bytes`、
`net.tx_bytes`、`os.uptime_sec`。

## 2. 协议

所有请求 `POST`，`Content-Type: application/json`，服务端返回统一信封 `{code,message,data,traceId,timestamp}`，
`code == "0"` 表示成功。Base URL 为平台地址 + `/monitor`（与后端 `server.servlet.context-path` 一致）。

| 路径 | 用途 | 请求体要点 |
| --- | --- | --- |
| `/agent/v1/register` | 注册 / 重新注册 | `agentId, hostname, ip, version, osType, token` |
| `/agent/v1/heartbeat` | 心跳 | `agentId, token, queueSize, droppedCount` |
| `/agent/v1/ingest` | 指标上报 | `agentId, token, points[]`，返回 `{accepted}` |
| `/agent/v1/config` | 拉取配置（GET） | 请求头 `X-Agent-Id` / `X-Agent-Token` |

`points[]` 元素结构：

```json
{ "objectType": "HOST", "objectId": "agent-6f1c9a3b7d20", "metricKey": "cpu.usage",
  "timestamp": 1796300000000, "value": 23.41, "labels": { "mount": "/" } }
```

`objectId` 使用 `agentId`：平台通过 `host.agent_id` 建立 agent → 主机映射，
因此同一台主机无需重复配置主机 ID。

## 3. 构建

```bash
# Linux amd64（生产）
CGO_ENABLED=0 GOOS=linux GOARCH=amd64 go build -trimpath \
  -ldflags "-s -w -X main.Version=1.0.0" -o monitor-agent .

# Linux arm64
CGO_ENABLED=0 GOOS=linux GOARCH=arm64 go build -trimpath -o monitor-agent-arm64 .

# Windows
$env:CGO_ENABLED='0'; go build -trimpath -ldflags '-s -w' -o monitor-agent.exe .
```

## 4. 部署

```bash
install -m 0755 monitor-agent /opt/monitor-agent/monitor-agent
install -m 0600 agent.json /opt/monitor-agent/agent.json
# 首次启动若 agent.json 不存在，会自动生成模板（含随机 agentId 与 token）
/opt/monitor-agent/monitor-agent -config /opt/monitor-agent/agent.json
```

systemd 单元示例：

```ini
[Unit]
Description=Monitor Agent
After=network-online.target

[Service]
ExecStart=/opt/monitor-agent/monitor-agent -config /opt/monitor-agent/agent.json
Restart=always
RestartSec=10
DynamicUser=true

[Install]
WantedBy=multi-user.target
```

验证：

```bash
./monitor-agent -once -config ./agent.json   # 采集一次并推送，便于连通性排查
```

## 5. 配置项（agent.json）

| 字段 | 默认 | 说明 |
| --- | --- | --- |
| `serverUrl` | — | 平台地址，含 `/monitor`，不要以 `/` 结尾 |
| `agentId` | 自动生成 | 全局唯一；与平台 `agent.agent_id` 对应 |
| `token` | 自动生成 | 平台侧存 SHA-256，明文仅保存在本地配置文件（0600） |
| `intervalSeconds` | 60 | 采集周期 |
| `heartbeatSeconds` | 30 | 心跳周期 |
| `queueCapacity` | 5000 | 环形缓冲容量，满则丢弃最旧数据并累计 `droppedCount` |
| `insecureSkipVerify` | false | 自签证书场景可置 true，生产不建议 |

## 6. 已知限制

- 仅采集根分区（Linux `/`、Windows `C:`）容量；多挂载点采集留待后续版本（`diskMounts` 已在配置中预留）。
- Windows 采集依赖 PowerShell 5.1+ 的 `Get-CimInstance` / `Get-NetAdapterStatistics`，无 cgo。
- 无本地磁盘落盘缓冲：进程重启后未发送的内存数据会丢失。
- 无自动升级：版本升级需替换二进制并重启。