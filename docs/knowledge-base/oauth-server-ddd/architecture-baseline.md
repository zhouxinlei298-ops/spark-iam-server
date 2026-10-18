# OAuth Server DDD 架构基线

本文是 `apollo-user-center` 的稳定架构摘要，供日常开发、设计评审、排障和新成员快速理解系统使用。它只记录已验证的长期约束；授权主体和交互流程见[授权服务器交互模型](../spark-iam-authorization-interactions.md)，仍需执行的上线与评审事项见[业务实施方案入口](../../implementation-plans/README.md)。

## 1. 系统职责

`apollo-user-center` 是 OAuth 2.0/2.1 Authorization Server 与 OIDC Provider，同时承载身份、组织、访问控制、应用和身份源的管理面。它不承担通用业务中台职责。

| 架构角色 | 负责内容 | 不负责内容 |
| --- | --- | --- |
| Authorization Server | 授权、认证交互、SSO、MFA、Consent、Token、OIDC、Federation Runtime | BFF 应用会话、业务 API 聚合 |
| Administration | 身份治理、组织、权限、应用、OAuth Client、Scope 与身份源配置 | 直接签发 Token、处理授权事务 |
| Web BFF | OIDC Client Flow、应用 Session、Token 服务端保存、管理 API 代理 | 授权服务器内部 Service/Store、授权服务器 SSO |
| Resource API | 校验 Access Token 并执行管理资源权限判断 | 用户登录、签发 Token |

## 2. 模块与依赖

当前采用粗粒度模块化单体：Maven 模块表达稳定依赖和发布候选边界，模块内再按子域切片，不把每个限界上下文都拆为独立模块。

| 模块 | 长期职责 | 关键约束 |
| --- | --- | --- |
| `authorization-server` | Administration 与 Authorization 运行时、启动装配 | 两个运行时子域通过 ArchUnit 与公开 Contract 隔离 |
| `user-web-bff` | `spark-user-web` 的 BFF 运行时 | 仅经 OIDC/Bearer HTTP 与授权服务器协作，可独立部署 |
| `integrations/administration-api` | 协议无关的 Administration Operations、Command、Query、Result 与 DTO 契约 | 不依赖 MVC、Dubbo 适配或持久化实现 |
| `security-crypto` | 跨 BFF/授权服务器复用的 purpose 密码基础设施与独立本机清理命令 | 无业务身份/会话模型；材料仅在 infrastructure，业务仅依赖 purpose API |
| `shared-kernel` | 少量稳定值对象、常量与跨模块事件定义 | 禁止放入 Spring Bean、Entity、Mapper、Repository 或通用业务服务 |

模块内以一级业务域为目录；每个业务域只允许 `interfaces`、`application`、`domain`、`infrastructure` 作为二级分层。依赖方向为 `interfaces -> application -> domain`，Infrastructure 实现 Domain/Application 定义的端口。Domain 不依赖 Spring、MyBatis Entity、Mapper、Redis/Nacos 或其他业务域实现。

2026-10-18 确认的收敛目标是：`administration.principal`（Identity/Organization/Access/SocialLogin）、
`administration.oauth`（Application/OAuth Client 与 OAuth 策略）、`administration.authentication`、
`administration.platform`（含 Protection）、`administration.shared`，以及 `iam.authorization`
（Protocol/Interaction/Authentication/Federation Runtime）、`iam.telemetry`（Audit/Observability）、
`iam.shared`。旧子域只允许按领域包收敛计划分批迁移；迁移期间类名、路由、Dubbo 接口、表、配置 key 与
SDK 契约保持不变。IAM 拥有 `sys_iam_*` 运行时事件与审计事实；平台/租户 Flow 配置发布和解析审计拥有
`sys_platform_flow_*` 表。详细职责见[目标模块与限界上下文](01-target-module-boundaries.md)与
[ADR-0009](adr/0009-iam-persistence-boundaries.md)。

### 2.1 迁移前债务基线

以下口径冻结自 2026-10-18 主源码静态 import 扫描，是后续批次“只减不增”的比较基线；重构或搬包必须重新
统计并只能下调：

| 债务 | 基线 | 说明 |
| --- | ---: | --- |
| 跨目标一级域 import | 241 处 / 86 个类 | 按目标一级域语义归属后统计 |
| 跨目标一级域持久化依赖 | 130 处 / 68 个被引用类型 | 跨域引用 Entity、Mapper、Repository 或 domain.repository |
| 历史分层反向依赖 | 491 处 / 332 个类 | 含 domain -> application/infrastructure、application -> infrastructure、interfaces -> infrastructure |
| IAM runtime -> Administration 持久化 | 21 处 / 9 个类 | 由 `StageOneArchitectureGuardTest` 白名单约束，只允许减少 |
| Administration -> IAM authorization/telemetry | 17 处 / 14 个类 | Phase 1 搬包后暴露；旧 protocol/interaction 口径仍为 0，由同一守卫冻结 |

授权运行时消费 Administration Client 数据时只依赖 stable Snapshot Query。运行时把可信投影组装为不可变
`RegisteredClient`：结构准入由 Apollo 管理面与运行时共享的同一 specification 裁决，客户端 TTL 只作为
`ClientTokenPolicyOverride` 进入 SparkIAM effective token policy，tenant / application / site domain 一次性
映射为不可变 security domain，不在 SparkIAM 内触发 Apollo 业务查询。

`user-web-bff` 使用 SparkIAM BFF building blocks 复用 OIDC RP、Cookie、CSRF 和 session port，但产品路由、响应契约、
管理 API 代理、租户切换策略、审计和 Apollo session store 仍归 Apollo。BFF 的 `selectedTenantId` 仅表示管理端
操作租户，不能改写 Token 签发身份中的 security domain。

## 3. 路由与认证所有权

认证机制由路由决定，不能根据 Cookie 是否存在动态选择：

| 路由 | 所有者 | 入站认证 | 出站行为 |
| --- | --- | --- | --- |
| `/oauth/**`、`/.well-known/**` | Authorization Server | OAuth/OIDC 协议或 Interaction 语义 | 签发协议结果 |
| `/admin/**` | Administration Resource API | `Authorization: Bearer` | 无 BFF/SSO Cookie 依赖 |
| `/bff/login`、`/bff/callback` | Web BFF | OIDC Client Flow | 与 Authorization Server 进行 OIDC 通信 |
| `/bff/session`、`/bff/logout` | Web BFF | BFF Cookie；写操作附带 BFF CSRF | 管理应用 Session |
| `/bff/admin/**` | Web BFF | BFF Cookie + BFF CSRF | 向 `/admin/**` 注入服务端保存的 Bearer Token |

浏览器经统一网关访问时，前端前缀 `/api` 仅用于代理，例如 `/api/bff/admin/**` 会转发为后端 `/bff/admin/**`。`/admin/**` 永远不接受 Cookie 回退认证，外部 Bearer 客户端也不会创建或读取 BFF Session。

## 4. 会话与凭证

四类安全上下文彼此独立，不共享 Cookie、Session ID、Redis Key 或 Logout 语义：

| 上下文 | 所有者 | 状态 |
| --- | --- | --- |
| Authorization Request | Authorization Server | 授权事务、Interaction 与 Interaction CSRF |
| Authorization SSO Session | Authorization Server / SSO 子域 | `SPARK_IAM_SSO` |
| BFF Application Session | Web BFF | `__Host-apollo-bff`、BFF CSRF、服务端 Token |
| Resource Bearer Authentication | Administration Resource API | 每请求 Bearer Token 校验结果 |

`/bff/logout` 只撤销 BFF 保存的 Token、删除 BFF Session 并清理 BFF Cookie；它不能结束 `SPARK_IAM_SSO`。全局退出使用 `/oauth/logout`，Token 撤销使用 `/oauth/revoke`。

## 5. OAuth/OIDC 安全基线

- 新的交互客户端使用 Authorization Code + PKCE `S256`；公共客户端不保存 Client Secret。
- 管理端 BFF 使用专用的 `master` confidential client，保存 `state`、`nonce`、PKCE verifier 与 Token；前端不接收 Access/Refresh Token。
- Redirect URI 精确匹配，OIDC 回调验证 `state`、`nonce`、Issuer、Audience 与签名。
- Access Token、Refresh Token、Authorization Code、Client Secret 和用户凭证不得出现在 URL、业务响应、文档或日志中。
- Scope 取客户端登记上限、用户授权与策略允许范围的交集；资源对象级权限由 Resource API 判断。
- 扩展授权必须有明确命名、威胁模型、客户端限制与退出策略，不能伪装为标准 OAuth/OIDC 语义。

## 6. 变更规则

| 变更类型 | 首先阅读 | 必须同步更新 |
| --- | --- | --- |
| 模块、子域、依赖方向 | [模块边界](01-target-module-boundaries.md) | 本文、对应 ADR、ArchUnit 规则 |
| OAuth/OIDC、SSO、BFF、Bearer、CSRF 或路由 | [认证与 BFF 边界](02-authentication-and-bff-boundaries.md) | 本文、路由测试、相关 ADR |
| Administration 对外契约或错误处理 | [错误码与故障语义](06a-administration-error-codes.md) | 知识库契约、客户端测试；若涉及未完成上线再同步实施计划 |
| 一次性迁移、脚本、灰度、回滚或物理拆分 | [业务实施方案](../../implementation-plans/README.md) | 方案、验证证据；稳定结论再回填本文 |

完整架构资料、原始论证和 ADR 索引见[OAuth Server DDD 模块化架构知识库](README.md)。
