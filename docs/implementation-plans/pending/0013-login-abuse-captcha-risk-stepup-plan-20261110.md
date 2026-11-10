# 登录防滥用、CAPTCHA 与高风险 Step-up 实施方案

- 编号：pending **0013**
- 日期：2026-11-10
- 状态：**评审稿；只做方案，不启动代码、数据库、配置或前端改造**
- 关联计划：
  - [0008 风险观察与自适应认证实施计划](0008-risk-adaptive-authentication-plan-20261019.md)：长期风险引擎与自适应认证总方向；
  - [0011 安全修复总计划](0011-security-remediation-plan-20261105.md)：安全治理背景；
  - [047 公开注册、验证码与密码重置安全实施计划](../047-public-registration-security-plan-20261019.md)：已选定 ALTCHA 自托管挑战方案，可评估复用；
  - SparkIAM 登录锁定实现：`iam-web-core` / `iam-redis-spring-web` / Apollo `AdministrationCredentialVerificationAuthenticator`。

> 本文是评审稿。文中所有表、字段、接口、配置键、Redis key 和前端契约都是方案草案，未冻结，不得直接作为实施依据。

---

## 1. 背景与问题

当前 SparkIAM 已有基于应用安全策略的密码失败保护：

1. Redis 记录 `tenant + app + username hash` 维度的失败；
2. 达到阈值后写入 lock key；
3. Redis TTL 到期自动解锁；
4. 用户主表不承载临时锁定状态。

该机制适合防止单账号持续暴力破解，但不能解决以下问题：

1. 攻击者轮换大量用户名，每个用户名只尝试一到两次，绕过单账号阈值；
2. 攻击者使用多 IP / 大型出口 / 代理池做密码喷洒；
3. 没有 CAPTCHA / 人机验证层，无法提高自动化成本；
4. 没有高风险账号维度的条件性 Step-up 策略；
5. `sys_application_verification_policy.trigger_mode = ALWAYS` 是应用级策略，会让该应用所有密码登录用户都进入 2FA，不符合“只对高风险账号”的目标。

同时，2FA 能力不能按一个全局默认方式统一假设：

- **Spark User Web** 当前已支持 TOTP 绑定与验证，可作为 SparkIAM 控制台 / 用户中心场景的方法之一；
- **Apollo IAM Server / G 端业务侧**没有可承接的等价前端，且业务侧明确不会使用身份验证器 App，因此 **TOTP 不能作为 Apollo/G 端 Profile 的默认或兜底 MFA 方法**。

因此本方案必须区分部署 Profile 和方法能力，不能把 Spark Portal 的 TOTP 能力直接推广到 Apollo/G 端。

---

## 2. 目标与非目标

### 2.1 目标

| 编号 | 目标 |
| --- | --- |
| G1 | 达到失败阈值的那一次请求立即返回 `account_locked`，而不是等下一次请求才命中锁 |
| G2 | 增加独立于单账号锁定的 IP / 子网 / 全局防滥用维度 |
| G3 | 引入 CAPTCHA / 人机挑战策略，优先提高自动化攻击成本，而不是无条件长锁用户 |
| G4 | 支持高风险账号条件性 Step-up，普通账号不因高风险策略被全量强制 2FA |
| G5 | 按部署 Profile 声明可用 MFA 方法；Apollo/G 端默认排除 TOTP，并优先使用 SMS OTP |
| G6 | 保持用户主表只表达账号生命周期和管理员禁用状态，不承载风控临时锁 |
| G7 | 审计保留内部原因，协议响应保持统一安全语义 |
| G8 | Spark User Web 管理端支持登录防滥用策略、CAPTCHA 策略、高风险账号 Step-up 策略管理 |
| G9 | 管理端支持账号锁定审计查询、当前锁定视图和受控解锁 |

### 2.2 非目标

| 项目 | 说明 |
| --- | --- |
| 不直接把风控锁写入 `sys_users.status` | 该字段只表达管理员禁用 / 启用 |
| 不新增永久全局账号锁 | 避免攻击者通过少量失败造成大范围拒绝服务 |
| 不假设 Apollo/G 端可使用 TOTP | 该 Profile 明确不使用身份验证器 App |
| 不在本计划内实现完整风险引擎 | 长期自适应认证仍归入 pending 0008 |
| 不用 CAPTCHA 替代 MFA | CAPTCHA 是抗自动化层，不是身份因子 |
| 不承诺第三方 CAPTCHA 供应商 | 公开注册已选 ALTCHA 自托管方案，本计划建议优先评估复用，商业 CAPTCHA 只作为后续可扩展 Provider |

---

## 3. 当前能力与约束

### 3.1 当前密码失败保护

当前实现按以下维度计数：

```text
tenant_id + app_id + username_hash
```

关键事实：

| 项 | 当前状态 |
| --- | --- |
| 单用户名失败阈值 | 已有 |
| Redis 滑动窗口 | 已有 |
| Redis TTL 自动解锁 | 已有 |
| 已锁定短路 BCrypt | 方案中要求；当前分支存在待评审改动，未提交 |
| 阈值命中立即返回 locked | 未实现；当前语义是下一次请求才命中锁 |
| IP / 子网失败阈值 | 未实现 |
| 应用 / 租户全局失败阈值 | 未实现 |
| 登录 CAPTCHA | 未实现；公开注册/重置已有 ALTCHA 方案，登录未接入 |
| 用户级高风险 MFA | 未实现 |
| 应用级 MFA `ALWAYS` | 已有，但会导致全量用户 2FA，不适合高风险定向场景 |

### 3.2 前端与 MFA 方法约束

| 部署 Profile | 认证页 / 用户中心 | TOTP | 说明 |
| --- | --- | --- | --- |
| SparkIAM / Spark User Web | `spark-user-web` | 可用 | 已有 TOTP 设置、二维码绑定和验证交互 |
| Apollo IAM Server / G 端 | 当前无等价维护前端；业务侧不使用身份验证器 App | **不可用** | 不得把 TOTP 配置为默认、兜底或唯一高安全方法；高风险验证优选 SMS OTP |

方法可用性必须由三个条件共同决定：

1. 后端验证器与凭据存储可用；
2. 前端能完成绑定和验证交互；
3. 业务部署允许该认证方式。

任一条件不满足，策略不得向该 Profile 下发该方法。

例如 Apollo/G 端 Profile 不能返回：

```text
allowed_methods = TOTP,SMS_OTP,...
default_method = TOTP
```

除非该 Profile 显式具备 TOTP 前端、后端凭据和业务授权。

---

## 4. 威胁模型

### 4.1 单账号暴力破解

```text
alice / password1
alice / password2
alice / password3
...
```

现有用户名维度锁定可以覆盖。

### 4.2 用户名轮换 / 密码喷洒

```text
alice   / password1
bob     / password1
carol   / password1
david   / password1
...
```

单用户名阈值无法覆盖，因为每个标识只失败一次或几次。

### 4.3 分布式密码喷洒

攻击者同时使用大量 IP。单 IP / 子网规则仍可能不足。

需要依赖：

1. 应用 / 租户全局失败率；
2. CAPTCHA；
3. 可选设备或环境信号；
4. 安全告警与人工处置。

### 4.4 锁定拒绝服务

攻击者可以对任意真实用户故意输错 N 次，把用户锁住。

缓解方式：

1. 普通应用优先触发 CAPTCHA，而不是直接长锁；
2. 锁定 TTL 不宜过长；
3. 高敏感应用可采用更严格阈值；
4. CAPTCHA 通过后不等于清空用户名锁，是否清空需设计评审；
5. 管理员可手动解锁。

### 4.5 账号枚举

所有自动化层判断不得依赖“用户是否存在”。

CAPTCHA、IP 限流、全局限流的触发规则应基于：

```text
interaction_id
trusted client IP
subnet
app / tenant 失败率
```

不应基于账号是否存在、是否绑定 MFA、是否高风险。

高风险账号 2FA 只能在密码验证成功后触发，否则会泄露账号安全状态。

---

## 5. 总体架构

目标分为四层，不合并成一个万能开关：

```text
Layer 1  Credential Lockout
         单账号 / 单凭据标识失败锁定

Layer 2  Login Abuse Protection
         IP / 子网 / 应用 / 租户维度限流与自适应 CAPTCHA

Layer 3  Deployment Capability Profile
         按 Spark Portal / Apollo G 端声明可用认证与 Step-up 方法

Layer 4  Risk Step-up
         密码成功后，按用户风险和应用策略决定是否要求第二因子或阻断待审查

Layer 5  Admin Control Plane
         Spark User Web 管理登录防滥用策略、CAPTCHA 策略、高风险账号策略、
         查看当前锁定与历史审计，并执行受控解锁
```

决策顺序：

```text
1. CAPTCHA / Abuse Protection
2. 密码校验
3. 失败：计数并可能锁定
4. 成功：评估用户 / 应用 / 风险策略
5. 需要时返回 verification_required 或 enrollment_required
6. 全部通过后才签发授权结果
```

认证运行面与 Spark User Web 管理面分离：

```text
登录运行面：只消费策略和 Redis/审计状态
管理面：维护策略、查看锁定、执行受控解锁
```

管理面不能直接改写 `sys_users.status` 来表达临时锁；管理员禁用仍走既有用户生命周期。

---

## 6. Phase 1：阈值命中立即锁定

### 6.1 现状

当前 `recordFailure()` 没有向调用方表达“这次失败是否触发锁”。

因此第 N 次失败流程是：

```text
Redis Lua 写入 lock
Java 侧继续返回 invalid_credentials / user_not_found
下一次请求才命中 lock
```

目标行为：

```text
第 N 次失败：
Redis Lua 写入 lock
Java 侧立即返回 account_locked
第 N+1 次请求继续直接命中已锁定短路
```

### 6.2 接口草案

`AttemptProtection.recordFailure()` 的返回值需要扩展。

推荐使用显式枚举：

```java
enum FailureOutcome {
    RECORDED,
    LOCK_TRIGGERED
}
```

`recordFailure()` 返回：

```java
FailureOutcome recordFailure();
```

不推荐只返回 boolean，原因是后续可能需要表达：

```text
RECORDED
LOCK_TRIGGERED
ALREADY_LOCKED
AUDIT_FAILED_BUT_LOCKED
```

不过枚举值集合需在实施设计评审时冻结。

### 6.3 认证器行为

所有计入失败的分支，在 `recordFailure()` 返回 `LOCK_TRIGGERED` 后，统一返回：

```text
account_locked
```

包括：

| 分支 | 对外结果 |
| --- | --- |
| 密码不匹配 | `account_locked` |
| 用户不存在 | `account_locked` |
| 密码正确但租户不匹配 | `account_locked` |
| 密码正确但账号停用 | `account_locked` |

这样可避免第 N 次失败泄露真实原因。

### 6.4 审计与响应分离

对外响应：

```text
error = account_locked
文案 = 登录尝试次数过多，为保护账号已临时限制登录，请约 N 分钟后重试。
```

内部审计仍应尽量保留真实失败分类：

```text
PASSWORD_MISMATCH
USER_NOT_FOUND
TENANT_MISMATCH
ACCOUNT_DISABLED
```

审计属于内部安全事件，不进入协议响应。

### 6.5 Phase 1 测试

| 场景 | 期望 |
| --- | --- |
| 第 N-1 次失败 | 返回通用凭据错误 |
| 第 N 次失败达到阈值 | 立即返回 `account_locked` |
| 第 N+1 次任意密码 | 已锁定短路，返回 `account_locked` |
| 已锁定请求 | 不读取用户、不执行 BCrypt |
| 阈值命中 | 认证尝试审计仍可保留内部原因 |
| Redis 写入失败 | fail-closed，不允许无保护认证 |
| Redis 读取失败 | fail-closed |

---

## 7. Phase 2：登录防滥用策略

### 7.1 新增策略表草案

表名草案：

```text
sys_login_abuse_policy
```

字段草案：

| 字段 | 说明 |
| --- | --- |
| `tenant_id` | 租户 |
| `app_id` | 应用 / client |
| `enabled` | 是否启用 |
| `ip_failure_threshold` | 单 IP 失败阈值 |
| `ip_window_seconds` | 单 IP 统计窗口 |
| `ip_action` | `CAPTCHA` / `DELAY` / `DENY` |
| `ip_block_seconds` | 可选临时阻断时长 |
| `subnet_failure_threshold` | 子网失败阈值 |
| `subnet_window_seconds` | 子网统计窗口 |
| `subnet_action` | 建议 `CAPTCHA`，避免直接长封禁 |
| `global_failure_threshold` | 应用 / 租户全局失败阈值 |
| `global_window_seconds` | 全局统计窗口 |
| `global_action` | `CAPTCHA` / `DELAY` / `DENY` |
| `captcha_mode` | `OFF` / `ALWAYS` / `AFTER_FAILURES` / `ADAPTIVE` |
| `captcha_provider` | `IMAGE` / `ALTCHA` / 后续可扩展；Apollo/G 端优先 `IMAGE` |
| `observation_mode` | 观察模式只记录不阻断 |

具体字段、索引、默认值在实施设计冻结。

### 7.2 Redis 计数维度

建议新增独立计数维度：

| 维度 | Key 逻辑 | 用途 |
| --- | --- | --- |
| 单凭据标识 | 已有：`tenant + app + username hash` | 单账号暴力破解 |
| 单 IP | `tenant + app + trusted client ip hash` | 同一 IP 对多个用户名喷洒 |
| 子网 | IPv4 `/24`，IPv6 `/64` | 对抗单 IP 轮换，但注意 NAT 误伤 |
| 应用全局 | `tenant + app + global` | 检测应用失败突增 |
| 租户全局 | `tenant + global` | 检测跨应用喷洒 |

所有维度必须使用 Redis TTL，不落用户主表。

### 7.3 IP 解析约束

在反向代理场景中，客户端 IP 只能来自可信代理链。

必须满足：

1. 明确受信任代理列表；
2. 从可信代理链解析真实客户端地址；
3. 不信任任意 `X-Forwarded-For`；
4. 记录解析策略版本；
5. 不能将代理 IP 误当成所有用户的同一客户端 IP。

### 7.4 动作设计

| 维度 | 推荐动作 |
| --- | --- |
| 单用户名 | 达到阈值后 `LOCK` |
| 单 IP | 先 `CAPTCHA`，严重时可 `DENY` |
| 子网 | 优先 `CAPTCHA`，慎用长封禁 |
| 应用全局 | `CAPTCHA` + 告警 |
| 租户全局 | `CAPTCHA` + 告警，必要时限流 |

不建议首个异常就长封禁大子网或全局登录，容易造成拒绝服务。

### 7.5 CAPTCHA Provider

需要区分既有实现和可复用程度：

#### 方案 A：IMAGE / Data Gateway 兼容模式

`data-gateway` 已有登录图形验证码实现：

| 项 | data-gateway 现状 |
| --- | --- |
| 获取 | `GET /oauth/captcha` |
| 展示 | 服务端渲染 120x42 图像，Base64 返回 |
| 存储 | Redis，5 分钟 TTL |
| 提交 | 登录请求携带 `captchaKey` + `captchaCode` |
| 消费 | 登录验证时删除 Redis key，避免同一个验证码反复尝试 |
| 字符 | 4 位，去除易混淆字符 |

这套实现的优势是 G 端和运维侧已有使用习惯，交互简单，无第三方依赖，适合 Apollo/G 端登录挑战第一阶段。

但不能直接照搬到 SparkIAM OAuth/OIDC interaction 流程，需要做以下安全增强：

| 现状缺口 | 登录挑战适配要求 |
| --- | --- |
| key 未绑定登录上下文 | 必须绑定 `interaction_id`、tenant、client、action |
| key 未绑定客户端环境 | 增加 trusted client IP hash 或浏览器绑定摘要 |
| Redis 存储验证码原文 | 建议只存摘要 |
| 无签发限流 | 按 interaction、IP、租户限流，防止刷图 |
| 4 位熵有限 | 可升级 5 位，或只在失败/风险命中后触发 |
| 图片识别可访问性弱 | 内网/G 端可接受；公网需评估替代或辅助方案 |

推荐抽象为 `LoginChallengeProvider`，`IMAGE` 是第一个实现，保持与 data-gateway 交互习惯兼容。

#### 方案 B：ALTCHA / 商业 CAPTCHA 扩展

公开注册与密码重置已选定 ALTCHA 自托管方案。登录挑战可在 Provider 抽象后并列接入，用于公网或更高风险场景。

登录挑战不能直接复用注册流程的 flow 绑定：

| 项 | 公开注册现状 | 登录挑战要求 |
| --- | --- | --- |
| 协议 | ALTCHA 自托管 | 可复用 |
| 绑定 | 公开流程 ID / action | OAuth/OIDC `interaction_id` + tenant + client + action |
| 消费 | 一次性消费 | 一次性消费 |
| 失败 | fail-closed | fail-closed |
| 前端 | 注册/重置页求解器 | 登录页需要独立接入 |

建议第一阶段按 Profile 分离：

| Profile | CAPTCHA 优先方案 |
| --- | --- |
| Apollo/G 端 | `IMAGE` / Data Gateway 兼容模式 |
| Spark Portal / 公网暴露面 | `ALTCHA`，必要时评估商业 Provider |

### 7.6 CAPTCHA 契约原则

服务端必须校验：

1. challenge 未过期；
2. token / solution 一次性；
3. 绑定 `interaction_id`；
4. 绑定 tenant；
5. 绑定 client / app；
6. 绑定 action，例如 `LOGIN_PASSWORD`；
7. 绑定可信客户端 IP 或 IP hash；
8. challenge / solution 不写入日志。

服务不可用时：

```text
如果策略要求 CAPTCHA，则 fail-closed；
如果策略为观察模式，只记录不阻断。
```

---

## 8. Phase 3：高风险 Step-up 与部署 Profile

### 8.1 策略分层

不能只依赖应用级 `ALWAYS`。

建议采用四层策略，取最强约束：

```text
1. 租户默认策略
2. 应用策略
3. 用户安全策略
4. 实时风险策略
```

应用级 `ALWAYS` 表示：

```text
该应用所有密码登录用户都必须 2FA
```

用户级策略表示：

```text
该账号按风险或管理员要求触发 Step-up
```

两者用途不同，不能互相替代。

### 8.2 用户级策略表草案

表名草案：

```text
sys_user_security_risk_policy
```

字段草案：

| 字段 | 说明 |
| --- | --- |
| `tenant_id` | 租户 |
| `user_id` | 用户 |
| `mode` | `INHERIT` / `OFF` / `WHEN_RISK` / `ALWAYS` |
| `risk_level` | `NONE` / `LOW` / `MEDIUM` / `HIGH` / `CRITICAL` |
| `reason_code` | 管理员标记 / 异常登录 / 密码风险 / 权限提升 |
| `allowed_methods` | 该 Profile 可用方法 |
| `default_method` | 默认方法 |
| `effective_from` | 生效时间 |
| `effective_until` | 失效时间 |
| `source` | `ADMIN` / `RULE_ENGINE` / `RISK_ENGINE` |

该表不是用户主表字段，而是独立安全策略表。

### 8.3 风险输入

第一版应只使用确定性规则，避免未验证模型自动阻断：

| 风险输入 | 说明 |
| --- | --- |
| 管理员标记 | 显式高风险账号 |
| 最近密码重置 | 重置后一段时间加强验证 |
| 新设备 / 新 IP | 需要可信设备模型，第一阶段可暂缓 |
| 异常 ASN / 数据中心 IP | 第二阶段可引入 |
| 应用失败率突增 | 来自 Phase 2 |
| 敏感 scope | 可复用现有 `ON_SENSITIVE` 思路 |
| 高权限账号 | 平台管理员、租户管理员、敏感角色 |

复杂模型、机器学习规则、长期设备信任仍归入 pending 0008。

### 8.4 Step-up 触发时机

高风险账号 2FA 必须在密码验证成功后触发。

流程：

```text
1. CAPTCHA / IP 防滥用检查
2. 密码校验
3. 密码错误：统一返回 invalid_credentials
4. 密码正确：读取部署 Profile、应用策略、用户策略、风险状态
5. 需要时返回 verification_required
6. 无可用方法：返回 enrollment_required
7. 完成后才进入授权结果
```

不能在密码校验前返回：

```text
该账号是高风险账号
该账号已开启强制 2FA
```

否则会泄露账号存在或账号安全状态。

### 8.5 部署 Profile

建议抽象两个初始 Profile：

#### A. Spark Portal Profile

承载系统：

```text
SparkIAM Server + Spark User Web
```

可用方法可包含：

```text
TOTP
WEBAUTHN / PASSKEY
SMS_OTP
RECOVERY_CODE
```

TOTP 可作为高风险 Step-up 方法之一。

#### B. Apollo / G 端 Profile

约束：

1. 业务侧不使用身份验证器 App；
2. 当前 Apollo IAM Server 没有等价维护前端；
3. TOTP 不可用。

该 Profile 默认排除：

```text
TOTP
```

可选方法必须按部署实际能力重新评审：

| 方法 | 是否可作为 Apollo/G 端 Step-up | 前置条件 |
| --- | --- | --- |
| TOTP | 默认不可用 | 明确排除 |
| SMS OTP | 需业务确认 | 短信通道、手机号可信绑定、成本与可达性 |
| Email OTP | 需业务确认 | 邮箱可信绑定、投递供应商、时效 |
| WebAuthn / 安全密钥 | 需单独评审 | 浏览器、终端形态、G 端设备策略、前端支持 |
| 企业证书 / UKey | 需单独评审 | 现有企业认证与终端能力 |
| IP / 内网边界 | 可作为准入控制 | 可信网络边界明确 |

补充约束：

```text
Apollo/G 端高风险验证优选 SMS OTP；
TOTP 不作为候选。
```

### 8.6 Apollo/G 端高安全兜底策略

如果 Apollo/G 端 Profile 没有任何可用第二因子，不能静默回落到 TOTP。

候选兜底策略：

| 策略 | 说明 | 适用 |
| --- | --- | --- |
| CAPTCHA + IP 边界 | 作为抗自动化和准入控制 | 所有高风险登录；有明确内网边界时更强 |
| SMS OTP | G 端优选第二因子 | 短信通道、可信手机号、模板和频控可用 |
| Email OTP | 备选 | 邮箱可信绑定、投递供应商、时效 |
| WebAuthn 安全密钥 | 需要单独评审 | 未来增强 |
| 临时阻断待审查 | 密码正确但账号高风险时拒绝登录，要求管理员处理 | SMS/Email 不可用或投递失败时的兜底 |
| 管理员解锁 / 审核登录 | 登录请求生成待审核事件，管理员确认后才放行 | 需要新增产品流程，不在第一阶段 |

重要原则：

```text
高风险账号没有可用第二因子时，系统必须 fail-closed，
不得静默允许密码登录，也不得用 TOTP 兜底。
```

优先顺序建议：

```text
1. CAPTCHA / IP 边界：所有高风险登录默认启用；
2. SMS OTP：Apollo/G 端首选第二因子；
3. Email OTP：SMS 不可用时的备选；
4. WebAuthn / UKey / 企业证书：后续增强；
5. 临时阻断待审查：无可用第二因子或验证通道失败时的兜底。
```

SMS OTP 必须满足以下前置条件后才可下发：

1. 用户存在可信、已验证手机号；
2. G 端业务接受短信验证方式；
3. 短信投递通道和模板可用；
4. 有频控、冷却时间和投递失败处理；
5. 验证码一次性、短 TTL、限尝试次数；
6. 手机号在日志和响应中脱敏。

#### 8.6.1 Data Gateway SMS 能力评估

`data-gateway` 已具备可复用的短信验证码能力：

| 项 | data-gateway 现状 |
| --- | --- |
| 开放契约 | `DataSmsOperations.sendVerificationCode(tenantId, mobile, smsType)` |
| MFA 模板 | `SmsTemplateEnum.MFA_SMS`，描述为“双因子验证码” |
| 验证码 | 6 位数字 |
| 频控 | 同一手机号 1 分钟内限制 1 条 |
| 缓存 | 发送成功后按租户、手机号、模板类型缓存验证码 |

它符合 G 端“优选短信验证”的方向，但不建议直接照搬登录 MFA 场景，需做以下增强：

| data-gateway 现状或风险 | 登录 Step-up 适配要求 |
| --- | --- |
| 验证码缓存按手机号 + 模板类型定位 | 还需绑定 interaction、subject、client/app 和 challenge ID |
| 验证码 TTL 1 分钟 | 登录 Step-up 可评审 2~5 分钟；提交失败需限尝试次数 |
| 服务日志记录验证码明文 | 必须移除；只记录手机号哈希/摘要和结果 |
| 短信记录保存模板参数与渲染内容，可能包含验证码明文 | 保存摘要或脱敏内容，不保存可登录凭证 |
| 缓存和记录按手机号维度 | 增加 5 次失败作废、冷却期与异常告警 |
| 当前能力偏开放接口语义 | Apollo/G 端登录应通过受控应用服务端口调用，不把开放 API 暴露给前端 |

实施上建议定义 `RiskStepupSmsSender` / `RiskStepupSmsVerifier` 端口：

```text
发送：tenant + interaction + subject + mobile hash + challenge
校验：interaction + subject + challenge + code
失败：一次性或限次数消费
供应商：优先适配 data-gateway 的 MFA_SMS 能力
```

若目标部署已接 data-gateway，可由 Apollo 侧适配其 SDK / 开放接口；若目标部署使用 SparkIAM 租户短信通道，则由 SparkIAM 短信端口承载。无论哪种通道，协议契约和失败语义必须一致。

### 8.7 策略能力投影

后端下发 Step-up 方法前，必须做方法能力过滤。

条件包括：

```text
部署 Profile
前端渲染能力
后端验证器
用户已绑定凭据
租户 / 应用策略
业务是否允许
```

例如 Apollo/G 端 Profile：

```text
后端可能支持 TOTP
但前端不支持
且业务不使用身份验证器 App
=> 不得下发 TOTP
```

如果过滤后没有任何方法：

```text
高风险 + 无可用方法
=> enrollment_required 或 BLOCK_REVIEW
=> 不得静默放行
```

具体选择需要评审冻结。

---

## 9. 观测、账号锁定审计与管理端能力

### 9.1 事件类型草案

建议使用既有观测 / 审计管道记录以下事件：

| 事件 | 说明 |
| --- | --- |
| `CREDENTIAL_FAILURE_RECORDED` | 凭据失败计数 |
| `CREDENTIAL_LOCK_TRIGGERED` | 本次失败触发锁 |
| `CREDENTIAL_LOCKED_REQUEST` | 已锁定期间收到请求 |
| `LOGIN_ABUSE_IP_THRESHOLD` | IP 维度命中 |
| `LOGIN_ABUSE_SUBNET_THRESHOLD` | 子网维度命中 |
| `LOGIN_ABUSE_GLOBAL_THRESHOLD` | 应用 / 租户全局命中 |
| `LOGIN_CAPTCHA_REQUIRED` | 要求 CAPTCHA |
| `LOGIN_CAPTCHA_PASSED` | CAPTCHA 通过 |
| `LOGIN_CAPTCHA_FAILED` | CAPTCHA 失败或重放 |
| `RISK_STEPUP_REQUIRED` | 高风险账号要求 Step-up |
| `RISK_STEPUP_PASSED` | Step-up 通过 |
| `RISK_STEPUP_BLOCKED` | 无可用方法，阻断待审查 |

因为管理端需要回答“这个账号为什么被锁定、什么时候解锁、由谁处理”，仅靠 Redis 当前 TTL 不够。
建议新增最小化账号锁定审计表，运行期锁定仍以 Redis 为事实源。

### 9.1 账号锁定审计表草案

表名草案：

```text
sys_account_lock_audit
```

字段草案：

| 字段 | 说明 |
| --- | --- |
| `id` | 审计主键 |
| `tenant_id` | 租户 |
| `app_id` | 应用 / client |
| `identifier_hash` | 用户名摘要，不保存原始用户名 |
| `subject_id` | 已知用户 ID；未知主体为空 |
| `trigger_dimension` | `USER` / `IP` / `SUBNET` / `GLOBAL` |
| `reason_code` | `PASSWORD_MISMATCH` / `USER_NOT_FOUND` / `TENANT_MISMATCH` / `ACCOUNT_DISABLED` |
| `attempt_count` | 触发时的窗口内失败次数 |
| `window_seconds` | 统计窗口 |
| `lock_duration_seconds` | 锁定时长 |
| `locked_at` | 锁定时间 |
| `expires_at` | Redis TTL 预计过期时间 |
| `status` | `ACTIVE` / `EXPIRED` / `UNLOCKED` |
| `unlocked_at` | 管理员解锁时间；自然过期可为空 |
| `unlocked_by` | 解锁管理员；自然过期为空 |
| `unlock_reason_code` | `ADMIN_UNLOCK` / `TTL_EXPIRED` / `SUCCESS_LOGIN` |
| `created_at` / `updated_at` | 审计记录时间 |

说明：

1. Redis lock key 是运行期锁的事实源；
2. 审计表负责回答“为什么锁、何时锁、何时过期、谁处理”；
3. `status` 只用于管理端查询和统计，不能反向驱动登录判定；
4. 未知主体只保存 `identifier_hash`，不保存原始用户名；
5. 已知用户可在查询时按权限关联用户，展示脱敏账号。

审计写入失败不应阻断 Redis 锁定状态转换，但必须打安全告警。如果评审认为锁定审计必须强一致，可改为本地事件 + outbox；该取舍需在 Phase 0 决策。

### 9.2 事件类型草案

### 9.3 事件字段要求

安全事件应包含：

```text
tenant_id
app_id / client_id
interaction reference / hash
identifier hash
trusted client ip / ip hash
dimension：USER / IP / SUBNET / GLOBAL
threshold
window
action
outcome
reason_code
```

不得记录：

```text
明文密码
明文用户名
CSRF token
CAPTCHA solution
授权码 / token
```

### 9.4 指标

建议输出指标：

| 指标 | 用途 |
| --- | --- |
| credential failure count by tenant/app | 基础失败率 |
| credential lock count | 锁定压力 |
| distinct username hash failures per IP | 密码喷洒检测 |
| captcha challenge count | 攻击压力 |
| captcha pass/fail ratio | 自动化识别效果 |
| risk step-up count | 高风险策略命中 |
| risk step-up success/failure | 可用性与攻击成功率 |

### 9.5 Spark User Web 管理端页面

管理端需要处理这些策略和审计，建议在 Spark User Web 增加以下管理能力。

#### 9.5.1 登录防滥用策略管理

页面：

```text
租户配置 / 应用安全 / 登录防滥用策略
```

能力：

| 能力 | 说明 |
| --- | --- |
| 查询策略 | 按租户、应用、启用状态查询 |
| 新增 / 编辑 | 配置用户名、IP、子网、全局阈值和窗口 |
| 配置动作 | `LOCK` / `CAPTCHA` / `DELAY` / `DENY` |
| CAPTCHA 配置 | 模式、Provider、site key、secret alias、TTL |
| 观察模式 | 只记录事件，不阻断登录 |
| 策略校验 | 阈值必须为正数；窗口、TTL 必须在允许范围内 |
| 操作审计 | 记录修改前后配置摘要和管理员 |

注意：

1. 单用户名阈值可复用或迁移既有应用安全策略中的 `credentialAuthMaxAttempts` / `attemptWindowSeconds` / `lockDurationSeconds`；
2. IP / 子网 / 全局维度建议新增策略对象，避免既有客户端认证策略语义膨胀；
3. CAPTCHA secret 不允许明文输入，只允许 secret alias 或外部配置引用；
4. 所有修改必须走 Spark User Web BFF 管理接口，并由后端二次校验。

#### 9.5.2 高风险账号 Step-up 策略管理

页面：

```text
用户安全 / 高风险账号认证策略
```

能力：

| 能力 | 说明 |
| --- | --- |
| 查询用户策略 | 按租户、用户、模式、风险等级、生效状态查询 |
| 设置用户策略 | `INHERIT` / `OFF` / `WHEN_RISK` / `ALWAYS` |
| 设置风险等级 | `LOW` / `MEDIUM` / `HIGH` / `CRITICAL` |
| 配置原因 | 管理员标记、异常登录、密码风险、权限提升等 |
| 配置生效期 | 支持永久或带失效时间 |
| 方法能力过滤 | 根据 Spark Portal / Apollo G 端 Profile 过滤可选项 |
| 撤销策略 | 恢复 `INHERIT` 并记录操作审计 |

Profile 过滤规则：

| Profile | 可选 Step-up 方法 |
| --- | --- |
| Spark Portal | TOTP / WebAuthn / SMS OTP / Recovery Code，按策略和绑定状态 |
| Apollo/G 端 | SMS OTP 优先；TOTP 必须隐藏；Email / UKey 需另行评审 |

管理端不得为 Apollo/G 端账号选择 TOTP。

#### 9.5.3 当前账号锁定管理

页面：

```text
安全审计 / 账号登录限制
```

数据来源：

```text
Redis 当前 lock key
```

能力：

| 能力 | 说明 |
| --- | --- |
| 查询当前锁定 | 按租户、应用、用户 ID、用户名摘要、剩余 TTL 查询 |
| 查看详情 | 锁定原因、触发次数、锁定时间、预计解锁时间 |
| 手动解锁 | 删除 Redis lock key，并可选择性清空失败窗口 |
| 操作审计 | 记录管理员、原因、目标、解锁前后状态 |
| 权限控制 | 仅授权管理员可查询和解锁 |

约束：

1. 管理员按精确用户名或用户 ID查询，后端做摘要后匹配，不做摘要模糊搜索；
2. 展示账号时按权限脱敏；
3. Redis lock key 仍是运行期事实源；
4. 解锁操作必须记录审计；
5. 解锁不能直接改 `sys_users.status`。

#### 9.5.4 账号锁定审计查询

页面：

```text
安全审计 / 账号锁定审计
```

数据来源：

```text
sys_account_lock_audit
```

查询条件：

```text
租户
应用
用户 ID
用户名摘要
原因
状态
时间范围
触发维度
```

展示字段：

```text
锁定时间
应用
账号摘要 / 脱敏账号
触发原因
尝试次数
锁定时长
预计过期时间
当前状态
解锁人
解锁原因
```

该页面回答：

```text
账号为什么被锁定？
是密码错误、用户不存在、租户不匹配还是账号停用触发？
何时锁定？
是否管理员解锁？
是否自然过期？
```

#### 9.5.5 管理 API 草案

以下 API 只是职责草案，实际路径需在实施设计冻结。

| API | 方法 | 用途 |
| --- | --- | --- |
| `/bff/admin/login-protection/abuse-policies` | `GET` | 查询防滥用策略 |
| `/bff/admin/login-protection/abuse-policies` | `POST` | 新增策略 |
| `/bff/admin/login-protection/abuse-policies/{id}` | `PUT` | 更新策略 |
| `/bff/admin/login-protection/captcha-config` | `GET` / `PUT` | 查询 / 更新 CAPTCHA 配置 |
| `/bff/admin/login-protection/account-locks` | `GET` | 查询 Redis 当前锁定 |
| `/bff/admin/login-protection/account-locks/unlock` | `POST` | 受控解锁 |
| `/bff/admin/login-protection/lock-audits` | `GET` | 查询锁定审计 |
| `/bff/admin/user-security/risk-policies` | `GET` | 查询高风险账号 Step-up 策略 |
| `/bff/admin/user-security/risk-policies` | `POST` | 设置高风险账号策略 |
| `/bff/admin/user-security/risk-policies/{id}` | `DELETE` | 撤销策略，恢复 `INHERIT` |

所有接口必须：

1. 走 Spark User Web BFF 管理会话；
2. 校验 CSRF；
3. 校验功能权限和数据租户边界；
4. 写管理操作审计；
5. 对高风险修改可叠加 Step-up。

---

## 10. 契约影响草案

以下内容需要实施设计阶段冻结。

### 10.1 认证交互响应

登录交互视图可能新增：

```json
{
  "captchaRequired": true,
  "captcha": {
    "provider": "ALTCHA",
    "payload": "...",
    "expiresIn": 120
  }
}
```

### 10.2 密码完成请求

密码完成请求需要携带 CAPTCHA proof。

候选方式：

| 方案 | 说明 |
| --- | --- |
| resume DTO 顶层增加 `challengeResponse` | 与公开注册模式类似，字段少 |
| authentication proof 内增加 challenge 字段 | 与 typed proof 绑定更紧，但影响 proof 契约 |
| 独立 challenge verify endpoint | 状态管理复杂，不推荐 |

具体方式需评审。

### 10.3 Step-up 响应

现有 `verification_required` / `enrollment_required` 语义可复用。

高风险账号不应新增类似：

```text
account_is_high_risk
```

的公开错误码，避免泄露账号状态。

---

## 11. 分阶段实施计划

### Phase 0：设计冻结

| 任务 | 说明 |
| --- | --- |
| 确认阈值语义 | 第 N 次失败立即 `account_locked` |
| 确认 Profile | Spark Portal 与 Apollo/G 端能力分离 |
| 确认 Apollo/G 端 Step-up 原则 | TOTP 排除；无可用因子时 fail-closed |
| 确认 CAPTCHA Provider | Apollo/G 端优先评估 Data Gateway IMAGE 兼容模式；Spark Portal 评估 ALTCHA 复用 |
| 确认观察模式 | 是否允许只告警不阻断 |
| 确认账号锁定审计模型 | 是否新增 `sys_account_lock_audit`；审计失败是告警还是 outbox |
| 确认管理端范围 | Spark User Web 管理登录防滥用、CAPTCHA、高风险账号策略、当前锁定和审计 |

### Phase 1：锁定语义增强

| 任务 | 说明 |
| --- | --- |
| `recordFailure` 返回 outcome | 表达是否触发锁 |
| 认证器统一映射 | 阈值命中返回 `account_locked` |
| 审计分离 | 内部保留真实原因，外部统一响应 |
| 账号锁定审计 | 记录原因、次数、窗口、锁定时间、预计过期时间 |
| 单测 / Redis 集成 | 覆盖并发、TTL、失败关闭 |

### Phase 2：防滥用计数

| 任务 | 说明 |
| --- | --- |
| 登录防滥用策略模型 | IP / 子网 / 全局阈值与动作 |
| 可信 IP 解析 | 代理链解析与测试 |
| Redis 多维计数 | 单 IP / 子网 / 全局 |
| 观察模式 | 只记录不阻断，用于评估误报 |

### Phase 3：登录 CAPTCHA

| 任务 | 说明 |
| --- | --- |
| Provider 抽象 | Apollo/G 端 IMAGE 优先；Spark Portal 可接 ALTCHA，后续可扩展 |
| 登录 challenge 绑定 | interaction / tenant / client / action / IP |
| 登录页前端接入 | Spark User Web 单独实施 |
| Apollo/G 端策略 | 前端能力满足前不下发不可用方法 |

### Phase 4：管理端策略与审计

| 任务 | 说明 |
| --- | --- |
| 登录防滥用策略页面 | 配置用户名、IP、子网、全局阈值和动作 |
| CAPTCHA 配置页面 | 配置模式、Provider、site key、secret alias、观察模式 |
| 高风险账号策略页面 | 配置 `INHERIT` / `WHEN_RISK` / `ALWAYS`、风险等级、原因、生效期 |
| 当前锁定页面 | 查询 Redis 锁、查看原因和 TTL、执行受控解锁 |
| 锁定审计页面 | 查询 `sys_account_lock_audit` 历史与原因 |
| 管理 API | BFF 管理接口、权限、租户边界、操作审计 |
| Profile 方法过滤 | Apollo/G 端不得选择 TOTP |

### Phase 5：高风险 Step-up

| 任务 | 说明 |
| --- | --- |
| 用户级安全策略 | 独立表，不改用户主表 |
| `ON_RISK` 评估 | 确定性规则优先 |
| 部署 Profile 能力过滤 | Apollo/G 端排除 TOTP |
| SMS Step-up 适配 | 优先评估 data-gateway `MFA_SMS` 能力；补齐 challenge 绑定、限次和脱敏 |
| 无第二因子 fail-closed | 阻断待审查或按评审策略 |

### Phase 6：目标环境验证

| 场景 | 验证 |
| --- | --- |
| 单账号 N 次失败 | 第 N 次立即锁定 |
| 锁定期间任意密码 | 统一 `account_locked` |
| TTL 到期 | 可重新登录 |
| 单 IP 多用户喷洒 | CAPTCHA / 限流命中 |
| 应用失败突增 | 全局规则命中 |
| Spark Portal 高风险 TOTP | Step-up 成功 |
| Apollo/G 端高风险 | 不出现 TOTP |
| Apollo/G 端高风险 | 可完成 SMS OTP Step-up |
| Apollo/G 端无可用因子 | 按评审策略阻断待审查 |
| Spark User Web | 可管理防滥用策略、CAPTCHA 策略、高风险账号策略 |
| Spark User Web | 可查询当前锁定与锁定审计，并可受控解锁 |

---

## 12. 回滚策略

| 能力 | 回滚方式 |
| --- | --- |
| 阈值命中立即锁定 | 恢复旧返回语义；已锁定短路可保留 |
| 登录防滥用策略 | `enabled=false` 或 observation mode |
| 登录 CAPTCHA | `captcha_mode=OFF` |
| 高风险 Step-up | 用户策略回 `INHERIT`，应用策略不开 `ON_RISK` |
| Redis 新计数 key | TTL 自动过期；不作为账号生命周期数据 |
| 新增策略表 | 保留历史数据，下线读取路径 |
| 管理端策略页面 | 隐藏入口；策略数据保留并回退默认关闭 |
| 当前锁定管理 | 隐藏页面；Redis TTL 自动解锁，不影响运行期判定 |
| 账号锁定审计页面 | 隐藏页面；审计表保留 |
| 高风险账号管理 | 用户策略回 `INHERIT`；Apollo/G 端继续隐藏 TOTP |

新增功能默认关闭，先观察，后灰度。

---

## 13. 风险与待裁决

| 编号 | 待裁决 | 影响 |
| --- | --- | --- |
| D1 | 阈值命中立即锁定是否所有失败分支统一返回 `account_locked` | 建议：是 |
| D2 | Apollo/G 端高风险账号无第二因子时，选择阻断待审查还是等待业务提供因子 | 安全影响最大 |
| D3 | 登录 CAPTCHA 采用 Data Gateway IMAGE 兼容模式还是 ALTCHA | 影响前端和后端 Provider；建议 Apollo/G 端 IMAGE |
| D4 | 全局 CAPTCHA 是租户级、应用级还是平台级 | 影响误伤范围 |
| D5 | 子网维度是否第一阶段启用 | 影响 NAT 误伤 |
| D6 | 是否启用观察模式 | 影响上线节奏 |
| D7 | SMS / Email OTP 是否可作为 Apollo/G 端 Step-up | 业务已表示 G 端优选 SMS；需确认通道、可信手机号、模板与成本 |
| D8 | 是否实现管理员审核登录 | 新产品流程，工作量较大 |
| D9 | `remember_device` 是否纳入本计划 | 当前未消费，不建议第一阶段承诺 |
| D10 | Spark User Web 是否承担全部策略管理 | 建议：是；平台 / 租户管理员按权限拆分 |
| D11 | 账号锁定审计是否新增 `sys_account_lock_audit` | 建议：是；否则管理端无法回答锁定原因和历史 |
| D12 | 解锁时是否同时清空失败窗口 | 建议：管理员确认合法后默认清空，避免立即再锁 |
| D13 | CAPTCHA secret 是否由 Spark User Web 维护 | 建议只维护 secret alias，不允许明文 secret |

---

## 14. 与 pending 0008 的边界

| 本计划 | pending 0008 |
| --- | --- |
| 解决确定性登录滥用控制 | 解决长期风险观察与自适应认证 |
| 规则明确：失败阈值、IP、子网、全局突增 | 可扩展风险信号、规则版本、模型与灰度 |
| 第一版不引入自动学习模型 | 后续可接入风险评分 |
| Apollo/G 端 Profile 明确排除 TOTP、优选 SMS OTP | 需要综合考虑短信通道、可信手机号与认证强度 |

本计划可以作为 pending 0008 的前置安全止血层。

---

## 15. 验收标准

### 15.1 安全验收

| 项 | 标准 |
| --- | --- |
| 阈值命中 | 第 N 次失败立即返回 `account_locked` |
| 已锁定 | 不读取用户、不执行 BCrypt |
| 轮换用户名 | IP / 子网 / 全局规则可命中 |
| CAPTCHA | 服务端一次性校验，无法重放 |
| Apollo/G 端 | 任何路径都不得下发 TOTP |
| Apollo/G 端高风险 | SMS OTP 作为首选 Step-up 方法可完成验证 |
| Apollo/G 端无 SMS / Email | 按评审策略阻断待审查，不静默放行 |
| 登录 CAPTCHA | Apollo/G 端 IMAGE 兼容模式服务端一次性校验通过 |
| Redis 异常 | fail-closed |
| 审计 | 不记录明文密码、明文手机号、短信验证码、token、CAPTCHA solution |
| 管理端 | 不允许通过修改 `sys_users.status` 解除登录临时锁 |
| 管理端 | Apollo/G 端策略管理不能选择 TOTP |
| 管理端 | CAPTCHA secret 不能明文保存或回显 |

### 15.2 可用性验收

| 项 | 标准 |
| --- | --- |
| 正常用户 | 未命中规则时不出现 CAPTCHA |
| 共享出口网络 | 子网规则优先 CAPTCHA，不长封禁 |
| Spark Portal | TOTP 用户可完成 Step-up |
| Apollo/G 端 | 不会出现身份验证器 App 引导 |
| Apollo/G 端高风险 | SMS OTP 可完成 Step-up；TOTP 不出现 |
| Apollo/G 端登录 CAPTCHA | IMAGE 兼容模式不破坏正常登录 |
| 观察模式 | 只产生事件，不阻断 |
| Spark User Web | 可配置登录防滥用、CAPTCHA、高风险账号策略 |
| Spark User Web | 可查询当前锁定、审计原因，并可受控解锁 |
| Spark User Web | Apollo/G 端策略管理中不显示 TOTP |

### 15.3 回归验收

必须覆盖：

1. 密码登录；
2. 社交登录；
3. Passkey 登录；
4. TOTP / SMS / Email 附加验证；
5. OAuth/OIDC 授权码流程；
6. 管理端 BFF 登录；
7. 公开注册与密码重置；
8. Redis Cluster 多实例场景。

---

## 16. 完成记录

| 项 | 状态 |
| --- | --- |
| 方案版本 | 2026-11-10 评审稿 |
| 是否实施 | 否 |
| 是否新增表 | 否；方案建议评审后新增 `sys_login_abuse_policy`、`sys_user_security_risk_policy`、`sys_account_lock_audit` |
| 是否新增代码 | 否；本文仅登记方案 |
| 是否修改 Apollo/G 端前端 | 否 |
| 评审结论 | 待评审 |
