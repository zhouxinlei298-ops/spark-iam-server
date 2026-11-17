# SSO 复用证据继承 + prompt 语义批次：开发/测试环境发布单

日期：2026-10-12（拟）
状态：**开发环境已发布（2026-10-15 用户确认）；测试环境与 §4 目标环境验收结果待回填**。
范围：`spark-iam` 框架（两发行线）、`apollo-user-center` 宿主（授权服务器 + user-web-bff）
相关：[租户认证与管理端边界计划 §6 Phase 5](../implementation-plans/025-tenant-auth-management-boundary-plan-20261007.md)、
[ADR-0005 prompt 语义](../../../spark-iam/docs/adr/0005-prompt-semantics-in-orchestrated-authorization.md)、
[ADR-0006 SSO 复用证据继承](../../../spark-iam/docs/adr/0006-sso-reuse-factor-evidence-inheritance.md)

## 1. 发布物清单

### 1.1 框架（spark-iam，两条发行线都要出）

| 内容 | 提交 | 说明 |
| --- | --- | --- |
| `prompt` 语义一致性（ADR-0005） | `27269458` | `consent` 强制、`none` 与其他值同现 `invalid_request`、`none` 不留挂起会话 |
| 交互超时受控恢复 C1–C6（ADR-0004） | `b1b072c9` | 能力；宿主不配 TTL 则不启用 |
| 文档收敛 + 未接线 API 清理 | `a9fcc448`、`0d8db290` | 行为无变化 |
| SSO 复用继承会话证据（ADR-0006） | `c2202cdc`、`75ca9259`、`31532331` | 本批核心：会话保存累积证据、复用入口继承、宿主直接恢复路径也返回证据 |

### 1.2 宿主（apollo-user-center）

| 内容 | 提交 | 说明 |
| --- | --- | --- |
| BFF 白名单放开 `prompt=consent` + BFF 层 Phase 4A | `caf6faad8` | 需框架 Phase 4A 能力同批 |
| 恢复端点 + 时序图/边界图 | `42133a922` | 同上 |
| 文档收敛与"同批发布"三组 | `170b9c551`、`6b65c6e54` | 文档 |
| 落点 `error-path` 可配置 + 路由族命名统一 | `3b4a8c161` | 配置项见 §2 |
| SSO 会话保存执行链证据（含首登/直接恢复路径） | `1a4a4912a`、`bcc2ea567` | 本批核心 |

前端仓库 `spark-user-web` 本批只有门禁脚本与用例（`74334a1d`），无运行时行为变化，不阻塞发版。

### 1.3 数据库

本批**没有**新增 SQL 迁移脚本；dev/test 已执行到 `0052`（见 [发布与部署文档](README.md) 的 SQL 状态列）。

## 2. 配置差异（Nacos，需在各环境确认后发布）

本批**不新增配置项**；以下为随批需确认到位的既有项（键名以 `apollo-user-iam.yaml` 为准）：

| 键 | 期望 | 为什么 |
| --- | --- | --- |
| `spark-iam.authorization-server.web.interaction-ttl` | `2m`（采纳取值） | 交互 TTL；与恢复、BFF state 构成三条关系 |
| `spark-iam.authorization-server.web.interaction-recovery-ttl` | `3m`（采纳取值） | 不配即停用恢复能力（回落现状） |
| `spark-iam.bff.state-ttl` | `10m` | 启动期 fail-closed 校验 `interaction + recovery ≤ state` 且 `state > interaction` |
| `spark.iam.deployment.browser-origin` / `internal-base-uri` / `issuer` | 各环境各自的值 | issuer 必须与 browser-origin 同 scheme/host/port，path 为授权服务上下文 |
| `spark.iam.interaction-frontends.*.error-path` | 各前端路由声明（默认 `/auth/error`） | 受控异常页落点 |
| `spark.iam.security.keyring.*` | 各环境密钥材料引用齐备 | 启动期 fail-fast 校验 |

**SSO 证据继承不需要开关**：会话无证据时行为与发布前完全一致（fail-closed），发布后第一次真实登录自然产生带证据的会话。

## 3. 实施步骤（每个环境各做一遍）

1. **私服（用户触发）**：`spark-iam` 两条发行线 jar 重出并同步（Boot2 = JDK 8，Boot3 = JDK 21）；
   建议最小集：`iam-flow`、`iam-authorization-server`、`iam-authorization-server-flow`、`iam-sso`、
   `iam-web-core`、`iam-spring-web`、`iam-spring-web-jakarta`（取决于该环境用哪条线）。
2. **宿主构建**：`apollo-user-center` 用与环境一致的 JDK 构建 `authorization-server` / `user-web-bff`。
3. **配置确认**：按 §2 核对 Nacos；确认三条 TTL 关系成立（否则 BFF 启动期直接阻断，属预期 fail-closed）。
4. **Client 登记核对**：`sys_application_client`（`redirect_uri`、`scopes`、`auto_approve`、`enable_pkce`、`logout_redirect_uri`）
   与前端/BFF 实际回调一致；`sys_application_client_flow_binding`（browser 流程绑定）存在。
5. **部署**：按环境既有顺序发布授权服务器与 BFF；启动后确认日志出现 `Started UserCenterApplication`
   且无 TTL/密钥校验失败。
6. **验收**（§4）留证：命令、脱敏日志/响应、涉及的库表与 Redis 键。

## 4. 目标环境验收清单

发布后按顺序执行，逐条留证；任一条不通过即停止后续步骤并按 §5 回滚。

| # | 场景 | 期望 | 备注 |
| --- | --- | --- | --- |
| 1 | 真实登录（登录页提交口令） | 签发授权码；新建 SSO 会话带 `factorEvidence`（`PASSWORD`/`KNOWLEDGE`） | 证据在 Redis 会话负载里可见 |
| 2 | 有效会话 + `prompt=none` | 302 携带 `code=`（不再 `interaction_required`） | 本批核心回归项 |
| 3 | 有效会话 + 无 `prompt`（已同意） | 302 携带 `code=` | 静默 SSO 复用 |
| 4 | 有效会话 + `prompt=login` | 302 到该租户登录页 | 强制重认证未被削弱 |
| 5 | 有效会话 + `max_age` 到期 / 未到期 | 登录页 / 静默签码 | 与 §22.2 判定顺序一致 |
| 6 | `prompt=none` + `max_age` 到期 | `interaction_required` | 不展示 UI |
| 7 | `prompt=consent`（已有同意记录） | 强制同意页且下发请求全集 | ADR-0005 D2 |
| 8 | `prompt=none login`（组合） | `invalid_request`，不展示 UI、不进入 Flow | ADR-0005 D3 |
| 9 | 跨租户应用 + 本租户会话 | 不复用；`prompt=none` → `login_required`；无 `prompt` → 该租户登录页 | 与本地一致，含租户隔离审计事件 |
| 10 | 交互过期 → 恢复链（4A） | 出口 A/B 与一次性令牌按 ADR-0004 | 依赖 §2 的 TTL 关系 |
| 11 | 多实例 Redis 并发 | 无会话/同意丢失；锁与 CAS 行为正确 | **仅目标环境可验** |
| 12 | 反代 / Cookie 域 / 证书 | `__Host-` 前缀与 Secure 生效、issuer 与前端同源 | **仅目标环境可验** |

## 5. 回滚方案

- 本批**无数据库迁移、无配置项新增**，回滚只需回退应用版本（框架 + 宿主同批回退）。
- 会话兼容：发布后新建的会话多出 `factorEvidence` 字段；Redis 序列化 profile 已关闭未知属性失败，
  旧版本可忽略该字段。若回滚后出现会话反序列化异常，兜底清理对应 `spark_authorization:oauth:sso-session:*` 键
  （用户需重新登录一次，无数据损失）。
- 恢复能力若已启用，回退框架时同步移除 `interaction-recovery-ttl`（或回退宿主），避免"宿主重试 + 框架无恢复端点"的错配。

## 6. 待用户触发/确认（发布前逐项确认）

1. 私服发布授权（两条发行线的 jar 重出与同步）。
2. 各环境 Nacos 变更（§2 键名/取值）、Client 登记核对。
3. 反代与 Cookie 域、证书；多实例 Redis 并发演练窗口。
4. 发布窗口与角色签字；发布后回填 [发布与部署文档](README.md) 的「环境与状态速查」。
5. 未决：`spark-user-web/docs/DEVELOPMENT_GUIDE.md` 的修改是否入库（本次未提交）。

