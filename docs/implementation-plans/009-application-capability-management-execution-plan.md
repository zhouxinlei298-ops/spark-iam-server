# 应用能力管理与授权服务器扩展实施方案

> 文档有效性（2026-10-19）：有效专项 / 契约或操作参考；具体完成状态须结合本页较新记录与当前源码。旧轮次的提交、环境与测试状态保留为历史证据，不自动代表当前状态。
> 当前事实见 [基线核对](../verification/current-document-baseline-20261019.md)，环境门禁见 [验收台账](../deploy/current-environment-acceptance-20261019.md)。

## 文档信息

| 项目 | 内容 |
| --- | --- |
| 文档状态 | In Progress；P1-P5 代码与本地验证完成，数据库发布、灰度与 cleanup 收尾未执行 |
| 版本 | 3.0（见下方变更记录） |
| 日期 | 2026-08-26 |
| 适用系统 | `apollo-user-center`（authorization-server）、`spark-user-web`、`spark-iam` |
| 目标能力 | 应用能力表治理（移除冗余的 sys_application_scope）、OAuth Scope 三层管理、RegisteredClient 字段扩展、租户级登录/SSO 策略、per-app 令牌 TTL 与授权记录管理、MFA 策略升级 |
| 不包含 | Keycloak 内核引入（本项目运行时用 spark-iam，不使用 keycloak） |
| 配套图表 | 同目录 `diagrams/`（可编辑 `.drawio` 源文件 + `.svg` 预览）；设计稿同目录 |

## 文档变更

- v3.0：2026-08-26 P5 代码实施与本地验证完成：一次性切换 `/tenant/:tenant/auth/*`，落地租户登录/注册/重置/记住我策略与页面流程，删除应用级登录策略运行时链路；SparkIAM 租户能力按 ADR-0011 保持通用 IAM 边界。数据库脚本已准备，目标库执行、灰度验证与 cleanup DROP 仍未执行。
- v2.5：2026-08-16 状态同步：P1-P4 任务均已完成，04-07 脚本已有目标库执行记录；剩余发布门禁为容量基线、事件保留清理启用、端到端授权回归、生产配置、备份恢复和 08 稳定期清理。
- v2.6：2026-08-26 新增 P5“租户统一登录页地址改造”：一次性切换到 `/tenant/:tenant/auth/*`，授权服务器根据 interaction 绑定的 client/tenant 生成登录、Consent、MFA 页面 Location；BFF 管理域仍使用 `master` registration，但不配置 `master` 静态页面兜底，旧 `/oauth/*` 不再作为认证入口。
- v2.7：2026-08-26 明确登录页能力由服务端租户级登录策略控制：注册、忘记密码、记住我由策略快照驱动；新增忘记密码页面和密码重置验收，记住我不接受客户端 TTL。
- v2.8：2026-08-26 明确新增租户“登录与账号”配置页，注册、忘记密码、记住我和登录方式由租户策略统一控制。
- v2.9：2026-08-26 方案收敛为单一租户登录策略：`tenant_login_policy` 统一负责登录能力和账号生命周期；删除 `sys_application_login_policy` 及其应用详情页和运行时查询链路。主题色暂不入策略表，后续以独立页面模板/品牌配置扩展。
- v1.0：初版（设计稿 + 图表 + 落地计划）。
- v1.1：修正 realm 误用，本系统无 realm 概念。
- v1.2：表名规范化为 `sys_tenant_config` / `tenant_email_config` 并补字段注释；`sys_application_scope` 改为直接移除。
- v1.3：取消 `sys_tenant_config`——授权配置由 Nacos 管理，issuer 为部署级单值且 spark-iam 无按租户解析能力，入库无必要。
- v1.4：客户端 scope 上限从字符串字段拆为独立关联表 `sys_application_client_scope`（引用全局目录 `sys_oauth_scope`）。
- v1.5：`sys_oauth_scope` 去掉 `tenant_id`（全局目录不按租户分区），唯一键改为 `(scope_code)`。
- v1.6：标记 `sys_application_client.scopes` 字段可移除，稳定期 DROP COLUMN。
- v1.7：租户相关表前缀统一为 `tenant_`，与 `tenant_info` / `tenant_user` 对齐。
- v1.8：`sys_application_mfa` 旧布尔列直接 DROP；新增前端组件复用 `@sparkzxl/ui-components` 约束。
- v1.9：一致性修订（D1 路径、风险表与 v1.8 对齐、P3-T1 事件机制待评审、P1-T4 去重）。
- v2.0：生成按阶段编号的 SQL 脚本，分 `scripts/sql/mysql/` 与 `scripts/sql/kingbase/`；新增 SQL 执行顺序与冲突评估（C1-C5，无阻断）。
- v2.1：纳入架构评审整改——P0 决策门禁、跨仓库兼容矩阵、`sys_application_scope_user` 收紧为授权准入名单、per-app 表收敛为 `sys_application_token_policy`、旧 scope/scopes DROP 延后。
- v2.2：恢复租户级窄策略 `tenant_sso_policy`；issuer、密钥、storage、PKCE/client-auth 白名单仍为 Nacos 部署基线。
- v2.3：`sys_oauth_scope.claims_mapping` 替换为独立表 `sys_scope_claim_mapper`；新增 spark-iam `ClaimSourceResolver` 兼容 SPI（默认丢弃 custom claims，向后兼容）。
- v2.4：声明映射 SPI 重构为两层——`ClaimMapperConfigProvider`（配置层）+ `ProtocolClaimMapperRegistry`（执行层），spark-iam 经 SPI 解耦不直接依赖 apollo 表。
- v2.5：SQL 收敛为 `spark-iam-migration` 单版本，按 `ddl`、`dml`、`cleanup`、`clean-data` 与数据库类型分类管理。

> 配套设计稿（同目录）：[应用能力管理与授权服务器扩展方案.md](../architecture/application-capability-management/应用能力管理与授权服务器扩展方案.md)、[租户Realm配置对照与MFA策略设计.md](../architecture/application-capability-management/租户Realm配置对照与MFA策略设计.md)。
> 后续品牌扩展设计：[租户认证页品牌与样式定制设计.md](../architecture/application-capability-management/租户认证页品牌与样式定制设计.md)。该设计不改变 P5 当前认证策略和发布门禁；企业模板包与外部企业认证页仅作长期预留，本次不交付。
> 配套图表（同目录 `diagrams/`，可编辑 `.drawio` + `.svg`）：[图1-应用能力管理整体架构](../diagrams/process/application-management/application-capability-overview/图1-应用能力管理整体架构.svg)、[OAuth Scope 三层模型](../diagrams/process/oauth/oauth-scope-three-tier/oauth-scope-three-tier-model.svg)、[声明映射器两层 SPI 骨架](../diagrams/process/oauth/claim-mapper-spi/protocol-claim-mapper-two-layer-spi.svg)、[应用详情页布局](../diagrams/process/application-management/application-detail-page/frontend-application-detail-layout.svg)、[RegisteredClient 能力扩展](../diagrams/process/application-management/registered-client-capability/registered-client-capability-expansion.svg)、[MFA 策略与 Scope/ACR 模型](../diagrams/process/authn-mfa/mfa-scope-acr-model/mfa-strategy-and-scope-acr-model.svg)。

---

## 当前状态快照（2026-08-26）

| 口径 | 状态 | 证据与剩余项 |
| --- | --- | --- |
| P1-P5 任务 | 代码完成 | 任务总览 16 项均为“已完成”；P5 完成租户认证页面、策略、BFF/普通 OIDC Client 一次性切换和 ApplicationLoginPolicy 删除。 |
| 数据库 | 04-07 已执行；P5 脚本已准备、未宣称执行 | 0012 用户名/MFA 租户唯一索引脚本已准备；0013/0014 为已执行旧版 0001/0002 的目标库补建并直接初始化 `tenant_login_policy`，不迁移旧应用策略；旧应用登录策略表已在存量库删除，最终态不创建且 cleanup 不再处理。目标库执行、预检、备份恢复和验证仍属发布门禁。 |
| 测试与回归 | 本地验证通过 | authorization-server 760 tests（0 failures / 0 errors / 1 skipped）；BFF 79 tests；SparkIAM 25 模块 BUILD SUCCESS；前端 type-check 与 production build 通过。目标环境端到端回归仍待执行。 |
| 发布收尾 | 未完成 | 生产配置与发布顺序、容量基线、备份恢复演练、目标库迁移验证、端到端授权回归、灰度稳定一个发布周期和 08 cleanup 均待完成。 |

---

## 〇、核心决策与约束

| # | 决策 | 说明 |
|---|---|---|
| D1 | 交付物位置 | 设计稿、图表和实施方案统一位于 `apollo-user-center/docs/architecture/application-capability-management/`；图表同时保留可编辑 `.drawio` 源文件与 `.svg` 预览，并从 `docs/implementation-plans/README.md` 索引指向此处 |
| D2 | `sys_application_scope` 延后移除 | P1 停止代码/接口使用并保留旧表；稳定期清理脚本才 DROP。客户端 scope 上限改落独立关联表 `sys_application_client_scope`（引用全局目录 `sys_oauth_scope`），不再塞字符串字段 |
| D3 | 应用详情页独立化 | `a-modal(80%)` → 独立路由 `/application/application-management/:appId/detail` |
| D4 | 系统 Scope 全局锁定 | OIDC 标准 scope 写入 `sys_oauth_scope` 全局目录，`is_system_locked=1`，前端禁改 |
| D5 | **租户概念：本系统无 realm，只有租户** | spark-iam 全代码 0 处 realm 引用，`keycloak/` 仅为参考源码。Keycloak 的 Realm 在本系统对应**租户 `tenant_info`**，仅作**概念对照**，不落地任何 realm 实体。授权服务器基础设施配置（issuer/密钥/storage/PKCE 白名单）保持由 Nacos 管理，不入库；其中启动期绑定项变更通过受控重启生效，不能仅凭 `refresh-enabled` 宣称热刷新 |
| D6 | MFA 是 claim 不是 scope | MFA 能力由 `amr/acr/auth_time` claim 表达；scope/`acr_values` 只是触发器 |
| D7 | 固化分层 | 系统级锁定（枚举/标准 scope）→ **部署级 Nacos 基线**（issuer/密钥、SSO 默认值与硬上限；启动期绑定项经重启生效）→ **租户级认证策略**（`tenant_sso_policy`、`tenant_login_policy`）→ 客户端级业务策略（scope 上限、Token TTL、OIDC `max_age`/重新认证、MFA、授权记录管理；登录方式只能收窄租户允许集合）→ 后续独立页面模板/品牌配置（不与认证策略耦合） |

> **关于 D5/D7 的演进（v1.1→v2.2）**：v1.3 取消混合多安全边界的宽表 `sys_tenant_config`，v2.2 仅恢复职责单一的窄策略 `tenant_sso_policy`；issuer、密钥、storage、PKCE/client-auth 白名单仍是 Nacos 部署基线。`refresh-enabled` 仅刷新 Spring Environment、启动期 Bean 不自动重建，相关变更经 P0 验证后受控重启发布。

---

## 一、现状与代码着陆点（已校验）

> 以下路径均已在本仓库中确认存在，是任务的精确改动锚点。

### 1.0 运行时底座与"有无 realm"

- **运行时授权服务器 = spark-iam**：`ApolloRegisteredClientRepository` 实现的是 `com.github.sparkzxl.iam.server.client.RegisteredClientRepository`。
- **spark-iam 无 realm 概念**：全代码 `realm` 引用数为 **0**；配置均来自 `bootstrap-local.yml` 的 `spark-iam.*` 段。
- **`keycloak/` 目录**：仅为**参考源码**（5.7 万处 realm 引用），运行时不依赖。本文"借鉴 Keycloak"指能力对照，不代表引入 Keycloak。
- **本系统域概念 = 租户**：`tenant_info`（`@TableName("tenant_info")`，tenant_id/name/access_url/status/expiration_date_time）+ `TenantId` 值对象，默认租户 `master`。

### 1.1 运行时链路（authorization-server）

```
ApolloRegisteredClientRepository.findByClientId()
    └─ RegisteredClientSnapshotQuery.findByApplicationId()
          └─ LegacyRegisteredClientSnapshotQueryAdapter   ← @Deprecated，本方案 P2 移除
                └─ ApplicationRepository / ApplicationClientRepository（读 sys_application / sys_application_client）
                     └─ sys_application.app_secret → SHA-256 → "{sha256}..." verifier
```

| 锚点文件 | 相对路径（authorization-server/src/main/java/org/apollo/oauth） | 现状 |
|---|---|---|
| 运行时仓库 | authorization/protocol/infrastructure/repository/ApolloRegisteredClientRepository.java | `baseBuilder()` 已映射 redirect/scopes/grant/TTL/PKCE，**未映射** idTokenSigningAlg / subjectType / jwks / acr / maxAge |
| 快照查询 | administration/application/infrastructure/adapter/LegacyRegisteredClientSnapshotQueryAdapter.java | `@Deprecated`，把明文 secret 现算 SHA-256 |
| MFA 策略 | authentication/infrastructure/security/ApolloApplicationMfaAssurancePolicy.java | `validateSingleFactor()` 多通道同开直接抛错 |
| 配置文件 | apollo-user-center/authorization-server/src/main/resources/bootstrap-local.yml | issuer/storage-mode/key-mode/mfa/TTL/SSO/pkce 全部写死 |

### 1.2 应用能力表（entity 层，原有 8 张；P1 停用 `sys_application_scope`，稳定期物理清理后剩 7 张）

包路径：administration/application/infrastructure/entity/

| 实体 | 表 | 关键字段 |
|---|---|---|
| Application | sys_application | app_id、app_secret、app_name、app_type、status |
| ApplicationClient | sys_application_client | protocol、grant_types、response_types、~~scopes~~（P1-T2 拆为 sys_application_client_scope 关联表，本字段标记可移除）、enable_pkce、code_challenge_method、4 个 TTL、auto_approve、is_restrict_login |
| ~~ApplicationEndpoint~~ | ~~sys_application_endpoint~~ | 2026-09-20 退役：端点改为由 `ApplicationProvisioningPolicy` 派生展示，表已由 0038 删除（见 [实施计划](016-passkey-rp-config-and-trusted-domain-plan.md) §8.4） |
| TenantLoginPolicy | tenant_login_policy | tenant_id 唯一；统一负责登录方式、注册、密码重置和记住我 |
| ApplicationMfa | sys_application_mfa | scene × {sms_status/email_status/totp_status} |
| ApplicationResource | sys_application_resource | authority_id、authority_type |
| ApplicationScope | sys_application_scope | **本方案移除/重组** |
| ApplicationScopeUser | sys_application_scope_user | user_id、username |

### 1.3 控制器层（接口现状）

包路径：administration/application/interfaces/，基址 `/admin/application`。P5 后保留：ApplicationController、ApplicationClientController、ApplicationEndpointController、ApplicationMfaController、ApplicationResourceController、ApplicationScopeController、ApplicationScopeUserController、ApplicationCacheController；ApplicationLoginPolicyController 已删除。

### 1.4 租户锚点

| 锚点 | 路径 |
|---|---|
| 实体 | administration/organization/infrastructure/entity/TenantInfo.java（`@TableName("tenant_info")`） |
| 控制器 | administration/organization/interfaces/TenantInfoController.java |

> 现有租户表只有 `tenant_info`（商务身份）与 `tenant_user`。P4 已有职责单一的 `tenant_sso_policy`；P5 新增职责单一的 `tenant_login_policy`，统一承载登录方式、注册、忘记密码和记住我等账号生命周期能力。`sys_application_login_policy` 在切换后删除。主题色/页面模板不进入认证策略表，后续独立扩展。授权服务器基础设施配置（issuer/密钥/storage 等）继续由 Nacos 管理，不恢复宽泛授权服务器配置表。

### 1.5 当前 SSO 实现约束（spark-iam）

- `IamSsoAutoConfiguration` 当前只创建一个由 Nacos 配置绑定的单例 `SsoSessionPolicy`，`DefaultSsoSessionService` 对所有会话使用同一策略；P4 前不具备按租户解析能力。
- `IdentityPrincipal` 已包含 `tenantId`，可作为策略解析主键；`SsoSession` 已保存身份与过期时间，但尚无策略解析器/策略快照契约。
- Redis key 当前为 `spark-iam:sso-session:{sessionId}`；同一授权服务器 host 只有一个 `__Host-spark-iam-sso` Cookie。因此首期同一浏览器、同一授权服务器 host 只保证一个活动租户 SSO，会话跨租户不得复用。

### 1.5 前端（spark-user-web）

| 锚点 | 路径 | 现状 |
|---|---|---|
| 路由模块 | src/router/modules/application-management.ts | 仅一个子路由 application-management |
| 列表+详情 | src/views/application-management/application-list/index.vue | 内嵌 a-modal 详情 |
| 详情 Modal | …/application-list/module/ApplicationDetail.vue | a-modal + a-tabs 6 个 Tab |
| Tab 组件 | …/module/Application{Config,ClientConfig,OiDcClientConfig,ScopeConfig,ScopeUserConfig,MfaConfig,Resource}.vue | 各自独立保存，无统一路由 |

---

## 二、阶段总览与依赖

| 阶段 | 主题 | 核心交付 | 周期估 |
|---|---|---|---|
| **P0** | 架构与迁移门禁 | ADR、spark-iam 兼容契约、迁移演练、发布/回滚手册 | 1 周 |
| **P1** | 前端独立化 + Scope 三层 + 授权准入名单重组 | 独立详情页路由；sys_oauth_scope 目录；sys_application_client_scope 关联表；旧 scope 代码停用、授权准入名单由 sys_application_scope_user 承载 | 2-3 周 |
| **P2** | 客户端密钥管理入库 + 声明映射 + 移除 LegacyAdapter | sys_application_client_secret 多密钥轮换；sys_scope_claim_mapper + ProtocolClaimMapper；直读新表 | 2 周 |
| **P3** | 事件审计 + 安全防御 + 邮件 SMTP | sys_auth_server_event；sys_client_auth_attempt 锁定；tenant_email_config | 2-3 周 |
| **P4** | 租户 SSO + per-app 令牌/授权 + MFA | `tenant_sso_policy`、`sys_application_token_policy`、授权记录 SPI、MFA 三维模型 | 2-3 周 |
| **P5** | 租户统一登录页与登录策略 | `/tenant/:tenant/auth/*` 前端路由、interaction 租户页面 URL resolver、`tenant_login_policy`、租户“登录与账号”配置页、BFF/普通 OIDC Client 入口一次性迁移、旧 `/oauth/*` 下线与跨租户校验 | 2-3 周 |

**阶段依赖**（关键路径）：

```
P0（ADR + 契约 + 演练）──────────> P1（Scope 目录 + 详情页骨架）──┬──> P2（密钥入库，详情页"密钥管理"Tab 填充）
                              └──> P3（事件 Tab、安全防御 Tab）
P0（租户 SSO resolver 契约）────> P4（tenant_sso_policy）
P2（RegisteredClient 字段扩展）─> P4（client_policy 高级 OIDC 字段消费）
P3（tenant_email_config）──────> P4（Email MFA 真正可用）
P4 内部：令牌策略与授权记录管理 ─> MFA 策略升级
```

P0 是唯一硬前置；P1、P2、P3 在"详情页骨架完成后"可部分并行；P4 依赖前三个阶段产出的表与字段。

---

## 2.5、任务跟踪总览

| 任务 | 优先级 | 状态 | 依赖 |
|---|---|---|---|
| P1-T1　建立全局 Scope 目录（sys_oauth_scope + sys_scope_claim_mapper） | 🔴 P0 阻塞 | ✅ 已完成 | 无 |
| P1-T2　应用 Scope 上限独立成关联表 | 🟠 P1 高 | ✅ 已完成 | P1-T1 |
| P1-T3　停用 sys_application_scope，授权准入名单重组 | 🟠 P1 高 | ✅ 已完成 | P1-T2 |
| P1-T4　前端应用详情页：Modal → 独立路由 | 🟡 P2 中 | ✅ 已完成 | P1-T1（骨架） |
| P2-T1　客户端密钥多密钥轮换 | 🟠 P1 高 | ✅ 已完成 | P1-T4（Tab 骨架） |
| P2-T2　移除 LegacyAdapter，Snapshot 直读新表 | 🟡 P2 中 | ✅ 已完成 | P2-T1 |
| P2-T3　RegisteredClient 高级字段映射 | 🟡 P2 中 | ✅ 已完成 | P2-T1 |
| P2-T4　声明映射 ProtocolClaimMapper 两层 SPI | 🟠 P1 高 | ✅ 已完成 | P1-T1 + P0 ADR-007 |
| P3-T1　授权服务器事件审计 | 🟡 P2 中 | ✅ 已完成 | P0 ADR-003 |
| P3-T2　客户端认证失败锁定 | 🟡 P2 中 | ✅ 已完成 | P1-T4（Tab 骨架） |
| P3-T3　租户邮件 SMTP 配置 | 🟡 P2 中 | ✅ 已完成 | 无 |
| P4-T2　租户级 SSO 策略 | 🟠 P1 高 | ✅ 已完成 | P0 ADR-004 + P1-T4 |
| P4-T3　per-app 令牌策略 + 授权记录管理 | 🟡 P2 中 | ✅ 已完成 | P2-T3 |
| P4-T4　MFA 策略升级为三维模型 | 🟡 P2 中 | ✅ 已完成 | P3-T3 |
| P5-T1　租户统一登录页地址与前端路由 | 🟠 P1 高 | ✅ 已完成 | P0 ADR-004 + P4-T2 |
| P5-T2　租户登录策略与“登录与账号”配置页 | 🟠 P1 高 | ✅ 已完成 | P3-T3 + P4-T2 |

> **优先级定义**：🔴 P0 = 阻塞关键路径，后续任务的前置；🟠 P1 = 高，核心交付价值；🟡 P2 = 中，可与其他任务并行；🟢 P3 = 可延后。
> **状态标记**：⬜ 未开始 → 🔄 进行中 → ✅ 已完成。每完成一个任务，在下方对应章节填写"完成检查点"并在本表更新状态。

---

## 三、P1：前端独立化 + Scope 三层 + 授权准入名单重组

### P1-T1　🔴 P0　建立全局 Scope 目录（sys_oauth_scope）

- **目标**：把 OIDC 标准 scope + 自定义业务 scope 收口为全局目录；标准 scope 和平台锁定 scope 不可改，自定义 scope 仅允许平台管理员治理。
- **DDL（新建）**：

```sql
CREATE TABLE sys_oauth_scope (
  id               BIGINT       NOT NULL PRIMARY KEY COMMENT '主键ID',
  scope_code       VARCHAR(128) NOT NULL COMMENT 'scope编码，如 openid / profile / 业务 scope',
  scope_name       VARCHAR(128) NOT NULL COMMENT 'scope展示名',
  scope_type       VARCHAR(16)  NOT NULL COMMENT '类型 STANDARD(OIDC标准) / CUSTOM(业务自定义)',
 description      VARCHAR(255) COMMENT '描述说明',
 min_acr          VARCHAR(64)  COMMENT '高敏 scope 触发 step-up 的最低 ACR（可空）',
  is_system_locked TINYINT      NOT NULL DEFAULT 0 COMMENT '是否系统锁定 0否/1是（OIDC标准 scope 锁定，禁止删改）',
  consent_required TINYINT      NOT NULL DEFAULT 0 COMMENT '是否需要用户确认授权 0否/1是',
  status           TINYINT      NOT NULL DEFAULT 1 COMMENT '状态 0禁用/1启用',
  created_at       DATETIME     COMMENT '创建时间',
  created_by       BIGINT       COMMENT '创建人',
  updated_at       DATETIME     COMMENT '更新时间',
  updated_by       BIGINT       COMMENT '更新人',
  UNIQUE KEY uk_scope (scope_code)
) COMMENT='全局 Scope 目录（平台级，无 tenant_id：OIDC 标准 scope 对所有租户通用，业务 scope 由平台统一定义；应用客户端通过 sys_application_client_scope 引用）';
```

- **配套声明映射器表**（替代旧 `claims_mapping` 逗号字符串）：

```sql
CREATE TABLE sys_scope_claim_mapper (
  id               BIGINT       NOT NULL PRIMARY KEY COMMENT '主键ID',
  scope_code       VARCHAR(128) NOT NULL COMMENT 'scope编码，引用 sys_oauth_scope.scope_code',
  claim_name       VARCHAR(128) NOT NULL COMMENT '声明名称，如 mfa_enabled / userType',
  source_type      VARCHAR(32)  NOT NULL COMMENT '来源类型 USER_ATTRIBUTE/USER_PROPERTY/STATIC',
  source_expr      VARCHAR(255) COMMENT '来源表达式：属性键/属性名/静态字面值',
  token_targets    VARCHAR(128) NOT NULL DEFAULT 'USERINFO' COMMENT '目标令牌位置，逗号分隔',
  consent_required TINYINT      NOT NULL DEFAULT 0 COMMENT '是否需要确认授权',
  is_system_locked TINYINT      NOT NULL DEFAULT 0 COMMENT '平台内置映射不可改',
  sort_order       INT          NOT NULL DEFAULT 0 COMMENT '声明输出排序',
  enabled          TINYINT      NOT NULL DEFAULT 1 COMMENT '是否启用',
  created_at DATETIME, created_by BIGINT, updated_at DATETIME, updated_by BIGINT,
  UNIQUE KEY uk_scope_claim (scope_code, claim_name),
  KEY idx_scope_enabled (scope_code, enabled)
) COMMENT='Scope 扩展声明映射器';
```

- **种子数据**（`is_system_locked=1`）：OIDC 标准 scope（`STANDARD`）为 openid、profile、email、phone、address、offline_access；`mfa`（`CUSTOM`）仅作为旧客户端的 MFA 触发器，无扩展声明；`mfa_status`（`CUSTOM`）通过 `sys_scope_claim_mapper` 承载 `mfa_enabled`、`mfa_factors` 两行映射（`source_type=USER_ATTRIBUTE`，`consent_required=1`）。`amr/acr/auth_time` 是认证上下文 claim，由授权服务器在满足协议条件时签发，不归入 profile 的静态 mapping。标准 OIDC claims（name、email 等）由 `UserInfoService.applyScopeFilter` 按 scope 硬过滤，不在 mapper 表中重复声明。
- **为什么无 tenant_id**：OIDC 标准 scope 对所有租户是同一套，没有按租户复制的理由；业务 scope 也由平台统一收口，避免各租户各自定义导致碎片。一张全局目录 + 客户端关联表（`sys_application_client_scope` 带 tenant_id）即可表达"谁用了哪些 scope"。
- **后端落地**：新增 entity OauthScope + mapper + repository + OauthScopeController（只读列表/分页 + **平台级** CRUD，is_system_locked=1 拒绝写）；seed **只允许由版本化 SQL 迁移执行**，不使用多实例下会竞争的 `@PostConstruct`。平台级 CRUD 必须单独校验平台管理员权限，租户管理员只能查询本租户已关联的 scope。
- **验收**：6 条标准 scope seed 存在且不可删除；`sys_scope_claim_mapper` 存在 2 条 mfa_status 映射 seed；接口 `GET /admin/application/oauth-scope/page` 返回目录；`openid→sub`、`profile→OIDC profile 标准 claims`（由 `applyScopeFilter` 硬过滤）、`mfa_status→mfa_enabled,mfa_factors`（由 mapper 表声明）；直接请求 profile 不额外暴露 MFA 绑定状态。
- **依赖**：无（最先动）。


> **完成检查点**
> - **状态**：✅ 已完成
> - **验收结果**：目录和声明映射器的系统锁定写保护、CUSTOM 类型校验已实现；平台管理员权限模型与租户管理员只读查询接口已落地——`OauthScopeServiceImpl` 写操作（save/update/delete）通过空租户上下文判定平台管理员并拒绝租户管理员，读操作（page/list/getById）对租户管理员按 `sys_application_client_scope` 关联的 scope 集合过滤，平台管理员看全量目录；`ApplicationClientScopeRepository.listDistinctScopeCodesByTenantId` 提供租户已关联 scope 解析。4 项定向测试覆盖锁定写保护、租户写拒绝、租户只读过滤、平台全量。SQL seed 尚未在目标数据库演练。

### P1-T2　🟠 P1　应用 Scope 上限独立成关联表（sys_application_client_scope）

- **目标**：把"客户端可请求的 scope 边界"从 `sys_application_client.scopes` 空格分隔字符串，拆为独立关联表 `sys_application_client_scope`（client × scope 多对多），引用 `sys_oauth_scope` 全局目录。运行时 `RegisteredClient.scopes = sys_oauth_scope 目录 ∩ sys_application_client_scope（客户端上限）∩ 客户端申请`。
- **为什么拆表（不止是"scope 越来越多"）**：P1-T1 建了带身份的全局 scope 目录（有主键/状态），但客户端仍把 scope code 复制成一串文本，形成完整性缺口。拆成关联表后：(1) 保存和运行时查询统一校验目录存在、启用且可供该租户使用，避免孤儿 code；(2) "哪些客户端用了 scope X" 走索引反查，目录退役能查清受影响面；(3) 解锁"每关联单独 consent / auto_approve"的 OIDC 真实语义。由于现有业务表使用软删除且跨 MySQL/Kingbase，不在本次引入物理外键；完整性由事务内校验、唯一索引和迁移预检保证。
- **DDL（新建）**：

```sql
CREATE TABLE sys_application_client_scope (
  id           BIGINT       NOT NULL PRIMARY KEY COMMENT '主键ID',
  tenant_id    VARCHAR(64)  NOT NULL COMMENT '租户ID',
  app_id       VARCHAR(64)  NOT NULL COMMENT '应用ID',
  scope_code   VARCHAR(128) NOT NULL COMMENT 'scope编码，引用 sys_oauth_scope.scope_code',
  auto_approve TINYINT      NOT NULL DEFAULT 0 COMMENT '该关联是否自动批准（1=免确认授权页，留口不强用）',
  created_at   DATETIME     COMMENT '创建时间',
  created_by   BIGINT       COMMENT '创建人',
  UNIQUE KEY uk_client_scope (app_id, scope_code),
  KEY idx_tenant_scope (tenant_id, scope_code)
) COMMENT='应用客户端 scope 上限关联表（与 sys_oauth_scope 一对多，表达该客户端可请求的 scope 边界）';
```

- **后端落地**：新增 entity ApplicationClientScope + mapper + repository；ApplicationClientController 保存接口改为维护关联表（增删关联记录）；保存时校验 scope_code 存在于 `sys_oauth_scope`、状态为启用且调用方有权绑定。Snapshot 拼装层从"读字符串 split"改为"join 关联表得 scope 列表"（与 P2-T2 Snapshot 直读新表一起改），并且运行时排除已停用 scope。全局 `consent_required=1` 优先于关联记录的 `auto_approve=1`；`offline_access` 一律要求显式 consent。
- **涉及文件**：新增 ApplicationClientScope.java/mapper/repository；改 ApplicationClientController.java；前端 ApplicationClientConfig.vue、ApplicationOiDcClientConfig.vue 的 scope 输入改为关联表多选（增删关联）。
- **验收**：创建 client 时 scope 只能从目录勾选并落关联表；勾了目录里不存在/停用的 scope 被拒绝；停用某 scope 后引用它的关联可被检出且不再进入运行时 `RegisteredClient.scopes`；全局 consent、关联 auto-approve 和 offline_access 的优先级有契约测试。
- **依赖**：P1-T1。


> **完成检查点**
> - **状态**：✅ 已完成
> - **验收结果**：客户端保存/更新已校验启用目录并在关联表与旧字符串字段之间双写；跨租户写入被拒绝。运行时 Snapshot 已改读关联表——`listByAppIdForProtocol` 通过 INNER JOIN `sys_oauth_scope` WHERE `status=1` 在查询层排除已停用 scope，Database Snapshot 的 `scopes()` 消费该结果，停用 scope 不再进入 `RegisteredClient.scopes`。consent 优先级已落地：`ApolloScopeConsentPolicy` 实现 spark-iam `ScopeConsentPolicy` SPI（通过 `ObjectProvider` 自动发现），实现三层优先级——全局 `consent_required=1` 优先于 per-association `auto_approve=1`；`offline_access` 一律强制 consent；per-association `auto_approve=1` 才免确认。`OauthScopeRepository.listConsentRequiredScopeCodes` 提供全局 consent_required 解析，DB 故障时仅保留 offline_access 兜底。前端多选已就绪（`oauthScopeList` 目录多选 + `scopeList` 关联表回显）。7 项定向契约测试覆盖 auto_approve 接受、consent_required 覆盖、offline_access 强制、无关联拒绝、空请求、双路 DB 故障兜底。
> - **总结**：含 SQL seed 尚未在目标数据库演练；Legacy Snapshot 仍读旧字符串字段，待 P2-T2 切换默认后完全统一。

### P1-T3　🟠 P1　停用 sys_application_scope，授权准入名单由 sys_application_scope_user 承载

- **背景**：`sys_application_scope` 既不是真正的 OAuth scope，也不参与授权运行时；`sys_application_scope_user` 的本质是**授权准入名单**：当应用开启限制登录时，仅名单内用户可进入该应用的授权/认证流程。两者与 OAuth scope 彻底解耦。
- **目标**：删除 `sys_application_scope` 的代码、接口和前端入口；`sys_application_scope_user` 改名为"应用授权准入名单"，修正其运行时判断必须按租户、应用和用户三元组精确匹配。
- **DDL**：P1 不 DROP `sys_application_scope`；先预检并处理 `sys_application_scope_user` 三元组空键/重复数据，再将 tenant_id、app_id、user_id 收紧为 NOT NULL 并新增唯一索引；稳定期清理脚本才删除旧表。保留 username/name 作为展示快照，运行时以 user_id 为准。
- **涉及文件（删除）**：`ApplicationScope.java`、对应 mapper、`ApplicationScopeController.java` 及其 service/DTO/VO；前端 `ApplicationScopeConfig.vue` 移除。
- **涉及文件（保留重命名）**：`ApplicationScopeUserController.java`（文案/接口语义统一为"授权准入名单"）；`ApplicationScopeUserService.checkUserRestrictLogin()` 的查询条件补齐 tenant_id + app_id + user_id（username 仅用于定位用户）；前端 `ApplicationScopeUserConfig.vue` 合并进新详情页"资源与访问"分区。
- **运行时判定顺序**：先按可信 `app_id` 读取应用及其 `tenant_id`，再在该租户内把登录标识解析为唯一 `user_id`；仅当 `is_restrict_login=1` 时查询 `(tenant_id, app_id, user_id)` 是否存在。名单判断不得直接按 username/name 查询，也不得向未认证调用方泄露“用户不存在”与“未在名单”的差异。
- **验收**：受限应用 A 的名单用户不能因属于应用 B 名单而通过 A；同名用户/跨租户不能互相放行；重复写入被唯一约束拒绝；`rg "sys_application_scope"` 仅命中迁移兼容或 `sys_application_scope_user`；OAuth scope 变化不影响准入判断。
- **依赖**：P1-T1。


> **完成检查点**
> - **状态**：✅ 已完成
> - **验收结果**：受限登录按可信应用的 tenant_id、app_id、user_id 三元组精确判断；名单写入使用应用租户的用户快照。
> - **总结**：旧 `sys_application_scope` 的后端代码、接口和前端入口已移除；租户物理删除同步清理客户端 Scope 关联与授权准入名单。04 脚本的约束迁移已在目标数据库执行；旧表物理 DROP 归入 08 稳定期清理。

### P1-T4　🟡 P2　前端应用详情页：Modal → 独立路由

- **目标**：`a-modal` 大弹窗 → 独立路由 `/application/application-management/:appId/detail`，可分享 URL、前进/后退、Tab 懒加载。
- **前端落地**：新增路由子项（application-management.ts）：

```ts
{
  path: 'application-management/:appId/detail',
  name: 'ApplicationDetail',
  component: () => import('@/views/application-management/application-detail/index.vue'),
  meta: { locale: '应用详情', requiresAuth: true, hideInMenu: true, roles: ['admin'] },
}
```

  新建页面骨架 `src/views/application-management/application-detail/index.vue`，顶部应用概览卡 + `a-tabs` 懒加载（8 分区：概览 / OAuth 客户端 / Scope 权限 / 密钥管理 / 安全策略 / 令牌与授权 / 资源与访问 / 事件审计）。列表页 `index.vue` 的"详情"操作改为 `router.push`；各原 `module/*.vue` 迁入 `application-detail/components/`，复用其 `validateAndSubmit`。租户 SSO 不放在应用详情页，进入租户设置独立管理。
  **前端组件复用约束**：涉及分页/表格/弹窗/表单的界面，优先复用 `@sparkzxl/ui-components`（源码 `sparkzxl-component-library/packages/ui-components/src`）——分页表格用 `PTable`、弹窗表单用 `EditModal`/`EditForm`、查询表单用 `QueryForm`、实体选择用 `EntityPicker`、状态标签用 `StatusTag`；这些组件已全局注册，与现有应用列表页风格一致。仅当组件库不支持需求时，才在该视图下单独定义原生组件，避免散落。
- **验收**：点击详情跳新路由；URL 可直接访问；刷新不丢 Tab 状态；8 个分区 Tab 存在（P2-P4 填充）；移动端/桌面端布局不溢出、不遮挡；分页表格复用 PTable 而非手写。
- **依赖**：无（可与 P1-T1 并行）。


> **完成检查点**
> - **状态**：✅ 已完成
> - **验收结果**：列表详情操作跳转 `/application/application-management/:appId/detail`；活跃 Tab 写入 URL query，刷新和前进/后退可恢复；8 个能力分区已就绪，现有配置和资源组件按 Tab 懒加载。
> - **总结**：已删除旧 `ApplicationDetail.vue` Modal 与 `ApplicationScopeConfig.vue` 入口；客户端 Scope 选项改读全局目录并提交 `scopeCodeList`。密钥、安全策略、令牌授权和事件审计的具体能力分别留待 P2-P4 填充。

**P1 里程碑**：sys_oauth_scope 目录上线 + 独立详情页骨架可访问 + scope 上限改勾选 + 授权准入名单按应用/租户精确生效；旧 scope 表仅停止使用，尚未物理删除。

---

## 四、P2：密钥管理入库 + 声明映射 + 移除 LegacyAdapter

### P2-T1　🟠 P1　客户端密钥多密钥轮换（sys_application_client_secret）

- **目标**：替代单一 `sys_application.app_secret`，支持 active+retiring 双密钥、过期、历史、轮换。
- **DDL（新建）**：

```sql
CREATE TABLE sys_application_client_secret (
  id          BIGINT       NOT NULL PRIMARY KEY,
  tenant_id   VARCHAR(64)  NOT NULL,
  app_id      VARCHAR(64)  NOT NULL,
  secret_hash VARCHAR(255) NOT NULL,   -- "{sha256}..." 或 PBKDF2，永不存明文
  secret_hint VARCHAR(16),              -- 明文末 4 位，便于人工识别
  status      VARCHAR(16)  NOT NULL,    -- ACTIVE / RETIRING（双密钥过渡）/ REVOKED
  issued_at   DATETIME     NOT NULL,
  expires_at  DATETIME,                 -- 到期自动转 REVOKED
  created_by BIGINT, created_at DATETIME, updated_by BIGINT, updated_at DATETIME,
  KEY idx_app (app_id), KEY idx_tenant (tenant_id)
);
```

- **后端落地**：entity ApplicationClientSecret + mapper + repository + ApplicationClientSecretController（生成/轮换/吊销/列表，生成时返回明文仅一次）。密钥只可由应用管理员创建或吊销，列表不返回 hash/明文；`expires_at` 必须在认证查询中实时过滤，不能依赖异步任务才变更状态。
- **spark-iam 契约前置**：当前 `RegisteredClient` 只有单个 `clientSecretHash`，P0 必须在 spark-iam 提供向后兼容的多 verifier 契约（例如 `clientSecretHashes` 或 `ClientSecretVerifier` 扩展点），并由 authorization-server 适配。没有该已发布依赖版本，不得切换到双密钥运行时路径。
- **Snapshot 改造**：LegacyAdapter 的 `credentialVerifier()` "现算 SHA-256" 迁移到"查 sys_application_client_secret 中 status∈{ACTIVE,RETIRING} 且未过期的 hash 列表"，通过 P0 提供的 spark-iam 多 verifier 契约匹配。
- **验收**：生成密钥后明文仅展示一次；轮换时旧密钥 RETIRING、新密钥 ACTIVE，过渡期新旧都能登录；过期/吊销后立即失效；并发轮换和撤销不能出现两把 ACTIVE 密钥或短暂放行 REVOKED 密钥。
- **依赖**：P1-T4（详情页"密钥管理"Tab）。


> **完成检查点**
> - **状态**：✅ 已完成
> - **验收结果**：`spark-iam` 已提供向后兼容的 `RegisteredClient.clientSecretHashes()` 与多 hash 客户端认证，单 hash 调用保持原行为；Apollo 管理面已提供生成、轮换、吊销和安全元数据列表接口，生成值仅本次响应返回，持久化仅保存 `{sha256}` verifier。应用详情"密钥管理"Tab 已接入上述专用接口，不展示 hash，公共客户端不显示密钥操作。定向测试覆盖 hash 存储、轮换顺序、公共客户端拒绝、吊销和过期校验。
> - **总结**：Snapshot 默认已切换到 `DatabaseRegisteredClientSnapshotQueryAdapter` 直读，多密钥运行时已生效（`matchIfMissing=true`）；`LegacyRegisteredClientSnapshotQueryAdapter` 仅作灰度回退保留，物理删除归入 08 稳定期清理。05 脚本已在目标数据库执行。

### P2-T2　🟡 P2　移除 @Deprecated LegacyAdapter，Snapshot 直读新表

- **目标**：删除 `LegacyRegisteredClientSnapshotQueryAdapter`，由直读新表的 `RegisteredClientSnapshotQuery` 实现替代。
- **落地**：新建非 Legacy 的 `RegisteredClientSnapshotQuery` 实现（从 sys_application / sys_application_client / sys_application_client_scope / sys_application_client_secret 直读拼装）；删除 Legacy 类与测试 LegacyRegisteredClientSnapshotQueryAdapterTest；更新 StageOneContractBoundaryTest 等引用。`sys_application_client_policy` 由 P2-T3 在该 Snapshot 的扩展映射完成后再接入，避免 P2-T2 读取尚未定义的表。
- **验收**：`rg "LegacyRegisteredClientSnapshotQueryAdapter"` 返回空（除 git 历史）；ApolloRegisteredClientRepositoryTest 全绿；findByClientId 运行时行为不变。
- **依赖**：P2-T1。


> **完成检查点**
> - **状态**：✅ 已完成
> - **验收结果**：已实现 `DatabaseRegisteredClientSnapshotQueryAdapter`，从 `sys_application`、`sys_application_client`、`sys_application_client_scope` 和 `sys_application_client_secret` 直读拼装 Snapshot；ACTIVE/RETIRING 且未过期的全部 verifier 会传给 spark-iam。**默认已装配 Database（`matchIfMissing=true`）**，显式设置 `apollo.oauth.client-snapshot.source=legacy` 可回退到旧实现；互斥装配与协议查询租户拦截器绕过已有定向测试。
> - **总结**：04/05 脚本已在目标数据库执行，默认已切换到 Database 直读；`LegacyRegisteredClientSnapshotQueryAdapter` 类与测试仅作灰度回退保留，物理删除归入 08 稳定期清理。

### P2-T3　🟡 P2　RegisteredClient 高级字段映射（sys_application_client_policy）

- **目标**：把 spark-iam `RegisteredClient` 已支持但未映射的字段落库（签名算法 / subjectType / jwks / acr / maxAge）。
- **DDL（新建）**：

```sql
CREATE TABLE sys_application_client_policy (
  id                              BIGINT PRIMARY KEY,
  tenant_id                       VARCHAR(64) NOT NULL,
  app_id                          VARCHAR(64) NOT NULL,
  id_token_signed_response_alg    VARCHAR(16),  -- RS256/ES256…（默认从 Nacos 配置取）
  token_endpoint_auth_signing_alg VARCHAR(16),
  token_endpoint_auth_method      VARCHAR(32),  -- client_secret_jwt/private_key_jwt…
  subject_type                    VARCHAR(16),  -- PUBLIC/PAIRWISE
  sector_identifier_uri           VARCHAR(512),
  jwks_uri                        VARCHAR(1024),
  jwks                            TEXT,         -- private_key_jwt 的内联密钥集
  require_auth_time               TINYINT,
  default_max_age_seconds         INT,
  default_acr_values              VARCHAR(255),
  created_at DATETIME, created_by BIGINT, updated_at DATETIME, updated_by BIGINT,
  UNIQUE KEY uk_app (app_id)
);
```

- **后端落地**：entity + controller；`baseBuilder()` 增加映射（`RegisteredClient.builder().idTokenSignedResponseAlgorithm(...)` 等）。算法只能从服务器实际可用签名密钥的白名单选择；`jwks` 只接受客户端**公钥** JWK，拒绝 `d` 等私钥参数；`jwks_uri` 强制 HTTPS、DNS/IP SSRF 拦截、超时/大小限制与缓存。`sector_identifier_uri` 同样实施受控抓取。
- **验收**：设置 `id_token_signed_response_alg=ES256` 且服务器存在可用 EC 签名密钥时，签发 ID Token header.alg 为 ES256；不兼容算法被拒绝；jwks 非空时 private_key_jwt 可用；私钥 JWK、内网 jwks_uri 和无效 TLS 地址均被拒绝。
- **依赖**：P2-T2。


> **完成检查点**
> - **状态**：✅ 已完成
> - **验收结果**：已收敛生成的策略 CRUD 写入路径：策略从可信应用继承 tenant_id，更新不可更换 app_id，管理面校验公开 JWKS、HTTPS URI、算法、主体类型、max_age 与 ACR 格式；私钥 JWK 参数、本地/非 HTTPS URI 和不安全组合会在持久化前拒绝。`source=database` 时，策略会二次校验后映射到 SparkIAM 的 ID Token 算法、subject、inline JWKS、jwks_uri、auth_time、max_age 和 ACR 字段；SparkIAM 签名器会按 `id_token_signed_response_alg` 选择匹配的私钥，不存在匹配密钥时 fail-closed。SSRF 防护与 private_key_jwt 已闭合：管理面对 `jwks_uri`/`sector_identifier_uri` 做保存期 DNS 解析预检（`ReservedNetworkAddressGuard`，全部解析地址须为公网，否则拒绝，等价于 SparkIAM 运行时校验）；SparkIAM 新增 `SsrfGuardedHttpsFetch`（URI 形状 → 全地址 DNS 校验 → 连接已验证 IP 且 SNI/证书绑定原主机 → 超时/大小上限）+ `DefaultClientJwkSetSource`（inline jwks 优先，否则受控抓取 + 5min TTL 缓存，kid miss 时刷新）；`RegisteredClientSnapshot` 贯通 `jwks_uri`，数据库 Snapshot 不再因 `jwks_uri` fail-closed；`ApolloRegisteredClientRepository` 按 `token_endpoint_auth_method` 动态路由 `private_key_jwt`/`client_secret_post`。`private_key_jwt`（RFC 7523）Provider 已落地：claim 校验（iss=sub=client_id、aud 交集、exp>now、iat 必须、exp-iat≤maxLifetime、jti 必须）+ nimbus 验签（RSASSA/ECDSA）+ kid miss 刷新重试，Discovery 已发布该方法。
> - **总结**：含 `jwks_uri` 的数据库策略与 `private_key_jwt` 认证方式已贯通运行时，不再 fail-closed。目标库 07 脚本已执行；剩余发布门禁为端到端授权回归（依赖 P2-T2 切换默认值）以及 SparkIAM 新增组件随 starter 重新发布到本地/制品仓库后由 Apollo 消费。

### P2-T4　🟠 P1　声明映射（ProtocolClaimMapper 两层 SPI）落地

- **目标**：`sys_scope_claim_mapper` 表生效，spark-iam 新增两层声明映射 SPI（`ClaimMapperConfigProvider` 配置层 + `ProtocolClaimMapperRegistry` 执行层），按 scope + 令牌目标精确透出扩展 claim。`UserInfoService.filterCustomClaims` 从硬编码 `return emptyMap()` 改为委托 Registry。`amr/acr/auth_time` 由认证上下文和 OIDC 参数决定；自定义 `mfa_enabled/mfa_factors` 仅在请求 `mfa_status` 且完成 consent 时透出。
- **两层 SPI 架构**（借鉴 Keycloak Protocol Mapper 模型，适配 spark-iam 现有组件）：

  ```
  配置层（apollo）                           执行层（spark-iam）
  ─────────────────────                      ─────────────────────────────────
  sys_scope_claim_mapper ──→ ClaimMapperConfigProvider ──→ ProtocolClaimMapperRegistry
  (表)                       (SPI · apollo 实现)           (编排器 · spark-iam 内置)
                             返回 List<ClaimMapperEntry>       │
                                                              │ 按 scope ∩ tokenTarget ∩ consent 过滤
                                                              ↓
                                                         DefaultProtocolClaimMapper
                                                         (按 source_type 取值)
                                                              │
                                                              ↓
                                              注入三条令牌通道
  ```

- **SPI 契约（须在 P0 定稿）**：
  - **ClaimMapperConfigProvider**（spark-iam 定义，apollo 实现）：声明映射配置的提供 SPI，从 `sys_scope_claim_mapper` 表读取命中的 mapper 行，返回运行时配置列表。

    ```java
    // spark-iam iam-authorization-server · oidc.claims 包
    public interface ClaimMapperConfigProvider {
        /** 返回这些 scope 激活的所有 mapper 行（enabled=1） */
        List<ClaimMapperEntry> findByScopes(Set<String> scopes);
    }
    ```

  - **ClaimMapperEntry**（不可变值对象）：一行 mapper 配置的运行时表示。

    ```java
    public record ClaimMapperEntry(
        String scopeCode,
        String claimName,
        ClaimSourceType sourceType,     // USER_ATTRIBUTE / USER_PROPERTY / STATIC
        String sourceExpr,
        Set<TokenTarget> tokenTargets,   // USERINFO / ID_TOKEN / ACCESS_TOKEN / INTROSPECTION
        boolean consentRequired,
        int sortOrder
    ) {}
    ```

  - **ProtocolClaimMapperRegistry**（spark-iam 编排器）：持有 `ClaimMapperConfigProvider`，按 scope + tokenTarget + consent 过滤命中的 mapper 行，依次执行 `DefaultProtocolClaimMapper` 取值并合并返回。默认行为（ConfigProvider 未注册）返回 `emptyMap`，向后兼容。

    ```java
    public interface ProtocolClaimMapperRegistry {
        Map<String, Object> resolveClaims(ProtocolClaimContext context);
    }
    // context: identity, authorizedScopes, tokenTarget, consentGranted
    ```

  - **DefaultProtocolClaimMapper**（内置取值逻辑）：按 `source_type` 执行取值——USER_ATTRIBUTE 从 `identity.principal().attributes()` 读 `sourceExpr` 键、USER_PROPERTY 从 principal 标准属性（subject/username/email）取、STATIC 写 `sourceExpr` 字面值。
- **职责边界**：`UserInfoConverter` 负责"加载"（从数据源取完整用户数据），`ProtocolClaimMapperRegistry` 负责"按 scope + mapper 配置精确透出扩展 claim"。标准 OIDC claims（name/email/phone 等）**不经过** Registry——由 `UserInfoService.applyScopeFilter` 和 `IdTokenClaimsBuilder.addScopeClaims` 按 scope 硬过滤，代码已验证正确工作。Registry 只管 custom/扩展 claims。
- **三个令牌通道接入点**（基于源码确认）：
  - **UserInfo 端点**：`UserInfoService.filterCustomClaims` 从硬编码 `return emptyMap()` 改为 `registry.resolveClaims(ctx(USERINFO))`。
  - **ID Token**：`TokenIssuanceSupport.signIdTokenIfApplicable` 在 `IdTokenClaimsBuilder.build()` 返回 `IdTokenClaims` 后，将 `registry.resolveClaims(ctx(ID_TOKEN))` 结果追加进 `claims.claims()` map 再签名（该 map 在 `IdTokenClaimsBuilder` 中由 `Collections.unmodifiableMap` 包装，需改为可变后追加再重新包装，或在 Builder 层注入 Registry）。
  - **Access Token**：`TokenIssuanceSupport` 在构建 `claims` LinkedHashMap（`issueTokenPair` 第 115 行区域）时 `putAll` `registry.resolveClaims(ctx(ACCESS_TOKEN))`，再传给 `tokenIssuer.issue()`。
- **注册与向后兼容**：`ProtocolClaimMapperRegistry` 是 spark-iam 编排器，`DefaultProtocolClaimMapperRegistry`（内置，`return emptyMap()`）保证未接入方无感。`ClaimMapperConfigProvider` 是可选 SPI——apollo `ApolloClaimMapperConfigProvider`（`@ConditionalOnProperty`）实现读 `sys_scope_claim_mapper`；未配置时 ConfigProvider 为 null，Registry 检测到后直接返回空集。
- **验收**：请求 `openid profile` 仅含标准 profile claims；满足认证条件的 ID Token 含 amr/acr/auth_time；请求 `openid mfa_status` 且完成 consent 才含 mfa_enabled/mfa_factors；只请求 openid 的不含资料或 MFA 状态；mapper 表中不存在的 claim 不被透出；ConfigProvider 未注册时行为与改造前完全一致。
- **依赖**：P1-T1（mapper 表 + seed）、P0（两层 SPI 契约 ADR-007）。


> **完成检查点**
> - **状态**：✅ 已完成
> - **验收结果**：`spark-iam` 已提供 Java 8 兼容的 `ClaimMapperConfigProvider`、`ProtocolClaimMapperRegistry` 和默认 fail-closed 实现；未注册 Provider 时返回空集。ID Token、Access Token 与 UserInfo 已按 scope、token target、consent 三重条件接入，43 项定向契约测试通过。Apollo 已读取 `sys_scope_claim_mapper` 的启用行并安全装配 Provider，非法类型或目标 fail-closed。
> - **总结**：两层 SPI 契约与 Apollo 装配均已验证；`sys_scope_claim_mapper` seed 已随 04 脚本在目标数据库执行。

**P2 里程碑**：密钥可轮换 + LegacyAdapter 移除 + 高级 OIDC 字段可配 + claims 按 scope 下发。

---

## 五、P3：事件审计 + 安全防御 + 邮件 SMTP

### P3-T1　🟡 P2　授权服务器事件审计（sys_auth_server_event）

- **目标**：记录 auth/token/mfa/authenticate 事件，脱敏（无密钥/code/token），按应用/租户查询与清理。
- **DDL（新建）**：

```sql
CREATE TABLE sys_auth_server_event (
  id             BIGINT PRIMARY KEY,
  tenant_id      VARCHAR(64) NOT NULL,
  app_id         VARCHAR(64),
  event_type     VARCHAR(32) NOT NULL,   -- AUTH / TOKEN / MFA / AUTHENTICATE
  result         VARCHAR(16) NOT NULL,   -- SUCCESS / FAILURE
  grant_type     VARCHAR(32),
  correlation_id VARCHAR(64),
  client_ip      VARCHAR(64),
  detail         VARCHAR(1024),          -- 脱敏文案
  created_at     DATETIME NOT NULL,
  KEY idx_tenant_time (tenant_id, created_at), KEY idx_app (app_id)
);
```

- **落地**：entity + AuthServerEventController（分页查询 + 保留期清理任务）；前端详情页"事件审计"Tab。写入采用异步、有限队列，队列满或存储异常不得阻断认证，但必须递增丢弃指标并告警。
- **事件采集决策**：P0 在 spark-iam 增加领域级 `AuthorizationServerEventPublisher` SPI，默认 no-op；`AuthorizationEndpointService`、Token/MFA 处理器在结果确定后发布标准事件，authorization-server 实现持久化适配器并传递 correlation_id。禁止在 spark-user-web 侧或仅靠 Repository AOP 采集，因为二者覆盖不到全部失败路径且无法稳定串联授权码、令牌和 MFA。
- **依赖**：P0（SPI 已发布）+ P1-T4。
- **验收**：一次登录失败产生一条 AUTHENTICATE/FAILURE；查询接口按 app/时间过滤；无明文密钥/code/token；事件写入失败可观测且不影响授权端点可用性。

> **完成检查点**
> - **状态**：✅ 已完成
> - **验收结果**：已对接 SparkIAM 事件 SPI，使用有界单线程队列异步持久化；队列满和落库异常只增加 Micrometer 指标并记录告警日志，不会影响 OAuth 协议路径。已登记客户端归入所属应用租户，未知客户端作为平台事件保存且不记录未验证 app_id。管理端和详情页支持按 app/事件类型/结果/时间范围过滤；保留清理任务每次仅删除一个受限批次，默认禁用，必须显式配置保留天数和批次上限后才执行。
> - **总结**：06 脚本已在目标数据库执行，审计事件管理面、查询过滤和受控保留清理均已实现；剩余：部署环境完成容量基线采集并显式配置保留期后启用清理任务。

### P3-T2　🟡 P2　客户端认证失败锁定（sys_application_security_policy + sys_client_auth_attempt）

- **目标**：Keycloak 式暴力破解防御——失败次数阈值/锁定时长/IP 维度。
- **DDL（新建）**：

```sql
CREATE TABLE sys_application_security_policy (
  id BIGINT PRIMARY KEY,
  tenant_id VARCHAR(64) NOT NULL,
  app_id VARCHAR(64) NOT NULL,
  max_auth_attempts INT NOT NULL DEFAULT 5,
  lock_duration_seconds INT NOT NULL DEFAULT 900,
  ip_allowlist VARCHAR(1024),
  ip_blocklist  VARCHAR(1024),
  UNIQUE KEY uk_app (app_id)
);
CREATE TABLE sys_client_auth_attempt (
  id BIGINT PRIMARY KEY,
  tenant_id VARCHAR(64) NOT NULL,
  app_id VARCHAR(64) NOT NULL,
  identifier VARCHAR(128) NOT NULL,   -- client_id / user_id / IP 值
  identifier_type VARCHAR(16) NOT NULL, -- CLIENT_ID / USER_ID / IP
  attempt_type VARCHAR(16) NOT NULL,  -- CLIENT_AUTH / USER_AUTH
  success TINYINT NOT NULL,
  occurred_at DATETIME NOT NULL,
  KEY idx_lock_window (tenant_id, app_id, attempt_type, identifier_type, identifier, occurred_at)
);
```

- **落地**：Redis Lua 原子滑动窗口计数；一条失败可分别按 `CLIENT_ID`/`USER_ID`/`IP` 写入尝试记录和计数，key 必须包含 tenant_id/app_id/attempt_type/identifier_type/identifier，防止跨租户、跨应用或跨标识维度串锁；明确 Redis 不可用时对 client authentication 失败关闭、对用户认证降级为限流并告警。IP 白/黑名单改为 CIDR 集合而非逗号文本，并记录管理操作审计。
- **验收**：连续失败达阈值后仅对应租户/应用/标识被锁 lock_duration_seconds；IP 黑名单拒绝；并发请求下计数无绕过；Redis 故障策略、管理解除和审计事件均有集成测试。

> **完成检查点**
> - **状态**：✅ 已完成
> - **验收结果**：应用安全策略已从受信任应用绑定 tenant，更新不可换绑 app；失败阈值和锁定时长已校验，IP 白/黑名单统一为 CIDR JSON 数组并在持久化前验证。Redis ZSET Lua 原子窗口、锁键、CIDR 实际匹配和覆盖三种既有认证方式的前置 provider 已接入；Redis 异常对 client authentication 失败关闭。
> - **总结**：06 脚本已在目标数据库执行；provider 锁定前置拒绝契约测试、认证尝试审计和按应用租户边界的管理解锁均已落地，应用详情页"安全策略"已提供阈值、锁定时长、CIDR 白黑名单配置和解除锁定入口。剩余：真实 Redis 实例的集成测试与并发压力验证。

### P3-T3　🟡 P2　租户邮件 SMTP 配置（tenant_email_config）

- **目标**：补齐 Email MFA 前置依赖（现 `EmailMfaVerifier` 直接抛"暂不支持邮箱 MFA"）。
- **DDL（新建）**：

```sql
CREATE TABLE tenant_email_config (
  id BIGINT NOT NULL PRIMARY KEY COMMENT '主键ID',
  tenant_id VARCHAR(64) NOT NULL UNIQUE COMMENT '租户ID，与 tenant_info.tenant_id 一对一，每个租户一组 SMTP 配置',
  smtp_host VARCHAR(255) COMMENT 'SMTP 服务器地址',
  smtp_port INT COMMENT 'SMTP 端口',
  username VARCHAR(255) COMMENT 'SMTP 认证账号',
  password_encrypted VARCHAR(512) COMMENT 'SMTP 密码（加密存储，禁止明文）',
  encryption VARCHAR(16) COMMENT '传输加密方式 NONE/SSL/TLS',
  from_address VARCHAR(255) COMMENT '发件人地址',
  enabled TINYINT NOT NULL DEFAULT 0 COMMENT '是否启用 0禁用/1启用',
  created_at DATETIME COMMENT '创建时间',
  updated_at DATETIME COMMENT '更新时间'
) COMMENT='租户邮件 SMTP 配置（Email MFA 与通知邮件的前置依赖，与 tenant_info 一对一）';
```

- **落地**：entity + controller + EmailSender（替换抛异常的实现）；前端"租户设置 > 邮件"Tab。密码字段只保存信封加密密文及 key_version，或保存部署密钥服务引用；任何读取接口均不返回密文，更新时支持轮换与连通性测试。
- **验收**：配置 SMTP 后，Email MFA 校验码能发出并校验通过；未配置时回退原禁用逻辑；密文不出现在日志/API/审计 detail 中，密钥轮换后历史配置仍可解密。
- **依赖**：无（P4 Email MFA 的前置）。


> **完成检查点**
> - **状态**：✅ 已完成
> - **验收结果**：已将生成的配置 CRUD 收敛为当前租户一条配置、密码仅写入、AES-GCM 加密落库且按 key_version 解密；所有查询 VO 均不含密文或密钥版本，更新不提交密码时保留原密文。Email MFA 已发送 Redis 五分钟验证码并在校验成功后消费，SMTP 密码仅在发送时解密。
> - **总结**：06 脚本已在目标数据库执行；租户设置已提供邮件 SMTP 配置入口，密码仅可写入或轮换、读取不会回显。剩余：部署须在 Nacos 密钥存储中配置 active_key_version 及对应 AES key（未配置时写入 fail-closed）；SMTP 连通性测试与真实 SMTP 集成演练待部署环境执行。

**P3 里程碑**：事件可审计 + 暴力破解可防御 + Email MFA 基础设施就绪。

---

## 六、P4：租户 SSO + per-app 令牌/授权 + MFA 升级

### P4-T1　~~宽泛租户授权服务器配置（sys_tenant_config）~~ —— 保持取消

- **取消原因**：经核实，`bootstrap.yml` 已通过 Nacos 配置中心管理 `spark-iam.*` 配置，`bootstrap-local.yml` 仅是本地开发 profile 覆盖文件。此外 spark-iam 的 `AuthorizationServerIssuerResolver` 只支持静态 issuer 或按请求 host 推导的动态 issuer，无按租户上下文解析能力；签名密钥等安全配置入库反而扩大攻击面。将基础设施配置与 per-app 业务策略混在一张表里是过度设计。
- **保留方案**：issuer / storage / 密钥 / PKCE 白名单 / client-auth 白名单 / production_mode 等基础设施配置保持 **Nacos 管理**；只为 SSO 增加职责单一的 `tenant_sso_policy`（P4-T2）。Nacos 变更是否可免重启由 P0 的 Bean 生命周期验证决定，未实现专用刷新机制前按受控重启发布。P2-T3 `sys_application_client_policy` 的默认值回退 Nacos 而非 `sys_tenant_config`。
- **无任务、无 DDL、无依赖**。

### P4-T2　🟠 P1　租户级 SSO 策略（tenant_sso_policy）

- **目标**：每个租户独立启停 SSO，并配置 idle timeout 与 max lifetime；未配置记录时继承 Nacos 默认值，租户值不得突破 Nacos 硬上限。SSO 生命周期不下放到 application/client，避免共享 Cookie 被某个 client 的策略改写。
- **DDL（新建）**：

```sql
CREATE TABLE tenant_sso_policy (
  id BIGINT PRIMARY KEY,
  tenant_id VARCHAR(64) NOT NULL,
  enabled TINYINT NOT NULL DEFAULT 1,
  idle_timeout_seconds INT NOT NULL,
  max_lifetime_seconds INT NOT NULL,
  created_at DATETIME, created_by BIGINT, updated_at DATETIME, updated_by BIGINT,
  UNIQUE KEY uk_tenant_sso_policy_tenant (tenant_id),
  CHECK (enabled IN (0, 1)),
  CHECK (idle_timeout_seconds > 0),
  CHECK (max_lifetime_seconds > 0),
  CHECK (idle_timeout_seconds <= max_lifetime_seconds)
);
```

- **spark-iam 兼容契约**：新增向后兼容的 `SsoSessionPolicyResolver`，默认实现继续返回现有 Nacos 单例策略；authorization-server 实现按 `identity.principal.tenantId` 读取租户策略并做有界缓存。创建、解析、touch 会话均重新取得有效策略；授权请求必须验证 SSO 中的 tenant 与 RegisteredClient 所属 tenant 完全一致。
- **运行时语义**：缺行继承 Nacos 默认；租户值保存和解析时均校验 Nacos 最小安全值/最大硬上限。策略调大不得延长既有会话的 absolute expiry；策略调小可在下一次 resolve/touch 缩短或立即过期；`enabled=0` 时下一次 resolve 拒绝复用且不得创建新 SSO。解析器故障时可以短期使用未过期的最后有效缓存；无有效缓存必须 fail closed，不复用、不创建 SSO。
- **Cookie 边界**：首期保留一个 `__Host-spark-iam-sso` Cookie。跨租户授权请求发现 tenant 不匹配时忽略/拒绝原 SSO 并要求重新认证；同一浏览器、同一授权服务器 host 的多租户 SSO 并存不在首期范围。若产品需要并存，应使用租户独立授权服务器 host，或后续设计多租户会话容器。
- **验收**：两个租户可配置不同 idle/max 并互不影响；缺行继承部署默认；越过部署硬上限拒绝保存和运行；禁用、缩短、调大、缓存故障、跨租户 Cookie 均有契约测试。
- **依赖**：P0（ADR-004、resolver 兼容 SPI、Cookie/缓存语义）+ P1-T4（租户设置/会话管理入口）。


> **完成检查点**
> - **状态**：✅ 已完成（运行时解析、跨租户约束、可观测性已落地并测试；07 脚本已在目标数据库执行；Redis 存储语义已静态验证，真机集成测试待环境就绪）
> - **验收结果**：
>   - **spark-iam SPI**：新增向后兼容 `SsoSessionPolicyResolver` + `SsoSessionPolicyContext` + `DefaultSsoSessionPolicyResolver`（默认返回 Nacos 单例策略）；`SsoSessionPolicy` 增加 `enabled`（默认 true，不破坏旧构造）；`DefaultSsoSessionService` 重构为按 `identity.principal.tenantId` 解析策略——create/resolve/rotate 均重新取策略，`enabled=0` 拒绝 create 并在 resolve 时撤销既有会话，策略调小立即缩短、调大不延长 absolute expiry，resolver 故障无有效缓存 fail closed；新增 `SsoSessionService.resolve(sessionId, expectedTenantId)` 跨租户契约（tenant 不匹配即撤销会话并返回空）。
>   - **IamSsoProperties / AutoConfiguration**：新增部署级 `hard-limits`（min idle / idle ceiling / max-lifetime ceiling）；`IamSsoAutoConfiguration` 注册 `SsoSessionPolicyResolver` 默认 Bean（`@ConditionalOnMissingBean`），`DefaultSsoSessionService` 改用 resolver。
>   - **authorization-server 适配器**：`ApolloSsoSessionPolicyResolver`（`@Component`，覆盖默认 Bean）按 tenant 读取 `tenant_sso_policy`，LRU 有界缓存（512 + 30s TTL + 2min 陈旧宽限）；缺行继承 Nacos 基线；越界值 clamp 到硬上限；DB 故障优先 last-good，无缓存抛异常 fail closed；`TenantSsoPolicyServiceImpl` 保存/更新时校验硬上限（越界即拒，运行时再 clamp 兜底）。
>   - **跨租户会话约束**：`ApolloSsoTenantIsolationFilter` 注册于 `/oauth/authorize`（order `HIGHEST_PRECEDENCE + 21`，紧随 SSO 会话恢复过滤器），通过可信的 client-to-tenant 查询（如 `RegisteredClientTenantQuery`）解析 client tenant，与 SSO 身份 tenant 不匹配时撤销请求中的 `AUTHENTICATED_IDENTITY/SUBJECT` 并清除 SSO Cookie，强制重新认证；该过滤器不得依赖登录策略表。
>   - **契约测试**：spark-iam `TenantSsoPolicyResolutionTest`（10 例）覆盖 per-tenant 解析、不延长 absolute、调小立即生效、禁用拒绝、fail closed、跨租户撤销/匹配/兜底；apollo `ApolloSsoSessionPolicyResolverTest`（9 例）覆盖缺行继承、覆盖、双租户独立、idle/lifetime clamp、禁用、缓存命中、故障 last-good、无缓存 fail closed；`ApolloSsoTenantIsolationFilterTest`（6 例）覆盖匹配放行、跨租户撤销+清 Cookie、空租户默认 master、缺 client 放行、非 authorize 路径跳过、order 校验。全部通过。
>   - **前端管理入口**：`spark-user-web` 新增 `TenantSsoPolicySettings.vue`（与 `TenantEmailSettings.vue` 同模式），在租户设置抽屉标题加"SSO 策略"按钮（仅 `master` 平台管理员可见），支持启停开关、idle/max 秒数配置、删除回退默认值；`api/tenant.ts` 新增 SSO 策略 CRUD 接口；`vue-tsc` 类型检查通过。
>   - **可观测性**：`ApolloSsoSessionPolicyResolver` 接入 Micrometer `apollo.sso_policy.resolve{outcome=cache_hit|store_hit|stale_fallback|fail_closed}` 计数器；`ApolloSsoTenantIsolationFilter` 跨租户撤销时发布 `IamObservabilityEvents`（`SESSION_LIFECYCLE/sso-tenant-isolation-revoke`，携带 session_tenant/client_tenant）；spark-iam 侧 `DefaultSsoSessionService` 已发布 `sso-session-tenant-mismatch`、`sso-session-disabled`、`sso-policy-resolve-failed` 事件。事件经 `IamObservabilityEventListener` → `Consumer<IamObservabilityEvent>`（apollo 侧日志消费者）统一落审计。
> - **总结**：运行时策略解析、per-tenant idle/max、enabled 开关、有界缓存与 fail-closed、保存/运行双校验硬上限、跨租户 Cookie 约束、策略变更后缓存主动失效、前端管理入口、可观测性事件均已实现并测试；spark-iam 已安装至本地仓库供 authorization-server 依赖；bootstrap-local.yml 已显式声明 `spark-iam.sso.hard-limits`。本轮修复：`ApolloSsoSessionPolicyResolver` 生产构造未注入 `MeterRegistry`（原 2 参构造把 provider 传 null，导致 `apollo.sso_policy.resolve` 计数器永不触发）——改为 `@Autowired` 注入 `ObjectProvider<MeterRegistry>`，并新增 `resolutionMetricsIncrementWhenMeterRegistryProvided` 回归测试断言 store_hit/cache_hit 计数自增；复核 `IamObservabilityEvents.publish` 为 null-safe（监听器缺失即 NO_OP，跨租户撤销路径不会 NPE）。Redis 存储语义已静态验证：`SsoSession`（`@JsonCreator` 覆盖全部六字段含 `maxExpiresAt`，且 `Serializable`）、`AuthenticatedIdentity`/`IdentityPrincipal`（`tenantId` 同样 `@JsonCreator`+`Serializable`）在 JDK 与 Jackson 两种序列化下均保留绝对过期与租户字段；`touch()`/`rotate()` 恒保留 `maxExpiresAt`，故策略调大无法延长既有会话的 absolute expiry。剩余：真机 Redis 端到端集成测试（本地无 redis/无缓存镜像/无 testcontainers，受网络环境阻塞）。

### P4-T3　🟡 P2　per-app 令牌策略 + 授权记录管理（sys_application_token_policy）

- **目标**：per-app 只管理 access/refresh/code/ID Token TTL 覆盖，并按 app_id 查询和撤销该应用产生的授权/令牌记录。`sys_application_client_policy.default_max_age_seconds` 与请求 `max_age` 只决定是否要求重新认证，不改变租户 SSO idle/max，也不得延长 SSO。
- **DDL（新建）**：

```sql
CREATE TABLE sys_application_token_policy (
  id BIGINT PRIMARY KEY,
  tenant_id VARCHAR(64) NOT NULL,
  app_id VARCHAR(64) NOT NULL,
  access_token_ttl_override INT, refresh_token_ttl_override INT,
  authorization_code_ttl_override INT, id_token_ttl_override INT,
  UNIQUE KEY uk_app (app_id)
);
```

- **落地**：entity + controller；前端详情页"令牌与授权"Tab；spark-iam 增加按 app_id 查询/撤销授权记录的独立 SPI。令牌族撤销接入 spark-iam 已有的重放检测；终止租户 SSO 与撤销单应用授权是两个独立命令。
- **验收**：TTL 覆盖生效；`max_age` 到期触发重新认证但不改写 SSO absolute expiry；可查看并撤销某用户对该应用的授权/令牌记录；刷新令牌族被重放时自动撤销。
- **依赖**：P0（授权记录 SPI）+ P2-T3。


> **完成检查点**
> - **状态**：✅ 已完成（TTL 覆盖 + 授权记录查询/撤销 + 令牌族重放检测均已落地并测试）
> - **验收结果**：
>   - **spark-iam SPI**：新增向后兼容 `ApplicationTokenPolicyResolver` + `ApplicationTokenPolicyContext` + `ApplicationTokenPolicy`（四字段值对象：access/refresh/code/idToken TTL，均非空正值）+ `DefaultApplicationTokenPolicyResolver`（默认返回 Nacos 部署基线）；`IamAuthorizationServerAutoConfiguration` 注册 `ApplicationTokenPolicyResolver` 默认 Bean（`@ConditionalOnMissingBean`）。
>   - **authorization-server 适配器**：`ApolloApplicationTokenPolicyResolver`（`@Component`，覆盖默认 Bean）按 appId 读取 `sys_application_token_policy`，LRU 有界缓存（512 + 30s TTL + 2min 陈旧宽限）；缺行继承 Nacos 基线；null 列表示该 token 类型继承部署默认；越界值不做 clamp（与 SSO 不同——token TTL 无安全风险方向，覆盖只缩短或延长非安全生命周期）；DB 故障优先 last-good，无缓存 fail closed；实现 `TokenPolicyCacheInvalidator`。
>   - **CRUD 全套**：`SysApplicationTokenPolicy` entity（映射 `sys_application_token_policy` 表）+ Mapper + Repository（含 `findByAppId`）+ Convert（MapStruct）+ DTO/SaveDTO/UpdateDTO/VO + Service + Controller（`/admin/platform/application-token-policy`）；Service 保存/更新/删除后调用 `TokenPolicyCacheInvalidator.evictAll()` 主动失效缓存。
>   - **共享契约 SPI**：`TokenPolicyCacheInvalidator`（`shared/contract/token/`）保持 platform 层与 authorization 协议层解耦。
>   - **契约测试**：`ApolloApplicationTokenPolicyResolverTest`（8 例）覆盖缺行继承、per-app 覆盖、null 列继承、双应用独立、缓存命中、缓存驱逐重载、DB 故障 last-good、无缓存 fail closed。全部通过。
>   - **令牌生成流程接入**：`ApolloRegisteredClientRepository.baseBuilder()` 注入 `ApplicationTokenPolicyResolver`，解析 per-app token policy 后 TTL 值通过 `RegisteredClient` 端到端贯通到 `TokenIssuanceSupport`/`TokenIssuer`；resolver 故障时 fail-soft 回退到 `ApplicationClient` TTL 配置（三级优先：token policy / client-config / null）。
>   - **前端管理入口**：`spark-user-web` 应用详情页"令牌与授权"Tab 从占位符替换为 `ApplicationTokenPolicy.vue`；`api/application.ts` 新增 token policy CRUD 接口；`vue-tsc` 类型检查通过。
>   - **授权记录管理 SPI**：`AuthorizationService` 新增 `findByRegisteredClientId(appId)` + `revokeByRegisteredClientId(appId)` 向后兼容默认方法；InMemory（遍历）和 Redis（`spark-iam:auth:client:<clientId>` set 索引）均实现。`AuthorizationRecordQuery` 共享契约 + `ApolloAuthorizationRecordQueryAdapter`（快照不含 token 值）。Controller 新增 `/authorization-records` + `/authorization-records/revoke` 端点。前端新增授权记录表格 + "撤销全部"按钮。
>   - **令牌族重放检测**：spark-iam `TokenIssuanceSupport.invalidateToken()`/`revokeTokenFamily()` 已接入 `AuthorizationService.findByTokenFamilyId()` + CAS `update()`，刷新令牌族被重放时自动撤销同族全部授权（既有能力）。
>   - **领域归属修正**：entity/CRUD 从 platform 域 `SysApplicationTokenPolicy` 迁移到 application 域 `ApplicationTokenPolicy`，与 `ApplicationClient`/`ApplicationMfa` 同级；resolver 用 FQN 消除 SPI 值对象与 DB entity 同名冲突。
> - **总结**：per-app 令牌 TTL 覆盖的 SPI、CRUD、运行时解析器、令牌生成流程接入、前端 Tab、按 app_id 查询/撤销授权记录 SPI + 端点 + 前端表格、令牌族重放检测均已实现并测试。P4-T3 全部验收标准达成。

### P4-T4　🟡 P2　MFA 策略升级为三维模型

- **目标**：把 `sys_application_mfa` 从"scene × 布尔开关"升级为"触发条件 + 通道优先级 + 目标 ACR + 记住设备"。
- **DDL（改造 sys_application_mfa，旧布尔列不保留，直接替换为新模型）**：

```sql
-- 删除旧布尔列（sms_status/email_status/totp_status 不保留），新增三维模型列
ALTER TABLE sys_application_mfa
  DROP COLUMN sms_status,
  DROP COLUMN email_status,
  DROP COLUMN totp_status;
ALTER TABLE sys_application_mfa
  ADD COLUMN trigger_mode     VARCHAR(16)   NULL,   -- ALWAYS / ON_SENSITIVE / ON_HIGH_ACR
  ADD COLUMN trigger_scopes   VARCHAR(512)  NULL,   -- 命中这些 scope 才触发
  ADD COLUMN channel_priority VARCHAR(255)  NULL,   -- ["totp","sms","email"]
  ADD COLUMN target_acr       VARCHAR(64)   NULL,   -- urn:spark-iam:acr:mfa / :mfa-strong
  ADD COLUMN remember_device  TINYINT       NULL,
  ADD COLUMN remember_ttl     INT           NULL,
  ADD COLUMN enabled          TINYINT       NULL;   -- 整条规则开关
```

- **配套：可信设备凭证表**（`remember_device`/`remember_ttl` 仅是策略开关与时长，真实"设备已通过 MFA"状态必须独立存表）：

```sql
CREATE TABLE sys_mfa_trusted_device (
  id          BIGINT       NOT NULL PRIMARY KEY,
  tenant_id   VARCHAR(64)  NOT NULL,            -- 租户隔离
  app_id      VARCHAR(64)  NOT NULL,            -- MFA 策略作用域，remember_ttl 取自此应用
  user_id     BIGINT       NOT NULL,            -- 绑定主体
  device_hash VARCHAR(255) NOT NULL,            -- 设备令牌/指纹哈希，仅存 hash 永不存明文
  acr         VARCHAR(64),                      -- 建立信任时满足的 ACR（撤销/过期后必须重新 MFA）
  issued_at   DATETIME     NOT NULL,            -- 完成MFA签发时间
  expires_at  DATETIME     NOT NULL,            -- issued_at + remember_ttl
  revoked_at  DATETIME,                         -- 撤销时间，NULL 表示有效
  created_at DATETIME, created_by BIGINT, updated_at DATETIME, updated_by BIGINT,
  UNIQUE KEY uk_user_app_device (tenant_id, user_id, app_id, device_hash),
  KEY idx_user_app_valid (tenant_id, user_id, app_id, expires_at, revoked_at)
);
-- 重新信任同一设备时 UPDATE 本行（清空 revoked_at、刷新 expires_at），而非新增。
```

- **后端落地**：`ApolloApplicationMfaAssurancePolicy` 重构——解除单因子限制（仅在满足 target_acr 的通道集合中按 channel_priority 选择，禁止强度降级），接入 `sys_oauth_scope.min_acr` 做敏感 scope step-up；保留 `urn:spark-iam:acr:mfa` 向后兼容，新增 `urn:spark-iam:acr:mfa-strong`（排除 SMS-only）。P0 定义 ACR 强度偏序和每个通道的可满足等级。remember_device 需配套独立可信设备凭证（仅存 hash、绑定用户/设备/过期时间、支持撤销），不能只保存两个策略列。
- **前端**：详情页"安全策略 > MFA"重构为规则编辑器（场景 + 触发条件 + 通道排序 + 目标等级 + 记住设备）。涉及列表/分页/弹窗的界面优先复用 `@sparkzxl/ui-components`（PTable / EditModal / EditForm / QueryForm），不支持时再单独定义原生组件。
- **验收**：能表达"登录默认不强 MFA；命中 `transfers:write` 时 step-up，优先 TOTP、SMS 兜底，记住 30 天"；SMS-only 不满足 mfa-strong；可信设备被撤销、过期或换用户后必须重新 MFA。确认当前环境无生产有效 MFA 数据后才执行 DROP；预检结果与 DBA 签字归档。
- **依赖**：P0（ACR/可信设备决策）+ P3-T3（Email MFA）+ P1-T1（min_acr）。


> **完成检查点**
> - **状态**：✅ 已完成
> - **验收结果**：ACR 强度偏序（PWD/MFA/MFA_STRONG，rank 偏序）已在 spark-iam 固化并通过 9 项单测；`MfaChannelAcrMatrix` 实现通道→ACR 偏序（totp 满足 mfa-strong，sms/email 仅满足 mfa，未知通道无法证明强度）与 `satisfiableChannels` 保序过滤/去重/默认 mfa，16 项单测全绿。`ApolloApplicationMfaAssurancePolicy` 已重构为三维模型：触发条件（ALWAYS/ON_SENSITIVE/ON_HIGH_ACR）、仅在满足 target_acr 的通道集合中按 channel_priority 选择（禁止静默降级，无可满足通道时 fail-closed）、可信设备跳过（查询有效凭证且 ACR 达标）、amr/acr 已达标时跳过重复 MFA 且不回源查询。**敏感 scope step-up 已接入**：新增 `OauthScopeMinAcrQuery` 契约 + `AdministrationOauthScopeMinAcrQuery` 实现（复用 `OauthScopeRepository.listByScopeCodes`，按 AcrStrength rank 取最高 min_acr，未知 URN 忽略），保障策略 `evaluate()` 先解析请求 scope 的 min_acr，有效目标 = max(策略 target_acr, scope floor)，scope min_acr 同时作为无条件触发器（独立于应用触发模式）；`configuration()` 早退优化已感知 scope floor，避免身份仅满足默认 MFA 但 scope 要求 mfa-strong 时错误跳过。`LoginPolicySnapshot` 与 `ApplicationMfaPolicySnapshot` 已对齐新签名，交互流程与保障策略间的策略快照桥接（`policySnapshotAttributes`/`policySnapshot`）已就位。本轮修复 `AuthorizationInteractionApplicationServiceImplTest`（`policy()` 构造器 + `policySnapshotAttributes` 调用对齐新签名）与 `ApplicationLoginInteractionPolicyResolverTest`（去掉残留的旧布尔参数）；额外修好两个预存失败：policy `configuration()` 在身份已满足默认 MFA 时跳过冗余回源查询、配置测试补齐 `MfaTrustedDeviceQuery` bean。authorization-server 134 项 Apollo*/MfaChannel*/OauthScopeMinAcr* 测试全部通过（BUILD SUCCESS），含 3 项 scope step-up 用例（触发模式不匹配仍 step-up、min_acr 抬高目标过滤弱通道、身份已满足则跳过）与 8 项 min_acr 查询实现用例。
> **前端 MFA 规则编辑器已落地**：新增 `ApplicationMfaPolicy.vue`（详情页"安全策略"Tab），以按场景的表格表达三维模型——触发条件（ALWAYS/ON_SENSITIVE/ON_HIGH_ACR）、敏感 scope 多选（ON_SENSITIVE 时从全局 scope 目录加载）、通道优先级有序多选（标注 TOTP 满足 MFA-Strong、SMS/EMAIL 仅 MFA）、目标 ACR、记住设备开关与时长、整条规则启用开关；API 层补 `ApplicationMfaPolicyView`/`ApplicationMfaPolicyRequest` 类型化定义与请求封装，详情页用新组件替换旧布尔模型 `ApplicationMfaConfig.vue`（已删除孤立旧组件），pnpm type-check 零错误。
> **可信设备生命周期已闭环**：新增 `revoke`（mapper `@Update` 置 `revoked_at`，区别于硬删除）全栈（mapper+repository+service+controller `POST /revoke`）；新增 `issueDevice` upsert 服务方法（同四元组已存在则清空 `revoked_at`、刷新 `expires_at`，否则新增），`completeMfa` 流程在 MFA 验证成功后 best-effort 签发——条件为策略 `rememberDevice=true` 且请求携带 `deviceHash`；`AuthorizationInteractionMfaVerifyRequest` 新增 `deviceHash` 字段；`findValidDevice` 已正确过滤 `revoked_at IS NULL AND expires_at > NOW()`。新增 `MfaTrustedDeviceServiceImplTest`（5 项：revoke 委托/无行、issuance 新增/upsert 清撤销/参数缺失拒绝），authorization-server 139 项测试全绿。
> - **总结**：代码级三维模型、ACR 偏序、通道矩阵、敏感 scope step-up、前端规则编辑器与可信设备生命周期（签发+撤销+运行时跳过）均已落地并测试；07 脚本已在目标数据库执行并完成验证。全量回归 authorization-server 342 项测试 0 失败（仅 1 项预存的无关 OrganizationServiceImplTest @SpringBootConfiguration 配置错误），并修复 P2-T3 引入的 StageOneContractBoundaryTest 单构造器断言回归（ApolloRegisteredClientRepository 现为向后兼容双构造器，改为 hasConstructorParameter 断言）。后续仅剩生产发布配置、备份恢复和端到端授权回归等门禁。
> - **本轮修复（生产启动阻塞）**：`ApolloSsoTenantIsolationFilter` 与 `ApolloRegisteredClientRepository` 同为多构造器 `@Component` 且无 `@Autowired` 标注、无无参构造器——Spring `determineCandidateConstructors` 对此类返回空数组，`createBeanInstance` 回退 `instantiateBean` 查无参构造器，抛 `NoSuchMethodException: <init>()`，应用在 `spark-iam.enabled=true` 时无法实例化这两个 Bean 而启动失败。对齐 `ApolloApplicationTokenPolicyResolver` 既有约定，分别在 Filter 的 3 参主构造器与 Repo 的 ObjectProvider（2 参）构造器上补 `@Autowired`；新增 `ApolloSsoTenantIsolationConfigurationTest`（`WebApplicationContextRunner`）断言上下文不再失败，filter/repo/契约边界 12 项测试全绿。

**P4 里程碑**：租户 SSO 独立可配 + per-app 令牌 TTL 与授权记录可管理 + MFA 可表达分级策略；部署安全边界仍由 Nacos 约束。

---

## 七、P5：租户统一登录页地址与前端路由

### P5-T1　🟠 P1　按 interaction 所属租户生成统一认证页面地址

- **目标**：将当前全局静态 `/oauth/login`、`/oauth/confirm`、`/oauth/mfa` 迁移为租户感知的前端页面地址，确保不同租户的登录页面、登录策略、MFA 和 Consent 进入各自页面。页面模板/品牌定制不在本期范围。
- **正式前端路由**：`/tenant/:tenant/auth/login`、`/tenant/:tenant/auth/register`、`/tenant/:tenant/auth/forgot-password`、`/tenant/:tenant/auth/consent`、`/tenant/:tenant/auth/mfa`、`/tenant/:tenant/auth/mfa/enroll`。
- **后端页面 URL resolver**：新增受控 `TenantInteractionPageUrlResolver`（名称可按实现调整），从服务端 interaction 绑定的 `client_id` 读取可信 `tenant_id/tenant_slug`，只使用部署级前端登记与租户绑定生成页面 Location。不得接受请求参数中的 `tenant`、`login_url` 或任意前端 URL 作为授权依据。
- **interaction API 边界**：继续使用 `/oauth/interactions/**`，不把 tenant 放入登录、MFA、Consent JSON DTO；如未来增加 `/{tenant}/oauth/interactions/**` 外层路径，必须校验路径 tenant 与 interaction 所属 tenant 一致。
- **展示模型**：`LoginInteractionVO`/前端 `AuthorizationInteractionView` 增加只读 `tenantSlug`（或等价字段），前端加载 interaction 后校验其与路由参数一致；不一致时停止渲染并记录安全事件。
- **前端跳转**：`oauth-interaction.ts` 不再硬编码 `/oauth/confirm`、`/oauth/mfa`，从当前租户路由上下文构造对应 `/tenant/{tenant}/auth/*` 地址，并保留原始 interaction query 参数。注册页是独立账号生命周期流程，注册成功后回登录页，不自动完成 OAuth 或创建 SSO。
- **租户登录策略**：登录页首次加载服务端租户级策略快照，至少包含 `registrationEnabled`、`passwordResetEnabled`、`rememberMeEnabled`、`enabledLoginMethods` 和受服务端限制的 `rememberMeMaxAgeSeconds`。前端仅按快照显示注册、忘记密码、记住我和登录方式；登录、注册、重置接口必须在服务端再次校验。
- **策略边界**：新增 `tenant_login_policy`（`tenant_id` 唯一）作为注册、允许登录方式、忘记密码、记住我和密码重置会话撤销策略的唯一事实来源；不再保留 `sys_application_login_policy` 或任何应用级登录策略覆盖。页面主题色/模板属于后续独立的页面模板能力，不参与认证策略计算。
- **租户策略管理页**：前端新增 `/tenant-settings/login`“登录与账号”页面，与 SSO、SMTP 同级；删除应用详情中的 `ApplicationLoginPolicy` 页面、路由、API 和菜单。策略 API、版本、审计和部署硬上限必须完整闭环。
- **记住我**：作为登录交互中的布尔意图提交；服务端根据租户策略和 SSO 硬上限决定会话持久性，不接受客户端提交 TTL，不写入 localStorage，不与 MFA 可信设备混用。
- **忘记密码**：新增 `/tenant/:tenant/auth/forgot-password` 和独立 password-reset 上下文；重置完成回登录页，不自动恢复 OAuth interaction、登录或签发 Token；账号枚举、验证码重放和跨租户请求必须拒绝。
- **BFF 入口**：当前 `spark-iam.bff.registration-id=master` 继续固定管理域 provider；`/bff/login` 不接受任意 tenant，授权服务器根据该 registration 绑定的 client/tenant 动态导向 `/tenant/master/auth/login`。框架静态页面配置（`spark-iam.authorization-server.pages.*`）已移除，页面落点只由 `TenantInteractionPageUrlResolver` 按前端登记表与租户绑定解析；`frontend-base-uri` 只负责回调成功后的页面返回，不作为登录页配置。
- **普通业务应用**：各 OIDC Client 通过已登记 `client_id -> tenant` 关系进入对应租户页面，不把 `clientId`、`appId` 或 `tenant` 作为可覆盖的前端参数。
- **切换策略**：直接切换，不设置 `master` 静态页面过渡配置。新交互禁止生成旧 `/oauth/login`、`/oauth/confirm`、`/oauth/mfa`、`/oauth/mfa/enroll`；旧路径下线，按部署策略返回 404/410 或明确迁移错误，绝不映射到 `master`。
- **验收**：覆盖 master 与至少一个业务租户的登录、注册、忘记密码、记住我、Consent、MFA、TOTP enrollment、社交登录回跳；覆盖租户策略关闭能力、登录方式受租户策略约束、客户端尝试覆盖策略或 remember-me TTL、未知/停用 tenant、interaction 与 URL tenant 不一致、旧路径下线、BFF master provider 和普通 OIDC Client 页面 Location；覆盖租户登录策略管理页及权限审计。

> **完成检查点（2026-08-26）**
> - **状态**：✅ 代码完成、本地验证完成；目标库执行与发布门禁未执行。
> - **页面与交互**：前端已一次性切换到 `/tenant/:tenant/auth/{login,register,forgot-password,consent,mfa,mfa/enroll}`；interaction 展示模型返回租户标识，前端校验路由租户与交互租户一致后渲染。注册和密码重置为独立匿名流程，不创建 SSO、不签发 Token、不自动恢复 OAuth interaction。
> - **页面解析边界**：SparkIAM 移除静态 login/consent/mfa 页面运行时依赖，新增 `AuthorizationInteractionPageResolver` SPI；Apollo `TenantInteractionPageUrlResolver` 只从可信 interaction/client 解析租户并用 allowlisted web issuer 生成页面地址，未知租户、client/tenant 不一致或 resolver 不可用时 fail closed，不回退 `master`。
> - **入口切换**：BFF master registration 与普通 OIDC Client 均经同一 interaction/client → tenant 页面解析链路；旧 `/oauth/login`、`/oauth/confirm`、`/oauth/mfa` 不再作为认证入口，未保留静态兜底。
> - **SSO / MFA / TOTP 隔离**：SparkIAM SSO 会话绑定 Apollo 在宿主边界映射的 opaque `securityDomain`，同安全域可替换、跨安全域拒绝；用户名与 TOTP 凭证查询在 Apollo 侧直接使用 `(tenant_id, username)`，大小写等值与唯一语义由数据库 collation 决定；0012 MySQL/Kingbase 迁移脚本已准备。持久会话由 Apollo 提交布尔意图和租户时长，SparkIAM 只接收 host 验证后的 duration 并强制部署级 hard ceiling。
> - **存量库直接启用**：0013 为已执行旧版 0001 的目标库幂等补建并校验 `tenant_login_policy`；0014 在预检清零后为活跃租户直接初始化新模型安全默认值（password 登录，注册/重置/记住我关闭），完全不读取旧应用登录策略。新库按最终态 0001/0002 初始化后可直接重放 0014 做幂等确认。
> - **验证**：SparkIAM 25 模块 `mvn test` BUILD SUCCESS；Apollo 760 tests（0 failures / 0 errors / 1 skipped），含“0014 直接初始化且不读取旧应用策略”的 MySQL 契约；BFF 79 tests；前端 `pnpm type-check` 与 `pnpm build` 通过。目标数据库演练与端到端浏览器回归仍待发布门禁。

**P5 里程碑**：一次性切换完成后，授权服务器不再为新交互返回全局静态认证页面；浏览器始终进入由可信 client/interaction 决定的租户页面，旧路径不再承担认证功能。

### P5-T2　🟠 P1　单一租户登录策略与“登录与账号”配置页

- **数据模型**：新增 `tenant_login_policy`，按 `tenant_id` 唯一；统一承载租户允许登录方式、注册、密码重置和记住我，不再设计应用级登录策略覆盖。
- **租户策略字段**：允许登录方式、注册模式/注册方式、`password_reset_enabled`、密码重置方式、`remember_me_enabled`、`remember_me_max_age_seconds`、重置后会话撤销策略、状态和版本；不包含 `theme_code`。
- **后端接口**：提供当前租户策略查询、保存、删除回退默认值和策略版本/硬上限查询；所有写入按当前管理会话租户鉴权并记录审计。匿名登录页只读查询脱敏后的展示策略快照。
- **前端页面**：新增 `/tenant-settings/login`“登录与账号”路由和页面，与 SSO、SMTP 同级。支持注册模式、注册/重置方式、忘记密码、记住我及最长时长、密码重置后会话撤销配置；应用详情中的登录策略页面、菜单和 API 删除。主题色/模板暂不在本页配置，后续新增独立的页面模板/品牌配置页。
- **运行时**：授权 interaction、注册服务、密码重置服务和登录服务均直接读取租户策略；策略缺失按平台安全默认值处理，租户停用或策略禁用时 fail closed。
- **直接初始化与删除**：旧应用登录策略不作为迁移数据源；0013 补建 `tenant_login_policy`，0014 为活跃租户直接初始化安全默认策略。运行时代码、接口、前端页面和测试均已删除；旧策略表已在存量库删除，最终态不创建，后续无需清理。
- **验收**：租户管理员可配置并审计策略；策略关闭后前端入口消失且匿名 API 拒绝；不存在应用级覆盖路径；记住我时长受部署 SSO 硬上限约束；策略版本变更后新交互立即生效，既有会话按定义处理；活跃租户新策略覆盖完整且无孤儿/非法策略。

> **完成检查点（2026-08-26）**
> - **状态**：✅ 代码完成、本地验证完成；目标库执行、灰度观察与 cleanup DROP 未执行。
> - **策略与管理页**：`tenant_login_policy` 已承载登录方式、注册、密码重置、记住我和重置后会话撤销策略；新增租户“登录与账号”管理页和匿名展示策略 API。主题色/模板未入策略表，本期使用内置统一模板。
> - **安全闭环**：注册/重置上下文与验证码保存在 Redis 并绑定租户、一次性消费、限流和防枚举；密码重置后按策略撤销 SSO、可信设备和应用授权。记住我只提交布尔意图，客户端不能提交 TTL；启用时服务端限制最短 60 秒并按部署 hard ceiling 截断，关闭时必须为 0。
> - **应用级策略删除**：旧应用登录策略的实体、Repository、Service、Controller、Query、Mapper/XML、前端 API/页面/路由和运行时引用已删除，生产代码扫描为空。MySQL/Kingbase 0001 不创建旧应用登录策略表，0002 不初始化应用策略；0013/0014 提供存量库补建与新策略直接初始化路径，08 cleanup 不再包含旧策略表 DROP。
> - **验证**：策略/公共匿名流程/interaction/TOTP/SSO/页面 resolver 相关定向测试通过；Apollo 760 tests、BFF 79 tests、前端 type-check/build 均通过。目标库 0013/0014 执行、备份恢复演练、灰度引用归零和 08 DROP 仍待发布门禁完成。

## 八、借鉴 Keycloak 能力对照（仅参考，不引入 Keycloak）

> Keycloak 的 Realm 在本系统概念上对应**租户 `tenant_info`**。下表"借鉴"指**用本项目自有表实现等价能力**，不代表引入 Keycloak 内核。

| Keycloak 能力 | 本项目落地（自有表/实现） | 优先级 |
|---|---|---|
| Realm 主体 | tenant_info（身份）；issuer/密钥/storage 留 Nacos；SSO 业务策略落 `tenant_sso_policy` | 现有/P4 |
| Client | sys_application + sys_application_client | 现有 |
| Client Scopes | sys_oauth_scope 全局目录 | P1 |
| 密钥轮换 Keys | Nacos（签名密钥引用）+ sys_application_client_secret（客户端密钥轮换） | P2 |
| 事件 Events | sys_auth_server_event | P3 |
| 暴力破解 Security Defenses | sys_application_security_policy + sys_client_auth_attempt | P3 |
| 会话 Sessions | Nacos（默认值/硬上限）+ `tenant_sso_policy`（租户启停与 idle/max）+ SsoSessionService | P4 |
| 令牌 Tokens | Nacos（TTL 默认值）+ sys_application_token_policy（per-app TTL 覆盖）+ 运行时撤销 | P4 |
| 邮件 Email | tenant_email_config（SMTP） | P3 |
| 用户资料声明映射 | sys_scope_claim_mapper + ProtocolClaimMapper SPI | P2 |
| 登录主题/页面模板 Themes | 本期使用内置统一模板；后续独立页面模板/品牌配置，不进入认证策略 | 后续 |
| 租户登录能力 | `tenant_login_policy`（允许登录方式、注册、密码重置、记住我）；不提供应用级登录策略覆盖 | P5 |
| 用户注册 User Registration | 暂缓（企业认证中心定位，弱场景） | — |

---

## 九、任务依赖关系（速查）

```
P0(ADR + spark-iam 契约 + 迁移演练) ─┬─> P1-T1(sys_oauth_scope) ─> P1-T2(scope 上限) ─> P1-T3(授权准入名单)
                                     ├─> P2-T1(多密钥契约)
                                     ├─> P3-T1(事件 SPI)
                                     └─> P4-T2(SSO resolver) / P4-T3(授权记录 SPI) / P4-T4(ACR、可信设备)
P1-T1(sys_oauth_scope + mapper) ─┬─> P2-T4(ProtocolClaimMapper)
                        └─> P4-T4(MFA min_acr)
P1-T4(详情页骨架) ───────┬─> P2-T1(密钥 Tab)
                        ├─> P3-T1(事件 Tab)
                        └─> P3-T2(安全策略 Tab)
P2-T1(密钥入库) ─> P2-T2(移除 Legacy) ─> P2-T3(client_policy)
P2-T3 ─> P4-T3(token/max_age，TTL 默认值从 Nacos 取)
P3-T3(邮件 SMTP) ─> P4-T4(MFA 升级)
P4-T2(租户 SSO) + P0(交互/issuer 边界) ─> P5-T1(租户页面 URL resolver 与前端路由)
P3-T3(邮件) + P4-T2(租户 SSO) ─> P5-T2(tenant_login_policy 与配置页)
```

可并行入口：P0 完成后，**P1-T1 与 P1-T4** 可同时启动；**P3-T3** 无前置，可与 P1/P2 并行。

---

## 十、数据迁移与兼容策略

### SQL 执行顺序

所有 SQL 存放在 `apollo-user-center/scripts/sql/`，按文件名前缀编号顺序执行：

| 序号 | 文件 | 类型 | 对应任务 | 依赖 |
---|---|---|---|---|
| 01 已执行 | `0001-spark-iam-integration` | DDL | 本分支改造：`sys_application_mfa` 加 `scene` 列、应用安全策略表、`sys_application.app_secret` 改可空；不创建旧应用登录策略表 | 无 |
| 02 已执行 | `0002-spark-iam-integration` | DML | 本分支改造：应用类型收敛为 server、master BFF 授权码 + PKCE S256、客户端配置收敛 | 01 |
| 03-07 已执行 | `0003-social-application-capability` | DDL+DML | 社交登录重构、应用能力 P1-P4；文件内按 Section 0003-0007 顺序执行 | 01 02 + P0 门禁 |
| 08 稳定期 | `0015-application-capability` | DDL | 删除已停用的 `sys_application_scope` 和已无运行时引用的 `sys_application_client.scopes`；不处理旧应用登录策略表 | 0013/0014 后验通过且 P1-P5 灰度稳定一个发布周期 |

> **不再维护 kingbase 方言脚本（2026-10-14 更新）**：Kingbase 库由 MySQL 结构一次性重建，旧的双库一一对应规则作废。唯一脚本口径见 [../../scripts/sql/README.md](../../scripts/sql/README.md) 与 `scripts/sql/v1/execution-manifest.json`。
> **关键约束**：04-07（应用能力 P1-P4）必须在 01-02（spark-iam 集成）之后执行，且 P0 的 ADR、spark-iam 兼容版本和迁移演练通过后才可执行。08 保留历史 0004 编号但属于稳定期清理，不能按文件名提前执行；存量库必须先完成 0013/0014，再在灰度稳定一个发布周期、备份完成、运行时引用归零后执行。

### 与本分支已有 DDL/DML 的冲突评估

本分支已执行的 `spark-iam-migration-ddl/dml` 与本次计划存在以下交叉点，已逐项评估并给出解决方式：

| 冲突点 | 本分支已有改动（01-02） | 本次计划改动（04-07） | 冲突类型 | 解决方式 |
|---|---|---|---|---|
| **C1: `sys_application_mfa` 结构** | 01 加了 `scene` 列 + 唯一索引 `uk_sys_application_mfa_app_scene(app_id, scene)` | 07 P4-T4 DROP `sms_status/email_status/totp_status` + ADD 三维模型列 | **顺序依赖**，非真冲突 | 07 的 SQL 明确标注"scene 列保留不动，只操作布尔列与新列"；唯一索引仍成立（app_id+scene 唯一）。三维列加在 scene 之后不影响索引 |
| **C2: `sys_application.app_secret` 可空** | 01 把 `app_secret` 从 NOT NULL 改为可空（`MODIFY COLUMN ... NULL`） | 05 P2-T1 建密钥轮换表、迁移 app_secret → `sys_application_client_secret` | **互补**，无冲突 | 本分支改可空正是为密钥轮换铺路（app_secret 可空 = 密钥不再绑死在 app 表）。P2 迁移读 app_secret 写入新表，迁移完成后 app_secret 可只读/移除 |
| **C3: 旧应用登录策略历史表** | 已执行旧版 0001 的目标库曾存在该表（theme_code、enabled_login_methods）；当前 0001 不创建 | P5-T2 直接启用租户级登录能力，并删除旧表及查询链路 | **直接初始化，不迁移** | 旧表已在存量库删除；0013 先补建结构，0014 为活跃租户直接初始化安全默认策略，完全不读取旧数据。管理员已存在的新策略保持不覆盖，后续环境无需再清理该表 |
| **C4: DML 已收敛 app_type=server、grant_types** | 02 把所有应用收敛为 server、master 授权码+PKCE、其余 refresh_token | 04 P1 迁移 scopes 字符串、05 P2 迁移密钥 | **数据前提**，非冲突 | 02 保证了 scopes 字段非空、app_secret 非空的前提条件（DML 有 blank_secret_count=0 校验），04 05 的迁移脚本可依赖此前提 |
| **C5: `sys_application_client.scopes` 字段** | 本分支未改此字段 | 04 P1 迁移数据到关联表、08 稳定期 DROP COLUMN | **本次计划内部分两步**，与本分支无冲突 | 04 只迁移，08 才清理；需等 P2-T2 代码切换、双读指标归零并确认无引用 |

**结论：无阻断性冲突。** 所有交叉点都是"本分支改动是本次计划的前提"（C1/C2/C4）或"本次计划内部两步走"（C5），按文件编号顺序执行即可。唯一需注意的是 C1 的 07（P4）——操作 `sys_application_mfa` 时必须保留 01 加的 `scene` 列和唯一索引。

1. **sys_application_scope**：P1 删除表对应代码、mapper、controller 和前端组件，但保留物理表到 08。08 执行前必须完成数据库备份、`rg "sys_application_scope"` 运行时引用归零和灰度观察；授权准入名单保留在 `sys_application_scope_user`，与 OAuth scope 无迁移关系。
2. **sys_application_client.scopes 字符串 → sys_application_client_scope 关联表**：迁移脚本按精确空白分隔拆分，逐项校验 scope 存在且启用；遇到未知/停用/重复 scope 必须使预检失败，不能静默跳过。迁移完成后运行时改读关联表；`scopes` 字段在 P2-T2 稳定且双读指标为零后由 08 删除，并删除对应实体字段与 DTO。
3. **sys_application.app_secret**：迁移期双读——新密钥首次生成后写入 `sys_application_client_secret(ACTIVE)`；认证路径在 spark-iam 多 verifier 契约发布前保留旧 verifier，P2-T2 切换后再使 app_secret 只读。
4. **配置迁移**：issuer / storage / 密钥 / PKCE 白名单 / client-auth 白名单 / production_mode 等保持由 **Nacos 配置中心**管理，无需迁移入库。`tenant_sso_policy` 不导入生产 seed；缺行即继承 Nacos SSO 默认值。上线 resolver 后再开放租户配置写入，避免先写策略但旧运行时不消费。
5. **sys_application_mfa 布尔列**：当前环境确认无生产有效 MFA 数据，旧三列（sms_status / email_status / totp_status）**不保留、不过渡**。07 执行前由 DBA 导出 `sys_application_mfa` 行数和三列非默认值计数，结果必须为零并随发布单归档；任一计数非零即停止 DROP，改走数据转换方案。

---

## 十一、风险与回滚

| 风险 | 影响 | 缓解 |
|---|---|---|
| 移除 LegacyAdapter 后 findByClientId 行为变化 | 登录中断 | P2-T2 前先用 ApolloRegisteredClientRepositoryTest + StageOneContractBoundaryTest 全绿；灰度切换 @Primary 实现 |
| 密钥轮换过渡期双密钥匹配 | 新旧密钥失效 | serverClient() 接受 hash 列表；RETIRING 状态明确过渡窗口 |
| spark-iam 契约尚未支持多密钥/授权记录 | 代码上线后能力不生效或认证中断 | P0 先发布兼容 SPI 和契约测试；authorization-server 仅在检测到目标版本后启用新路径 |
| MFA 三维改造向后不兼容 | 旧应用 MFA 失效 | 当前环境无生产有效 MFA 数据，07 前归档零数据预检；若不满足则停止 DROP 并切换数据转换方案；`urn:spark-iam:acr:mfa` 保留兼容 |
| Nacos 配置误判为热刷新 | issuer/签名器配置不一致 | P0 验证 Bean 生命周期；未实现刷新机制前按受控重启发布，并在发布后探测 discovery、ID Token、introspection issuer 一致性 |
| 租户 SSO 解析或隔离错误 | 跨租户复用会话、策略绕过或认证不可用 | SSO tenant 与 client tenant 强校验；resolver 有界缓存；无有效缓存 fail closed；禁用/缩短/跨租户 Cookie 契约测试 |
| 单 Cookie 无法并存多租户 SSO | 同浏览器切换租户时需重新认证 | 首期明确限制；需要并存时使用租户独立 AS host，后续再评审多租户会话容器 |
| 页面 tenant 与 interaction 所属 tenant 不一致 | 错误租户展示品牌/策略，形成跨租户交互风险 | tenant 只作为路由上下文；服务端从 client/interaction 解析可信租户，前端展示模型强校验，不一致立即终止 |
| 旧静态路径仍被当作认证入口 | 未携带租户的请求落入错误认证域 | 旧路径直接下线，返回 404/410 或迁移错误；新授权交互禁止生成旧路径 |
| 事件审计或 Redis 安全防御故障 | 授权链路被阻塞或失去安全可见性 | 事件异步有界队列 + 丢弃告警；Redis key 原子计数、明确故障策略、指标和演练 |

回滚原则：04-07 只做新增结构、兼容读写或经零数据预检的 MFA 列替换；每次发布前先备份、记录 precheck/postcheck 结果并保留旧代码路径的功能开关。08 才执行 `sys_application_scope` 和 `sys_application_client.scopes` 的破坏性清理，必须在一个发布周期稳定、运行时引用归零后执行。DROP 无法恢复业务数据，回滚依赖发布前数据库备份和对应的重建 SQL，不能仅靠重新 ADD COLUMN。

---

## 十二、P0 架构与迁移门禁

P0 的产出是可审计的 ADR、版本矩阵和迁移演练记录；任一项未通过，不进入 P1。

| ADR | 决策 | 已选方案 | 验收产物 |
|---|---|---|---|
| ADR-001 | 部署级配置生效方式 | Nacos 为配置源；issuer、签名器、SSO 默认/硬上限等启动期 Bean 默认受控重启生效，只有实现并测通专用刷新机制后才允许热更新 | 生命周期测试、发布/回滚步骤、issuer 一致性探针 |
| ADR-002 | 多密钥认证 | spark-iam 提供向后兼容的多 verifier SPI；旧版本保持单密钥路径 | spark-iam 版本、契约测试、旧/新密钥轮换集成测试 |
| ADR-003 | 授权服务器事件 | spark-iam 领域事件 SPI + authorization-server 持久化适配器，默认 no-op | 事件类型、correlation_id 传播、失败/丢弃指标测试 |
| ADR-004 | 租户 SSO 与 Cookie 语义 | Nacos 提供默认/硬上限，`tenant_sso_policy` 按 tenant 覆盖；新增兼容 `SsoSessionPolicyResolver`；tenant/client 强匹配；缩短、禁用、故障缓存和单 Cookie 语义按本文固化，不提供 per-app SSO timeout | resolver 契约测试、缓存/禁用/跨租户测试、会话 UI 原型 |
| ADR-005 | MFA/可信设备 | 定义 ACR 强度偏序、通道满足矩阵、可信设备凭证和撤销模型；当前零生产数据前提下允许直接替换旧布尔列 | 数据零值预检、MFA/撤销契约测试 |
| ADR-006 | 授权记录边界 | 按 app_id 的授权/令牌记录 SPI 与租户 SSO SPI 分离；撤销应用授权不等价于终止租户 SSO | SPI 契约、撤销范围与审计测试 |
| ADR-007 | Scope 声明映射 | `sys_scope_claim_mapper` 多行表替代 `claims_mapping` 逗号字符串；采用两层 SPI——`ClaimMapperConfigProvider`（配置层，apollo 实现，读 mapper 表返回 `ClaimMapperEntry` 列表）+ `ProtocolClaimMapperRegistry`（执行层，spark-iam 内置，按 scope ∩ tokenTarget ∩ consent 过滤并执行取值）；spark-iam 不直接依赖 apollo 表，通过 ConfigProvider SPI 解耦；首期 source_type 仅 USER_ATTRIBUTE/USER_PROPERTY/STATIC，EXPRESSION 待安全评审 | 两层 SPI 契约测试（ConfigProvider no-op + Registry 默认空集 + scope/tokenTarget/consent 过滤 + 三通道注入验证） |
| ADR-008 | 认证策略与页面模板分离 | `tenant_login_policy` 不保存主题色、Logo 或模板标识；本期使用内置统一模板，后续以独立页面模板/品牌配置扩展，模板解析不参与认证能力和授权判断 | 策略表无展示字段；模板配置独立版本、白名单、审计和回滚测试 |

### 跨仓库兼容矩阵

| 仓库 | P0 后最低能力 | 发布顺序 | 兼容策略 |
|---|---|---|---|
| `spark-iam` | 多 verifier SPI、授权事件 SPI、`SsoSessionPolicyResolver`、`ProtocolClaimMapper`、按 app_id 查询/撤销授权记录 SPI | 1 | SSO resolver 默认回退现有 Nacos 单值策略；ProtocolClaimMapper 默认 no-op 丢弃 custom claims；其他新 SPI 默认 no-op 或单值兼容，不破坏现有调用方 |
| `apollo-user-center` | 新表双读/双写、租户 SSO/授权记录 SPI 适配器、功能开关、管理 API | 2 | 未检测到目标 spark-iam 版本时禁止开放租户 SSO 写入口或启用新路径 |
| `spark-user-web` | 新详情页、平台 Scope 管理和策略表单 | 3 | 后端能力未就绪时 Tab 只读/隐藏，禁止提交半配置 |

## 十三、非功能、测试与发布门禁

### 非功能需求

- **性能**：以生产基线压测为准，RegisteredClient 查询、授权端点和令牌端点 p95 不得劣于基线 10%；新增关键查询必须通过 MySQL/Kingbase 的 `EXPLAIN` 复核索引命中。
- **可靠性**：迁移前完成可恢复数据库备份；04-07 的数据校验必须为零异常；08 仅在稳定一个发布周期后执行。认证核心链路的 RPO=0，RTO 沿用现有授权服务器发布规范。SSO 策略缓存必须有 TTL/版本并限制陈旧窗口，无有效值时 fail closed。
- **安全**：平台 Scope 写权限、密钥/SMTP 读取、授权准入名单修改均记录管理员审计；不记录 token、code、密钥或 SMTP 密文；JWK URI 受 HTTPS、网络和大小约束。
- **可观测性**：采集 RegisteredClient 拒绝原因、SSO 策略命中来源/缓存年龄/解析失败/tenant mismatch、密钥轮换/撤销、MFA step-up、事件写入丢弃、Redis 锁定故障、迁移异常计数；每项都有仪表盘与告警阈值。
- **容量**：P0 从生产采集峰值 RPS、授权记录量、事件日增量和租户数，填写容量基线及保留期；未填写前不得以“默认配置”上线事件审计清理任务。

### 测试与发布门禁

| 门禁 | 必测内容 | 通过条件 |
|---|---|---|
| 数据库演练 | MySQL/Kingbase 04-08、预检/后检、回滚演练、索引 EXPLAIN | 精确迁移、零未知 scope、无全表扫描、方言结果等价 |
| 协议契约 | OIDC scope/consent/claims、双密钥、private_key_jwt、租户 SSO resolver、`ProtocolClaimMapper`（默认 no-op + mapper 精确透出 + consent 门控）、`max_age`、ACR/MFA、撤销 | spark-iam 与 authorization-server 契约测试全绿 |
| 租户页面路由 | interaction client/tenant 解析、页面 Location allowlist、前端 tenant 一致性、旧路径下线、BFF master 与普通 OIDC Client | 新交互全部生成租户页面；跨租户/未知租户/可覆盖参数均拒绝 |
| 隔离与安全 | 授权准入名单精确三元组、SSO tenant/client 匹配、禁用/缓存故障/跨租户 Cookie、JWK SSRF、SMTP 密文、Redis 并发锁定 | 不发生越权、跨租户复用、泄露或计数绕过 |
| 灰度 | 双读/新路径开关、issuer 一致性、事件丢弃率、错误率与延迟 | 指标稳定一个发布周期，满足 NFR 后才允许 08 |

## 十四、里程碑与负责人

| 里程碑 | 包含任务 | 完成定义 | 目标日期 | 负责 | 工时(人日) |
|---|---|---|---|---|---|
| M0-P0 | ADR-001~008、契约与迁移演练 | 版本矩阵确认、SSO resolver/ProtocolClaimMapper/授权记录契约、策略与页面模板边界、Kingbase 重建演练（由 MySQL 结构一次性重建）、发布手册评审完成 | T+1 周 | 架构/授权服务器/spark-iam/DBA | 待估 |
| M1-P1 | P1-T1~T4 | scope 目录上线、独立详情页可访问、准入名单按 app/tenant 生效 | T+3 周 | 后端/前端/DBA | 待估 |
| M2-P2 | P2-T1~T4 | 目标 spark-iam 版本下密钥可轮换、LegacyAdapter 移除、ProtocolClaimMapper 按 scope 精确透出声明 | T+5 周 | spark-iam/后端/安全 | 待估 |
| M3-P3 | P3-T1~T3 | 事件/安全防御/邮件就绪且可观测 | T+7 周 | spark-iam/后端/运维 | 待估 |
| M4-P4 | P4-T2~T4 | 租户 SSO、per-app 令牌/授权记录和 MFA 分级稳定 | T+9 周 | spark-iam/后端/前端 | 待估 |
| M5-P5 | P5-T1~T2 | master 与业务租户认证页面按 interaction 正确分流；租户登录策略可配置并实时控制注册、忘记密码和记住我；旧路径下线且无 master 静态兜底 | M4 后 2-3 周 | authorization-server/spark-iam/前端 | 待估 |
| M6-清理 | 08 | P5 灰度稳定一个发布周期后清理旧结构 | M5 后一个发布周期 | 后端/DBA | 待估 |
