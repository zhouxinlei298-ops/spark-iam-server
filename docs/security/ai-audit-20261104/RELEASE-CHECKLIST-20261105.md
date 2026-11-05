# U1–U9 安全修复与 Path 改造发布清单（2026-11-05）

- 分支：`feat-security-remediation`（spark-iam-server）；`feat-security-remediation`（spark-user-web）
- 代码基线：U1 `6ad2817` → U9（本文档所属提交）
- 任务书：`AGENT-TASK.md`；tracker：`IMPLEMENTATION-TRACKER-20261105.md`（各单元偏差以 tracker 为准）

## 1. 配置先行（发布前必须完成，全部为部署/数据侧动作）

| # | 项 | 说明 | 未完成的后果 |
|---|---|---|---|
| 1 | `spark.iam.protocol-plane.issuer` 已配置 | audience policy `REQUIRED_RESOURCE` 生效前提；缺失时 pass-through，A-01/U6 判定形同虚设 | console 授权不生效 |
| 2 | master 客户端绑定 consoleResource + scopes | **执行 `scripts/sql/v2/{mysql,postgresql}/0009-admin-console-resource-binding.sql`**（resource 目录+绑定、scope 目录、客户端允许集；幂等；详见 `A-01-CONSOLE-BINDING-RUNBOOK.md`） | BFF 登录 `invalid_target`/`invalid_scope`，登录后 `/bff/admin/**` 全 403 |
| 2b | `sys_application_protocol_profile` 有 master 的 `enabled=1` 行 | SQL 0009 预检已校验；缺行时资源绑定被整条忽略 | 同 2 |
| 2c | BFF `spark-iam.bff.console-scopes` 含 `iam.admin.*` | 缺省已含，登录显式请求（不依赖注册默认 scopes） | 令牌缺 scope → `SCOPE_MISSING` |
| 3 | AS `spark-iam.admin-boundary.console-resource` | 与 2 同值；缺失启动失败（fail-fast，属预期） | 启动失败 |
| 4 | BFF `spark-iam.bff.console-resource` | 同值；空则授权请求不带 resource | 同 2 |
| 5 | `INTERACTION_COMPLETION_SERVICE_TOKEN`、`SENSITIVE_OPERATION_CONTEXT_INVALIDATION_TOKEN` | A-08 已去默认值；未设置启动失败/作废静默失效 | 启动失败（强于 401，属预期） |
| 6 | `spark-iam.sdk.resource` | U1 SDK 面必填（enforce 默认开）；无 HTTP SDK 消费方仍需配置以过启动校验 | 启动失败 |
| 7 | `spark-iam.datasource.allowed-cidrs` | A-04 业务网段 CIDR；未配置=私网/回环全拒 | 数据源保存/工单执行 400 |
| 8 | 各应用的 resource 绑定齐备 | 跑 `scripts/sql/v2/*/0010-resource-binding-inventory-and-bulk-bind.sql` 的 SECTION 1 清点：`binding_count=0` 且会签发用户令牌的应用需补绑，并确认其登录带 `resource=`（audience-policy 缺省 REQUIRED_RESOURCE，不带即 `invalid_target`） | 该应用登录失败 |

## 2. 代码发布顺序

1. AS（authorization-server 镜像/服务 `spark-iam-server`）先发；
2. BFF（user-web-bff）随 AS 同窗口发布（`BffResponseAssembler` 已切 `/me/info`——不同批会造成 `/bff/session` 失败）；
3. spark-user-web 静态资源随 BFF 发布（前端已全量 `/me` 与自托管 iconfont）；
4. apollo-iam-server（消费方）无需随发（Dubbo transport 不变；A-12 allowlist 对已登记应用透明）。

## 3. 回滚开关

| 项 | 开关 | 位置 |
|---|---|---|
| console 授权（A-01/U6） | **无开关**（2026-11-05 裁决删除 legacy 例外）：回滚=回旧镜像 + 执行 SQL 0009 回滚块 | 部署平台 + SQL |
| SDK 面观察模式（U1） | `spark-iam.sdk.enforce-resource=false` | Nacos/bootstrap |
| Dubbo 消费方准入（A-12） | `apollo.administration.dubbo-consumer-allowlist.enabled=false`（应急；默认必须开） | Nacos |
| Path 改造回滚 | 无配置开关——回退镜像版本（双前缀窗口已结束，回滚=回旧镜像） | 部署平台 |
| step-up（051 固化） | enforce-only 无运行期关闭（D7 裁决） | - |

## 4. 发布后验证（冒烟）

1. master 用户登录 → `/bff/session` 组装成功（`/me/info` 链路）；非 master 用户登录被拒（BFF 纵深）。
2. 控制台任一管理页读/写正常；直连旧路径 `/admin/personal/**`、`/admin/api/v1/**` → 404；`/bff/admin/unknown` → 404。
3. 个人设置全流程：改密（验证码）、Passkey 注册/登录、社交绑定、头像上传与展示、登录日志。
4. 敏感操作 step-up：数据源保存、工单模板保存、scope 保存、租户登录策略保存、社交 secret 写入（各弹 MFA 确认；未带证据直打 403）。
5. 负向抽查：`app-a` 人令牌直连 `/admin/probe` → 403（A-01）；`tenantId: victim` 头直连裸前缀/公开页 → 身份租户/空（A-03）；私网数据源保存 → 400（A-04）。
6. 审计出箱：`ADMIN_BOUNDARY_REJECTED`、`SDK_BOUNDARY_REJECTED`、`SELF_SERVICE_BOUNDARY_REJECTED`、`CLIENT_ALLOW_LIST/OUTSIDE_SCOPE` 可见。
7. 登录 TOTP：同窗同码第二次登录拒绝（A-13）；下一窗口新码通过。

## 5. 监控指标（发布后一周观察）

| 指标 | 阈值/预期 | 数据源 |
|---|---|---|
| 旧路径 404（`/admin/personal/**`、`/admin/api/v1/**`） | 归零（外部调用方残留在快速下降后清零） | NGINX access log |
| `ADMIN_BOUNDARY_REJECTED` 拒绝率 | 稳定后≈0（非零=存在未登记调用方或配置漂移） | 审计 outbox |
| `invalid_target` / 无 aud 令牌数 | 归零 | 签发侧日志 |
| `/me/info` 失败率 | ≈0（非零=前端/网关残留旧路径） | BFF 日志 |
| Dubbo 未登记消费方拒绝 | 0（非零=新服务接入未登记） | 应用日志 WARN |

## 6. 遗留待办（不阻塞发布，按归属推进）

| 项 | 归属 |
|---|---|
| A-19 auto_approve 隔离复验 + D9 裁决实施 | 安全专项（需隔离环境） |
| A-21 Nexus 启用 TLS（服务端）+ 轮换 HTTP 期 token + 本仓 `.npmrc` 切 https | 运维 + 前端（`.npmrc` 已留切换注释） |
| A-13 隔离环境低频复验（同窗重放行为复测） | 安全专项 |
| 双租户库负向（A-03/A-04 真实库 PoC） | 安全专项 |
| 真机回归（U4/U5 项：控制台全流程浏览器走查） | 本地起服执行 |
| 旧路径流量取数（P0-4） | 运维 |
| RBAC 权限点细分（A-06 豁免 190 条逐步标注） | 租户管理员面开放时 |
| 3 个存量测试失败归属（v2 清单 0008/customData 断言/global-id baseline） | 各归属单元裁决 |

## 7. 双人复核项（0011 §7.3）

- A-02 `/openapi/sms` Controller 删除；
- A-04/A-05 执行路径变更（preQuery 移位）；
- A-08 默认 token 移除（配置先行确认后再发）。
