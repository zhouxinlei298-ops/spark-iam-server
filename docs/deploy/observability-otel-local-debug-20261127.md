# OTel Agent 本地调试记录（2026-11-27）

状态：**本地调试通过，目标环境验收未执行**。本文只记录可在本机验证的 Agent 行为，不替代 dev/test 验收，也不授权容器部署。

## 制品

- Agent：`opentelemetry-javaagent-2.34.0.jar`
- 官方 release 资产名：`opentelemetry-javaagent.jar`（入库前必须重命名带版本文件）
- SHA256：`da44154cea128257779c8a782b9651fd7c0c6aa177cd3810f9a867ac8509555d`
- Manifest：`Implementation-Version=2.34.0`
- JVM：Zulu JDK 8 `1.8.0_462`

## 构建与启动

```bash
mvn -pl authorization-server -am clean package -DskipTests
mkdir -p "$HOME/logs/nacos"
export APOLLO_SECURITY_KEY_DIR="$PWD/security"
export OTEL_AGENT_JAR=/absolute/path/to/opentelemetry-javaagent-2.34.0.jar
./scripts/otel/run-local-debug.sh
```

脚本默认：

```text
spring.profiles.active=local
otel.traces.exporter=none
otel.metrics.exporter=none
otel.logs.exporter=none
otel.propagators=tracecontext,baggage
otel.instrumentation.logback-mdc.enabled=true
otel.instrumentation.logback-appender.enabled=false
```

`none` 模式仍创建有效 span，只是不导出；因此日志可以带 `trace_id`。

## 已验证项

| 项 | 结果 | 证据 |
| --- | --- | --- |
| Agent 加载 | PASS | `opentelemetry-javaagent - version: 2.34.0` |
| 服务健康 | PASS | `GET /actuator/health` 返回 200，DB/Nacos/Redis 为 `UP` |
| 请求 `trace_id` | PASS | health/discovery/userinfo 请求后日志出现 32 位 hex trace id |
| W3C `traceparent` 续传 | PASS | 入站 `4bf92f3577b34da6a3ce929d0e0e4736` 保持一致 |
| `tenantId` 传播 | PASS | header 写入 MDC 后日志显示 `tenantId:local-debug-tenant` |
| legacy `traceId` 边界 | PASS | `BootContextFilter` 回归测试：仅投影 `upstream_trace_id`，不覆盖 OTel `trace_id` |
| 并发 MDC 隔离 | PASS | 20 个唯一 `traceparent` 并发请求全部按原 id 命中 |
| 三 exporter 显式关闭 | PASS | 最终进程日志无 `LoggingSpanExporter` |
| Agent ERROR/WARN | PASS | 最终进程为 0 |

`/oauth/userinfo` 未携带 token 时返回 401 是预期结果，只用于生成可观测请求，不构成功能失败。

## 本地限制与注意事项

1. **不要开启 `OTEL_JAVAAGENT_DEBUG=true` 做正式验证。** Agent debug 模式会启用 `LoggingSpanExporter`，即使 exporter 配置为 `none` 也会打印 span；它只适合定位插桩问题。
2. `JAVA_TOOL_OPTIONS` 按 JVM 参数逐项解析；含空格的 `-D` 值必须在值外层加内嵌双引号。
3. 本地 Nacos 客户端要求先创建 `$HOME/logs/nacos`，否则 Logback 初始化失败。
4. 框架默认 pattern 已输出 `trace_id`；脚本追加 `trace_id:` 标签只是为了人工取证更直观。
5. Agent jar 当前仍在 `/private/tmp` 校验目录，**不是内部制品**；容器实施前必须由运维上传受控 registry/物料目录并登记 SHA256。

## 未验证边界

- 目标容器镜像、entrypoint、init-container / emptyDir 挂载。
- dev/test SLS Project、Logstore、`trace_id` / `tenantId` 字段索引。
- OTLP collector、后端 trace 查询、跨服务 `traceparent`。
- `@Scheduled`、XXL-Job、`CompletableFuture` common pool、自建线程池的目标环境行为。
- OAuth 敏感字段红线、性能基线和回滚演练。
