# 租户、部署配置与 MFA 策略设计

> 关联：[应用能力管理与授权服务器扩展方案.md](应用能力管理与授权服务器扩展方案.md)、[落地执行计划.md](../../implementation-plans/009-application-capability-management-execution-plan.md)。本文保留 Keycloak 能力对照，但不把 Realm 作为本系统实体或租户配置表。

## 一、Keycloak 能力的正确对照

本系统没有 Realm。`tenant_info` 是租户业务身份；授权服务器 issuer、密钥、存储模式等是部署级基础设施配置，由 Nacos 管理。SSO 是租户业务策略，落到窄表 `tenant_sso_policy`；这不等于恢复混合多类配置的 `tenant_realm_config` 或 `sys_tenant_config`。Keycloak 的 Realm 仅作能力对照。

| Keycloak 能力 | Apollo 落地 | 配置边界 | 阶段 |
|---|---|---|---|
| Realm 主体 | `tenant_info`（业务身份） | 不创建 Realm 实体 | 现有 |
| Realm 设置 / Keys | Nacos + 部署密钥服务 | 部署级；启动期项默认受控重启生效 | P0 验证 |
| Client | `sys_application` + `sys_application_client` | 客户端级 | 现有 |
| Client Scopes | `sys_oauth_scope` + `sys_application_client_scope` | 平台目录 + 客户端上限 | P1 |
| Client Scope mappings | 关联表 + 运行时目录校验 | 客户端级 | P1 |
| Events | spark-iam 事件 SPI + `sys_auth_server_event` | 运行时/运营 | P3 |
| Brute Force Detection | `sys_application_security_policy` + Redis 原子计数 | 客户端级 | P3 |
| Sessions | Nacos 默认/硬上限 + `tenant_sso_policy` + SsoSessionService | 部署级基线 + 租户级策略 | P0 契约 + P4 |
| Tokens / Authorization | token TTL 覆盖 + 按 app_id 的授权记录 SPI | 客户端级 | P4 |
| Email | `tenant_email_config` | 租户业务配置，密钥受保护 | P3 |
| User Profile | `sys_scope_claim_mapper` + `ProtocolClaimMapperRegistry`（两层 SPI） | scope 级 | P2 |

Nacos 的 `refresh-enabled` 只说明配置环境可以刷新；issuer、签名器和 SSO 默认/硬上限是否立即生效由 P0 生命周期测试决定。未实现专用刷新机制前，变更必须受控重启并验证 discovery、ID Token、introspection 的 issuer 一致。租户 SSO 行可运行时生效，但必须受 Nacos 硬上限约束。

### 1.1 SSO 配置与运行时边界

- 每个租户可独立设置 `enabled`、`idle_timeout_seconds`、`max_lifetime_seconds`；缺行继承 Nacos 默认值，客户端不可覆盖 SSO 生命周期。
- `sys_application_client_policy.default_max_age_seconds` 与 OIDC `max_age` 只控制认证新鲜度。触发重新认证不等于终止 SSO，也不得延长 SSO absolute expiry。
- spark-iam 需先增加通用 `SsoSessionPolicyResolver`，由 Apollo 在 create/resolve/touch 时按映射后的 `IdentityPrincipal.securityDomain` 解析策略，并在宿主侧强制 SSO 安全域与 RegisteredClient 租户一致。
- 策略调大不延长既有会话，调小可缩短/过期，禁用后下一次 resolve 拒绝复用；解析失败且无有效缓存时 fail closed。
- 当前单一 `__Host-spark-iam-sso` Cookie 只保证同一浏览器、同一授权服务器 host 下一个活动租户 SSO。跨租户请求要求重新认证；多租户并存需租户独立 host 或后续多租户会话容器。

## 二、MFA 策略模型

### 2.1 当前局限

现有 `sys_application_mfa` 是 `scene × {sms_status,email_status,totp_status}` 布尔矩阵，无法表示按高敏 scope 触发、按认证强度选择通道或可信设备记忆。

### 2.2 目标模型

MFA 包含两层持久化配置和一层请求级触发语义：

1. **部署级基础设施**：全局默认开关和密钥服务引用留在 Nacos/部署密钥服务，不按租户入库。
2. **应用级策略**：`sys_application_mfa` 每条记录表示 `(scene, trigger condition, channel priority, target ACR)`；可选可信设备策略指向独立凭证存储。
3. **请求级触发**：客户端以 `acr_values` 请求认证等级；高敏 scope 的 `min_acr` 也可触发 step-up。

| 字段 | 含义 | 校验 |
|---|---|---|
| `scene` | 触发业务场景 | 保留现有唯一键 `(app_id, scene)` |
| `trigger_mode` | `ALWAYS` / `ON_SENSITIVE` / `ON_HIGH_ACR` | 与 trigger_scopes/target_acr 一致 |
| `trigger_scopes` | 命中的高敏 scope | 每项必须存在于全局目录并有权限绑定 |
| `channel_priority` | 认证通道优先级 | 仅在满足目标 ACR 的通道中选择，禁止静默降级 |
| `target_acr` | 要达到的认证等级 | 必须属于 P0 固化的 ACR 偏序 |
| `remember_device` / `remember_ttl` | 是否允许可信设备 | 依赖可撤销、仅存 hash 的可信设备凭证 |
| `enabled` | 整条规则开关 | 默认安全值由策略决定 |

### 2.3 ACR 与通道

| ACR 值 | 含义 | 最低通道要求 |
|---|---|---|
| `urn:spark-iam:acr:pwd` | 单因素 | 密码 |
| `urn:spark-iam:acr:mfa` | MFA，兼容既有语义 | 由 P0 通道矩阵定义 |
| `urn:spark-iam:acr:mfa-strong` | 强 MFA | TOTP、硬件凭证或后续通过评审的抗钓鱼通道；SMS-only 不满足 |

P0 必须将每个通道对应的 `amr`、可满足 ACR 和降级规则写入 ADR；策略求值器只能选择满足 `target_acr` 的候选通道。

## 三、Scope、ACR 与 Claim 边界

| 概念 | 职责 | 控制方 |
|---|---|---|
| scope | 客户端请求的数据/权限 | 客户端请求，服务端校验目录与客户端上限 |
| `acr_values` | 客户端请求的认证等级 | 客户端请求，服务端策略决策 |
| `amr` / `acr` / `auth_time` | 本次认证实际方法、等级和时间 | 服务端签发 |
| `mfa_enabled` / `mfa_factors` | 用户 MFA 绑定状态 | 服务端仅在 `mfa_status` + consent 时签发 |

`mfa` 不是“用户已启用 MFA”的证明，而是为旧客户端提供的自定义触发器；主路径是 OIDC `acr_values`。`profile` 只携带标准 profile claims，不承载 MFA 绑定状态。

高敏业务 scope 可设 `min_acr`，例如 `transfers:write → urn:spark-iam:acr:mfa`。授权服务器在请求该 scope 时判断当前认证等级，不足则进入同一 MFA 决策路径。

## 四、数据与实施约束

当前环境没有生产有效 MFA 数据，因此 07 可在发布前完成以下预检后直接删除旧布尔列：

1. `sys_application_mfa` 总行数和三列非默认值计数均为零。
2. DBA 导出结果并附在发布单。
3. 任一计数非零则停止 DROP，改为将单通道记录转换为 `channel_priority` 的迁移方案。

实施顺序为 P0（ACR/可信设备/契约决策）→ P1（scope min_acr）→ P3（Email MFA）→ P4（策略求值器和表结构）。完整验收、灰度和回滚规则以 [落地执行计划](../../implementation-plans/009-application-capability-management-execution-plan.md) 为准。
