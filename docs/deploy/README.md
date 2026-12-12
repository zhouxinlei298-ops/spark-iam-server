# 发布与部署文档

本目录存放**可执行的发布/部署/运维文档**：发布单、维护窗口执行清单、发布门禁与回滚方案。
设计、方案、评审与一次性交付记录仍在 [../implementation-plans/](../implementation-plans/README.md)；长期可复用的设计结论在 [../knowledge-base/](../knowledge-base/README.md)。

## 按需求找文档

| 我要做的事 | 文档 |
| --- | --- |
| 运行期密钥本地演练、开发/测试收敛与生产首次上线 | [Security Crypto 上线步骤](security-crypto-rollout-20261007.md) |
| 为容器镜像约定密钥目录/属主/env 默认值，按标准形态挂载 K8s/Docker Secret 并排查读取失败 | [镜像密钥挂载契约](security-image-mount-contract.md) |
| 在 dev 环境按契约执行密钥挂载切换（Secret/Deployment/Nacos/验收/回滚） | [密钥挂载切换执行单（dev）](security-mount-dev-execution-20261030.md) |
| 初始化、校验与交付七类 keyring 材料及解包 KEK | [密钥首次初始化与部署接入](security-materials-runbook.md) |
| 接入 OpenTelemetry Java Agent：三态模式、挂载形态、配置基线、采集红线与验证门禁 | [OTel Agent 标准接入规范](observability-otel-agent.md) |
| 查看 OTel Agent 本地 JDK 8 调试证据、限制与未验证边界 | [OTel Agent 本地调试记录](observability-otel-local-debug-20261127.md) |
| **发起一次发布 / 看发布注意事项与实施步骤** | [Passkey 与附加验证发布文档（注意事项 + 实施步骤）](passkey-2fa-mfa-release-plan-20260923.md) |
| 看发布门禁、核心回归场景与回滚矩阵 | [Passkey 与附加验证：维护窗口发布、演练与验收门禁](passkey-2fa-mfa-release-and-rehearsal.md) |
| 按阶段 0–11 逐项演练/执行并留证 | [执行步骤清单（演练 + 维护窗口）](passkey-2fa-mfa-rehearsal-checklist.md) |
| 配置部署可信域与 Passkey RP（含 Nacos 变更） | [部署可信域统一与 Passkey RP 配置发布 Runbook](passkey-rp-config-and-trusted-domain-runbook-20260918.md) |
| 执行 `0035` 删列前的逐项门禁签署 | [0035 删列门禁单](passkey-rp-config-and-trusted-domain-0035-gate-checklist.md) |
| 接 Administration SDK（Dubbo/HTTP）前后核对宿主运行时前提 | [Administration SDK 运行时契约](administration-sdk-runtime-contract.md) |
| 为敏感操作 MFA 二次验证（enforce-only）发布做前后端同批、配置、覆盖率与验收核对 | [敏感操作 MFA 发布核对单](sensitive-operation-stepup-release-checklist-20261031.md) |
| 查看用户分页 RBAC 查询与返回的 SDK 调用方式 | [用户分页 RBAC 查询与返回 SDK 指南](../guides/administration-user-page-rbac-sdk.md) |
| 发布 spark-iam-server 前核对签名密钥文件模式四项（jwks SHA-256、首键 kid、managed=false、未启用受管密钥） | [签名密钥文件模式发布检查单](#签名密钥文件模式发布检查单2026-12-10-阶段-0-后) |

## 环境与状态速查

| 环境 | Nacos 命名空间（`apollo-user-iam.yaml`） | 配置状态 | SQL 状态 | 应用发版 |
| --- | --- | --- | --- | --- |
| 开发 `apollo-dev` | `998b79c4-8597-47ac-851b-b459f2428ad6` | 已发布（`55dace41…`；2026-10-15 用户确认开发环境已再次发布） | 0020–0038 已执行；摘要已对齐；后续实际版本按环境只读核对 | **已发布并验证**（2026-10-15 用户确认；历史验证：BFF Redis 会话存储漏存 OIDC nonce 的缺陷修复后重建发布，登录成功，见发布文档 §2.8）；**2026-11-04** 051 敏感操作 MFA 前后端同批已发布（发布后验收待回填，见 [051 核对单 §7.5](sensitive-operation-stepup-release-checklist-20261031.md#75-dev-发布记录)） |
| 测试 `apollo-test` | `0bf9ceab-b2aa-430e-9a47-9583adc27998` | 已发布（`b76c3b95…`） | 已按执行清单执行（含 `0039` 摘要对齐，**待只读复核**） | **已发布（含 BFF nonce 修复）**；登录验收与发布后终态核对待回填 |
| 本地 `local` | `998b79c4…`（127.0.0.1） | 2026-10-11 完整候选 `apollo-user-iam.yaml` 已同步本机 Nacos | 0052 已同步本地演练环境 | **2026-10-11 已完成 `local` 激活演练**（落点三分支、受控异常页、Passkey 注册、协议错误状态码；证据见[多前端落点计划](../implementation-plans/028-multi-frontend-landing-and-deployment-contract-plan-20261010.md) §13）。本机结论不替代目标环境验收 |
| 生产 | 待确认 | 已发布（含 OSS Nacos 快照；2026-12-10 用户确认，版本/证据待回填） | v2 `0013-tenant-bootstrap-template` 已随本次发布执行（2026-12-12 用户确认已发布完；gate 留证待补录）；**KB 环境需单独核对**——2026-12-12 曾报 `tenant_bootstrap_template` 不存在，按 [0013 PG 脚本](../../scripts/sql/v2/postgresql/0013-tenant-bootstrap-template.sql) 执行（URL 带 `currentSchema=public,sys_catalog`；种子 `status=1`，曾误为 2 的行需 UPDATE 修正） | **已发版**（`master-localization-platform`，含 release-20261130 合并；2026-12-12 用户确认已发布完）。本次基线 `20261119153617-master-localization-platform-22616140`（`2261614`）→ 含 `fa81a79` 租户豁免收口等 69 提交；发布时构建提交与验收留证待回填。发布前预案（SQL/seata 预检/回滚口径）见 2026-12-12 编制记录，预案文件未入库 |

> **2026-10-12 说明**：上表 SQL 列为旧回填值。用户报告开发/测试环境的实际执行进度为 **`0045`**（`0046`–`0052` 待执行，
> `0049` 为本地一次性脚本不重放），
> 待发布范围与执行顺序见 [开发/测试环境待发布清单盘点](pending-dev-test-release-inventory-20261012.md)；
> 各环境核对后按实际结果回填本表。

> **2026-10-15 回填**：用户确认开发环境已完成发布。上表 SQL、Nacos 和应用版本列仍是旧基线，
> 具体发布版本、迁移版本与配置差异需按开发环境只读核对后回填；不得把本行状态当作测试或生产验收。

本机授权服务日志固定写入 [logs/apollo-user-center.log](/Users/zhouxinlei/IdeaProjects/apollo-user-project/apollo-user-center/logs/apollo-user-center.log)。本地演练前先确认该文件可写；启动、浏览器交互和 fail-closed 分支的证据都应从这里核对。

部署主域当前由 `spark.iam.deployment.browser-origin` 声明，`spark.iam.deployment.issuer` 必须与其同 scheme/host/port；issuer path 是授权服务上下文，支持 `/api` 或同一域名下按 path 代理的 `/api/<service>`。开发/测试的浏览器主域仍为 `spark-user-web.apollo-*.svc.cluster.local`；业务租户 Passkey 需求保留，但入口只允许出现在 `spark-user-web`，`tenant_passkey_config` 是租户 Passkey origin 的唯一业务来源，不在 Nacos 重复声明。多前端落点登记使用 `spark.iam.interaction-frontends.*`，租户绑定存放在 `tenant_interaction_frontend`。

## 约定

1. 新发布单命名：`<主题>-release-plan-YYYYMMDD.md`；环境专用执行单可加环境后缀。
2. 发布单必须包含：发布物清单（构件提交 + 脚本 SHA-256 + 配置差异）、注意事项、分阶段实施步骤、验收标准、回滚方案、角色签字。
3. 发布完成后回填状态到本 README 的「环境与状态速查」，并把一次性证据归档到 [../implementation-plans/](../implementation-plans/) 的证据文档中。
4. 文档中不得出现未取证即宣称「已完成/已验收」的表述；未验证项须显式标注。

## 签名密钥文件模式发布检查单（2026-12-10 阶段 0 后）

每次发布 spark-iam-server（含仅改配置、仅换镜像的发布）前逐项核对并留证。当前生产为**文件模式**（`managed.enabled=false`，文件模式为唯一签名源）。2026-12-10 0006 阶段 0 已预置引导代码与部署物料 `bootstrap` 配置段（`managed=false` 下零行为）；四项全部通过才可发布，任一不符立即停止并按 [003 runbook](../implementation-plans/003-spark-iam-productization-kt1-signing-key-runbook-20260815.md)「文件模式（当前态）」处理。设计依据见 [pending/0006](../implementation-plans/pending/0006-signing-key-bootstrap-and-convergence-plan-20261209.md) 第 9 节。

- [ ] **1. jwks.json SHA-256 与基线一致**：对本次制品内 `json/jwks.json`（或已迁移的外部挂载文件）执行 `shasum -a 256 json/jwks.json`，结果与发布单登记基线一致；不一致即构建漂移或误替换，禁止发布。
- [ ] **2. 首键 kid 与基线一致且含私钥**：`jq -r '.keys[0].kid' json/jwks.json` 与基线一致；`jq -r '.keys[0].d != null' json/jwks.json` 输出 `true`（文件模式要求首键为活动签名私钥，缺 `d` 启动即失败）。
- [ ] **3. managed.enabled=false**：目标环境 Nacos 配置 `spark.iam.authorization-server.signing-key.managed.enabled` 为 `false`（grep 配置导出确证）；任何环境不得在本次发布中改为 `true`。
- [ ] **4. 未启用受管密钥**：目标环境 `managed.enabled` 仍为 `false`（第 3 项已核），且 `bootstrap.source` 保持 `auto` 预置形态、`bootstrap.jwk-file` 为空占位；阶段 1 无痕切换的发布单另行编制（须含 `managed.enabled=true` 与检查点记录），不在本检查单范围内。

留证：把四项命令输出（摘要、kid、配置行、grep 结果）贴入发布单对应小节。

## 部署契约与多前端落点

2026-10-10 起的部署地址契约只保留三个部署地址事实；SSO 硬上限属于同一个 `spark.iam.deployment` 安全边界。

| 配置 | 语义 | 约束 |
| --- | --- | --- |
| `spark.iam.deployment.browser-origin` | 管理台、默认交互页前端和唯一 Passkey 前端的浏览器 origin | 必填，绝对 HTTP(S) origin，无 path/query/fragment/user info；生产使用 HTTPS；默认登记项 origin 必须严格等于该值 |
| `spark.iam.deployment.issuer` | 授权服务器 canonical issuer，用于 Discovery、`iss`、JWKS 和 private_key_jwt | 必填，scheme/host/port 与 browser origin 相同；必须有干净的授权服务上下文 path，不得是根 path、query、fragment、空段、`.`、`..` 或编码段 |
| `spark.iam.deployment.internal-base-uri` | 授权服务器服务端进程内拨号基址，供 BFF token/userinfo/JWKS/revoke 和管理面出站使用 | 必填，HTTP(S) 且主机必须是 `localhost`、`127.0.0.1` 或 `[::1]`；不得等于 browser origin 或 issuer；禁止暴露给浏览器或反向代理公网入口 |
| `spark.iam.deployment.sso.hard-limits.*` | 本部署内租户 SSO 会话硬上限，Apollo 唯一消费来源 | 生产必须显式声明；保存租户策略时拒绝越界，运行期二次收敛。`min-idle-timeout` 默认 1m，`max-idle-timeout-ceiling` 默认 24h，`max-lifetime-ceiling` 默认 24h |

### `spark.iam.deployment` 配置示例

生产形态：

```yaml
apollo:
  deployment:
    browser-origin: https://iam.example.com
    internal-base-uri: http://127.0.0.1:8701
    issuer: ${spark.iam.deployment.browser-origin}/api
    sso:
      hard-limits:
        min-idle-timeout: 1m
        max-idle-timeout-ceiling: 24h
        max-lifetime-ceiling: 24h
```

本地演练形态：

```yaml
apollo:
  deployment:
    browser-origin: http://localhost:3000
    internal-base-uri: http://127.0.0.1:8701
    issuer: ${spark.iam.deployment.browser-origin}/api
    sso:
      hard-limits:
        min-idle-timeout: 1m
        max-idle-timeout-ceiling: 24h
        max-lifetime-ceiling: 24h
```

授权服务部署在同一浏览器 origin 的更深 path 时，可使用 `issuer: ${spark.iam.deployment.browser-origin}/api/authorization-server`。该 path 由反向代理转发到 `internal-base-uri`；issuer 不改为回环地址。

以下形状会被拒绝：`browser-origin: https://iam.example.com/console`（origin 不得带 path）；`issuer: https://iam.example.com`（授权服务上下文不得为根 path）；`issuer: https://sso.example.com/api`（跨 host）；`internal-base-uri: http://iam-internal.example.com:8701`（非回环）；`internal-base-uri: ${spark.iam.deployment.issuer}`（与 issuer 相同）。

`spark-iam.authorization-server.issuer` 是 SparkIAM 框架自身的 issuer 配置；启动校验要求它与
`spark.iam.deployment.issuer` 严格相等。旧 `web-issuer`、`server-issuer`、`server-internal-base-uri`、
`apollo.authorization-server.issuer` 以及 BFF 地址/签名键冗余配置已废弃，出现会阻断启动。

交互页落点由部署级 `spark.iam.interaction-frontends.*` 登记和数据库表 `tenant_interaction_frontend` 的租户级绑定决定。
登记表只描述 `origin`、`base-path`（可选包含一次 `{tenant}` 的路径模板）、契约版本与 v1 页面类型/路径映射，不表达能力字段。页面 URL 按
`origin + base-path 替换 {tenant}（存在时） + pages[type].path` 拼装；无占位符时不追加租户段，默认模板 `/tenant/{tenant}` 保持既有路由。默认前端必须 ACTIVE 且 origin 等于
`spark.iam.deployment.browser-origin`；只有登记项 `DRAIN` 或绑定 `DISABLED` 回退默认前端，未发布、未登记、不支持页面、
不可信 origin 或非法状态一律 fail-closed。操作契约见
[multi-frontend-landing-and-deployment-contract-plan-20261010](../implementation-plans/028-multi-frontend-landing-and-deployment-contract-plan-20261010.md)。

`spark-iam.bff.enabled=true` 时，`authorization-server` 会在启动阶段从 `app-id=spark-user-web`
登记项派生 master BFF 客户端回调，并幂等写入 `sys_application_client`：
`${origin}/api/bff/callback` 与 `${origin}/api/bff/logout-callback`。默认前端不是
`spark-user-web`、登记项不可用、master 客户端行不唯一或写库失败都会阻断启动；不再需要环境专用
`master-bff-client-uri-mysql.sql`。

**BFF 同进程出站调用超时（写死，无配置项）**：管理面代理（`/bff/admin/**`）与令牌撤销（`/oauth/revoke`）
统一使用 **3s 连接 / 5s 读取**超时。这些调用面向部署内管理面与授权服务器，超时属于"请求线程不被拖死"的硬约束
而不是环境差异（默认 `RestTemplate` 无连接/读取超时，授权服务器挂住会占死撤销路径的请求线程）。
需要调整时改 [BffRuntimeConfiguration](../../user-web-bff/src/main/java/org/apollo/oauth/bff/infrastructure/config/BffRuntimeConfiguration.java)
的常量并随应用发布；安全审计入站/出站的超时仍走 `spark-iam.bff.security-audit.*` 配置（语义不同）。

### 候选配置示例（不含真实秘密）

`temp/apollo-user-iam.yaml` 是候选内容，并已于 2026-10-11 完整同步到本机 Nacos；目标环境仍需按发布流程发布。`spark.iam.deployment` 是唯一部署级安全边界：`browser-origin` 是默认浏览器前端 origin，`issuer` 是同源 canonical OAuth/OIDC issuer，`internal-base-uri` 只供服务端回环拨号；SSO 硬上限也位于该组，SparkIAM 同名配置仅通过 `${spark.iam.deployment...}` 派生。地址缺失、跨域、非回环或越界租户会话策略 fail-closed。

交互前端登记应覆盖实际路由形态：默认 `spark-user-web` 可使用 `base-path: /tenant/{tenant}`，也可使用不含占位符的 `/auth-center` 或根路径 `/`；`pages.path` 可分别登记 `/auth/login`、`/oauth/login`、`/auth/consent` 等真实路径。`ACTIVE` 才可解析，`DRAIN` 回退默认前端；未登记、未发布、不支持页面或非法 origin 一律拒绝。第二前端必须是显式登记的公开 HTTPS origin，并通过租户绑定选择；未绑定租户继续使用默认前端。部署契约不维护第二份可信域、HTTP redirect 主机或 OAuth client 域名名单。

## 交互页落点失败与受控 OAuth 异常页

落点解析失败（未登记前端、绑定未发布、页面未承接、交互类型映射缺失）不再抛协议异常，也不再返回协议 JSON：

1. 服务端按 `WARN` 记录带原因的单条日志（`interaction page resolution rejected: … reason=…`），面向浏览器的失败不写 `ERROR`，映射缺失这类配置漂移写 `ERROR`；
2. 浏览器被 302 到**默认前端的统一异常页** `${默认前端 origin}${error-path}?error=<分类码>&tenant=<租户>`（`error-path` 见下）；
3. 框架会在这条重定向 URL 上追加 `interaction_id` / `csrf_token` 票据参数，异常页忽略它们，不使用、不回显。

**异常页路径可配置（2026-10-11）**：异常页路径不再写死在解析逻辑里。每个登记项可声明
`spark.iam.interaction-frontends.frontends[].error-path`（origin 下的绝对路径，不含查询 / 片段 / `{tenant}`），未声明时按 `/auth/error`
处理；非法路径在启动期 fail-closed（不会把用户 302 到不存在的地址）。异常页默认由**默认前端**承载（与租户绑定无关），
因此某个绑定前端未实现异常页也不会出错；调用方已知用户所在前端时可用
`InteractionFrontendRegistry#errorUrl(appId, errorCode, tenant)` 让异常页落在该前端（未登记或 `DRAIN` 回退默认前端）。

**恢复出口 B 与落点解析同源（2026-10-14）**：交互失效恢复的出口 B 也按同一处配置组装地址
（默认前端登记项的 `origin` + `error-path`），服务端不保留任何硬编码的异常页兜底路径——兜底一旦写死，配置改了异常页仍会把
用户送到部署之外的地址。恢复记录不可读（例如存储故障）时按「租户未知」降级：不带 `tenant`，地址仍是配置声明的绝对地址，
不退化成相对路径或框架错误页。

**路由族（2026-10-11 命名统一）**：无租户公共页统一走 `/auth/**`（受控异常页 `/auth/error`、退出确认兜底页 `/auth/logout-confirm`），
租户页走 `/tenant/:tenant/auth/**`（登录、注册、找回、Consent、验证、退出确认）。异常页必须能在**租户未知**时渲染，
因此刻意不带租户段，租户只作为查询参数用于展示。

**前端契约要求**：默认前端必须提供所声明的异常页路径（不参与鉴权、不读取交互凭据）。`spark-user-web` 已实现 `/auth/error`，
按分类渲染标题、说明、处理措施与「返回应用 / 复制排查信息」；`platform-web` 接入时可声明自己的 `error-path`，但一旦某前端被
用作异常页承载方（默认前端，或调用方显式指定），该前端就必须实现对应路径。

异常分类码（服务端下发，前端维护文案）：

| 分类码 | 触发场景 | 用户侧处理建议 |
| --- | --- | --- |
| `invalid_client` | 客户端未登记、租户登录策略缺失或 client 与策略租户不一致 | 确认应用已登记且租户归属一致；联系平台管理员 |
| `temporarily_unavailable` | 租户绑定未发布、前端未登记、页面未承接、交互类型映射缺失 | 确认绑定已发布、登记表含所需页面；必要时等待缓存失效或联系管理员 |
| `invalid_interaction` | 交互已过期或已被使用 | 从应用侧重新发起登录 |
| `invalid_request` | 交互类型缺失或请求参数无效 | 从应用侧重新发起；反复失败时携带错误码联系管理员 |
| `server_error` | 未知分类或服务端故障 | 稍后重试；持续失败携带错误码联系管理员 |

授权端点自身的客户端入口错误（例如直接访问 `/oauth/authorize` 且 `client_id` 未登记）由框架渲染为 **400 `invalid_client`**，且不带 `WWW-Authenticate`；token 端点保持 401 + `Basic` 挑战。该行为依赖 spark-iam 的 `AUTHORIZATION` 响应契约，发布时 `iam-core`、`iam-web-core`、`iam-spring-web` 必须与 Apollo 同批发布。

租户绑定读取有 Redis 缓存（键 `spark_authorization:tenant_interaction_frontend:{tenant}:{page}`，TTL 12h）。控制台保存会按仓储路径失效缓存；**直接改库不会**，落点最多滞后一个 TTL，目标环境应避免绕过管理台的绑定变更。

## 交互超时受控恢复（Phase 4A，2026-10-11 本地实现）

交互超时后由原 Client 自动重启一次授权，不需要用户重新输入密码（SSO 仍有效时直接复用；SSO 失效、`prompt=login`、
`max_age` 到期或 MFA 需重验时才回到登录 / 验证页）。契约见
[ADR-0004](../../../spark-iam/docs/adr/0004-interaction-recovery-error-contract.md)，能力清单见
[21. 交互生命周期与恢复能力清单](../../../spark-iam/docs/21-interaction-lifecycle-and-recovery-capabilities.md)。

| 配置 | 语义 | 约束 |
| --- | --- | --- |
| `spark-iam.authorization-server.web.interaction-recovery-ttl` | 失效交互恢复记录存活时间；**未配置 = 不启用恢复**（行为与今天完全一致，可作为灰度开关）。**框架级、对该授权服务器上的所有 Client 生效**（管理端 BFF 与第三方应用同一套策略），不含按 Client / 按租户覆盖 | 配置后必须为正数且 ≤ 30m；必须 **≤ `spark-iam.bff.state-ttl`**，否则 BFF 启动期直接失败（`BffRecoveryTtlContractValidator`）。建议 2m–3m。启动期读取，改动需重启 |
| `spark-iam.bff.state-ttl` | 管理端登录事务 state TTL（既有配置，**仅 BFF 自身**） | 它不"开启"恢复，只**约束**恢复：恢复记录比客户端事务活得久会引导浏览器进入无法验证的回调，因此必须 ≥ 恢复 TTL |
| `spark.iam.interaction-frontends.frontends[].error-path` | 受控异常页路径 | 见上节；默认 `/auth/error` |

两者不是两个开关：**只有框架属性决定是否启用与恢复窗口多长**；`bff.state-ttl` 只提供上界，并由 BFF 在启动期校验该上界。
第三方 Client 不受这条校验保护（框架无法知道其 state TTL），属文档声明的客户端责任：其自身事务 TTL 短于恢复 TTL 时，
用户会落到该客户端自己的失败页——安全降级，不会循环。

**配置时必须同时满足第三条（否则管理端恢复静默失效）**：`bff.state-ttl` 要**明显大于** `interaction-ttl`。
原因是两条时钟的起点不同：BFF 的 state 事务在**发起授权时**（`login()` 写 session/state）开始计时，而交互在浏览器
**到达 `/oauth/authorize` 之后**才创建；两者 TTL 相等时 state 必然先到期，等到交互超时再走恢复，BFF 校验自身 state
时它已经过期，用户直接落到 `/403`——功能看起来"配了但没生效"。

**采纳取值（2026-10-11 决策）**：`interaction-ttl: 2m` / `interaction-recovery-ttl: 3m` / `bff.state-ttl: 10m`
（满足 `state-ttl ≥ interaction-ttl + recovery-ttl + 余量`，余量 5m）。仅做安全降级、不启用恢复时保持既有取值不变。

`BffRecoveryTtlContractValidator` 现在把三件事都在 BFF 启动期 fail-closed（`spark-iam.bff.enabled=true` 时）：
① `recovery-ttl ≤ state-ttl`（ADR-0004 D5.1）；② `state-ttl > interaction-ttl`；③ `interaction-ttl + recovery-ttl ≤ state-ttl`。
未声明 `interaction-ttl` 时按框架默认 5m 推算；未配置 `recovery-ttl`（未启用恢复）时不校验。
不合规的配置会直接阻断启动，错误信息给出三个属性名与采纳取值。

行为与落点：

1. 交互读取失败（`invalid_interaction` / `not_found`）时，前端**顶层导航**到
   `/api/oauth/interactions/{interactionId}/recovery?csrf_token=…`（只读提示端点，无副作用，恒 303）；
2. 出口 A（仅可信超时）：303 → 原 Client **已登记**回调，携带原 `state`、标准错误码 `temporarily_unavailable`
   与一次性 `recovery_token`；管理端链路由此进入 `/api/bff/callback`，BFF 校验自身 state 后最多自动重启一次；
3. 出口 B（已消费 / 拒绝 / 取消 / 未知 ID / CSRF 失配 / 预算用尽）：303 → 受控异常页
   `?error=invalid_interaction[&tenant=…]`，不重试、不进入循环；
4. 重启请求重新评估 Client、Scope、SSO、MFA、Consent、`prompt`、`max_age` 与认证强度；新事务的
   `state` / `nonce` / PKCE 全部重新生成，不复用旧材料。

**决策归属（谁决定什么）**：自动恢复不是某一层的整体决策，而是三段分工，缺一段都不会越权：

| 决策 | 归属 | 说明 |
| --- | --- | --- |
| 是否**可恢复**（失效分类、出口 A/B） | 授权服务器（框架分类器 + 恢复记录） | 宿主与前端都不能改判；恢复记录绑定 `clientId` 与**已校验回调**，只有原 Client 能领到重启凭据 |
| 是否**重启**（消费 `recovery_token`） | **原 Client** | 管理端链路 = `user-web-bff`（它就是该次授权的原 Client）；第三方业务应用 = 该应用自己。授权服务器不能替客户端生成 `state`/`nonce`/PKCE，也不能替它发回调 |
| **预算 / 防循环** | 框架（记录内 `attemptBudgetUsed`，对所有 Client 生效）+ BFF（自身 attempt 标记，只防 BFF 自身循环） | BFF 只能"选择不重启"（收窄），不能把不可恢复变成可恢复 |
| 顶层导航到恢复端点 | 租户认证页前端（`/{tenant}/auth/**`） | 只发起只读提示请求，不判断可恢复性 |
| 受控异常页 | 登记前端（默认前端承载 `error-path`） | 出口 B 的落点 |
| 资源契约分发（049）发布注意事项、构建顺序、开启检查表与回滚 | [契约分发发布注意事项](contract-distribution-release-notes-20261028.md) |

因此"管理端做自动恢复"只对**管理端链路**成立：`user-web-bff` 是 master Client 的原 Client，它做重试是本分；
它**不是**租户业务应用的恢复入口（这正是边界计划 §1/§5.5 修复的缺陷：租户登录页失效时回退 `/bff/login`）。
租户业务应用若不实现重启，服务端仍会把标准错误码与一次性 `recovery_token` 交给它，用户看到的是该应用自己的
失败页——安全降级，不需要 Apollo 侧再改动。

**`temporarily_unavailable` 属语义借用**：RFC 6749 §4.1.2.1 字面语义为服务端过载 / 维护，此处借它表达
「原请求仍可重试」，不新增公开扩展错误码（内部失效分类只出现在服务端日志与审计，不下发到浏览器）。

**客户端契约（收到出口 A 重定向时）**：`error=temporarily_unavailable` 只表示"本次授权未能完成"，
真正可恢复的凭据是随行的一次性 `recovery_token`（查询参数）。客户端应当：

1. 已知该参数时（管理端 BFF 即如此）：校验自身 state 与浏览器事务后，带 `recovery_token` 重新发起一次标准授权；
2. 未知该参数时：按普通 OAuth 错误处理即可——向用户提示并可重新发起一次**全新**授权（新的 `state` / `nonce` / PKCE）；
3. 两种情况下都**不要**按 `temporarily_unavailable` 做自动重试循环：该码在这里是"终态 + 可重发"，
   不是"稍后同一请求会成功"。服务端的每条恢复链最多自动重启一次（预算随新 attempt 延续）。

启用恢复时新增的 Redis 键（前缀 `spark_authorization:oauth:`）：`interaction-recovery:{interactionId}`（恢复记录）、
`interaction-recovery-token:{sha256(recovery_token)}`（一次性令牌索引）；交互键在逻辑过期后额外存活一个恢复窗口。
恢复记录与恢复结果同时写入 `sys_iam_audit_outbox`（`INTERACTION_RECOVERY_RECORDED` / `INTERACTION_RECOVERY_CONSUMED`）。
本能力为**框架变更，必须与 Apollo 同批发布**（`iam-core`、`iam-web-core`、`iam-spring-web`、`iam-redis-spring-web`）。

## OSS 历史部署准备评审

[OSS 版本发布与三服务消费部署评审](oss-nacos-runtime-deployment-review-20261006.md) 从迁移资料目录归位；仅作为历史部署准备资料，不表示已发布或当前部署状态。

## 当前验收入口（2026-10-19）

[环境验收与历史剩余项台账](current-environment-acceptance-20261019.md) 承接已删除旧记录未闭环项。旧发布单是其日期/版本快照，不代表当前环境状态。