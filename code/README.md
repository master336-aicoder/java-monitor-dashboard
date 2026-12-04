# Monitor Dashboard 平台 — 代码工程说明

本目录是《监控平台需求分析》《技术详细设计》《接口设计》《数据库设计》《UI 设计规范》《指标清单》《开发计划》
七份文档的落地实现。技术基线 **Spring Boot 3.5.9 / Spring Framework 6.2.x / JDK 21 / MySQL 8.0 / Vue 3 + Vite + Bootstrap 5**。

- 后端统一上下文路径：`/monitor`
- 后端 HTTP 端口：`18080`，管理端口（Actuator）：`18081`（不经过 Nginx，不对外暴露）
- 前端构建 base：`/monitor/`，生产由 Nginx 托管静态文件并反代 API
- 统一响应信封：`{code,message,data,traceId,timestamp}`，`code == "0"` 表示成功

---

## 1. 目录结构

```
code/
├── pom.xml                     聚合 POM（packaging=pom，parent=spring-boot-starter-parent:3.5.9）
├── monitor-common/             公共层：统一响应、异常与错误码、TraceId、JSON/加密/时间工具、指标模型
├── monitor-dao/                MyBatis-Plus 实体与 Mapper（39 张表）
├── monitor-domain/             领域服务：主机、组件、生命周期、采集任务、Agent、分页支持
├── monitor-collect/            采集能力
│   ├── collector-spi/          插件 SPI、调度、注册表
│   └── collector-plugins/      8 个内置插件（Linux SSH / WinRM / HTTP / MySQL / Redis / SNMP / JMX）
├── monitor-metric/             指标写入、分层降采样、查询、最新值缓存
├── monitor-alert/              告警规则、判定引擎、事件、通知分发
├── monitor-view/               总览与自定义看板渲染
├── monitor-report/             报表模板、任务、导出（XLSX/CSV）、订阅
├── monitor-system/             认证鉴权、用户、角色、审计、系统参数、数据字典
├── monitor-api/                REST 控制器、Spring Security、SSE、Agent 接入、OpenAPI
├── monitor-bootstrap/          启动模块（唯一可执行 jar）+ Flyway 迁移脚本 + 配置文件
├── web/                        Vue 3 前端
├── agent/                      Go 采集 Agent（静态二进制）
└── deploy/                     Nginx 配置、systemd 单元、部署与构建脚本
```

依赖方向：`monitor-api → 各业务域 → monitor-domain → monitor-dao → monitor-common`。
`monitor-common` 不依赖任何业务模块；`monitor-dao` 不依赖 `monitor-domain`。

---

## 2. 构建与运行

### 2.1 环境要求

| 组件 | 版本 |
| --- | --- |
| JDK | 21（本机 `D:\Programs\Java\jdk-21`） |
| Maven | 3.6.3+（本机 `D:\Programs\apache-maven-3.6.3\bin\mvn.cmd`，仓库 `D:\maven\repo`） |
| MySQL | 8.0（库 `monitor`，Flyway 自动建表） |
| Node.js | 20+（本机 v26.10.0） |
| Go | 1.21+（仅编译 Agent 需要） |
| Nginx | 1.20+（仅生产部署需要） |

### 2.2 后端

```powershell
cd code
$env:JAVA_HOME='D:\Programs\Java\jdk-21'
D:\Programs\apache-maven-3.6.3\bin\mvn.cmd -B -DskipTests package
java -jar monitor-bootstrap\target\monitor-bootstrap-1.0.0.jar --spring.profiles.active=dev
```

首次启动 Flyway 自动执行 `V1__init.sql`（39 张表）与 `V2__seed.sql`（角色/权限/字典/指标定义/告警规则等种子数据），
并创建默认管理员 `admin / Monitor@123`（首次登录请立即修改）。

数据库重置（开发环境）：

```sql
DROP DATABASE IF EXISTS monitor;
CREATE DATABASE monitor DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
```

### 2.3 前端

```powershell
cd code\web
npm install
npm run dev      # http://127.0.0.1:5173/monitor/ ，API 通过 Vite 代理到 18080
npm run build    # 产物 dist/，由 Nginx 托管到 /monitor/
```

### 2.4 Agent

```powershell
cd code\agent
$env:CGO_ENABLED='0'
go build -trimpath -ldflags "-s -w -X main.Version=1.0.0" -o monitor-agent.exe .
.\monitor-agent.exe -once -config .\agent.json   # 采集一次并推送，用于连通性验证
```

详见 `code/agent/README.md`。

### 2.5 一键脚本

- `deploy/scripts/build.ps1`：Windows 本地打包后端 + 前端 + Agent，`-Run` 可直接启动后端。
- `deploy/scripts/deploy.sh`：Linux 生产部署（`backend|web|agent|all`），含 systemd 安装与 Nginx reload。
- `deploy/nginx/monitor.conf`：生产站点配置（静态托管 + API 反代 + SSE 关闭缓冲）。
- `deploy/scripts/monitor.service`、`monitor.env`：systemd 单元与环境变量模板。

---

## 3. 关键实现说明

### 3.1 存储分层

`metric_raw`（15 天，按月 RANGE 分区）→ `metric_1m`（90 天）→ `metric_5m`（1 年）→ `metric_1h`（3 年）。
`DownsampleService` 定时把细粒度数据聚合到粗粒度表；`MetricQueryService` 按时间跨度自动选择最合适的表。
MySQL 分区要求主键包含分区键，因此 `metric_raw` 主键为 `(id, ts)`。

### 3.2 告警判定

`AlertEngine` 定时扫描启用规则，按 `ruleType` 分派：`THRESHOLD`（阈值+持续时长）、`BASELINE`（基线偏移）、
`EXPRESSION`（Aviator 表达式）、`NO_DATA`（无数据超时）。状态机 `OK → PENDING → FIRING → RESOLVED`
（含 `ACK` / `CLOSED`），状态变更发布 `AlertChangedEvent`，由 `NotifyDispatcher` 按通知策略与静默规则分发，
同时经 `AlertStreamService` 通过 SSE `/monitor/api/v1/alerts/stream` 推送到前端。

### 3.3 采集双模式

- **主动检查**：`CollectScheduler` 按 `collect_task.cron` 调度插件，插件通过 SSH/WinRM/JDBC/SNMP/HTTP/JMX 拉取数据。
- **Agent 推送**：Go Agent 通过 `/monitor/agent/v1/ingest` 上报，平台按 `agent_id` 关联主机。

### 3.4 认证授权

JWT（HS256，jjwt 0.12.6）+ BCrypt。`JwtAuthFilter` 解析 Bearer Token 并注入 `CurrentUser`；
`SecurityConfig` 放行登录、Agent 接入、内部接口、健康检查与 OpenAPI。前端按权限码（如 `host:view`）过滤菜单与按钮。

---

## 4. 与设计文档的偏差（重要）

实现过程中基于"不引入 Spring Cloud、不引入 Quartz、单库可运行"的约束做了如下简化，均已在代码注释与本节说明：

| # | 文档设计 | 实际实现 | 原因与影响 |
| --- | --- | --- | --- |
| 1 | 各域先定义 Service 接口再实现 | 直接用 `@Service` 具体类 | 单体应用无多实现需求，减少样板代码；对外契约由 Controller + OpenAPI 保证 |
| 2 | Quartz 集群调度 | Spring `ThreadPoolTaskScheduler` + `CronTrigger` | 省去 11 张 Quartz 表；单实例部署无集群选主需求。**多实例部署需改为 Quartz 或加分布式锁** |
| 3 | 时序数据库（InfluxDB/TDengine） | MySQL 分区表 + 降采样 | 一期降低运维成本；写入吞吐上限约数千点/秒，超过需引入专用 TSDB |
| 4 | Redis 会话与最新值缓存 | 内存缓存 + 可选 Redis（`spring-boot-starter-data-redis`，未配置时自动降级） | 本机未部署 Redis；单实例内存缓存足够，多实例需启用 Redis |
| 5 | Nacos 配置中心 + 注册中心 | 直接依赖 `nacos-client`，`monitor.nacos.enabled=false` 默认关闭 | 未部署 Nacos；开关打开后可注册 |
| 6 | 报表按订阅 cron 精确触发 | 简化 cron 解析（支持 `分 时 日 月 周` 五段），`ReportTaskService` 定时扫描 | 满足日报/周报/月报场景，复杂表达式不支持 |
| 7 | WinRM 支持 Negotiate/Kerberos | 仅 Basic over HTTP/HTTPS | 依赖 JDK 内置能力，避免引入 Kerberos 配置复杂度；生产建议 Windows 主机改用 Agent |
| 8 | Windows 主机指标优先 WinRM | 优先 Agent，WinRM 兜底 | WinRM 采集项少且易受策略限制 |
| 9 | 分区自动维护 | 手工/运维脚本按月建分区（`pmax` 兜底） | 避免应用内 DDL 权限；上线前需确认 `pmax` 分区存在 |
| 10 | 接口层 DTO 与实体分离 | 简单场景直接返回实体，复杂入参用 record DTO（`AuthDtos`） | 减少映射代码；敏感字段（`password`、`tokenHash`）在序列化处排除 |

---

## 5. 接口一览

OpenAPI：`http://127.0.0.1:18080/monitor/v3/api-docs`；Swagger UI：`http://127.0.0.1:18080/monitor/swagger-ui.html`。

| 域 | 前缀 | 主要端点 |
| --- | --- | --- |
| 认证 | `/api/v1/auth` | `login`、`refresh`、`logout`、`me`、`change-password` |
| 总览 | `/api/v1/overview` | `GET /` |
| 主机 | `/api/v1/hosts` | 列表/详情/增删改、`/stats`、`/groups`、`/{id}/tags` |
| 中间件 | `/api/v1/components` | 列表/详情/增删改、`/stats`、`/clusters` |
| 生命周期 | `/api/v1/lifecycle` | `eol-summary`、条目维护、OS 版本信息 |
| 采集 | `/api/v1/collect-tasks` | 任务 CRUD、`/{id}/run`、`/{id}/runs`、`/plugins`、`/test-connection` |
| 指标 | `/api/v1/metrics` | `definitions`、`series`、`latest`、`latest-batch` |
| 告警 | `/api/v1/alerts`、`/api/v1/alert-rules` | 事件列表/确认/关闭、SSE 流；规则 CRUD |
| 通知 | `/api/v1/notify` | 通道、策略、静默、值班 |
| 看板 | `/api/v1/dashboards` | CRUD、`/{id}/render` |
| 报表 | `/api/v1/reports` | 模板、任务、生成、下载、订阅 |
| 系统 | `/api/v1/users`、`/roles`、`/configs`、`/dicts`、`/audit-logs` | 用户/角色/参数/字典/审计 |
| Agent | `/agent/v1` | `register`、`heartbeat`、`ingest`、`config` |
| 内部 | `/internal/v1` | 服务间调用（预留） |

---

## 6. 前端说明

- 路由 17 个业务页面 + 登录页，`createWebHistory('/monitor/')`。
- 状态：`stores/auth.js`（reactive + localStorage `monitor.auth`），权限码控制菜单与按钮。
- 组件：`ModalDialog`、`AppPagination`、`ChartBox`（ECharts 封装 + ResizeObserver）、`StatusBadge`、`toast`。
- 样式：`styles/theme.css` 定义商务风格设计令牌（主色 `#1B3A5C`、强调色 `#2E6BA8`、背景 `#F5F7FA` 等），
  与《UI 设计规范》一致；220px 侧边栏 + 56px 顶栏。
- 请求：`api/http.js` 统一注入 `Authorization: Bearer` 与 `X-Trace-Id`，自动解包信封，401 跳登录。

### 6.1 可视化配置（不使用 JSON 文本编辑）

所有原先需要手写 JSON 的配置项已改为结构化可视化编辑，界面不再暴露 JSON 输入框：

| 配置界面 | 交互方式 | 落库格式 |
| --- | --- | --- |
| 自定义看板 `DashboardView` | 拖拽排序（`draggable` + 拖拽手柄 `bi-grip-vertical`）、面板宽度下拉（1/4、1/3、半宽、2/3、整行）、面板弹窗选择展示类型与数据来源 | `dashboard.panels` / `dashboard.layout` 仍为 JSON 字符串，由 `saveLayout()` 生成，`render` 接口行为不变 |
| 采集任务 `CollectTaskView` | `KeyValueEditor` 键值对编辑器 + 按插件预置常用键（端口、用户名、密码等） | `collect_task.params` JSON 字符串，敏感值后端 AES 加密为 `ENC(...)` |
| 通知通道 `NotifyView` | `KeyValueEditor` + 按通道类型预置键（Webhook：url/secret/method；Email：host/port/username/password/from/to；Log：path） | `notify_channel.config` JSON 字符串 |
| 报表任务 `ReportView` | `KeyValueEditor` + 按模板预置筛选键（主机：bizSystem/osType/status；中间件：type/status；告警：level/from/to；版本：product/eolBucket） | `report_task.params` JSON 字符串 |

`KeyValueEditor`（`src/components/KeyValueEditor.vue`）对外只暴露 `v-model` 字符串，内部维护键值行数组；
`secretKeys`（默认 `password/secret/token/apiKey`）对应的值以密码框呈现，空键行在序列化时自动丢弃。

---

## 7. 已验证项

- `mvn -DskipTests package` 全量构建通过；Flyway 迁移成功；Tomcat 在 `18080` 启动，context path `/monitor`。
- 冒烟通过（HTTP 200，`code=0`）：`/ping`、`/auth/login`、`/overview`、`/hosts`、`/components`、`/alerts`、
  `/alert-rules`、`/collect-tasks`、`/metrics/definitions`、`/users`、`/roles`、`/dicts`、`/configs`、
  `/reports/templates`、`/dashboards`、`/audit-logs`、`/lifecycle/eol-summary`。
- 前端 `npm run build` 产出 `dist/`。
- Agent `go vet ./...` 与 Windows/Linux(amd64) 交叉编译通过。

### 尚未验证 / 待办

- 单元测试与集成测试未编写（`-DskipTests` 构建）。
- 8 个采集插件仅完成实现，未对真实 SSRF/JDBC/SNMP 目标做端到端验证。
- 报表订阅 cron 与邮件通道未接真实 SMTP。
- SSE 在 Nginx 后的长连接稳定性未做压测。
- 分区维护脚本未纳入定时任务。