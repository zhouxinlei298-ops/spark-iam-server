# OAuth Server DDD 契约（标准归纳）

> 本文件是 `spark-iam-server` 的 OAuth Server DDD 契约标准版，随 `docs/knowledge-base/` 入库；修改模块边界、协议行为或数据访问方式前必读。

## 1. 系统职责与角色边界

`apollo-user-center`（spark-iam-server 宿主）是 OAuth 2.0/2.1 Authorization Server 与 OIDC Provider，同时承载身份、组织、访问控制、应用和身份源的管理面；不承担通用业务中台职责。

| 架构角色 | 负责内容 | 不负责内容 |
| --- | --- | --- |
| Authorization Server | 授权、认证交互、SSO、MFA、Consent、Token、OIDC、Federation Runtime | BFF 应用会话、业务 API 聚合 |
| Administration | 身份治理、组织、权限、应用、OAuth Client、Scope 与身份源配置 | 直接签发 Token、处理授权事务 |
| Web BFF | OIDC Client Flow、应用 Session、Token 服务端保存、管理 API 代理 | 授权服务器内部 Service/Store、授权服务器 SSO |
| Resource API | 校验 Access Token 并执行管理资源权限判断 | 用户登录、签发 Token |

## 2. 模块化单体与依赖方向

粗粒度模块化单体：Maven 模块表达稳定依赖与发布候选边界，模块内按子域切片。

| 模块 | 长期职责 | 关键约束 |
| --- | --- | --- |
| `authorization-server` | Administration 与 Authorization 运行时、启动装配 | 两个运行时子域经 ArchUnit 与公开 Contract 隔离 |
| `user-web-bff` | `spark-user-web` 的 BFF 运行时 | 仅经 OIDC/Bearer HTTP 协作，可独立部署 |
| `integrations/administration-api` | 协议无关的 Operations/Command/Query/Result 契约 | 不依赖 MVC、Dubbo 或持久化 |
| `security-crypto` | purpose 密码基础设施与独立清理命令 | 无业务模型；业务仅依赖 purpose API |
| `shared-kernel` | 稳定值对象、常量与跨模块事件 | 禁止 Spring Bean/Entity/Mapper/Repository |

- 模块内一级业务域为目录，二级只允许 `interfaces`、`application`、`domain`、`infrastructure`；依赖方向 `interfaces -> application -> domain`，infrastructure 实现端口；Domain 不依赖 Spring、MyBatis Entity/Mapper、Redis/Nacos 或其他业务域实现。
- 一级域收敛目标：`administration.{principal, oauth, authentication, platform, shared}`、`iam.{authorization, telemetry, shared}`；旧子域按领域包收敛计划（implementation-plans 040）分批迁移，迁移期间类名、路由、Dubbo 接口、表、配置 key 与 SDK 契约不变。
- 表所有权：IAM 拥有 `sys_iam_*` 运行时事件与审计事实；平台/租户 Flow 配置发布与解析审计拥有 `sys_platform_flow_*` 表。

### 2.1 迁移前债务基线（2026-10-18 冻结，只减不增）

| 债务 | 基线 |
| --- | --- |
| 跨目标一级域 import | 241 处 / 86 类 |
| 跨目标一级域持久化依赖 | 130 处 / 68 被引用类型 |
| 历史分层反向依赖 | 491 处 / 332 类 |
| IAM runtime -> Administration 持久化 | 21 处 / 9 类（StageOneArchitectureGuardTest 白名单） |
| Administration -> IAM authorization/telemetry | 17 处 / 14 类 |

授权运行时消费 Administration Client 数据只依赖 stable Snapshot Query，组装为不可变 `RegisteredClient`；BFF 的 `selectedTenantId` 仅表示管理端操作租户，不能改写 Token 签发身份中的 security domain。

## 3. 路由与认证所有权

认证机制由路由决定，不能根据 Cookie 是否存在动态选择：

| 路由 | 所有者 | 入站认证 |
| --- | --- | --- |
| `/oauth/**`、`/.well-known/**` | Authorization Server | OAuth/OIDC 协议或 Interaction 语义 |
| `/admin/**` | Administration Resource API | `Authorization: Bearer`（永不接受 Cookie 回退） |
| `/bff/login`、`/bff/callback` | Web BFF | OIDC Client Flow |
| `/bff/session`、`/bff/logout` | Web BFF | BFF Cookie；写操作附带 BFF CSRF |
| `/bff/admin/**` | Web BFF | BFF Cookie + BFF CSRF，注入服务端保存的 Bearer |

## 4. 会话与凭证（四上下文彼此独立）

| 上下文 | 所有者 | 状态 |
| --- | --- | --- |
| Authorization Request | Authorization Server | 授权事务、Interaction 与 CSRF |
| Authorization SSO Session | Authorization Server | `SPARK_IAM_SSO` |
| BFF Application Session | Web BFF | `__Host-apollo-bff`、CSRF、服务端 Token |
| Resource Bearer Authentication | Administration Resource API | 每请求 Bearer 校验 |

`/bff/logout` 只清 BFF 侧，不能结束 SSO；全局退出 `/oauth/logout`，撤销 `/oauth/revoke`。

## 5. OAuth/OIDC 安全基线要点

- 新交互客户端仅 Authorization Code + PKCE `S256`；公共客户端不保存 Secret；管理端 BFF 用专用 `master` confidential client，前端不接收 Access/Refresh Token。
- Redirect URI 精确匹配；OIDC 回调校验 `state`、`nonce`、Issuer、Audience 与签名；凭证类信息不出 URL/响应/文档/日志。
- Scope 取「客户端登记上限 ∩ 用户授权 ∩ 策略允许」交集；资源对象级权限由 Resource API 判断。
- 扩展授权必须有命名、威胁模型、客户端限制与退出策略，不得伪装标准语义。

## 6. Contract 边界

- **模块内 Contract**：administration 子域 -> authorization 运行时的 Facade/Query/Snapshot，放 `administration/shared/contract/`；**跨进程 Contract**：`integrations/administration-api` 对外部消费方，二者不得混放。
- 错误码与故障语义（06a）：稳定错误码、客户端异常层次、HTTP/Dubbo 协议映射、重试策略与 `R<T>` 信封字段见完整文档。

## 7. ADR 决策索引（0001–0019）

| ADR | 决策 | 状态要点 |
| --- | --- | --- |
| 0001 | 优先采用模块化单体 | 已接受 |
| 0002 | 认证机制由路由所有权决定 | 已接受 |
| 0003 | 授权服务器 SSO 与 BFF Session 分离 | 已接受 |
| 0004 | 采用粗粒度一级业务模块 | 已接受 |
| 0005 | 独立 `bootstrap` 启动装配模块 | 已接受 |
| 0006 | Administration 协议无关契约与双协议客户端 | 已接受 |
| 0007 | administration 与 authorization 运行时统一为单个 `authorization-server` 模块 | 已接受 |
| 0008 | OAuth2 扩展授权处理密码/CA 登录，移除 PasswordGrantFlow | 已实施；2026-12-13 修订 `extension_password` 独立开关 |
| 0009 | 收敛 IAM 运行时持久化与平台 Flow 表名 | 已接受 |
| 0010 | Token Endpoint 顶层编排可中断 Grant Flow | 已接受 |
| 0011 | SparkIAM 租户能力与 Apollo 租户业务解耦 | 已接受 |
| 0012 | 认证方法、附加验证与 Yubico WebAuthn 边界 | 已接受 |
| 0013 | 用途化运行期 Keyring 与新格式 | 实施中（真实环境清理与发布验收未执行） |
| 0014 | 匿名账号流程短期凭证与既有领域边界 | 已接受 |
| 0015 | 公开账号流程状态、幂等与跨存储恢复 | 已接受 |
| 0016 | 公开账号防滥用、故障关闭与安全切换 | 已接受 |
| 0017 | 独立凭据世代与在线失效 | 方向确认，实现与跨宿主验收进行中 |
| 0018 | 应用客户端密钥明文镜像与下载闭环 | 已实现并完成本地部署验证 |
| 0019 | 签名密钥引导与文件模式退役 | 阶段 0 已实施；阶段 1–3 待生产前置核验 |

## 8. 变更规则

| 变更类型 | 先读本文件 | 必须同步 |
| --- | --- | --- |
| 模块、子域、依赖方向 | §2、§2.1 | 本文、§7 ADR 索引、ArchUnit 规则 |
| OAuth/OIDC、SSO、BFF、Bearer、路由 | §3、§4、§5 | 本文、路由测试、ADR |
| Administration 契约或错误处理 | §6 | 契约、客户端测试 |
| 一次性迁移、灰度、回滚 | 按发布流程另行编制发布单 | 方案与证据；稳定结论回填本文与 §7 |
| 新增架构决策 | 新增 ADR 并更新 §7 索引 | 本文相关章节结论 |
