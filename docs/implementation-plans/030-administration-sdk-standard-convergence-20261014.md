# Administration SDK 标准收敛与旧消费方专有适配清理

> 文档有效性（2026-10-19）：有效专项 / 契约或操作参考；具体完成状态须结合本页较新记录与当前源码。旧轮次的提交、环境与测试状态保留为历史证据，不自动代表当前状态。
> 当前事实见 [基线核对](../verification/current-document-baseline-20261019.md)，环境门禁见 [验收台账](../deploy/current-environment-acceptance-20261019.md)。

- 状态：**已实施（2026-10-15，`spark-iam-server` `master` 本地验证）**；评估与设计内容保留为决策依据。
  仍未闭环：目标环境真实调用量确认、揭示审计表 `gateway_caller` / `requester_caller` 的 DDL 语义收敛。
- 适用仓库：`spark-iam-server`（`integrations`、`authorization-server`）。
- 关联材料：[ADR-0006](../knowledge-base/oauth-server-ddd/adr/0006-administration-multi-protocol-clients.md)、
  [ADR-0008](../knowledge-base/oauth-server-ddd/adr/0008-extension-grant-authentication.md)、
  [目标模块与限界上下文 §7–§8](../knowledge-base/oauth-server-ddd/01-target-module-boundaries.md)、
  [当前事实与验收摘要](../verification/current-document-baseline-20261019.md)、
  [租户残余清理记录](../verification/tenant-residual-cleanup-20261014.md)。

### 实施状态（2026-10-15）

本文档的 §4/§5/§8.3 已按用户 2026-10-15 的实施指令落地（同一决策集，未重开）：

| 项 | 结果 |
| --- | --- |
| S1 死代码 | `AdministrationPaths` 的 10 个 `THIRD_LOGIN_*` 常量与两行注释已删除，全仓零引用 |
| 令牌面（D3/§4.1） | `administration-api.authentication`（5 文件）、Dubbo/HTTP 适配器、`TOKENS_*`、starter 装配、服务端 Dubbo/HTTP 入口与 `Token*CompatibilityService(Impl)`（含测试）全部删除；守卫基线下调为 main 14 / test 18（2026-10-15 实测） |
| 揭示面（§4.2） | 契约删除 `tenantId`/`gatewayCaller`/`requesterCaller`；调用方改由服务端派生（`RevealCallerProvider` + `RevealCallerRegistry`，默认登记 `apollo-iam-server-dubbo`），provider 侧入口与应用服务双重 fail-closed；MFA 适配器改为显式进程内/系统调用方语义 |
| InvocationContext 下沉（§8.3-10） | `administration-spring-boot-starter` 新增 `AdministrationInvocationContextAutoConfiguration`（`@ConditionalOnClass(RequestLocalContextHolder)` + BeanPostProcessor），宿主不再手工构造 |
| 错误码（§5.6） | `AdministrationExceptionErrorCodeRegistrar` 集中注册 `ExceptionCodeResolver`，`AdministrationExceptionCodeRegistrationGuardTest` 锁死“新增子类未注册即失败” |
| SDK 自带 Dubbo 装配（§5.2/§8.3-7） | `administration-client-dubbo` 通过 `spring.factories` 提供 `AdministrationDubboClientAutoConfiguration`，宿主只需提供运行时 |
| 运行时契约（§5.5/§8.3-8） | 前提与门禁写入 [Administration SDK 运行时契约](../deploy/administration-sdk-runtime-contract.md)，并有 provider 侧 SPI 守卫测试 |
| 消费侧错误码还原（§5.6 方案 c） | `AdministrationFailureTranslator` + `AdministrationFailureTranslationBeanPostProcessor` 把 `ADMN_*` 还原成契约异常族（SDK 侧，`sparkzxl-dubbo-starter` 为 `provided`） |
| 宿主 glue 移除（对端 `apollo-iam-server`） | 已删除 `DubboAdministrationConfiguration` 与 `SparkIamUserRepository.call()` 手工 bind；`/admin/**` 身份改由 BFF 会话解析（`AdminSessionContextInterceptor`，fail-closed 401） |

仍未闭环：S0 的“目标环境真实调用量确认”；揭示审计表 `gateway_caller` / `requester_caller` 两列的语义收敛（需 DDL 迁移）。

**§8.3-2 已关闭（2026-10-15 决策）**：provider 侧准入**不扩展到**全部 `/admin/**` Dubbo 面。管理面的身份
信任锚收敛到消费方 HTTP 入口的会话闸门（`apollo-iam-server` 的 `AdminSessionContextInterceptor`：BFF 会话
+ 写操作 CSRF），Dubbo 线只负责传播已认证请求的上下文；provider 侧保留的准入只有揭示面（D4 按 Dubbo 应用名
登记）。部署前提与残留风险见
[Administration SDK 运行时契约](../deploy/administration-sdk-runtime-contract.md) §2.2。

## 0. 结论速览

`integrations` 是 User Center（`spark-iam-server`）对外的 Administration SDK：`administration-api` 是协议无关契约，
`administration-client-dubbo` / `administration-client-http` 实现双协议适配，`administration-spring-boot-starter`
负责装配。**消费方登记已变更（2026-10-14 决策）**：`apollo-iam-server` 服务端直连；
`apollo-auth-server` 不再接入 `spark-iam-server`，`spark-iam-server` 也不接收它的调用
（原登记见 [01-target-module-boundaries.md:440](../knowledge-base/oauth-server-ddd/01-target-module-boundaries.md)）。

三条已定决策：

| 决策 | 内容 |
| --- | --- |
| D1 消费方 | `apollo-auth-server` 不再切回 `spark-iam-server`，且 `spark-iam-server` 不接收其调用 |
| D2 接入方式 | `apollo-iam-server` 接入 `administration-api.protection` 为**服务端直连**（不经门面） |
| D3 令牌面 | `api.authentication.TokenAdministrationOperations` **退役** |
| D4 调用方识别 | 按 **Dubbo 应用名**派生并校验调用方 |
| D5 业务接入面 | quota / dataflow / purchase **不再允许接入** |
| D6 运行形态 | `spark-iam-server` 自身**只接进程模式**（embedded） |
| D7 令牌面调用方 | **无**，直接删除，无需兼容期 |
| D8 跨语言接入 | **存在**跨语言 / 非 JVM 接入方 → 保留 `apollo-data-protection` 的 **Dubbo + HTTP** 面 |

回答本次三个问题：

1. **是否存在只面向旧消费方的接口**：存在，但不是“整体面向”，而应拆成“数据面 + 一个专有面 + 一处死代码 +
   一个保留能力面”。
   - 数据面（User / Organization / Enterprise / Access / Platform）：通用，保留。
   - 令牌生命周期面（`api.authentication.TokenAdministrationOperations`）：为 legacy 登录/令牌兼容保留，属于**专有面**，
     按 D3 退役。
   - 受保护字段揭示面（`api.protection.*`）：**保留能力面**。按 D1/D2，它不再有 `apollo-auth-server` 门面消费方，
     改由 `apollo-iam-server` 服务端直连；保留的是能力，需要清理的是它把单一门面写死进契约与校验的实现。
   - 三方登录残留**死代码**（`AdministrationPaths.THIRD_LOGIN_*`）：立即清理。
2. **不合理的行为和接口**：见 §3，共 9 项。其中 4 项（R1–R3、R5）属安全与边界问题：恒假 MFA stub、
   裸 accessToken 入参、调用方自报身份；其余 5 项（R4、R6–R9）为契约与工程级（命名耦合调用方、单消费方准入模型、
   包落位错误、死常量、消费方专有 DTO）。
3. **需要处置的适配代码（作废 / 移除 / 泛化）**：见 §4，精确到文件。死常量可立即清理；
   令牌面按 D3 退役；揭示面保留能力、把调用方改锚 `apollo-iam-server`。

标准 SDK 的目标形态见 §5：**SDK 只承载 Administration 数据面**，协议（Token/UserInfo/Revoke）走标准 OAuth/OIDC 端点，
数据保护揭示作为保留能力面留在 SDK 内、按能力单独准入，调用方身份由服务端派生而不是由请求自报。

追加结论（2026-10-14）：数据保护分两层。运行形态在 `spark-iam-server` 内部选（`protection.sdk.mode`：
远程走 `apollo-data-protection-server`，或进程模式走 embedded），`apollo-data-protection` 归属不变；
对外契约固定，业务侧消费 `spark-iam-server` 必须显式走 `administration-api.protection`，
揭示面保留在 `administration-api`，不新增独立数据保护 API → 见 §10。

## 1. `integrations` 现状盘点

```text
integrations/                                   # packaging=pom，User Center SDK 聚合父模块
├── administration-api                          # 协议无关契约（17 个 *Operations + Command/Query/Result + shared）
│   ├── access        (Role / RoleAuthority / Menu)
│   ├── authentication(Token)                    # ← 专有面
│   ├── enterprise    (Enterprise / EnterpriseAuth / EnterpriseCa / Qualification / Subject)
│   ├── identity      (User / UserRole)
│   ├── organization  (Organization / OrganizationGroup / Station)
│   ├── platform      (Dictionary / Area)
│   ├── protection    (ProtectedFieldReveal / RevealAudit)   # ← 保留能力面（多消费方、单独准入）
│   └── shared        (PageResult / AdministrationErrorCode / 异常族 / InvocationContext)
├── administration-client-dubbo                  # 16 个 Dubbo 适配器（含 Token）
├── administration-client-http                   # 15 个 HTTP 适配器 + AdministrationPaths
└── administration-spring-boot-starter           # 双协议装配（显式选择、启动期快速失败）
```

| 契约 | 域 | 归类 | 判定 |
| --- | --- | --- | --- |
| `UserAdministrationOperations`、`UserRoleAdministrationOperations` | identity | 数据面 | 保留 |
| `OrganizationAdministrationOperations`、`OrganizationGroupAdministrationOperations`、`StationAdministrationOperations` | organization | 数据面 | 保留 |
| `EnterpriseAdministrationOperations` 等 5 个 | enterprise | 数据面 | 保留 |
| `RoleAdministrationOperations`、`RoleAuthorityAdministrationOperations`、`MenuAdministrationOperations` | access | 数据面 | 保留 |
| `PlatformAdministrationOperations` | platform | 数据面 | 保留 |
| `TokenAdministrationOperations` | authentication | **专有面** | 拆分/退役（§4.1） |
| `ProtectedFieldRevealAdministrationOperations`、`ProtectedFieldRevealAuditAdministrationOperations` | protection | **保留能力面** | 保留能力，泛化调用方与准入（§4.2） |
| `AdministrationPaths.THIRD_LOGIN_*` | （无契约） | **死代码** | 立即清理（§4.3） |

## 2. 判定依据：专有面、死代码与保留能力面

- **文档已明确登记**：跨进程契约的消费方写的就是“`integrations` 客户端 / 外部服务（当前为 `apollo-auth-server`）”
  （[01-target-module-boundaries.md:440](../knowledge-base/oauth-server-ddd/01-target-module-boundaries.md)）。
- **ADR-0008 已明确令牌面的来历**：删除 `TokenDubboService.loginByPassword` / `loginByCa` 后，
  “非登录管理操作仍由 `TokenAdministrationOperations` 提供”
  （[0008-extension-grant-authentication.md:25](../knowledge-base/oauth-server-ddd/adr/0008-extension-grant-authentication.md)）。
  即该接口是旧 Dubbo 登录兼容路径的收尾遗留，服务于 `apollo-auth-server` 的登录/令牌场景 → **判为专有面**。
- **三方登录专有契约刚刚退役**：BinHub 三方登录快照链路（`sys_third_login_user` 等）与对应 HTTP/Dubbo/契约在
  `319aec4` 一并删除（见[租户残余清理记录](../verification/tenant-residual-cleanup-20261014.md)），
  但 HTTP 路径注册表没有同批收敛 → **判为死代码**。
- **揭示面是“能力保留、实现单点”**：能力本身继续成立，但消费方已变更为 `apollo-iam-server` 服务端直连（D2）；
  后者已在根 POM 管理 `administration-api`、`administration-client-dubbo`，`iam-business` 依赖
  `administration-spring-boot-starter`。但当前契约把“`apollo-auth-server` 单一门面”写进契约本身——`ProtectedFieldRevealCommand`
  类注释是“只有 auth-server 门面可以填充 tenantId、gatewayCaller 和 requesterCaller”
  （`integrations/administration-api/.../protection/ProtectedFieldRevealCommand.java:10`），服务端又硬编码
  `TRUSTED_GATEWAY = "apollo-auth-server"`
  （`authorization-server/.../protection/application/service/ProtectedFieldRevealApplicationService.java:50`）、
  `GATEWAY_CALLER = "apollo-auth-server"`
  （`authorization-server/.../identity/infrastructure/adapter/ProtectedFieldMfaContactFacadeAdapter.java:29`）。
  该实现无法容纳第二个消费方，因此**判为需泛化的保留能力面**，不判为专有面。

## 3. 不合理的行为和接口清单

| # | 位置 | 现状行为 | 为什么不合理 | 风险 | 处置 |
| --- | --- | --- | --- | --- | --- |
| R1 | `TokenAdministrationOperationsDubboImpl.getMfaConfigByAppId`（`:50`） | 恒返回 `mfaStatus=false` | stub 冒充真实查询。历史上 `apollo-auth-server` 的 `AuthenticateServiceImpl`（`:158-164`）用 `isMfaStatus()` 决定是否返回 MFA 挑战，依赖该字段；按 D1/D3 它不再接入、该面退役 | 若该面被误接入，登录会绕过 MFA；现状是“假成功”反模式 | 随 D3 整体退役，不再为它补替代能力 |
| R2 | `createLoginMfaChallenge`（`:59`） | 恒返回 `required=false` | 同上；MFA 挑战链路已由新的交互编排承担，旧入口不应保留“假成功” | 同上 | 随 D3 整体退役 |
| R3 | `userinfo(String accessToken)` / `revokeToken(String accessToken)`（`:66`、`:74`） | 在**管理数据面**接收裸 accessToken，返回完整用户资料 / 撤销令牌 | 令牌内省与撤销属授权服务器协议职责（`/oauth/**`、`/userinfo`），不是 Administration 数据；且以裸令牌为入参等于把令牌当口令传递。已确认 `apollo-auth-server` 的 `userinfo`/`revoke` 走 `oauth-sdk` 标准端点，本契约这两条无消费方 | 边界越权、令牌泄漏面扩大；违反“Administration 不处理授权事务” | 随 D3 从 SDK 移除 |
| R4 | `checkUserRestrictLogin(appId, username)` | 读的是应用-用户登记数据，但命名与语义绑死“登录” | 数据面契约被调用方流程命名污染；不过它只被 `apollo-auth-server` 使用，按 D1 不再有消费方 | 契约通用性丧失 | 随 D3 退役；若后续需要该数据，另立标准准入查询命名 |
| R5 | `ProtectedFieldRevealApplicationService.validate`（`:176`） | `gatewayCaller` 必须等于字面量 `"apollo-auth-server"`，而该值由**请求自报** | 按 D1，`apollo-auth-server` 不再是消费方，这个信任锚已失去意义；且调用方身份本就不该由请求自报 | 任何能进入该 Dubbo 面并可填写该字段的调用方都能通过校验 | 调用方身份改由服务端派生并锚定 `apollo-iam-server`（D2 直连）；契约删除 `gatewayCaller`/`requesterCaller` |
| R6 | `administration-api` 的 `protection` 包 | 能力保留在对外 SDK 是对的，但契约含门面专用字段、装配按“唯一门面”假设 | 与“契约对任意已登记消费方成立”冲突：保留能力 ≠ 保留单一门面模型 | 每新增一个消费方就要复制门面或加硬编码 | 保留能力面，泛化调用方建模 + 能力级准入（§4.2） |
| R7 | `TokenUserInfoCompatibilityService(Impl)`、`TokenRevocationCompatibilityService(Impl)` 落在 `iam.federation.social.login` 包 | 令牌生命周期兼容服务放在“社交登录”子域 | 归属错误，且是已退役社交链路的产物；`AdministrationApiRemoteBoundaryGuardTest` 已把它计入白名单债务 | 子域语义漂移、债务沉淀 | 随 §4.1 一并退役 |
| R8 | `AdministrationPaths` 中 10 个 `THIRD_LOGIN_*` 常量（`:139–151`） | 无任何引用，仍宣告 `/admin/api/v1/third-login-*` | 契约已删除但路径面残留，对外宣告了不存在的接口 | 误导接入方、静态面失真 | 立即删除常量与两行注释 |
| R9 | `TokenUserInfoResult` 等第三方消费 DTO | 与数据面 DTO 共用 `administration-api` | 契约只为单一消费方设计，违背“外部契约词汇唯一所有者、对任意消费方成立” | 契约随单一消费方漂移 | 随对应能力面一起处置 |

## 4. 处置清单：作废 / 移除 / 泛化

### 4.1 令牌生命周期面（专有面）

决策：按 D3 直接退役，不再为它补替代能力（按 D1，`apollo-auth-server` 不接入、也不需要迁移到本 SDK；
它当前依赖的 `user-dubbo-client:1.0-SNAPSHOT`（`apollo-auth/apollo-auth-server/pom.xml:86`）由 legacy
`apollo-user-center` 提供，与本 SDK 无关）。

执行前仍需一次调用量确认（非决策阻塞）：目标环境里本面的 Dubbo/HTTP 端点是否真的没有调用方；
若发现工作区之外的第三方在用，需要单独处置后再删。

- `integrations/administration-api/.../authentication/`（5 个文件：`TokenAdministrationOperations`、
  `RestrictLoginResult`、`ApplicationMfaConfigResult`、`TokenUserInfoResult`、`LoginMfaChallengeResult`）。
- `integrations/administration-client-dubbo/.../DubboTokenAdministrationOperations.java`。
- `integrations/administration-client-http/.../HttpTokenAdministrationOperations.java`、
  `AdministrationPaths` 的 `TOKENS_*`（`:133–137`）。
- `administration-spring-boot-starter` 中 `TokenAdministrationOperations` 的装配与导入。
- 服务端：`TokenAdministrationOperationsDubboImpl`、`TokenAdministrationOperationsHttpController`、
  `TokenUserInfoCompatibilityService(Impl)`、`TokenRevocationCompatibilityService(Impl)`。
- 测试与守卫：该面当前无独立适配器测试，删除后需下调 `AdministrationApiRemoteBoundaryGuardTest`
  的白名单与引用基线（main 19 / test 21），并同步移除 `TokenUserInfoCompatibilityServiceImplTest`。

### 4.2 受保护字段揭示面（保留能力，调用方改锚 `apollo-iam-server`）

**能力保留**：按 D1/D2，不再有 `apollo-auth-server` 门面消费方，`apollo-iam-server` 服务端直连，
因此不删除能力、不退出 SDK。要改的是把旧门面假设写死的那部分实现：

- 契约侧：`ProtectedFieldRevealCommand` 删除 `gatewayCaller` / `requesterCaller`；`tenantId` 同样由服务端派生。
  调用方身份不再由请求自报。
- 服务端识别机制（已定）：**Dubbo 应用名**。服务端从 Dubbo 调用上下文派生调用方，允许名单按应用名维护
  （首位 `apollo-iam-server-dubbo`；不再登记 `apollo-auth-server`），未登记直接拒绝。按本服务分层约束，
  应用层只能通过 `application/port` 端口读取，读取 Dubbo 上下文放在 `infrastructure` 实现。
- 残留风险：Dubbo `application` attachment 由消费方声明，因此允许名单需要在 **provider 侧过滤/准入**落地，
  不能只在应用服务里比较字符串。
- 进程内调用：`ProtectedFieldMfaContactFacadeAdapter` 作为进程内可信调用，改用显式的内部/系统调用方语义，
  不再冒充网关名字。
- 保留既有安全基线：能力级 allowlist、`purpose` 与字段最小权限（`purposeAllows`）、
  `ATTEMPT`/`RESULT` 审计、批量上限（50/批）、租户一致性校验。
- 模块侧：**留在 `administration-api`**，作为对外唯一的保护契约；不另立 protection 模块、独立客户端或第二套
  数据保护 API。契约按要求改造为“不含调用方自报字段 + 能力级准入”。

### 4.3 死代码（可立即清理，风险最低）

- `AdministrationPaths.java:139–151`：`// 第三方登录应用`、`// 联邦` 两行注释与 10 个 `THIRD_LOGIN_*` 常量。

### 4.4 企业（Enterprise）功能面退役（另立计划）

按业务决定 `spark-iam-server` 的企业 **跨进程 SDK 契约面**退役（2026-10-25 最终口径）：5 个 `Enterprise*AdministrationOperations`、
10 个客户端适配器、33 个 `AdministrationPaths` 企业路径常量已删除；企业五张表、`/admin/enterprise` HTTP 管理面与前端页面保留，不执行数据库删除。
范围、耦合点（含 `UserRoleAdministrationOperations.cleanEnterpriseRoleAndReSave` 这条已发布操作）、
CA 认证对 `sys_enterprise_ca` 的依赖、数据处置选项与阶段规划见
[企业功能面退役计划](031-enterprise-capability-retirement-plan-20261015.md)；本文不再重复。

## 5. 标准 SDK 设计

### 5.1 定位与红线

1. **SDK 只做 Administration 数据面**：身份、组织、企业、访问权限、平台字典，以及按能力单独准入的数据保护
   揭示/审计。协议语义（Token、UserInfo、Revoke、MFA 挑战）只能在 `/oauth/**`、`/userinfo`、`/.well-known/**`
   等标准端点表达，消费方用 `iam-oauth2-client`，不经 SDK。
2. **契约对“任意已登记消费方”成立**：契约、字段、错误码不得出现单一消费方名字或只为它成立的注释；
   跨进程词汇唯一所有者是 `administration-api`（对应规范红线 1）。
3. **调用方身份服务端派生**：任何“谁在调用”的判断来自服务端认证与注册信息，不来自请求字段。
4. **失败关闭**：能力缺失/未实现时返回显式错误码，不用“恒假/恒真”stub 伪装成功。
5. **批量优先**：高频按 ID 读取提供批量契约并显式声明上限，避免消费方循环调用。
6. **迁移闭环**：移动或删除公共契约时同批更新调用方、测试、文档与发布说明（对应规范红线 9）。
7. **发布面收口**：`administration-api` 已发布 17 个 `*Operations`，而当前唯一消费方
   （`apollo-iam-server`）实际只引用 `UserAdministrationOperations` 一个（`SparkIamUserRepository`）。
   新增面必须能指明登记消费方与用途；无消费方的面先评估再决定"保留 / 收敛 / 退役"，不得因为已经发布就默认长期维护。

### 5.2 目标模块与契约分层

```text
integrations/
├── administration-api            # 数据面契约，不含 Token/协议能力
│   ├── identity / organization / enterprise / access / platform
│   └── shared                    # PageResult / AdministrationErrorCode / 异常族 / InvocationContext
├── administration-client-dubbo
├── administration-client-http
├── administration-spring-boot-starter
└── protection（保留能力面）      # 揭示/审计契约留在 administration-api，作为对外唯一保护契约；
                                  # 按能力单独准入，契约不含调用方自报字段
```

分层规则沿用规范 §2.3：契约在底层共享模块（无传输/框架类型）；适配器只做翻译；业务只依赖契约；装配层按
部署配置显式选择并快速失败；横切逻辑（认证头、租户头、trace、错误映射）集中在共享 Executor。

**依赖姿态与主机（host）义务**

`administration-client-dubbo` **自带自己的 Dubbo 消费实现，不引入 Dubbo 运行时、也不引入框架 Dubbo starter**：
它只依赖 `administration-api`，并把 `org.apache.dubbo:dubbo` 声明为 `provided`（注释即写明"消费应用自带运行时，
例如 `phoenix-dubbo-starter`"）。因此 SDK 不保证运行时能力，能力由 host 引入的 Dubbo 运行时提供。

`administration-spring-boot-starter` 在 `transport=dubbo` 时**只做校验**（`TransportSelection` 检查
`DubboReference` 是否在 classpath），不注册任何 Dubbo 适配器 Bean；`HttpTransportConfiguration` 只在
`transport=http` 时生效。所以 `transport=dubbo` 下 host 必须自己承担：

| host 义务 | 现状 | 影响 |
| --- | --- | --- |
| 引入 Dubbo 运行时 | apollo-iam-server 引入 `sparkzxl-distributed-dubbo-starter`（→ `sparkzxl-dubbo-starter` → `dubbo-spring-boot-starter`） | 缺失则启动期快速失败（starter 的 `TransportSelection`） |
| 注册 `org.apollo.integration.admin.dubbo` 的 16 个适配器 Bean | **host 自写**（apollo-iam-server 的 `DubboAdministrationConfiguration` 用 `@ComponentScan`） | 漏配则应用没有 `*AdministrationOperations` Bean |
| 提供上下文传播与错误码附件的 filter | 由 host 引入的运行时提供（见 §5.5/§5.6） | 换运行时即换语义，契约上未声明 |
| `auto-trust-serialize-class: true` | 两个 host 都配了 | 对象 attachment 序列化依赖该开关 |

**建议**：把"注册 Dubbo 适配器"下沉到 SDK 自己——由 `administration-client-dubbo` 通过 `spring.factories`
提供自动配置（`@ConditionalOnProperty(transport=dubbo)` + `@ConditionalOnClass(DubboReference.class)`），
host 只需提供运行时。这样 host 不必各自复制 `DubboAdministrationConfiguration`，SDK 的两条线装配也对称。

### 5.3 契约规范

- 命名：`*AdministrationOperations` 按子域拆分；入参 `*Command` / `*Query`，出参 `*Result`，分页统一
  `PageResult<T>`；不出现调用方流程词汇（如 `login`、`restrict-login`）。
- 错误语义：继续用 `AdministrationErrorCode` 与 `shared` 异常族（`UnauthenticatedException`、
  `ForbiddenException`、`NotFound`、`Conflict`、`RateLimited`、`Unavailable`、`Timeout`、`Protocol`、`Transport`），
  新增能力必须落到该族，不另建同义错误码。
- 上下文：`InvocationContext`（tenant/actor/trace，令牌不落日志）由 Executor 传递；
  业务契约不接收 `tenantId`、`caller` 等本应由服务端派生的字段。
- 批量：显式上限（现有揭示为 50/批、组织快照 200/批），在契约注释中写明。

### 5.4 消费方准入模型

- 消费方以登记客户端/服务身份接入，服务端按登记主体推导租户与调用方；
- 高敏能力（揭示、审计查询）要求按能力单独授权，未登记的消费方直接拒绝；允许名单按 **Dubbo 应用名**维护，
  当前登记 `apollo-iam-server-dubbo`，不再登记 `apollo-auth-server`（D1/D2/D4）；
- 传输协议由部署配置固定为 `dubbo` 或 `http`，不提供自动回退（ADR-0006 决策）。

### 5.5 传输等价性之一：调用上下文传播（机制已有，信任模型待定）

**先更正一处**：Dubbo 线的上下文传播**不需要新写代码**，但它**不是 SDK 提供的**——
`administration-client-dubbo` 把 Dubbo 声明为 `provided`，自己不引入运行时。传播能力来自
**host 引入的 Dubbo 运行时**：框架 `sparkzxl-dubbo-starter` 提供 `RequestContextFilter`
（`@Activate(group={PROVIDER,CONSUMER}, order=-2)`，SPI 自动生效），apollo-iam-server 通过
`sparkzxl-distributed-dubbo-starter` 引入它；换用别的运行时（例如 `phoenix-dubbo-starter`）语义就可能不同，
而 SDK 契约目前对此没有任何声明。`RequestContextFilter` 的行为：

- consumer 侧把 `RequestLocalContextHolder.getLocalMap()` 作为对象 attachment（键 `request-local-context`）传出；
- provider 侧把该 map 与 Dubbo 全部 attachments 合并后 `RequestLocalContextHolder.setLocalMap(...)`，
  并在 `onResponse` / `onError` 中 `remove()`；
- 这也是各服务需要 `auto-trust-serialize-class: true` 的原因（对象 attachment 要能序列化）。

**真正的问题不是"有没有传播"，而是两条线的信任模型不同**

| 线 | 服务端如何得到租户/主体 | 可信度 |
| --- | --- | --- |
| HTTP | 只信 `Authorization: Bearer`：`` 用 `authorizationService.findByToken` 反解 identity 与租户；`tenantId` 头还要求 `registeredClientId == master` + `source=apollo-user-web-admin` + **BFF 签名校验通过**（`TenantContextSignature`，60s 时效），否则回落到 token 内租户 | token/签名派生，可信 |
| Dubbo | 整包采信消费方进程内的 `RequestLocalContextHolder` 快照 | 消费方声明值，**不可信** |

因此：**Dubbo 线上到达的租户/主体是声明值，不能作为授权输入**。HTTP 侧刻意做的"租户必须来自 token 或签名上下文"
在 Dubbo 线没有等价物。这决定了 SDK 要补的是**准入与校验策略**，不是传导代码：

- 准入：provider 侧按 Dubbo 应用名（D4）过滤未登记调用方，不能只在应用服务里比字符串；
- 校验：服务端对通过准入的调用方，限定其可用租户集合（或要求同时携带 Bearer token 由服务端反解，
  与 HTTP 同源）；不允许"attachment 里写什么租户就是什么租户"。
- Dubbo 应用名可由 Dubbo 隐式参数直接取（消费端自动带上 `application`），无需 SDK 额外传导。

**客户端侧现状（决定改造顺序）**：apollo-iam-server 的租户与身份来源目前都是**过渡 mock**，
两者形态一致、位置正确、只差数据源：

| 项 | 现状 | 说明 |
| --- | --- | --- |
| `TenantContextInterceptor` + `TenantProperties`（`apollo.iam.tenant-id`，默认 `zj-platform`） | 拦截器在 `preHandle` 写入 `RequestLocalContextHolder`，`afterCompletion`/`afterConcurrentHandlingStarted` 回收，空值 fail-closed | 位置就是最终位置；**后续从身份读取**替换固定值，接口层读取方式不变 |
| `AdminMockIdentityInterceptor` + `AdminMockIdentityProperties` | 只在 `/admin/**` 生效，写入**标准属性**（`tenantId` / `userid` / `account` / `name` / `Authorization`），接口层经 `AdminContexts` 薄封装只读标准键，同样回收 | 自述为过渡实现，待 BFF 会话解析（`IamAdminBearerInterceptor`）接入后替换；**不引入第二种上下文路径**，键与 `IamAdminBearerInterceptor` 一致，Dubbo 传播回的就是这一份 |

**InvocationContext 载体的双轨现状与收敛方向（2026-10-15 补充）**

- `InvocationContextHolder`（administration-api）是 **HTTP 线**的上下文载体：
  `HttpInvocationExecutor.buildHeaders()` 读取它生成 `Authorization` / `tenantId` / `trace_id` /
  `X-Apollo-Actor` 四个头（token 缺 `Bearer ` 前缀时自动补）。
- **Dubbo 线没有任何消费者**：16 个 `Dubbo*AdministrationOperations` 纯透传；传递由框架
  `RequestContextFilter` 整包传播 `RequestLocalContextHolder` 完成。宿主手工
  `InvocationContextHolder.bind(...)` 在 Dubbo 线是**空转**。
- 现状宿主样板：apollo-iam-server `SparkIamUserRepository.call()` 手工
  `new InvocationContext(tenantId, null, token, null)` —— `actor` / `traceId` 恒为空
  （HTTP 线一旦启用会缺两个头），且每个 host 都要复制这一段。
- **收敛决策（方案 A + SDK 收敛）**：绑定下沉到 `administration-spring-boot-starter`，宿主不再手工构造：
  1. starter 新增自动配置（`@ConditionalOnClass(RequestLocalContextHolder)`）注册 BeanPostProcessor；
     `sparkzxl-core` 作为 **optional** 依赖，不破坏 `administration-client-dubbo` 只依赖
     `administration-api` 的边界；
  2. 匹配规则：bean 实现的接口位于 `org.apollo.oauth.administration.api.*` 且以
     `AdministrationOperations` 结尾；
  3. JDK 动态代理包装：调用前保存旧值 → 从标准请求上下文派生并绑定 → 调用 → finally 恢复旧值/清空；
  4. 字段映射：`tenantId ← getTenantId()`、`actor ← JWT_KEY_USER_ID`、
     `bearerToken ← JWT_TOKEN_HEADER`（裸 token 即可，executor 自动补前缀）、
     `traceId ← traceId()`（`"N/A"` 视为空）；
  5. 宿主配套：删除 `SparkIamUserRepository.call()` 的手工 bind/clear。
- 验收：starter 单测（字段映射、空值→null、`N/A`→null、恢复语义、异常路径同样恢复）；
  宿主 `mvn -o clean install`；**Dubbo 行为不变**（仍由 `RequestContextFilter` 传播）；
  切 HTTP transport 时四个头齐全。

**顺序约束**：Dubbo attachment 传出的租户就是这两个拦截器写入 `RequestLocalContextHolder` 的值，
因此**必须先完成"从身份读取"的来源替换，再切 Dubbo**；否则等于把一个固定 mock 租户声明给服务端，
而服务端按 §5.5 会采信。当前 `/admin/**` 的同名请求头已不被采信（`AdminMockIdentityInterceptor` 明确声明），
所以服务端无法自行纠正，只能由客户端先具备可信身份来源。

**需要固化为部署契约的运行时前提**（因为是 host 决定的，SDK 无法保证）：
`auto-trust-serialize-class: true`（对象 attachment 序列化）、`dubbo.provider.filter: -exception`
（关闭 Dubbo 内置 ExceptionFilter，由框架 `ExceptionEnhancedFilter` 接管，见 §5.6），
以及 provider 侧准入过滤的登记位置。

**上游已知风险（静态分析，需在框架仓库确认）**：`RequestContextFilter` 的 `client` 是 filter 实例上的
`ThreadLocal`，嵌套 Dubbo 调用（provider 内再发起 consumer 调用）时内层 `remove()` 会让外层 `onResponse`
读到初值，导致外层 provider **不执行** `RequestLocalContextHolder.remove()` → 线程池上下文残留；
provider 侧 `attachmentMap.putAll(threadLocalMap)` 未判空，未携带该 attachment 的调用会 NPE。
这两条属于框架侧缺陷，SDK 文档应记录为已知依赖风险。

### 5.6 传输等价性之二：失败语义与错误码

**先更正一处**：Dubbo 线的异常传递也不是"没有映射"。它同样由 host 引入的运行时提供——框架 `ExceptionEnhancedFilter`
（`@Activate(PROVIDER,CONSUMER)`）已实现：provider 侧把异常解析成
`RPC_ERROR_CODE` / `RPC_ERROR_MESSAGE` / `RPC_ORIGIN_SERVICE` 三个 attachment 并把异常替换为
`RuntimeException(message)`；consumer 侧读到错误码后还原为 `RpcCaptureException`
（`serialize.allowlist` 已登记该类型）。

**遗留问题**：`ExceptionCodeResolver.resolve(exception, fallback)` 先判 `exception instanceof BaseException`，
再按**精确类**查已注册 resolver，最后兜底 `ExceptionErrorCode.RPC_SERVICE_EXCEPTION`（`C0110`）。
`AdministrationException` 既不实现 `BaseException`，全仓也没有为它注册 resolver（唯一注册方是
`sparkzxl-mybatis-starter` 的数据库异常）。结果是：**403/404/409/429/503 这类 SDK 业务错误码在 Dubbo 线上被折叠成
单个 `C0110`，只剩原始 message**，而 HTTP 线保留精确语义。消费方因此无法按错误码写统一的重试与冲突处理，
规范 §2.3 第 10 条要求的"同一组契约测试"（成功/业务失败/传输失败/超时/无权限/不可用）在 Dubbo 线无法成立。

**设计（推荐 a）**

| 方案 | 做法 | 评价 |
| --- | --- | --- |
| a | 在 spark-iam-server 注册 `ExceptionCodeResolver`：把 `AdministrationException` 每个具体子类映射到对应 `AdministrationErrorCode`，让 `ADMN_xxx` 直接进 attachment；消费方按同一映射把 `RpcCaptureException` 还原为契约异常族 | 复用框架机制，改动小，双线错误码一致；**推荐** |
| b | 只在 SDK Dubbo 客户端把 `RpcCaptureException` 映射为契约异常 | 信息已被折叠，映射不完整，不宜单独使用 |
| c | 由 SDK 提供统一的"错误码→契约异常"映射函数，HTTP（status→异常）与 Dubbo（errorCode→异常）共用 | 与 a 组合，保证两条线可跑同一组契约测试 |

注意 `ExceptionCodeResolver` 按精确类匹配，子类逐个注册容易漏 → 注册器应集中在一处并用测试锁死
"新增异常子类未注册即失败"。

### 5.7 契约演进与版本

HTTP 契约的版本位在路径上（`/admin/api/v1`）；Dubbo 没有路径版本位，且现有适配器与服务端
都没有声明 `version` / `group`（`@DubboReference`、`@DubboService` 均为默认值）——默认值即事实契约。

**设计**：向后兼容的纯新增方法允许直接加；破坏性变更必须走并行接口或显式 Dubbo `version`，
并在本文档登记变更点与迁移窗口；不得靠"消费方一起发版"隐式达成，因为契约是发布的 artifact。

## 6. 迁移阶段与验收

| 阶段 | 内容 | 验收证据 |
| --- | --- | --- |
| S0 冻结与盘点 | 确认各契约的在线消费方与调用量；`apollo-auth-server` 迁移排期 | 调用方清单 + 确认记录 |
| S1 死代码清理 | 删除 `THIRD_LOGIN_*` 常量与注释 | 编译通过；`rg` 零引用；无行为变化 |
| S2 揭示面调用方与准入泛化 | 契约去 `gatewayCaller/requesterCaller`，服务端按登记名单派生调用方，支持 `apollo-auth-server` 门面 + `apollo-iam-server` 直连 | 揭示契约测试（成功 / 未登记拒绝 / 租户不匹配 / 审计缺失 / 字段越权）+ 边界守卫测试 |
| S3 令牌面退役 | 移除 §4.1 全部文件与装配，下调守卫基线 | 编译通过；标准端点回归；`AdministrationApiRemoteBoundaryGuardTest` 新基线 |
| S4 SDK 冻结 | 更新知识库 §7–§8、ADR 记录、SDK 使用文档；对外发布说明 | 文档与代码一致；契约清单复核为 0 专有面，保留能力面准入已登记 |

## 7. 非目标与风险

- 非目标：本轮不删除 `protection` 能力本身（`apollo-iam-server` 直连消费，跨语言接入方另走
  `apollo-data-protection` 的 Dubbo/HTTP 面），不改变数据保护运行时；不改动 Data 面契约行为；
  不改变 `apollo-data-protection` 服务与引擎的归属或部署方式（§10）。
- 风险 1：`TokenAdministrationOperations` 无消费方（已确认），按 D3 直接删除；风险降为“删除时同步下调守卫基线”。
- 风险 2：调用方识别改为 Dubbo 应用名后，`apollo-iam-server` 必须走 Dubbo 才能提供该上下文，
  而它当前走 HTTP（`iam-business` 排除了 `administration-client-dubbo`）→ 需要跨仓库确认与改造（§8.3-1）。
- 风险 3：Dubbo `application` attachment 可被消费方声明，若只在应用层比字符串，等于把旧的自报模型换个字段 →
  必须落到 provider 侧准入过滤（§8.3-2）。
- 风险 4：本评估只做静态与文档证据，不代表目标环境验收。

## 8. 结论清单

### 8.1 已关闭

| 原问题 | 结论 | 证据 |
| --- | --- | --- |
| 揭示面消费方 | `apollo-iam-server` **服务端直连** `administration-api.protection`（D2）；`apollo-auth-server` 不再接入、也不被接收（D1） | 用户决策 2026-10-14 |
| 令牌面是否退役、是否要补替代能力 | **退役**（D3），不补替代能力 | 用户决策 2026-10-14 |
| `TokenUserInfoCompatibilityService` / `TokenRevocationCompatibilityService` 是否还有代码内非 SDK 消费方 | **无**。唯一生产消费方就是 `TokenAdministrationOperationsDubboImpl` 自身，其余命中均为测试与守卫白名单 | 全仓引用扫描：除该 Dubbo 实现外，只有 `AdministrationApiRemoteBoundaryGuardTest` 与 `TokenUserInfoCompatibilityServiceImplTest` |
| `apollo-auth-server` 的 `userinfo` / `revoke` 实际来源 | **不是本契约**。它走 `oauth-sdk` 的标准端点（`/oauth/userinfo/web`、`revoke-token-url`） | `apollo-user-center/oauth-sdk` 的 `TokenEndpointManager:54`、`OauthEndpointManager:182`、`TokenEndpointClient:59` |
| `apollo-auth-server` 迁移时间点 | **不再需要**。它保留对 `apollo-user-center` 旧制品（`oauth-sdk`、`user-dubbo-client`）的依赖，与本 SDK 无关 | 用户决策 2026-10-14；`apollo-auth/apollo-auth-server/pom.xml:82,86` |

### 8.2 已定（2026-10-14 第二轮）

| 原问题 | 结论 |
| --- | --- |
| 调用方识别机制 | **Dubbo 应用名**：服务端从 Dubbo 调用上下文派生调用方，允许名单按 Dubbo 应用名维护（首位 `apollo-iam-server-dubbo`） |
| quota / dataflow / purchase 明文路径 | **不再允许它们接入**；`apollo-auth-server` 门面链路随之作废，不需要替代路径 |
| `spark-iam-server` 保护运行形态 | **只接进程模式**（embedded）；远程面保留给跨语言接入方（§10.4） |
| 令牌面是否还有调用方 | **无**；按 D3 直接删除，无需兼容期 |
| 跨语言 / 非 JVM 接入方 | **存在** → 保留 `apollo-data-protection` 的 Dubbo + HTTP 面（§10.4） |

### 8.3 仍需处理的执行项（非决策）

1. **`apollo-iam-server` 的调用传输与"Dubbo 应用名"识别必须一致**：`administration-client-dubbo` 才能提供 Dubbo
   应用名上下文，而 `iam-business` 当前引入 `administration-spring-boot-starter` 时**排除了**它（走 HTTP）。
   要么改成 Dubbo，要么为 HTTP 侧单列一套等价识别机制——二选一，需要确认。
2. **provider 侧准入过滤的落地范围**：Dubbo `application` attachment 由消费方声明，允许名单不能只在应用服务里
   比字符串；需要 provider 侧过滤/准入（范围待定：仅 protection 面，还是全部 `/admin/**` Dubbo 面）。
3. **面向 quota / dataflow / purchase 的历史计划要标记不再排期**：`apollo-auth-sdk` 的
   批量组织快照 / `resolve-workflow` / reveal 门面链路（见
   [当前事实与验收摘要](../verification/current-document-baseline-20261019.md)）在"不再允许接入"后失去目标消费方；
   其中组织批量快照属基础数据，是否另有用途需确认。
4. **Dubbo 线租户信任与准入落地**（§5.5）：上下文传播由框架 `RequestContextFilter` 提供，**不需要新写**；
   要定的是准入（provider 侧按应用名过滤）与租户校验（登记允许租户集合，或要求携带 Bearer token 由服务端反解），
   并把 `auto-trust-serialize-class`、`dubbo.provider.filter: -exception`、准入登记位置固化进部署契约。
5. **Dubbo 线错误码一致性**（§5.6）：注册 `ExceptionCodeResolver` 把 `AdministrationException` 各具体子类
   映射到 `AdministrationErrorCode`，使 `ADMN_xxx` 能过 Dubbo 线；并按
   "成功 / 业务失败 / 传输失败 / 超时 / 无权限 / 不可用"补齐两条线同一组契约测试。
   同时把框架两个已知缺陷（嵌套调用 ThreadLocal 残留、缺 attachment 时 NPE）记为依赖风险并反馈框架仓库。
6. **Dubbo 契约版本策略落地**（§5.7）：确认破坏性变更走并行接口还是显式 `version`，并在文档登记。
7. **SDK 自带 Dubbo 装配**（§5.2）：把适配器注册下沉到 `administration-client-dubbo` 的自动配置，
   host 只提供运行时；否则每个 host 都要复制 `DubboAdministrationConfiguration`。
8. **声明运行时前提并加 host 级契约测试**（§5.2/§5.5）：把"host 必须提供上下文传播、错误码附件、
   `auto-trust-serialize-class`"写成部署契约，并在 host（apollo-iam-server）加断言
   —— 至少校验 `DubboReference`、适配器类、以及 `RequestContextFilter` 的 SPI 资源存在，
   避免"运行时换了一版、传播静默失效"。
9. **客户端租户/身份来源先落地，再切 Dubbo**（§5.5）：`TenantProperties` 与
   `AdminMockIdentityProperties` 是过渡 mock，拦截器位置已经预留；需先替换为从身份读取
   （BFF 会话 / `SparkIamAdminBearerInterceptor`），否则 Dubbo 线会把固定 mock 租户声明给服务端。
10. **InvocationContext 绑定下沉到 starter**（§5.5，2026-10-15 已定方案 A + SDK 收敛）：宿主不再手工
   `new InvocationContext(...)`；`administration-spring-boot-starter` 通过
   `@ConditionalOnClass(RequestLocalContextHolder)` 的自动配置注册 BeanPostProcessor，用 JDK 动态代理包装
   所有 `org.apollo.oauth.administration.api.*AdministrationOperations` Bean，调用前从标准请求上下文派生
   `InvocationContext`（tenantId / userid / Authorization / traceId）并绑定，结束后恢复旧值；
   `sparkzxl-core` 为 optional 依赖。宿主侧删除 `SparkIamUserRepository.call()` 的手工 bind/clear。
   收益：Dubbo 线消除空转样板；HTTP transport 切换时 `Authorization` / `tenantId` / `trace_id` /
   `X-Apollo-Actor` 四头齐全（现状 actor/traceId 恒为空）。

## 10. 数据保护对外契约归属：统一走 `administration-api`，不新增独立数据保护 API

### 10.1 结论：运行形态与对外契约是两层

**第一层：`spark-iam-server` 的保护运行形态（对业务侧不可见）**

当前状态（2026-10-14 确认）：**`spark-iam-server` 自身只接进程模式**（`protection.sdk.mode=embedded`）。
远程形态保留，但它的消费者是**跨语言 / 非 JVM 接入方直接连 `apollo-data-protection-server`**，
不经过 `spark-iam-server` 的 `administration-api`。两种形态实现同一个 `DataProtectionClient` 契约：

| 形态 | 配置 | 走向 |
| --- | --- | --- |
| 远程 | `protection.sdk.mode=dubbo`（默认）或 `http` | `apollo-data-protection-server`（Dubbo `DataProtectionDubboService` 或 HTTP `/v1`） |
| 进程模式 | `protection.sdk.mode=embedded` | 进程内 `EmbeddedDataProtectionClient` → `core` / Provider |

即：`apollo-data-protection` 的服务与引擎归属不变，其 Dubbo / HTTP 面**按跨语言需求保留**；
`spark-iam-server` 侧若要切换形态只改部署配置，不改对外契约，也不需要业务消费方配合改造。

**第二层：业务侧消费 `spark-iam-server`（契约固定）**

1. **必须显式走 `administration-api`**（`api.protection.*`）：`apollo-iam-server`**服务端直连**从这里接入（D2），
   不得直连保护引擎，也不得依赖 `apollo-data-protection` 的 Dubbo/HTTP 客户端；`apollo-auth-server` 不再是消费方（D1）。
2. **必须显式调用**：普通查询/详情只返回掩码值；明文只能通过显式 `reveal` 获取（携带 `purpose` / `reason` /
   `correlationId`），禁止在 getter、DTO 序列化或普通查询里隐式触发。
3. 揭示面留在 `administration-api`，不另立 protection 模块、独立客户端或第二套契约。

### 10.2 依据：能力与显式属性已在 `spark-iam-server` 内

| 论断 | 证据 |
| --- | --- |
| 当前运行链路（进程内形态） | `apollo-auth → spark-iam-server 业务接口 → authorization-server → data-protection-adapter → EmbeddedDataProtectionClient → core/Provider`（[适配计划 §1](029-data-protection-adapter-implementation-plan-20261012.md)） |
| 引擎能力（加密/解密/索引/掩码/Provider/Key）由 embedded 提供 | [适配计划 §11.1](029-data-protection-adapter-implementation-plan-20261012.md) 职责表 |
| 显式属性已由本服务承载 | `authorization-server/src/main/resources/protection/protected-fields.json`（entityName/fieldName/ownerType/fieldCode/purpose/normalizer/maskRule/indexType）+ `@ProtectedOperation` + `ProtectedEntityCatalog` + `ProtectionDescriptorRegistry` |
| 保护专属表与治理面在本服务 | `sys_protected_field_value`、`sys_protected_field_reveal_audit`、`sys_protected_field_mode_state`；`/admin/data-protection/mode`、`/tasks`（受控模式切换与一键加密/解密） |
| 明文出口唯一且审计 fail-closed | 只有 `ProtectedFieldRevealApplicationService` 一条；审计写失败即 `AUDIT_UNAVAILABLE` 拒绝 |
| 消费链路已收敛到本服务 | 内嵌方案 §0 已核实：只有 `authorization-server` 声明 SDK 依赖并引用 `org.apollo.protection.*`；quota/dataflow/purchase 对 protection 零依赖 |
| 远程/进程两形态均已具备 | `apollo-data-protection-sdk` 的 `DataProtectionProperties.mode`（`dubbo` 默认 / `http`，`httpBaseUrl` 默认指向 `apollo-data-protection-server:8801`）；`EmbeddedProtectionAutoConfiguration` 以 `protection.sdk.mode=embedded` + `@ConditionalOnMissingBean(DataProtectionClient.class)` 装配 |
| 跨语言/非 JVM 接入方存在，须保留 dubbo + http | 用户决策 2026-10-14；Dubbo `DataProtectionDubboService` + HTTP `/v1`（`apollo-data-protection-api` / `apollo-data-protection-sdk`） |

### 10.3 边界与前提

- 形态选择是 `spark-iam-server` 的内部实现细节：`protection.sdk.mode` 决定远程或进程模式，
  对外契约、消费方代码与审计语义都不随之改变；切换按
  [适配计划](029-data-protection-adapter-implementation-plan-20261012.md) 的受控流程（`modeVersion` 发布、预检与二次确认）执行。
- 消费方必须显式调用：普通读掩码、明文显式 `reveal`，与既有
  [当前事实与验收摘要](../verification/current-document-baseline-20261019.md) 的
  “只新增显式 `revealProtectedFields`、不得隐式触发”约定一致。
- 契约仍按 §4.2 改造：删除调用方自报的 `gatewayCaller` / `requesterCaller`，
  调用方由服务端按 **Dubbo 应用名**派生并校验（允许名单首位 `apollo-iam-server-dubbo`，不再登记 `apollo-auth-server`）；
  能力级 allowlist、`purpose` 最小权限、审计与 50/批上限保持不变。
- quota / dataflow / purchase **不再接入**本服务；`apollo-auth-server` 门面链路作废，不提供替代路径。
- 内嵌方案 D0 明确“多调用方场景是内嵌方案的失效边界”：把消费方统一收在 `spark-iam-server` 契约上
  （不再经 `apollo-auth-server` 这类第三方门面），才能保证远程/进程两种形态都能自由选择。

### 10.4 已定（2026-10-14）

| 问题 | 结论 |
| --- | --- |
| `spark-iam-server` 保护运行形态 | **只接进程模式**（embedded）；仓库内无 `protection.sdk.mode` 是预期状态，配置在 Nacos |
| 跨语言 / 非 JVM 接入方 | **存在** → 保留 `apollo-data-protection` 的 **Dubbo 与 HTTP 两个面**，它们直连 `apollo-data-protection-server`，不占用 `spark-iam-server` 的 `administration-api` |
| 远程形态的价值 | 保留给跨语言接入方；不是 `spark-iam-server` 自身数据的运行路径 |

## 11. 证据索引

| 结论 | 证据 |
| --- | --- |
| 消费方登记已由 apollo-auth-server 变更为 apollo-iam-server（直连） | 用户决策 2026-10-14（D1/D2）；旧登记见 `docs/knowledge-base/oauth-server-ddd/01-target-module-boundaries.md:440` |
| 令牌面为 legacy 登录兼容遗留 | `docs/knowledge-base/oauth-server-ddd/adr/0008-extension-grant-authentication.md:25` |
| MFA 恒假 stub | `authorization-server/.../authentication/interfaces/operations/TokenAdministrationOperationsDubboImpl.java:50,59` |
| 裸 accessToken 入参 | 同上 `:66,74` |
| 揭示契约“仅门面可填” | `integrations/administration-api/.../protection/ProtectedFieldRevealCommand.java:10` |
| 调用方自报身份校验 | `authorization-server/.../protection/application/service/ProtectedFieldRevealApplicationService.java:50,176` |
| 服务端硬编码调用方名 | `authorization-server/.../identity/infrastructure/adapter/ProtectedFieldMfaContactFacadeAdapter.java:29,67` |
| 死常量 | `integrations/administration-client-http/.../internal/AdministrationPaths.java:139-151` |
| 三方登录契约已退役 | `git show --stat 319aec4`；`docs/verification/tenant-residual-cleanup-20261014.md` |
| 揭示能力保留、`apollo-iam-server` 直连 | 用户决策 2026-10-14；`apollo-iam-server/pom.xml:64`、`apollo-iam-server/iam-business/pom.xml:23-33`、`apollo-iam-server/docs/configuration/dependency-management.md:36` |
| 保护引擎在本服务内运行 | `apollo-data-protection/docs/implementation-plan-embedded.md`（D1、§0 现状基线、§4.2 引擎职责） |
| 显式属性目录 | `authorization-server/src/main/resources/protection/protected-fields.json` |
| 令牌面历史消费方（含 MFA 依赖，按 D3 退役） | `apollo-auth-server/.../AuthenticateServiceImpl.java:137,158` |
| `apollo-iam-server` 当前走 HTTP 客户端 | `apollo-iam-server/iam-business/pom.xml:23-33`（引入 starter 时排除 `administration-client-dubbo`） |
| 门面转发链路未落地 | `apollo-auth-sdk` 无 reveal 方法；`apollo-auth` 全仓无 `/rpc/protected-field/reveal` 实现 |
| `userinfo` / `revoke` 走标准端点而非本契约 | `apollo-user-center/oauth-sdk` 的 `TokenEndpointManager:54`、`OauthEndpointManager:182`、`TokenEndpointClient:59` |
| 运行形态与识别机制等二次决策 | 用户决策 2026-10-14（Dubbo 应用名识别；quota/dataflow/purchase 不再接入；只接进程模式；无令牌面调用方；保留跨语言 Dubbo+HTTP 面） |
| Dubbo 上下文传播由框架提供 | `sparkzxl-framework/sparkzxl-rpc/sparkzxl-dubbo-starter/src/main/java/com/github/sparkzxl/dubbo/filter/RequestContextFilter.java`（`@Activate` + `request-local-context` 对象 attachment） |
| Dubbo 错误码附件与 `RpcCaptureException` | 同目录 `ExceptionEnhancedFilter.java`（`RPC_ERROR_CODE` / `RPC_ERROR_MESSAGE` / `RPC_ORIGIN_SERVICE`）、`resources/security/serialize.allowlist` |
| 错误码解析按精确类匹配并兜底 `C0110` | `sparkzxl-framework/sparkzxl-core/src/main/java/com/github/sparkzxl/core/support/ExceptionCodeResolver.java`；全仓无 `AdministrationException` 注册 |
| 框架 SPI 自动激活 | `sparkzxl-rpc/sparkzxl-dubbo-starter/src/main/resources/META-INF/dubbo/org.apache.dubbo.rpc.Filter` |
| SDK 不带 Dubbo 运行时（provided 姿态） | `integrations/administration-client-dubbo/pom.xml`（`org.apache.dubbo:dubbo` 为 `provided`，注释指向 `phoenix-dubbo-starter`） |
| starter 在 dubbo 下只校验、不注册适配器 | `integrations/administration-spring-boot-starter/.../AdministrationClientAutoConfiguration.java`（仅有 `HttpTransportConfiguration` 嵌套配置 + `TransportSelection` 校验） |
| host 自写 Dubbo 适配器注册 | `apollo-iam-server/iam-business/.../infrastructure/config/DubboAdministrationConfiguration.java` |
| 守卫基线与白名单 | `authorization-server/src/test/java/org/apollo/oauth/architecture/AdministrationApiRemoteBoundaryGuardTest.java:40-56` |
| `apollo-auth-server` 未接入且不再需要接入新 SDK | `apollo-auth/apollo-auth-server/pom.xml:82,86`（仍依赖 `oauth-sdk` / `user-dubbo-client`，由 legacy user-center 提供） |
