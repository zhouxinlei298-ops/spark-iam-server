# Administration SDK 标准收敛与 apollo-auth-server 专有适配清理评估

- 状态：**评估与设计交付（2026-10-14）**，本轮不改运行时代码；每一项移除都要先满足下文门禁。
- 适用仓库：`spark-iam-server`（`integrations`、`authorization-server`）。
- 关联材料：[ADR-0006](../knowledge-base/oauth-server-ddd/adr/0006-administration-multi-protocol-clients.md)、
  [ADR-0008](../knowledge-base/oauth-server-ddd/adr/0008-extension-grant-authentication.md)、
  [目标模块与限界上下文 §7–§8](../knowledge-base/oauth-server-ddd/01-target-module-boundaries.md)、
  [apollo-auth-sdk 数据保护适配](apollo-auth-sdk-protected-data-adaptation.md)、
  [租户残余清理记录](../verification/tenant-residual-cleanup-20261014.md)。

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
3. **需要处置的适配代码（作废 / 移除 / 泛化）**：见 §4，精确到文件。其中死常量可低风险先行；
   令牌面退役与揭示面泛化必须先过消费方门禁。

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
- **揭示面是“能力保留、实现单点”**：能力本身对多消费方成立（`apollo-auth-server` 当前门面，`apollo-iam-server`
  后续直连；后者已在根 POM 管理 `administration-api`、`administration-client-dubbo`，`iam-business` 依赖
  `administration-spring-boot-starter`）。但当前契约把“单一门面”写进契约本身——`ProtectedFieldRevealCommand`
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
| R1 | `TokenAdministrationOperationsDubboImpl.getMfaConfigByAppId`（`:50`） | 恒返回 `mfaStatus=false` | stub 冒充真实查询；且**已确认有消费方依赖该字段**：`apollo-auth-server` 的 `AuthenticateServiceImpl`（`:158-164`）用 `isMfaStatus()` 决定是否返回 MFA 挑战 → 一旦迁移到本 SDK，MFA 分支会静默失效 | 登录绕过 MFA（安全回归，不是展示问题） | 退役该能力或显式 `NOT_SUPPORTED` 错误码；迁移前必须先修 |
| R2 | `createLoginMfaChallenge`（`:59`） | 恒返回 `required=false` | 同上；MFA 挑战链路已由新的交互编排承担，旧入口不应保留“假成功” | 同上 | 同上 |
| R3 | `userinfo(String accessToken)` / `revokeToken(String accessToken)`（`:66`、`:74`） | 在**管理数据面**接收裸 accessToken，返回完整用户资料 / 撤销令牌 | 令牌内省与撤销属授权服务器协议职责（`/oauth/**`、`/userinfo`），不是 Administration 数据；且以裸令牌为入参等于把令牌当口令传递 | 边界越权、令牌泄漏面扩大；违反“Administration 不处理授权事务” | 让消费方改用标准端点（`iam-oauth2-client`）；从 SDK 移除 |
| R4 | `checkUserRestrictLogin(appId, username)` | 读的是应用-用户登记数据，但命名与语义绑死“登录” | 数据面契约被调用方流程命名污染，其他消费方无法复用 | 契约通用性丧失 | 重命名为标准准入查询（如“用户是否登记到该应用”） |
| R5 | `ProtectedFieldRevealApplicationService.validate`（`:176`） | `gatewayCaller` 必须等于字面量 `"apollo-auth-server"`，而该值由**请求自报** | 调用方身份不是服务端派生的可信身份；且字面量写死单一消费方，第二个消费方（`apollo-iam-server`）接入时无法扩展 | 任何能进入该 Dubbo 面并可填写该字段的调用方都能通过校验；新消费方只能再加硬编码 | 调用方身份改由服务端派生；契约删除 `gatewayCaller`/`requesterCaller`；准入改为登记名单 |
| R6 | `administration-api` 的 `protection` 包 | 能力保留在对外 SDK 是对的，但契约含门面专用字段、装配按“唯一门面”假设 | 与“契约对任意已登记消费方成立”冲突：保留能力 ≠ 保留单一门面模型 | 每新增一个消费方就要复制门面或加硬编码 | 保留能力面，泛化调用方建模 + 能力级准入（§4.2） |
| R7 | `TokenUserInfoCompatibilityService(Impl)`、`TokenRevocationCompatibilityService(Impl)` 落在 `iam.federation.social.login` 包 | 令牌生命周期兼容服务放在“社交登录”子域 | 归属错误，且是已退役社交链路的产物；`AdministrationApiRemoteBoundaryGuardTest` 已把它计入白名单债务 | 子域语义漂移、债务沉淀 | 随 §4.1 一并退役 |
| R8 | `AdministrationPaths` 中 10 个 `THIRD_LOGIN_*` 常量（`:139–151`） | 无任何引用，仍宣告 `/admin/api/v1/third-login-*` | 契约已删除但路径面残留，对外宣告了不存在的接口 | 误导接入方、静态面失真 | 立即删除常量与两行注释 |
| R9 | `TokenUserInfoResult` 等第三方消费 DTO | 与数据面 DTO 共用 `administration-api` | 契约只为单一消费方设计，违背“外部契约词汇唯一所有者、对任意消费方成立” | 契约随单一消费方漂移 | 随对应能力面一起处置 |

## 4. 处置清单：作废 / 移除 / 泛化

### 4.1 令牌生命周期面（专有面）

门禁：**必须先确认没有在线消费方**。当前 `apollo-auth-server` 仍依赖旧 `user-dubbo-client:1.0-SNAPSHOT`
（`apollo-auth/apollo-auth-server/pom.xml:86`），尚未接入本 SDK，因此退役前要同步完成它的迁移或明确豁免。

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

### 4.2 受保护字段揭示面（保留能力，泛化调用方与准入）

**能力保留**：`apollo-auth-server` 当前作为门面消费，`apollo-iam-server` 后续直接调用，因此不删除能力、
不退出 SDK。要改的是把单一门面假设写死的那部分实现：

- 契约侧：`ProtectedFieldRevealCommand` 删除 `gatewayCaller` / `requesterCaller`；`tenantId` 同样由服务端派生。
  调用方身份来自服务端认证上下文（登记客户端 / 调用上下文），不再由请求自报。
- 服务端：移除 `TRUSTED_GATEWAY` / `GATEWAY_CALLER` 字面量，改为**登记调用方允许名单**（当前至少含
  `apollo-auth-server` 与后续的 `apollo-iam-server`）；未登记调用方直接拒绝。
- 进程内调用：`ProtectedFieldMfaContactFacadeAdapter` 作为进程内可信调用，改用显式的内部/系统调用方语义，
  不再冒充网关名字。
- 保留既有安全基线：能力级 allowlist、`purpose` 与字段最小权限（`purposeAllows`）、
  `ATTEMPT`/`RESULT` 审计、批量上限（50/批）、租户一致性校验。
- 模块侧：**留在 `administration-api`**，作为对外唯一的保护契约；不另立 protection 模块、独立客户端或第二套
  数据保护 API。契约按要求改造为“不含调用方自报字段 + 能力级准入”。

### 4.3 死代码（可立即清理，风险最低）

- `AdministrationPaths.java:139–151`：`// 第三方登录应用`、`// 联邦` 两行注释与 10 个 `THIRD_LOGIN_*` 常量。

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
- 高敏能力（揭示、审计查询）要求按能力单独授权，未登记的消费方直接拒绝（当前为 `apollo-auth-server` 门面，
  后续包含 `apollo-iam-server` 直连），允许名单由服务端维护；
- 传输协议由部署配置固定为 `dubbo` 或 `http`，不提供自动回退（ADR-0006 决策）。

## 6. 迁移阶段与验收

| 阶段 | 内容 | 验收证据 |
| --- | --- | --- |
| S0 冻结与盘点 | 确认各契约的在线消费方与调用量；`apollo-auth-server` 迁移排期 | 调用方清单 + 确认记录 |
| S1 死代码清理 | 删除 `THIRD_LOGIN_*` 常量与注释 | 编译通过；`rg` 零引用；无行为变化 |
| S2 揭示面调用方与准入泛化 | 契约去 `gatewayCaller/requesterCaller`，服务端按登记名单派生调用方，支持 `apollo-auth-server` 门面 + `apollo-iam-server` 直连 | 揭示契约测试（成功 / 未登记拒绝 / 租户不匹配 / 审计缺失 / 字段越权）+ 边界守卫测试 |
| S3 令牌面退役 | 移除 §4.1 全部文件与装配，下调守卫基线 | 编译通过；标准端点回归；`AdministrationApiRemoteBoundaryGuardTest` 新基线 |
| S4 SDK 冻结 | 更新知识库 §7–§8、ADR 记录、SDK 使用文档；对外发布说明 | 文档与代码一致；契约清单复核为 0 专有面，保留能力面准入已登记 |

## 7. 非目标与风险

- 非目标：本轮不删除 `protection` 能力本身（明确保留给 `apollo-iam-server` 后续调用），不改变数据保护运行时；
  不改动 Data 面契约行为；不改变 `apollo-data-protection` 服务与引擎的归属或部署方式（§10）。
- 风险 1：`TokenAdministrationOperations` **已确认有在线消费方**：`apollo-auth-server` 的登录链路调用
  `checkUserRestrictLogin` 与 `getMfaConfigByAppId`（`AuthenticateServiceImpl:137,158`）。删除前必须先让它改走
  替代能力，否则会造成登录入口不可用；工作区之外是否还有消费方以 S0 调用量盘点为硬门禁。
- 风险 2：揭示调用方身份从“自报字符串”改为“服务端派生 + 登记名单”需要 `apollo-auth-server` 侧同步改造，
  并与 `apollo-iam-server` 的接入方式一起确定 → 需要跨仓库协同，不在单仓库内闭环。
- 风险 3：本评估只做静态与文档证据，不代表目标环境验收。

## 8. 待确定清单

### 8.1 已关闭（2026-10-14 复查）

| 原问题 | 结论 | 证据 |
| --- | --- | --- |
| `TokenUserInfoCompatibilityService` / `TokenRevocationCompatibilityService` 是否还有代码内非 SDK 消费方 | **无**。唯一生产消费方就是 `TokenAdministrationOperationsDubboImpl` 自身，其余命中均为测试与守卫白名单 | 全仓引用扫描：除该 Dubbo 实现外，只有 `AdministrationApiRemoteBoundaryGuardTest` 与 `TokenUserInfoCompatibilityServiceImplTest` |
| `apollo-auth-server` 的 `userinfo` / `revoke` 实际来源 | **不是本契约**。它走 `oauth-sdk` 的标准端点（`/oauth/userinfo/web`、`revoke-token-url`）；未发现 Dubbo `userinfo` / `revoke` 的调用点 | `apollo-user-center/oauth-sdk` 的 `TokenEndpointManager:54`、`OauthEndpointManager:182`、`TokenEndpointClient:59` |
| `apollo-auth-server` 是否真的消费令牌面 | **是，但只消费两个方法**：`checkUserRestrictLogin`（真实实现）与 `getMfaConfigByAppId`（恒假 stub，见 R1） | `apollo-auth-server/.../AuthenticateServiceImpl.java:137,158` |

### 8.2 仍待确定

1. `apollo-auth-server` 迁移到 `spark-iam-server` 构件的时间点。它当前仍依赖 `apollo-user-center` 的旧制品
   （`oauth-sdk:1.0.6-SNAPSHOT`、`user-dubbo-client:1.0-SNAPSHOT`），尚未接入任何新 SDK。
2. `apollo-iam-server` 接入 `administration-api.protection` 的方式：服务端直连 `spark-iam-server`，
   还是经 `apollo-auth-server` 门面透出；两种方式的调用方登记、配额（50/批）与审计归属需要提前确定。
3. `TokenAdministrationOperations` 在工作区之外是否还有在线消费方（S0 调用量盘点为硬门禁）。
4. R1 的处置口径：为 `apollo-auth-server` 提供 MFA 判定的替代能力，还是让登录链路整体改走新的交互编排。

## 10. 数据保护对外契约归属：统一走 `administration-api`，不新增独立数据保护 API

### 10.1 结论：运行形态与对外契约是两层

**第一层：`spark-iam-server` 的保护运行形态（对业务侧不可见，部署期选择）**

两种都成立，实现的是同一个 `DataProtectionClient` 契约：

| 形态 | 配置 | 走向 |
| --- | --- | --- |
| 远程 | `protection.sdk.mode=dubbo`（默认）或 `http` | `apollo-data-protection-server`（Dubbo `DataProtectionDubboService` 或 HTTP `/v1`） |
| 进程模式 | `protection.sdk.mode=embedded` | 进程内 `EmbeddedDataProtectionClient` → `core` / Provider |

即：`spark-iam-server` 的数据保护可以独立走 `apollo-data-protection-server`，也可以走进程模式；
切换只改部署配置，不改对外契约，也不需要消费方配合改造。`apollo-data-protection` 的服务与引擎归属不变
（`server` / `embedded` / `core` / `provider` 的定位与部署方式不在本次范围内）。

**第二层：业务侧消费 `spark-iam-server`（契约固定）**

1. **必须显式走 `administration-api`**（`api.protection.*`）：`apollo-auth-server` 与后续 `apollo-iam-server`
   都从这里接入，不得直连保护引擎，也不得依赖 `apollo-data-protection` 的 Dubbo/HTTP 客户端。
2. **必须显式调用**：普通查询/详情只返回掩码值；明文只能通过显式 `reveal` 获取（携带 `purpose` / `reason` /
   `correlationId`），禁止在 getter、DTO 序列化或普通查询里隐式触发。
3. 揭示面留在 `administration-api`，不另立 protection 模块、独立客户端或第二套契约。

### 10.2 依据：能力与显式属性已在 `spark-iam-server` 内

| 论断 | 证据 |
| --- | --- |
| 当前运行链路（进程内形态） | `apollo-auth → spark-iam-server 业务接口 → authorization-server → data-protection-adapter → EmbeddedDataProtectionClient → core/Provider`（[适配计划 §1](data-protection-adapter-implementation-plan-20261012.md)） |
| 引擎能力（加密/解密/索引/掩码/Provider/Key）由 embedded 提供 | [适配计划 §11.1](data-protection-adapter-implementation-plan-20261012.md) 职责表 |
| 显式属性已由本服务承载 | `authorization-server/src/main/resources/protection/protected-fields.json`（entityName/fieldName/ownerType/fieldCode/purpose/normalizer/maskRule/indexType）+ `@ProtectedOperation` + `ProtectedEntityCatalog` + `ProtectionDescriptorRegistry` |
| 保护专属表与治理面在本服务 | `sys_protected_field_value`、`sys_protected_field_reveal_audit`、`sys_protected_field_mode_state`；`/admin/data-protection/mode`、`/tasks`（受控模式切换与一键加密/解密） |
| 明文出口唯一且审计 fail-closed | 只有 `ProtectedFieldRevealApplicationService` 一条；审计写失败即 `AUDIT_UNAVAILABLE` 拒绝 |
| 消费链路已收敛到本服务 | 内嵌方案 §0 已核实：只有 `authorization-server` 声明 SDK 依赖并引用 `org.apollo.protection.*`；quota/dataflow/purchase 对 protection 零依赖 |
| 远程/进程两形态均已具备 | `apollo-data-protection-sdk` 的 `DataProtectionProperties.mode`（`dubbo` 默认 / `http`，`httpBaseUrl` 默认指向 `apollo-data-protection-server:8801`）；`EmbeddedProtectionAutoConfiguration` 以 `protection.sdk.mode=embedded` + `@ConditionalOnMissingBean(DataProtectionClient.class)` 装配 |

### 10.3 边界与前提

- 形态选择是 `spark-iam-server` 的内部实现细节：`protection.sdk.mode` 决定远程或进程模式，
  对外契约、消费方代码与审计语义都不随之改变；切换按
  [适配计划](data-protection-adapter-implementation-plan-20261012.md) 的受控流程（`modeVersion` 发布、预检与二次确认）执行。
- 消费方必须显式调用：普通读掩码、明文显式 `reveal`，与既有
  [apollo-auth-sdk 数据保护适配](apollo-auth-sdk-protected-data-adaptation.md) 的
  “只新增显式 `revealProtectedFields`、不得隐式触发”约定一致。
- 契约仍按 §4.2 改造：删除调用方自报的 `gatewayCaller` / `requesterCaller`，
  调用方由服务端按登记名单派生；能力级 allowlist、`purpose` 最小权限、审计与 50/批上限保持不变。
- 内嵌方案 D0 明确“多调用方场景是内嵌方案的失效边界”：把消费方统一收在 `spark-iam-server` 门面，
  才能保证远程/进程两种形态都能自由选择。

### 10.4 待确认

- 各环境实际采用哪种形态：仓库内没有 `protection.sdk.mode`（配置在 Nacos，例如 `apollo-user-iam.yaml` 只登记了
  `protection.sdk.application.id`），而部署文档仍保留“data-protection SDK 需要 SM2 请求签名密钥文件”的启动前置，
  两种形态的痕迹都在 → 必须逐环境核对实际生效值与依赖（远程依赖 `apollo-data-protection-server` 可用性、
  Dubbo/HTTP 极性和 SM2 签名链路；进程形态依赖策略文件与密钥物料随应用发布）。
- 是否存在工作区之外、跨语言或非 JVM 的接入方需要独立的数据保护调用面；若有，需单独评估。

## 11. 证据索引

| 结论 | 证据 |
| --- | --- |
| SDK 消费方登记为 apollo-auth-server | `docs/knowledge-base/oauth-server-ddd/01-target-module-boundaries.md:440` |
| 令牌面为 legacy 登录兼容遗留 | `docs/knowledge-base/oauth-server-ddd/adr/0008-extension-grant-authentication.md:25` |
| MFA 恒假 stub | `authorization-server/.../authentication/interfaces/operations/TokenAdministrationOperationsDubboImpl.java:50,59` |
| 裸 accessToken 入参 | 同上 `:66,74` |
| 揭示契约“仅门面可填” | `integrations/administration-api/.../protection/ProtectedFieldRevealCommand.java:10` |
| 调用方自报身份校验 | `authorization-server/.../protection/application/service/ProtectedFieldRevealApplicationService.java:50,176` |
| 服务端硬编码调用方名 | `authorization-server/.../identity/infrastructure/adapter/ProtectedFieldMfaContactFacadeAdapter.java:29,67` |
| 死常量 | `integrations/administration-client-http/.../internal/AdministrationPaths.java:139-151` |
| 三方登录契约已退役 | `git show --stat 319aec4`；`docs/verification/tenant-residual-cleanup-20261014.md` |
| 揭示能力保留（多消费方） | 用户决策 2026-10-14；`apollo-iam-server/pom.xml:64`、`apollo-iam-server/iam-business/pom.xml:23-33`、`apollo-iam-server/docs/configuration/dependency-management.md:36` |
| 保护引擎在本服务内运行 | `apollo-data-protection/docs/implementation-plan-embedded.md`（D1、§0 现状基线、§4.2 引擎职责） |
| 显式属性目录 | `authorization-server/src/main/resources/protection/protected-fields.json` |
| 令牌面在线消费方（含 MFA 依赖） | `apollo-auth-server/.../AuthenticateServiceImpl.java:137,158` |
| `userinfo` / `revoke` 走标准端点而非本契约 | `apollo-user-center/oauth-sdk` 的 `TokenEndpointManager:54`、`OauthEndpointManager:182`、`TokenEndpointClient:59` |
| 形态配置在 Nacos、两种形态痕迹并存 | `docs/verification/protection-key-domain-cutover-20261014.md:9`；`docs/deploy/passkey-rp-config-and-trusted-domain-runbook-20260918.md:167` |
| 守卫基线与白名单 | `authorization-server/src/test/java/org/apollo/oauth/architecture/AdministrationApiRemoteBoundaryGuardTest.java:40-56` |
| 消费方尚未接入新 SDK | `apollo-auth/apollo-auth-server/pom.xml:86`（`user-dubbo-client` 依赖） |
