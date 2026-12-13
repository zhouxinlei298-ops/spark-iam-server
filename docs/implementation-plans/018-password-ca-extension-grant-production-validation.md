# 密码/CA 扩展授权生产验收计划

> 文档有效性（2026-10-19）：有效专项 / 契约或操作参考；具体完成状态须结合本页较新记录与当前源码。旧轮次的提交、环境与测试状态保留为历史证据，不自动代表当前状态。
> 当前事实见 [基线核对](../verification/current-document-baseline-20261019.md)，环境门禁见 [验收台账](../deploy/current-environment-acceptance-20261019.md)。

> 说明：本文档写在服务独立拆分之前，正文中的 `scripts/sql/spark-iam-migration/**`（0019–0049 等旧编号）已随旧脚本集废弃；当前脚本口径为 `scripts/sql/v1/`（执行顺序见 `scripts/sql/v1/execution-manifest.json`），Kingbase 库由 MySQL 结构一次性重建，不再维护第二方言脚本。

> **代码实施状态：✅ 已完成（2026-07-21）**<br>
> **当前计划状态：🚧 生产验收待执行**
> **范围决策：** 本阶段仅实现密码与 CA 登录。SMS 登录不接入：`iam-oauth2-client` 不再提供或注册 `SmsAuthorizationFlow`，`apollo-user-center` 不实现 SMS 扩展 Grant、验证码认证端口或 `/oauth/sms/login`。现有短信发送、MFA、注册和找回密码功能保持原有职责。
> **实施证据：** `authorization-server` 已装配 `ExtensionAuthorizationPasswordGrantHandler` 与 `ExtensionAuthorizationCaGrantHandler`；两者都要求可信机密客户端认证，并只从已认证 `RegisteredClient.attributes.tenant_id` 派生租户。两者均由 SparkIAM Token Endpoint 顶层编排器统一解析和绑定 `direct-grant` Flow；仅密码授权可暂停/恢复 MFA，CA 身份以 `amr=ca`、`acr=mfa-strong` 表达充分认证并直接完成。密码与 CA 请求均不传递 `tenant_id`。白名单脚本已覆盖 MySQL 与 PostgreSQL/KingbaseES。SparkIAM 标准 `password` grant、密码/CA Dubbo 兼容服务和相关管理端点已删除，`OAuth2Grant.PASSWORD` 仅以弃用常量保留源码兼容。

## 1. 背景

`apollo-auth-server` 服务于独立的监管/政务前端。该前端直接采集账号密码或 CA 证书身份，不适合重定向到授权交互页；但 Token 必须仍由 `apollo-user-center` 统一签发，保证刷新、撤销、审计和 Discovery 的单一来源。

OAuth 2.1 不允许新增 Resource Owner Password Credentials Grant。这里的密码登录因此使用受限的扩展 `grant_type`，仅供 BFF 代表已登记的机密客户端调用，不能暴露给浏览器或公共客户端。

SMS 不是当前业务登录需求。本阶段不为未来需求预建登录端点、Grant 或跨服务验证码校验；后续若确有需求，必须单独完成威胁模型、客户端白名单、验证码防重放、限流和 ADR 评审。

## 2. 当前链路

![密码与 CA 扩展授权](../diagrams/process/oauth/password-ca-extension-grant/password-ca-extension-grant-flow.svg)

可编辑源文件见[draw.io 图表](../diagrams/process/oauth/password-ca-extension-grant/password-ca-extension-grant-flow.svg)。

| 登录方式 | 扩展 `grant_type` | 授权服务器处理器 | BFF 请求类型 |
| --- | --- | --- | --- |
| 密码 | `extension_password` | `ExtensionAuthorizationPasswordGrantHandler` + `direct-grant` Flow | `PasswordAuthorizationRequest` |
| CA | `ca` | `ExtensionAuthorizationCaGrantHandler` + `direct-grant` Flow（强认证，无 MFA 恢复） | `CaAuthorizationRequest` |

`tenant_id` 不属于 BFF 请求参数。授权服务器只在客户端认证成功后，从 `RegisteredClient.attributes.tenant_id` 取得租户，并以该租户执行身份查询。

## 3. 组件归属

| 边界 | 职责 |
| --- | --- |
| `apollo-auth-server` | RSA 解密、MFA 编排、当前 appId 到 OAuth client registration 的选择、Token/UserInfo 调用及应用会话维护 |
| `iam-oauth2-client` | `OAuth2LoginCoordinator`、密码/CA 类型化请求和标准 Token/UserInfo HTTP 调用 |
| `apollo-user-center` | 扩展 Grant 认证、可信客户端和租户校验、Token 签发及事件发布 |
| SparkIAM | 客户端认证、Grant 白名单、Flow 分派、Scope 交集、Token 生命周期和协议错误响应 |

不得通过 Dubbo、管理 HTTP 端点或内部 Store 绕过 `/oauth/token`；BFF 不持有租户参数，也不自行签发 Token。

## 4. 实现状态

### 4.1 服务端扩展 Grant

- `ExtensionAuthorizationPasswordGrantHandler` 负责 `extension_password` 的输入白名单、租户校验与完成后的令牌语义；它调用 SparkIAM 顶层 `CredentialVerificationAuthenticator` 验证账号密码，并把初始身份交给顶层 Flow。认证实现依据应用安全策略处理失败计数和审计，Handler 不编排该业务策略。
- `ExtensionAuthorizationPasswordGrantHandler` 实现 `AuthorizationGrantFlowHandler`，由 `AuthorizationGrantRoute` 委托顶层 `AuthorizationGrantFlowOrchestrator` 执行或恢复 `direct-grant` Flow；Grant 自身不保存 Flow 会话或恢复事务。
- `ExtensionAuthorizationCaGrantHandler` 复用 `CaIdentityFacade` 解析 CA 身份，并以通用 `amr=ca`、`acr=mfa-strong` 初始身份进入 `direct-grant` Flow；它不传递原始 CA 材料到 Flow，不发起 MFA，也不接受 MFA 恢复参数。
- 两个处理器均作为 `ExtensionAuthorizationGrantHandler` Bean，由 `IamAuthorizationServerAutoConfiguration` 自动收集到 `AuthorizationGrantRoute`；它们的注册不依赖顶层 Flow 编排器。处理 Flow 型 Grant 请求时，`AuthorizationGrantRoute` 必须有顶层编排器，否则返回明确的服务端错误，避免绕过 Flow 语义。
- 身份验证失败返回标准 OAuth `invalid_grant` 语义；未登记或未授权的 client/grant 使用标准客户端与 Grant 错误。

### 4.2 BFF OAuth 客户端

- `PasswordAuthorizationFlow` 使用 `OAuth2Grant.of("extension_password")`，不再发送标准 `password` grant。
- `CaAuthorizationFlow` 使用 `OAuth2Grant.of("ca")`。
- `OAuth2LoginCoordinator.standard(...)` 默认只注册 Password、CA、Authorization Code 和 Client Credentials Flow；SMS 登录 Flow 与请求 DTO 已删除。
- `AuthenticateServiceImpl.loginByPassword` 和 `caLogin` 通过 Coordinator 调用授权服务器，然后从 UserInfo 的 `sub` 启动既有用户上下文补全。

### 4.3 已删除兼容入口

- SparkIAM 内置 `PasswordGrantFlow`、`ResourceOwnerPasswordAuthenticator` 和默认实现。
- `TokenDubboService.loginByPassword`、`TokenDubboService.loginByCa` 及对应 DTO、HTTP/Dubbo 兼容端点。
- SMS 登录客户端 Flow、请求 DTO、测试与默认 Coordinator 注册。

~~非登录管理操作仍由 `TokenAdministrationOperations` 提供；~~（2026-10-15 更新：该面已按 D3 退役，不再提供；）
短信的 MFA、注册、找回密码和验证码发送能力不受上述删除影响。

## 5. 客户端注册与数据迁移

可信 BFF client 必须是机密客户端，使用 `client_secret_basic` 或 `client_secret_post`，并在注册属性中设置唯一 `tenant_id`。授权 Grant 白名单只允许其实际需要的 `extension_password` 和/或 `ca`。

- MySQL 脚本：0002-spark-iam-integration-mysql.sql（旧脚本集已废弃）（应用类型迁移与受信客户端白名单合并执行）
- KingbaseES/PostgreSQL 脚本：0002-spark-iam-integration-kingbase.sql（旧脚本集已废弃）（应用类型迁移与受信客户端白名单合并执行）

脚本执行前须核对 client、tenant 和应用的唯一对应关系；不得为公共客户端或浏览器客户端增加这两个 Grant。

## 6. 安全约束

1. 仅可信机密客户端可调用扩展 Grant；客户端认证、Grant 白名单和 Scope 交集由标准 Token 端点处理。
2. 用户密码、CA 证书材料、client secret 和 Token 不得进入 URL、日志或通用业务响应。
3. BFF 与客户端 SDK 不得接受或转发 `tenant_id`；租户只由注册客户端属性派生。
4. CA Subject、Issuer、序列号及有效期必须完整验证，不能只信任前端传入的显示字段。
5. CA 主认证成功后只向 Flow 传递身份快照及认证保障声明；`ca` 不接受 `mfa_code` 或 `interaction_reference`，因此没有浏览器/Token MFA 恢复旁路。
6. 扩展 Grant 不替代浏览器的 Authorization Code + PKCE；`spark-user-web` 继续使用 OIDC 授权码流程。
7. SMS 若将来重新评估，必须是新的受控登录设计，不能恢复已删除的 `sms` Grant 或复用 MFA 验证码作为登录凭据。

## 7. 存量 Password Grant 白名单与治理（0008-F-1，2026-12-13）

> 来源：[0008 图表审计代码问题登记](pending/0008-diagram-audit-code-findings-20261213.md) F-1 与 [0009 任务书](pending/0009-AGENT-TASK.md) T1.1–T1.4。本节是「存量 Password Grant 白名单」的登记载体与退出计划权威位置。

### 7.1 独立关闭开关（T1.1，已落地）

按 spark-iam-server AGENTS.md「开关治理」四类判据归类：**装配期层级门控**。

- **归类理由**：该开关决定「启动期是否装配 `extension_password` 这个 `spark-iam.authorization-server` 子能力」，运行期不变化；与同文件 `social` 先例（`spark-iam.social.ticket.enabled`，`ApolloExtensionGrantConfiguration`）治理形态完全同型。落地为 `@IamFeatureEnabled(value = "authorization-server", enabledProperty = "extension-password.enabled")` 精确挂 `extensionPasswordLoginGrantFlow` Bean，`extensionCaLoginGrantFlow` 与 `socialLoginTicketGrantFlow` 不受影响。
- **语义核对**：框架 `IamFeatureEnabledRule` 对 `enabledProperty` 层缺省取 `false`（missing=禁用，与特性层 `matchIfMissing` 默认一致）；因此属性未登记时密码授权不装配。三环境 YAML（`iam-deploy/spark-iam-server/{dev,local,prod}/spark-user-iam.yaml`）已显式登记现网值 `spark-iam.authorization-server.extension-password.enabled=true`（存量使用方保持可用），止血时切 `false`（重启生效）。
- **为什么不选运行期热开关**：`SensitiveOperationSwitchPort` 先例面向「运维豁免型」语义——要求 Nacos 热重绑后不重启生效的运行期豁免；`extension_password` 关闭是能力装配决策而非运行期豁免，且该 Grant 走标准 `/oauth/token` 机密客户端认证，无「部分豁免某客户端继续用」的运行期语义。AGENTS.md 明确两类开关互补不可互替；若未来出现「不重启紧急止血」的硬要求，再按端口范式立项并在 ADR 说明取舍（当前裁决：重启止血可接受）。

### 7.2 新建客户端默认授予剔除（T1.2，已落地）

`ApplicationProvisioningPolicy.SERVER_GRANT_TYPES` 移除 `EXTENSION_PASSWORD`（保留 `refresh_token` + `extension_ca`），`defaultGrantTypes` 经引用自动联动；PUBLIC 分支（`authorization_code` + PKCE S256）不变。与 AGENTS.md「存量 Password Grant 不得用于新客户端」约束对齐；历史默认值 `refresh_token extension_password extension_ca` 仅作为存量基线保留在库内数据中。

### 7.3 存量盘点与白名单（T1.3，盘点脚本已落地、清单待用户裁决）

- **盘点脚本**：`scripts/sql/v2/mysql/0015-password-grant-inventory.sql` 与 `scripts/sql/v2/postgresql/0015-password-grant-inventory.sql`（只读；已登记 v2 manifest step 15；0014 已被 0007 OSS 上传传输方式脚本占用，故顺延编号）。SECTION 1 产出存量 `grant_types` 含 `extension_password` 的客户端清单（含 app_type、protocol、auth method、scope 集合、可用密钥到期）；SECTION 2 产出最小 Scope 核对输入；SECTION 3 三条不变量（公共客户端持有、死客户端持有、无可用密钥持有）期望全为 0 行。**禁止直接修改存量数据**。
- **白名单登记模板**（每个保留条目逐项填写，由用户裁决后登记到本节表格）：

| 字段 | 口径 |
| --- | --- |
| 客户端 | `app_id` + `tenant_id` + `protocol`，必须是机密客户端（`client_secret_post`/`client_secret_basic`） |
| 保留理由 | 接入方系统名、业务依赖说明、无替代方案论证 |
| 最小 Scope | 实际使用面必需集合（对照盘点 SECTION 2 收窄，超出部分移除） |
| 限流 | Token 端点按客户端的限流阈值与观察指标 |
| 退出计划 | 替代方案（Authorization Code + PKCE 或 `ca`）、迁移里程碑、关闭开关演练窗口 |

- **裁决结果（2026-12-13，用户裁决）**：**dev/test 无存量条目，白名单登记为空**。dev/test（apollo-test 集群）以本地导出副本 `apollo_local_iam` 实测为据（副本数据锚点 2026-12-03：`sys_application_client` 共 12 行，`grant_types` 仅 `authorization_code refresh_token` ×6 与 `client_credentials` ×1，含 `extension_password` 为 0 行；SECTION 3 三条不变量全部 0 行）。016 计划记载的「28 行 `refresh_token extension_password extension_ca`」为 2026-09-18 历史快照，该形态在副本中已不存在。**prod 未盘点**：发布窗口由运维对 prod 库执行 0015 只读复核，确认 0 行后方可进入 §7.4 关闭面。

### 7.4 退出计划（T1.3 产出，触发条件=T1.3 裁决完成）

1. **冻结面**：新建客户端默认不授予（已落地）；装配开关可全局关闭（已落地）。dev/test 存量复核已满足（2026-12-13 实测 0 条目，见 §7.3）。
2. **收敛面**：按白名单裁决结果，对清理项由管理员在客户端配置中移除 `extension_password`（管理面操作，非直接改库）；对保留项按模板补最小 Scope 与限流。
3. **关闭面**：全部存量条目退出后，三环境将 `spark-iam.authorization-server.extension-password.enabled` 切 `false` 并保留一轮发布周期观察，再移除 `ExtensionAuthorizationPasswordGrantHandler` 装配（本节即退出计划登记处，关闭动作回写本节状态）。
4. **验证口径**：每次收敛动作后回归「未登记客户端用 `extension_password` 应拒绝」的 grant 校验失败路径与客户端供给策略用例。

### 7.5 0002 迁移口径核对（T1.4）

历史「应用类型迁移与受信客户端白名单合并执行」口径由旧脚本集 `0002-spark-iam-integration-{mysql,kingbase}.sql` 承载，该脚本集已随 `scripts/sql/spark-iam-migration/**` 废弃（见文档头部说明），当前脚本口径为 `scripts/sql/v1/`（冻结）与 `scripts/sql/v2/`（现行增量）。016 计划记载的存量基线「28 行 `refresh_token extension_password extension_ca`」由此前的 0002 迁移写入，7.2 之后新默认不再产生该形态；两套口径通过 7.3 盘点脚本衔接，不修改 v1/v2 历史脚本。

## 8. 验证与退出条件

已完成的定向验证（JDK 8，离线）：

```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/zulu-8.jdk/Contents/Home \
mvn test -pl authorization-server \
  -Dtest=ExtensionAuthorizationPasswordGrantHandlerTest,ApolloExtensionGrantConfigurationTest,PasswordGrantProductionConfigurationTest

JAVA_HOME=/Library/Java/JavaVirtualMachines/zulu-8.jdk/Contents/Home \
mvn test -pl iam-oauth2-client -o \
  -Dtest=PasswordAuthorizationFlowTest,CaAuthorizationFlowTest,OAuth2LoginCoordinatorTest,OAuth2LoginCoordinatorClientCredentialsTest

JAVA_HOME=/Library/Java/JavaVirtualMachines/zulu-8.jdk/Contents/Home \
mvn install -pl iam-oauth2-client -am -o -DskipTests

JAVA_HOME=/Library/Java/JavaVirtualMachines/zulu-8.jdk/Contents/Home \
mvn test -pl apollo-auth-server -am -o \
  -Dtest=OAuth2ClientConfigurationTest \
  -Dsurefire.failIfNoSpecifiedTests=false
```

验证结果：SparkIAM 客户端 6 项、授权服务器 4 项、BFF 5 项测试均通过。BFF 回归使用 `MockRestServiceServer` 验证两个扩展 Grant 的表单、机密客户端认证、无 `tenant_id` 传递和 UserInfo Bearer 调用；安装最新 SparkIAM SNAPSHOT 后再执行 BFF 测试，避免跨仓库构建错误使用旧 artifact。

发布环境仍须按运行手册配置真实 client registration、`tenant_id` 属性、client secret、Nacos 服务发现和白名单脚本，并在发布前对真实环境执行密码/CA 冒烟、错误响应、Discovery、撤销和刷新验证。这些是环境交付与上线门禁，不改变本阶段的实现完成状态。

## 9. 关联文档

- [Spark IAM 授权服务器交互模型](../knowledge-base/spark-iam-authorization-interactions.md)：授权方式与主体交互。
- [ADR-0008](../knowledge-base/oauth-server-ddd/adr/0008-extension-grant-authentication.md)：扩展 Grant 与移除标准 Password Grant 的决策。
- [认证与 BFF 边界](../knowledge-base/oauth-server-ddd/02-authentication-and-bff-boundaries.md)：SSO、BFF 和协议端点边界。
