# OTel Java Agent 标准接入规范（spark-iam-server）

适用对象：`spark-iam-server`（`authorization-server` 可执行镜像，监听 8701）。本文规定 OpenTelemetry Java Agent 的**标准接入方式**：三态模式、制品与版本、挂载形态、配置基线、采集红线、开关治理、验证门禁与回滚。

状态：**草案，未在任何环境实施**。本文只定义标准，不构成环境变更授权；实施需按 [README](README.md) 的发布流程单独授权。

配套文档：流程图 [otel-standard-access-flow-20261125](../diagrams/otel-standard-access-flow-20261125.drawio)（四阶段与三态矩阵）；密钥类运行期注入见 [security-image-mount-contract.md](security-image-mount-contract.md)。

## 0. 待定项（不得默认为已确认）

| 项 | 当前状态 | 影响 |
| --- | --- | --- |
| 后端 | 暂定 SkyWalking OAP，未最终确定 | 只影响 collector 路由与告警面，不影响应用代码 |
| 挂载方式 | K8s 倾向 init-container，Swarm 需基础镜像路径 | 影响部署模板与基础镜像，不影响镜像内容 |
| Collector 归属 | 平台统一 / 各环境自管，未定 | 影响 endpoint 配置与升级节奏 |
| Agent 具体版本 | `v2.34.0` 已完成本地 JDK 8 加载与请求调试；目标环境兼容矩阵仍待实测 | 内部制品必须 pin SHA256；目标环境有回归则降 2.33.x |

## 1. 结论：单一实现，三层分工

**只做 OTel 一种实现**，不做 SkyWalking / Sleuth 多客户端抽象；SkyWalking 与 Zipkin 只作为**后端**，由 collector 路由。

| 层 | 职责 | 不做什么 |
| --- | --- | --- |
| `sparkzxl-framework`（库侧） | `TraceContext` SPI、MDC 归一化到 `trace_id`、Servlet/Gateway/Feign/WebClient 传播、Absent 语义 | 不捆绑 agent jar、不设 `-javaagent`、不存 collector 配置、不打印 JVM 参数 |
| `spark-iam-server`（宿主，本文） | 定义接入标准：模式、版本、挂载、配置、红线、门禁、回滚 | 不实现埋点（由 agent 完成） |
| 部署环境（`iam-deploy` / 基础镜像） | 执行挂载与 `OTEL_*` 环境变量 | 不决定模式语义 |
| Collector / 后端 | OTLP 接收、路由到 SkyWalking OAP / Zipkin | 不反向影响应用代码 |

理由：OTel Java Agent 是 JVM 启动期字节码注入，接入点只有「制品 + 启动参数 + `OTEL_*` 配置」三处，全部属于部署期；框架是库/BOM，控制不了这三处，因此框架侧只做与 agent 无关的库侧支撑。

## 2. 三态模式（部署态决定）

| 模式 | 挂 agent | 创建 span | 日志 `trace_id` | 导出 | 进入方式 | 适用 |
| --- | --- | --- | --- | --- | --- | --- |
| `off` | 否 | 否 | 空 | 否 | **默认态**：不设 `JAVA_TOOL_OPTIONS` | 本地、单测、暂不接入 |
| `none` | 是 | 是 | **有** | 否 | `OTEL_TRACES_EXPORTER=none` + `OTEL_METRICS_EXPORTER=none` + `OTEL_LOGS_EXPORTER=none` | **推荐上线态**：先验证挂载，后端未定 |
| `logging` | 是 | 是 | 有 | 控制台 | `OTEL_TRACES_EXPORTER=logging`（按所选版本确认支持） | dev 自证，不需要 collector |
| `otlp` | 是 | 是 | 有 | 是 | `OTEL_EXPORTER_OTLP_ENDPOINT` + `OTEL_EXPORTER_OTLP_PROTOCOL` | 后端到位后按环境切 |

三条硬规则：

1. **三个 exporter 都要显式关**（traces / metrics / logs）。不要依赖默认值——不同 agent 版本默认不同，只关 traces 可能仍在导出 metrics 并刷错误日志。
2. **`OTEL_SDK_DISABLED=true` 不是「无后端模式」**。它会关闭整个 SDK，`Span.current()` 无效，日志 `trace_id` 随之为空，正好丢掉 `none` 模式唯一的价值。
3. **模式是部署期状态，不是运行期开关**。切换模式需改环境变量并重启；`none` 与 `otlp` 之间只差配置，不需要换镜像。

## 3. 配置分层：哪些能进 Nacos，哪些不能

| 配置 | 归属 | 原因 |
| --- | --- | --- |
| agent 路径、`-javaagent` | 部署模板 / `JAVA_TOOL_OPTIONS` | JVM 启动期读取 |
| `OTEL_*`（service.name、exporter、endpoint、sampler、propagators、resource） | 部署环境变量 | agent 在 Spring 上下文之前初始化，Nacos 对它无效 |
| `logging.console-pattern` / `logging.file-pattern` | Nacos 应用配置 | logback 由 Spring 初始化，Nacos 属性可用 |
| `management.*`（Prometheus 指标口径） | Nacos 应用配置 | 应用态 |

**反例**：把 `OTEL_TRACES_EXPORTER` 写进 `iam-deploy` 的 Nacos yaml——不会生效，且会让人误以为已配置。

## 4. 制品与兼容矩阵

- agent 以**内部制品**提供：文件名带版本（`opentelemetry-javaagent-<x.y.z>.jar`），登记 sha256；版本与摘要写入 `iam-deploy` 对应环境。
- **禁止运行时从公网下载**（含 init-container 内 `curl`）：不可复现、供应链不可审计，对 OAuth 授权服务器不可接受。
- 升级走发布门禁，不允许静默替换。

| 项 | 基线 | 状态 |
| --- | --- | --- |
| JDK | `oracle-jdk-env:8u241`（基础镜像） | OTel Java Agent 官方要求 Java 8+ |
| Spring Boot | `sparkzxl-dependencies` 2.7.x（`AGENTS.md` 记 2.7.9，BOM 当前 2.7.18，以实际解析为准） | 待按环境核对 |
| `opentelemetry-api` | 1.45.0 | 2026-11-25 本地核对：字节码 major 52（Java 8 可用） |
| Logback | 1.2.x（`sparkzxl-log-starter`） | agent 支持 Logback 1.0+ |
| Dubbo | `sparkzxl-distributed-dubbo-starter` + `sentinel-apache-dubbo3-adapter` | agent 支持 Dubbo 2.7+ |
| Redis | Lettuce（`iam-redis`、`iam-bff-redis`）+ Redisson 3.17.1（框架 cache/lock） | agent 支持 Lettuce 4.0+ / Redisson 3.0+ |
| Tomcat / Servlet | 随 Boot 2.7 | 随 agent 版本实测 |

> 未在目标环境实测的项一律按「未验证」处理；本文不替代兼容性验证。

## 5. 挂载方案（按交付形态）

### 5.1 Kubernetes（标准形态）

init-container 把 agent 拷贝到 `emptyDir`，应用容器只读挂载：

```yaml
spec:
  initContainers:
    - name: otel-agent
      image: <registry>/otel-javaagent:<x.y.z>      # 内部构建，校验 sha256
      command: ["cp", "/agent/opentelemetry-javaagent.jar", "/otel/"]
      volumeMounts:
        - name: otel-agent
          mountPath: /otel
  containers:
    - name: spark-iam-server
      env:
        - name: JAVA_TOOL_OPTIONS
          value: "-javaagent:/otel/opentelemetry-javaagent.jar"
      volumeMounts:
        - name: otel-agent
          mountPath: /otel
          readOnly: true
  volumes:
    - name: otel-agent
      emptyDir: {}
```

选择理由：版本与镜像解耦（回滚只改 tag）、不改基础镜像、不改应用镜像。

若运维愿意统一安装 **OTel Operator**，可用 `Instrumentation` CR 自动注入，零部署模板改动；代价是多一个平台组件、升级影响面扩大。两种形态二选一，不要同时存在。

### 5.2 Docker Swarm

Swarm 没有 init-container，退到以下任一：

1. **基础镜像内置**：基础镜像提供 `/otel/opentelemetry-javaagent.jar`，应用只设 `JAVA_TOOL_OPTIONS`；
2. **bind mount**：节点放置 agent jar，服务挂载到 `/otel`（只读），版本由节点物料管理。

### 5.3 本地开发

直接挂载，用 `none` 模式自证，不需要 collector。本地调试可复用仓库脚本；部署态统一用 `OTEL_*` 环境变量（见 §6），避免改 entrypoint：

```bash
export APOLLO_SECURITY_KEY_DIR="$PWD/security"
export OTEL_AGENT_JAR=/absolute/path/to/opentelemetry-javaagent-2.34.0.jar
./scripts/otel/run-local-debug.sh
```

脚本默认使用 `none` 模式：三个 exporter 均显式关闭，但 Agent 仍创建 span 并向 MDC 注入 `trace_id`。不要在正式验证中开启 `OTEL_JAVAAGENT_DEBUG=true`；debug 模式会启用控制台 span exporter。

### 5.4 前置确认与注意事项

| 项 | 要求 | 状态 |
| --- | --- | --- |
| `entrypoint.sh` 是否透传 `JAVA_TOOL_OPTIONS` | 基础镜像职责；`Dockerfile` 只 `ENTRYPOINT ["/usr/bin/tini","--","/app/entrypoint.sh"]` | **未验证**，需平台确认 |
| Zadig 部署模板能否表达 `initContainers` / `volumes` | 决定 5.1 是否可行；不能则退到 5.2 | **未验证** |
| 只读根文件系统 | agent 需要可写 `java.io.tmpdir`（解压），用 emptyDir 挂 `/tmp` | 按环境核对 |
| stderr 噪声 | JDK 8 会向 stderr 打 `Picked up JAVA_TOOL_OPTIONS` | 需在日志采集侧说明，避免误判为错误 |
| 制品来源 | agent 镜像/jar 由内部 registry 提供，pin 摘要 | 待定 |

## 6. 配置基线

| 配置 | 取值 | 说明 |
| --- | --- | --- |
| `OTEL_SERVICE_NAME` | `spark-iam-server` | 不设时默认 `unknown_service` |
| `OTEL_RESOURCE_ATTRIBUTES` | `deployment.environment=<env>,service.version=<镜像tag>,service.namespace=<ns>` | 低基数 |
| `OTEL_TRACES_EXPORTER` | `none` / `otlp` | 按模式 |
| `OTEL_METRICS_EXPORTER` | `none` | 指标仍以 Prometheus 为准，避免双管道 |
| `OTEL_LOGS_EXPORTER` | `none` | 日志仍走 logback 文件/SLS |
| `OTEL_TRACES_SAMPLER` | `parentbased_traceidratio` + `OTEL_TRACES_SAMPLER_ARG` | `otlp` 模式下按量评估 |
| `OTEL_PROPAGATORS` | `tracecontext,baggage` | 上游有 B3 时才追加 `b3` |
| `OTEL_EXPORTER_OTLP_PROTOCOL` | `grpc`（4317）/ `http/protobuf`（4318） | 与 endpoint 端口一致 |
| `OTEL_INSTRUMENTATION_LOGBACK_MDC_ENABLED` | `true` | MDC 注入 `trace_id`/`span_id`/`trace_flags` |
| `OTEL_INSTRUMENTATION_LOGBACK_APPENDER_ENABLED` | `false` | 不采集日志记录（`logs.exporter=none` 时无意义） |

明确**不配置**：

| 配置 | 原因 |
| --- | --- |
| `OTEL_INSTRUMENTATION_HTTP_SERVER_CAPTURE_REQUEST_HEADERS` | 默认不采集请求头；开启会把 `Authorization`/`Cookie` 送进 span 属性 |
| `OTEL_INSTRUMENTATION_SERVLET_EXPERIMENTAL_CAPTURE_REQUEST_PARAMETERS` | 默认不采集请求参数；OAuth 回调 query 含 `code`/`state` |

**日志 pattern 覆盖**（当前 `sparkzxl-dependencies 2.0.1` 的 `logback-base.xml` 用 `%X{tid}`，不打印 `trace_id`）。在 Nacos 应用配置里覆盖：

```yaml
logging:
  console-pattern: "%d{yyyy-MM-dd HH:mm:ss.SSS} [trace_id:%X{trace_id:-}, tenantId:%X{tenantId:-N/A}] %5p ${PID:- } [%-40.40logger{15}] : %m%n${LOG_EXCEPTION_CONVERSION_WORD:-%wEx}"
  file-pattern: "%d{yyyy-MM-dd HH:mm:ss.SSS} [trace_id:%X{trace_id:-}, tenantId:%X{tenantId:-N/A}] %5p ${PID:- } [%-40.40logger{15}] : %m%n${LOG_EXCEPTION_CONVERSION_WORD:-%wEx}"
```

> 该 pattern 使用 `trace_id`，与 OTel agent 的 MDC 注入同名；框架侧（`sparkzxl-framework` 2.0.1 主线）同步把 `BaseContextConstants.LOG_TRACE_ID` 从 `tid` 改为 `trace_id` 后，日志键与 agent 注入一致。覆盖依赖属性在 logback 初始化前可用（Nacos 属性源已就绪），需在目标环境实测确认。

## 7. 采集红线（OAuth 宿主）

| 禁止进入 span / 日志的内容 | 原因 |
| --- | --- |
| `Authorization`、`Cookie`、`Set-Cookie` | Bearer / 会话凭据 |
| `/oauth2/token` 请求体（`code`、`refresh_token`、`client_secret`） | 令牌与客户端凭据 |
| 回调 query 的 `code` / `state` / `client_id` | 授权码与状态 |
| `session` / `refresh_token` / `id_token` 值 | 长期凭据 |
| WebAuthn assertion / attestation 原文 | 认证材料 |
| 租户 ID、客户端 ID 作为 span 属性 | 高基数；应放日志与事件，不放指标/属性 |

**验证方法**（不是文档推断，必须实测）：用一条带 `?code=...&state=...` 的回调请求和一次 `/oauth2/token` 调用，在 trace 后端检查 span 属性；同时确认 `url.query` 是否被采集（不同 agent 版本默认行为可能不同）。任一敏感字段出现即视为门禁失败。

## 8. 开关治理与兼容性记录

**默认不关任何 instrumentation**；要关必须有记录，记录至少包含：

| 字段 | 说明 |
| --- | --- |
| `instrumentation` | 如 `otel.instrumentation.jedis` |
| 症状 | 具体报错或异常行为 |
| agent 版本 | `<x.y.z>` |
| 客户端版本 | 如 `jedis x.y.z` |
| 触发条件 | 集群模式 / Pipeline / 异步命令 / 连接池预热等 |
| 复现与回归方式 | 如何确认关掉后正常、升级后是否仍需要 |

规则：

1. 开关按**服务**维度维护，不共用全局参数块（各服务客户端不同）。
2. agent 升级时把「已关的 instrumentation」列为回归项，能恢复就恢复。
3. 反例：`otel.instrumentation.jedis.enabled=false` 来自另一个用 Jedis 的服务；`spark-iam-server` 的 Redis 客户端是 **Lettuce + Redisson**，Jedis 不在 classpath 上，该开关在本服务无效，不得复制。

## 9. 验证门禁（dev → test → prod）

| # | 门禁 | 方法 | 通过标准 |
| --- | --- | --- | --- |
| 1 | Agent 加载 | 启动日志 | 出现 agent 版本信息，无 ERROR |
| 2 | 服务健康 | `GET /actuator/health` | 200 |
| 3 | 日志关联 | 抽查日志行 | 有 `trace_id`（`none`/`otlp` 模式） |
| 4 | Trace 端到端 | 一次完整授权流程 | trace 后端可查，跨进程 `traceparent` 续上 |
| 5 | 敏感字段 | §7 的实测请求 | 无令牌/授权码/凭据外泄 |
| 6 | 性能 | `/oauth2/token` P95、CPU、内存 | 与基线对比不劣化（阈值按环境定） |
| 7 | 回滚 | 移除 `JAVA_TOOL_OPTIONS` 后重启 | 服务正常启动、健康 200 |
| 8 | 异步上下文 | `@Async` / `CompletableFuture` / `@Scheduled` 各触发一次 | 按 §11.5 断言；未覆盖项写入已知限制 |

> 本地或 dev 通过**不等于**测试/生产验收；每个环境单独取证，未验证项显式标注。

## 10. 回滚

| 目标 | 操作 | 生效方式 |
| --- | --- | --- |
| 完全关闭（`off`） | 删除 `JAVA_TOOL_OPTIONS` | 重启 |
| 保留挂载、停止导出（`none`） | 三个 exporter 改 `none` | 重启 |
| 仅停止日志采集 | `OTEL_INSTRUMENTATION_LOGBACK_APPENDER_ENABLED=false` | 重启 |

若 agent 走卷挂载（5.1 的 emptyDir 或 5.2 的 bind mount），回滚**不需要回滚应用镜像**；若 agent 已烤进应用镜像，回滚需重新发版——这是优先选卷挂载的原因之一。回滚后按 §9 第 1、2 项复核。

## 11. 线程上下文与异步追踪

trace 在异步线程里丢失，是接入后最常见的问题，且通常不报错、只是日志里 `trace_id` 为空或对不上。本节把三类上下文拆开，明确各自的传播责任。

### 11.1 三层上下文，各有各的传播机制

| 层 | 载体 | 谁负责传播 | 用途 |
| --- | --- | --- | --- |
| 追踪上下文 | `io.opentelemetry.context.Context`（ThreadLocal） | OTel Java Agent 对 `ExecutorService` 的埋点；未覆盖的跳转需显式 `Context.current().wrap(...)` | span、`trace_id` 日志注入 |
| 日志上下文 | MDC（`trace_id`、`tenantId` 等） | 框架 `ContextTaskDecorator` 提交时快照、执行时恢复；agent 在 logging event 创建时注入 `trace_id` | 日志按 trace / 租户检索 |
| 业务上下文 | `RequestLocalContextHolder`（plain `ThreadLocal`） | `ContextTaskDecorator`（`@Async`、框架线程池）；手动场景用 `RequestContextHelper.wrapRunnable/wrapCallable` | tenantId、clientId、userId 等业务字段 |

三条原则：

1. **三层不互相替代**：trace 真值只来自 OTel Context；`trace_id` 写进 MDC 只是日志投影；`RequestLocalContextHolder` 只放业务状态。
2. **不要用 OTel baggage 承载租户等业务状态**：baggage 是跨进程传播，不是线程内状态；用它承载租户会带来跨服务污染与隐私面扩大。
3. **不要自造 trace id**：任何「拿不到就 `IdUtil` 生成一个」的写法，都会让日志与后端 trace 对不上（2.0.1 的 `TraceFilter` 与 `TracedRoundRobinLoadBalance` 都有这个问题，见 11.4）。
4. **trace 不进 `RequestLocalContextHolder`**：业务上下文只放业务状态，避免业务快照（decorator、`RequestContextHelper.capture()`、审计/持久化）把观测字段一起带走，也避免异步任务开启新 trace 时继承旧 id。`RequestLocalContextHolder.traceId()` 保留一版**只读投影**（内部委托 `TraceIdContext`），标记 `@Deprecated`，下一版删除。

### 11.2 现状（2.0.1 框架已有能力）

| 机制 | 位置 | 覆盖 | 缺口 |
| --- | --- | --- | --- |
| `ContextTaskDecorator` | `sparkzxl-core/.../context/ContextTaskDecorator.java` | 提交时快照 `RequestContextHelper.capture()` + `MDC.getCopyOfContextMap()` + tenantId；子线程恢复、`finally` 清理 | 只在 `ThreadPoolAutoConfig.taskExecutorBuilder` / `ThreadPoolExecutorFactory` 装配的线程池生效 |
| `@Async` | `ThreadPoolAutoConfig`（`@EnableAsync` + `TaskExecutorBuilder`） | 走 `applicationTaskExecutor`，带 decorator | 业务自建 `Executor` 不带 decorator |
| `@Scheduled` / `ThreadPoolTaskScheduler` | — | **无 decorator**（scheduler 不使用 TaskDecorator） | agent 是否覆盖 `ScheduledThreadPoolExecutor` **待实测** |
| `CompletableFuture` / `new Thread()` | — | 无 | `wrapRunnable` + `Context.current().wrap(...)` |
| XXL-Job / 自建 `ScheduledThreadPoolExecutor` | `sparkzxl-job-executor-starter`、`SignLocalCache` | 无 | 任务线程默认无 trace |
| Dubbo 负载均衡 | `TracedRoundRobinLoadBalance` | 读 `RequestLocalContextHolder.traceId()`，Dubbo 线程上为空 → 每次生成随机 id，缓存永不命中 | 应改为读 `TraceIdContext`（span 优先） |
| TTL | `TransmittableThreadLocalMdcAdapter`、`ThreadPoolAutoConfig` 的 `TtlExecutors` import | adapter 已替换 MDC 适配器，但**没有任何 executor 被 `TtlExecutors` 包装**（import 未使用） | 实际传播由 decorator 完成，TTL 目前是死配置 |

### 11.3 线程跳转处理规则

| 场景 | 处理 | 说明 |
| --- | --- | --- |
| 框架线程池 / `@Async` | 直接使用，不要重复包装 | decorator 已生效；boot-starter 的 `TracingContextTaskDecorator` 会显式传播 OTel Context，不依赖 agent 是否覆盖该 executor |
| 业务自建 `Executor` | `ContextTaskDecorator` 或 `TtlExecutors` 二选一 | 两套机制不要同时加 |
| 自建 `Executor` 的 trace 传播 | 用 `TracingContextTaskDecorator`，或在提交处 `Context.current().wrap(...)` | agent 覆盖不到的 executor 必须显式传播，不能只靠业务上下文复制 |
| `CompletableFuture` / `new Thread()` | `RequestContextHelper.wrapRunnable/wrapCallable` + `Context.current().wrap(...)` | 两个都要：前者管业务/MDC，后者管 trace |
| `@Scheduled` / XXL-Job | 显式 wrap；未 wrap 前按「无 trace」记录 | 是否被 agent 覆盖待实测，不假设 |
| 读取 traceId | 一律走 `TraceIdContext`（`SpringContextUtils.getTraceId()` 是静态便捷入口） | 不从 `RequestLocalContextHolder` 取；`traceId()` 只读投影仅作过渡 |

清理规则：每个被包装的任务在 `finally` 里 `MDC.clear()` + `RequestContextHelper.reset()`；禁止在共享线程上残留。请求线程最外层用 `MDC.clear()` 可以，中间层不得使用（会清掉外层写入的键）。

### 11.4 框架侧改造挂钩（在上一轮清单上追加）

| 文件 | 改动 |
| --- | --- |
| `TracedRoundRobinLoadBalance`（Dubbo） | traceId 来源改为 `TraceIdContext`（span 优先），避免每次随机 key 导致缓存失效 |
| `ThreadPoolAutoConfig` | 删除未使用的 `TtlExecutors` import；或明确改为 `TtlExecutors` 包装并去掉 decorator 的 MDC 拷贝（二选一） |
| `ContextTaskDecorator` | 保留；补注释说明它**不负责** OTel Context（由 agent 负责），避免后人误以为 decorator 能带 trace |
| `RequestContextHelper` | `wrapRunnable/wrapCallable` 保持；补充与 `Context.current().wrap` 组合的说明 |
| `TracingContextTaskDecorator`（新增，`sparkzxl-boot-starter`） | 继承 `ContextTaskDecorator`，`decorate()` 时捕获 `io.opentelemetry.context.Context.current()`，子线程 `makeCurrent()`；让 `@Async` 的 trace 传播不依赖 agent 覆盖。与 agent 的 executor 埋点双重传播无害（同一 context），注释写明 |
| `BootContextFilter` | 只写 MDC `trace_id`（投影），不再写 `RequestLocalContextHolder.setTraceId` |
| `RequestLocalContextHolder` | `setTraceId`/`traceId` 标记 `@Deprecated`；`traceId()` 改为委托 `TraceIdContext` 的只读投影，下一版删除 |
| `RestTemplateHeaderInterceptor` / `FeignHeaderRequestInterceptor` | legacy `traceId` header 改为从 `TraceIdContext` 取；agent 的 `traceparent` 为主，header 仅兜底 |

traceId 读取点迁移（与上表按文件维度互补；隔离后必须逐个改，否则这些地方会拿到空值或 `"N/A"`）：

| 调用点 | 现状 | 改法 |
| --- | --- | --- |
| `BootContextFilter` | 写 `setTraceId` + `MDC.put` | 只写 MDC，不写 holder |
| `TracedRoundRobinLoadBalance` | 读 `RequestLocalContextHolder.traceId()` | 读 `TraceIdContext`；无 span 时生成随机 key（行为不变） |
| `RestTemplateHeaderInterceptor` | 从 holder 读 `traceId` 塞 header | 读 `TraceIdContext`；`traceparent` 为主，header 兜底 |
| `FeignHeaderRequestInterceptor` | 同上 | 同上 |
| `ContextTaskDecorator` / `RequestContextHelper` | 复制整个 map | 不再携带 traceId（因不写进 holder） |

### 11.5 验证矩阵（必须实测）

| 场景 | 断言 | 备注 |
| --- | --- | --- |
| 请求线程日志 | `trace_id` 等于后端 trace id | 基线 |
| `@Async` 方法日志 | `trace_id` 与请求一致 | decorator + agent 双重保障 |
| `CompletableFuture.supplyAsync`（common pool） | 记录是否一致 | 不一致则必须显式 wrap，并写入已知限制 |
| `new Thread()` | 预期为空；显式 wrap 后一致 | 证明 wrap 有效 |
| `@Scheduled` | 记录是否一致 | agent 覆盖待实测 |
| XXL-Job handler | 预期为空（除非显式 wrap） | 写入已知限制 |
| 任务结束后 MDC | 无残留 | 防线程池串号 |
| Dubbo 重试 | 同一 trace 的多次调用选择不同实例 | 验证缓存 key 生效 |
| `RequestLocalContextHolder.traceId()` 只读投影 | 与 `TraceIdContext.getTraceId()` 一致 | 过渡期断言，删除前保留 |
| `@Async` 不依赖 agent | 用未被 agent instrument 的自建 executor 验证 `trace_id` 仍存在 | 证明 `TracingContextTaskDecorator` 生效 |
| Dubbo 同步调用 | consumer / provider 两侧 `trace_id` 一致；provider 侧业务上下文（tenantId）仍在 | trace 由 agent 续上、业务传播未被破坏 |
| Dubbo async / `CompletableFuture` 回调 | 记录回调线程 `trace_id` 是否存在；缺失则按需 `Context.current().wrap(...)` | 异步 RPC 高发区 |
| 未接入 agent 的下游 | 预期 trace 在该边界断开 | 按设计，写入已知限制 |

### 11.6 已知缺口

- `@Scheduled`、XXL-Job、`CompletableFuture` common pool、自建 `ScheduledThreadPoolExecutor` 是否被 agent 覆盖：**未验证**；验证前按「不覆盖」处理，代码里显式 wrap。
- `sparkzxl-gateway-plugin` 已决定退役（工作区无消费者），Reactor/WebFlux 不在本次范围；若未来有 WebFlux 服务接入，需单独评估 MDC 在事件循环上的传播。
- TTL 与 `ContextTaskDecorator` 目前是两套并存的传播机制，实际生效的是 decorator；是否统一为 TTL 待定（涉及所有消费者线程池）。

### 11.7 RPC 传播分工（Dubbo / Feign / RestTemplate）

| 内容 | 谁负责 | 机制 |
| --- | --- | --- |
| `traceparent` / span | **OTel agent** | Dubbo：attachments；Feign / RestTemplate / WebClient：HTTP headers；gRPC：metadata |
| tenantId / userId / clientId 等业务键 | **框架** | Dubbo `RequestContextFilter`（attachment `request-local-context`）、`RestTemplateHeaderInterceptor`、`FeignHeaderRequestInterceptor` |
| `traceId` header | **退役** | 与 `traceparent` 重复；trace 不写进 holder 后，Dubbo attachment 也自然不再带 |
| Dubbo LB 缓存 key | 框架 | `TracedRoundRobinLoadBalance` 读 `TraceIdContext`（span 优先）；LB 执行时 span 未激活则退化为随机 key |

要点：

1. **Feign 没有专用 instrumentation**，`traceparent` 由底层 HTTP 客户端（Apache HttpClient 4.3+ / OkHttp）注入，span 是 HTTP 层的，不是 Feign 层的。
2. **业务上下文不能依赖 agent**：OTel 不传 `RequestLocalContextHolder`，框架 filter/interceptor 必须保留。
3. **未接入 agent 的下游不认 `traceparent`**，trace 在该边界断开——这是设计选择（D27），不是缺陷。
4. **异步 RPC 回调**（Dubbo async、`CompletableFuture` 组合）中 `Span.current()` 可能失效，需要时在回调处 `Context.current().wrap(...)`（见 §11.5）。
5. **下游 phoenix 服务**：挂 agent 即有 span；日志关联需 phoenix 迁移（`%X{tid}` → `%X{trace_id}`、`mdcFields` 同步），见 §11.8。

### 11.8 SLS 字段迁移与 phoenix 下游

**SLS（阿里云日志服务）**：`logback-appender-aliyun.xml` 的 `<mdcFields>` 把 MDC 键提升为 SLS 可查询字段；appender 的 `<pattern>` 不含 trace id，所以**链路查询完全依赖 `mdcFields`**。Spark 与 Phoenix 代码分支已迁移到 `tenantId,trace_id`；目标 SLS 项目/Logstore 索引仍必须同步切换：

| 项 | 现状 → 目标 |
| --- | --- |
| sparkzxl `logback-appender-aliyun.xml` | 已改为 `tenantId,trace_id` |
| phoenix `logback-appender-aliyun.xml` | 已改为 `tenantId,trace_id` |
| SLS 索引 / 查询 / 仪表盘 / 告警 | `tid` → `trace_id`，同窗口切换 |
| 验证 | 用已知 `trace_id` 在 SLS 查到日志并与后端 trace 对上 |

`tid` 不再写入 MDC，**无法与 `trace_id` 灰度共存**；SLS 查询未同步会静默失效（字段缺失、不报错）。

**phoenix 下游服务**：代码分支已完成 span 读取、`%X{trace_id}` pattern 和 `mdcFields` 迁移；挂 agent 后仍需在目标环境验证日志与 SLS 查询。

## 12. 与现有可观测性的边界

| 维度 | 现状 | 与 trace 的关系 |
| --- | --- | --- |
| 指标 | `micrometer-registry-prometheus` + `management.metrics.tags.application` | 指标权威仍是 Prometheus；agent 指标导出关闭，避免双管道 |
| 运行期事件 | `iam/telemetry` 领域事件（best-effort） | 与 trace 互补：事件给业务语义，trace 给调用链 |
| 安全审计 | `IamAuditEvent` / 审计发布器（必须保证） | trace 不得替代审计；trace 丢失不影响审计完整性 |
| 关联 ID | `X-Correlation-ID` / `iam_correlation_id`（SparkIAM §12.6） | 与 `trace_id` 并存：correlation 用于业务关联，trace 用于调用链，互不替代 |

## 13. 变更记录

| 日期 | 内容 |
| --- | --- |
| 2026-11-25 | 首版草案：三态模式、挂载形态、配置基线、采集红线、开关治理、门禁与回滚；配套流程图 |
| 2026-11-26 | 增补 §11 线程上下文与异步追踪：三层上下文模型、2.0.1 现状、跳转规则、框架改造挂钩与验证矩阵；trace 不进 `RequestLocalContextHolder`（保留只读投影一版）、boot-starter 新增 `TracingContextTaskDecorator` 显式传播 OTel Context；§9 增加异步上下文门禁 |
| 2026-11-27 | Agent v2.34.0 本地 JDK 8 调试通过：`none` 三 exporter 关闭、W3C `traceparent` 续传、tenantId 传播、20 并发 trace 隔离；新增本地调试脚本与 `BootContextFilter` legacy 投影回归测试。目标环境验收仍待执行 |
