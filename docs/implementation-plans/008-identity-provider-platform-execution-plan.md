# 身份供应商平台落地执行计划

> 文档有效性（2026-10-19）：有效专项 / 契约或操作参考；具体完成状态须结合本页较新记录与当前源码。旧轮次的提交、环境与测试状态保留为历史证据，不自动代表当前状态。
> 当前事实见 [基线核对](../verification/current-document-baseline-20261019.md)，环境门禁见 [验收台账](../deploy/current-environment-acceptance-20261019.md)。

## 文档信息

| 项目 | 内容 |
| --- | --- |
| 文档状态 | In Progress；P0 正式验收与后续阶段验收未闭环 |
| 版本 | 1.5 |
| 日期 | 2026-08-16 |
| 适用系统 | `apollo-user-center`（`authorization-server`）、`spark-user-web`、`spark-iam` |
| 目标能力 | 将现有 JustAuth 社交登录升级为可配置、可扩展、按租户隔离的 Identity Provider 平台 |
| 首期协议 | JustAuth 兼容、OpenID Connect；通用 OAuth 2.0 在 OIDC 稳定后交付 |
| 统一回调 | `${issuer}/oauth/interactions/social/callback` |
| 不包含 | Keycloak 内核替换、BinHub 历史链路迁移、LDAP 用户联邦、首期 SAML、多组织身份归并 |
| 配套图表 | [身份供应商平台目标架构](../diagrams/process/identity-provider/identity-provider-platform/身份供应商平台目标架构.svg)、[供应商配置到登录闭环](../diagrams/process/identity-provider/provider-config-login-loop/供应商配置到登录闭环.svg)，可编辑源文件均为同名 `.drawio` |

## 文档变更

- v1.5：2026-08-16 注册快照边界修订：apollo-auth-server 负责解析 BinHub profile 并组装本地用户、`sys_third_login_user`、自然人组织/角色、企业与 callback/user 绑定的完整注册快照；用户中心仅校验、持久化、维护关系、签发 token 并发布携带快照租户的登录成功审计事件。跨服务契约不传递 raw `thirdToken`。
- v1.4：2026-08-16 callback 边界修订：`sys_social_login_callback` 从用户中心契约、运行时和表基线移除，apollo-auth-server 直接读取自身 Nacos 配置；BinHub profile 解析留在 apollo-auth-server，用户中心仅持久化注册数据并签发 token。`sys_social_sso_config` 同步退出运行时；旧的 14 号双库脚本已随旧脚本集废弃（Kingbase 由 MySQL 结构一次性重建）。
- v1.3：2026-08-16 边界修订：明确 `sys_social_user` 与 `sys_third_login_user` 是两个概念；不保留旧标准社交兼容链路，BinHub 仅保留 `apollo-auth` 侧调用契约，无关 CRUD 与历史表在切换后删除。
- v1.2：2026-08-16 状态同步：区分代码/本地测试证据与计划验收状态，说明标准社交登录基础已推进到灰度护栏，但 P0 门禁与 P1-P6 验收尚未更新为完成。
- v1.1：补充 Keycloak 式供应商目录、可信图标契约、租户配置向导、interaction 登录入口和未绑定账号处理，形成从配置到登录的前端闭环。
- v1.0：结合 `authorization-server` 当前实现、标准社交登录迁移方案和并行 callback 改造，形成可排期执行的 P0-P6 计划。

> 本文是 `docs/implementation-plans/008-identity-provider-platform-execution-plan.md` 的可执行落地版本。两者冲突时，以本文为准。
> 原文中 DIRECT 与 INTERACTION 双 callback 的目标已被本方案修订：目标态只有 authorization interaction 拥有
> 社交 Provider 的发起、state、callback、SSO 建立和授权恢复语义。

---

## 当前状态快照（2026-08-16）

| 口径 | 当前状态 | 说明 |
| --- | --- | --- |
| 代码/本地测试 | 基础能力已落地 | 统一 interaction callback、租户 Provider 配置、JustAuth 装配、外部身份绑定/自动注册/解绑、Nacos Secret 引用、OIDC client Flow 基础、管理端与 interaction 登录入口均已有代码和针对性测试；标准社交登录迁移记录显示阶段 3-7 的代码与灰度护栏已准备。 |
| 计划验收 | P0 未闭环 | P0-T1 不能仅以代码存在判断完成，仍需 callback URI、state 重放、跨租户、SSO 建立和失败重试验收记录；ADR/威胁模型、跨仓库版本矩阵也未冻结。 |
| 产品化缺口 | P1-P6 未按本计划验收 | Definition/Adapter SPI、通用外部 OIDC Adapter、Secret 多版本与健康检查、配置生命周期、事件告警、Kingbase 重建（由 MySQL 结构一次性重建）、真实 IdP、多节点灰度和旧 callback 退役仍需执行并留证。 |
| 环境缺口 | 未执行生产切换 | 目标数据库迁移、真实密钥导入、真实第三方 callback、allowlist 灰度和稳定期观察均未记录完成。 |

---

## 〇、可行性结论与核心决策

### 0.1 可行性结论

结论为**有条件可实施**。现有代码已具备租户 Provider 配置、JustAuth Adapter、Redis interaction、外部身份绑定、
HMAC subject、Nacos 密钥引用和灰度开关，首期不需要拆分独立 Broker 服务。主要工作集中在稳定 SPI、统一 Definition、
OIDC 协议安全、配置生命周期和管理端，属于现有模块边界内的增量演进。

前端闭环同样**可实施，但当前骨架不能直接验收**。Vue 3/Arco、interaction 登录页、管理 API 客户端和社交管理页面均可复用；
真正的前置是 P1 的 Definition/品牌/schema 契约和 P2 的最终入口投影。若先继续扩展旧 CRUD 表单，会形成第二套 Provider
事实来源，后续仍需返工。

| 能力 | 当前成熟度 | 结论 |
| --- | --- | --- |
| Interaction 内社交登录 | 已存在，并行任务正在统一 callback 与 SSO 结果处理 | 可复用，作为所有后续阶段硬前置 |
| JustAuth Provider | 已有 Adapter、Dispatcher、source allowlist 和真实配置装配 | 可增量收口为 Definition/Adapter |
| 租户 Provider 配置 | `sys_social_provider`、`sys_social_provider_config` 已存在 | 可扩表，不重建主模型 |
| 外部身份绑定 | `sys_social_user` 已有配置实例 + subject HMAC 唯一键 | 可复用，需补齐自助绑定和解绑门禁 |
| State/Interaction | `AuthorizationInteractionStore` 支持跨请求交互状态 | 可复用，callback 必须原子消费并阻止重放 |
| 密钥管理 | Nacos AES-GCM 引用已存在 | 可复用存储适配器，需增加版本与原子切换 |
| 通用 OIDC | 有 Nimbus 与 OIDC Client 基础，但无外部 IdP 完整 Adapter | 需要新增协议实现和 SSRF/JWKS 防护 |
| Provider 管理前端 | 已有目录、租户配置和绑定页面骨架 | 仍使用 CRUD 表格、静态表单和旧 API，需按 Definition/Config 重构 |
| Interaction 登录前端 | 已能展示文字按钮并调用 interaction authorize | 需补 `iconKey`、服务端展示决策、逐 Provider 状态和绑定闭环 |
| SAML | Java 8 基线下无受维护的目标实现 | 首期不实施，JDK 升级后单独立项 |

### 0.2 核心决策

| # | 决策 | 说明 |
| --- | --- | --- |
| D1 | 模块化单体 + Adapter SPI | 保持 `authorization-server` 单部署单元，Spark IAM 提供稳定 SPI，Apollo 提供管理与运行时适配 |
| D2 | Interaction 是唯一社交登录宿主 | Provider 发起和回调都绑定 authorization interaction；唯一 callback 为 `/oauth/interactions/social/callback` |
| D3 | 直接门户不拥有独立回调 | 门户如需社交登录，先发起标准 OAuth/OIDC 授权并创建 interaction，再选择 Provider；旧 `/social-login/callback` 不再由运行时生成或登记 |
| D4 | Definition 与租户实例分离 | Definition 描述代码能力与 schema；`public_id` 描述租户的一组凭据和策略，绑定只关联配置实例 |
| D5 | 运行时只消费可信快照 | callback 根据 interaction 中的 Provider public ID 显式读取 `tenant_id + public_id` 快照，不依赖请求 ThreadLocal 的隐式租户条件 |
| D6 | Definition schema 由代码控制 | 数据库只保存已发布定义的版本与摘要，不接受 Java 类名、脚本或前端提交的 schema |
| D7 | 默认不持久化上游 token | 登录只消费 token 获取身份；确需调用上游 API 时另建加密授权客户端能力，不复用登录绑定表 |
| D8 | OIDC 先于通用 OAuth2 | 先交付 issuer/discovery/JWKS/nonce 约束更明确的 OIDC；任意 endpoint 式 OAuth2 需额外安全评审 |
| D9 | Secret 采用版本记录 + 原子指针 | Nacos/Vault 保存密文，数据库保存版本引用和状态；健康检查通过后才切换 active version |
| D10 | SAML 延后 | 完成 JDK 与 Spring Boot 升级决策后再选择受维护的 OpenSAML 版本，不在本计划关键路径内 |
| D11 | 品牌元数据是可信 Definition | 固定社交类型由代码发布 `category/iconKey`，前端只从本地受控图标注册表渲染；不接受任意远程图标 URL、SVG 或 CSS |
| D12 | 登录展示由服务端裁决 | interaction 根据应用、租户、配置、Secret 和灰度策略返回最终入口及排序；前端不自行拼接、过滤或选择 AUTO_REDIRECT |

### 0.3 目标架构

![身份供应商平台目标架构](../diagrams/process/identity-provider/identity-provider-platform/身份供应商平台目标架构.svg)

图中主链路只有一条：浏览器在 interaction 中选择 Provider，外部 IdP 回到统一 callback，本地身份验证成功后恢复
原 authorization request。管理 API、数据库和 Secret Store 只提供可信配置，不处理授权事务。

前端配置与使用闭环如下。平台发布 Definition 后，租户从目录创建配置、写入 Secret、健康检查并启用；只有形成
可信运行时快照的实例才会进入 interaction 登录页。目录图标和登录按钮使用同一个 `iconKey` 语义，但分别由管理端
和授权交互 API 返回各自最小投影。

![供应商配置到登录闭环](../diagrams/process/identity-provider/provider-config-login-loop/供应商配置到登录闭环.svg)

---

## 一、现状与代码着陆点（已校验）

### 1.1 并行 callback 改造

以下文件正在由并行任务修改，本文不重复实现，P0 只负责集成验收：

| 锚点 | 当前在途目标 |
| --- | --- |
| `authorization/interaction/interfaces/AuthorizationInteractionController.java` | `/oauth/interactions/social/callback` 作为 interaction callback，认证成功后建立 SSO Session |
| `authorization/sociallogin/application/service/ApolloSocialInteractionService.java` | 发起和回调均覆盖 Provider `redirect-uri`，返回本地 `AuthenticatedIdentity` 或可重试结果 |
| `authorization/sociallogin/application/service/SocialCallbackUriFactory.java` | 从稳定 issuer 计算 interaction callback URI |
| `authorization/sociallogin/domain/model/SocialInteractionCallbackResult.java` | 封装 callback 后的跳转位置与可信本地身份 |

P0 合入门禁：不得仅以文件存在判断完成，必须通过 callback URI、state 重放、跨租户、SSO 建立和失败重试测试。

### 1.2 authorization-server 运行时

```text
POST /oauth/interactions/social/authorize
  -> ApolloSocialInteractionService.authorize
  -> AuthorizationSocialProviderFacade.findEnabledByProviderId
  -> SocialLoginCoordinator.authorizationUrl
  -> SocialLoginProviderGateway / Adapter

GET /oauth/interactions/social/callback
  -> ApolloSocialInteractionService.callback
  -> SocialLoginCoordinator.authenticate
  -> SocialLoginOutcomeResolver
  -> sys_social_user 绑定解析
  -> interaction 写入 subject
  -> SSO Session
  -> /oauth/login -> resume -> authorization code
```

| 能力 | 现有实现 | 缺口 |
| --- | --- | --- |
| Provider 装配 | `ApolloSocialLoginProviderRepository` | 当前只接受 `JUSTAUTH`，schema 固定为 `agentId/enablePkce` |
| Adapter 分发 | `ApolloSocialLoginProviderGateway` + Spark IAM dispatcher | 缺 Definition Registry 与 OIDC Adapter |
| Interaction 登录 | `ApolloSocialInteractionService` | 等待并行 callback 改造完成并回归 |
| 绑定解析 | `ApolloSocialIdentityService`、`SocialUserBindingService` | 自助绑定、自动注册和解绑安全门禁未形成完整闭环 |
| Provider 入口 | `SocialLoginEntryService` | 需改为按应用策略、租户、灰度 allowlist 的交集返回 |
| 上游 token | `SocialLoginCoordinator.persistAuthenticatedOutcome` | 与“默认不保存”目标冲突，需引入显式持久化策略 |

### 1.3 管理面与数据

现有表：

- `sys_social_provider`：Provider 目录，已有 `provider_code/adapter_type/adapter_source/status`。
- `sys_social_provider_config`：租户配置实例，已有 `public_id/tenant_id/client_id/client_secret_ref/entry_mode/binding_policy`。
- `sys_social_user`：外部身份绑定，已有 `(provider_config_id, provider_subject_hmac)` 唯一键。
- `sys_social_provider_secret_audit`：密钥写入审计，但尚无多版本实体。
- `sys_auth_server_event`：可承载登录、绑定与安全事件，不再新增重复的通用登录审计表。

现有管理接口以 CRUD 为主，存在自动生成接口、路径风格不统一和敏感实体写入口，需要按本计划收口为显式命令 API。

### 1.4 spark-iam 边界

`iam-social-login` 已提供 `SocialLoginCoordinator`、Provider Repository、Adapter Dispatcher、Outcome Resolver 和统一结果；
`iam-social-login-justauth` 已提供 JustAuth Adapter。新增能力应继续落在这些边界，`spark-iam` 不依赖 Apollo 表、
Nacos 或租户实体。

### 1.5 spark-user-web 现状

| 落点 | 当前能力 | 必须调整 |
| --- | --- | --- |
| `views/social-management/provider-directory` | CRUD 表格，可新增 JustAuth source、填写展示名称和图标 URL | 改为按 `category` 分组的 Definition 卡片目录；移除浏览器提交 adapter/source/schema 和任意图标 URL |
| `views/social-management/tenant-config` | 静态 `data-config.json`，直接编辑 scope 文本和 `adapterSettings JSON` | 改为服务端 schema 驱动的配置向导，分离公开配置与 Secret 命令，展示状态机和健康检查结果 |
| `views/oauth/login/module/LoginForm.vue` | interaction 返回 Provider 后展示纯文字按钮，点击正确调用 `/oauth/interactions/social/authorize` | 扩展为可信品牌按钮、单入口自动跳转、防重复发起、失败重试和 `social_bind_required` 跳转 |
| `utils/oauth-interaction.ts` | `socialProviders` 只有 `providerId/displayName` | 增加 `definitionCode/category/iconKey` 与服务端裁决的 presentation，不暴露 adapter、clientId、callback 或 Secret |
| `api/social-login.ts` | 仍保留 `/social-login/entries` 和直接 authorize 客户端 | 目标态删除；门户也必须先创建标准 OAuth/OIDC interaction |
| 路由与目录 | `social-management` 与 `identity-source-management/social-login` 两套页面并存 | 统一到 `identity-source-management/social-login`，迁移菜单权限后删除重复实现 |

现有前端可以复用 Vue 3、Arco、`httpClient`、interaction 页面和表格基础设施，但不能在旧 CRUD 页面上继续堆字段。
尤其是 `icon` 不能继续作为可编辑远程 URL：固定供应商使用 Definition 的 `iconKey`，通用 OIDC/OAuth2 使用平台通用图标；
首期若有租户自定义 Logo 需求，只预留受控文件资产 ID，不允许直接加载外部 URL 或原始 SVG。

图标方案权衡：

| 方案 | 优点 | 代价/风险 | 结论 |
| --- | --- | --- | --- |
| 租户填写任意图片 URL | 上线快、无需发版 | 跟踪请求、失效、CSP、SVG 注入、品牌漂移 | 拒绝 |
| 后端下发 base64/SVG 内容 | API 看似自包含 | 响应膨胀、净化复杂、仍有注入面 | 拒绝 |
| Definition `iconKey` + 前端本地 SVG | 可审计、离线稳定、目录与登录一致 | 新品牌资产需前端发版，未知 key 需回退 | 首期采用 |
| 受控文件资产 ID | 可支持租户定制且不暴露远程 URL | 需要文件安全扫描、权限、缓存和生命周期 | 后续可选 |

### 1.6 关键缺口

| 缺口 | 影响 | 计划阶段 |
| --- | --- | --- |
| callback 改造尚在并行分支 | 后续工作无法稳定联调 | P0 |
| Definition、配置 schema 与 Adapter 尚未形成稳定契约 | 新增 Provider 仍需改核心装配代码 | P1 |
| 运行时查询未固化 `tenant_id + public_id` | 存在隐式租户条件或二次查询风险 | P2 |
| 上游 token 默认持久化行为未裁决 | 与安全目标不一致 | P2 |
| OIDC discovery/JWKS/nonce/SSRF 未实现 | 无法安全接入企业自建 OIDC | P3 |
| Secret 无版本与健康检查 | 无法可靠轮换和回滚 | P4 |
| 动态管理表单和配置生命周期未实现 | 租户无法自助配置 | P4 |
| 目录为 CRUD 表格且图标来源不可信 | 固定社交类型不可识别，并引入跟踪/XSS/品牌不一致风险 | P1/P4 |
| 登录页只展示文字按钮，AUTO_REDIRECT 与错误状态未闭环 | 已启用配置不等于用户可稳定登录 | P2/P4 |
| 自助绑定、解绑、AUTO_REGISTER 未闭环 | 账号接管与锁死风险 | P5 |
| Kingbase 重建、真实 IdP 和多节点演练未执行 | 不具备生产发布条件 | P6 |

---

## 二、阶段总览与依赖

| 阶段 | 主题 | 核心交付 | 周期估算 |
| --- | --- | --- | --- |
| P0 | 架构与 callback 合入门禁 | 统一 interaction callback、ADR、兼容矩阵、回归基线 | 1 周 |
| P1 | Definition 与 Adapter SPI | Definition Registry、schema、Adapter 契约、JustAuth 兼容 | 2 周 |
| P2 | 运行时收口 | 显式租户快照、token 策略、JustAuth 生产闭环 | 1-2 周 |
| P3 | OIDC 与通用 OAuth2 | 安全 HTTP 客户端、OIDC Adapter、受控 OAuth2 Adapter | 2-3 周 |
| P4 | 配置生命周期与前端闭环 | 版本化 Secret、目录/图标、配置向导、interaction 登录入口 | 3-4 周 |
| P5 | 绑定、安全与审计 | 自助绑定、解绑、可选自动注册、事件审计 | 2 周 |
| P6 | 迁移、灰度与退役 | Kingbase 重建（MySQL 结构一次性重建）、真实 IdP 验收、灰度、旧 callback 退役 | 1-2 周 |

关键路径：

```text
P0(callback + ADR)
  -> P1(Definition/SPI)
  -> P2(JustAuth 运行时收口)
  -> P3(OIDC)
  -> P4(目录、配置、登录前端与 Secret 生命周期)
  -> P5(绑定策略)
  -> P6(迁移与灰度)
```

P4-T3/T4 可在 P1 schema 契约稳定后与 P2/P3 并行；P4-T5 必须等待 P2 的 interaction 快照稳定。P5 的管理端绑定
查询可提前开发，但用户自助绑定必须在 P4-T5 登录状态机完成后联调。

## 2.5、任务跟踪总览

| 任务 | 优先级 | 状态 | 依赖 |
| --- | --- | --- | --- |
| P0-T1 统一 interaction callback 合入验收 | P0 阻塞 | 代码已合入，正式验收未闭环 | 无 |
| P0-T2 ADR、协议边界与威胁模型冻结 | P0 阻塞 | 未开始 | P0-T1 设计结果 |
| P0-T3 跨仓库版本矩阵与测试工具链 | P0 阻塞 | 未开始 | P0-T2 |
| P1-T1 IdentityProviderDefinition SPI | P1 高 | 未开始 | P0 |
| P1-T2 Adapter Registry 与 JustAuth 兼容 | P1 高 | 未开始 | P1-T1 |
| P1-T3 Provider 数据模型扩展 | P1 高 | 未开始 | P1-T1 |
| P2-T1 显式租户 Provider 快照 | P1 高 | 未开始 | P1-T3 |
| P2-T2 上游 token 持久化策略 | P0 阻塞 | 未开始 | P1-T2 |
| P2-T3 JustAuth 生产闭环 | P1 高 | 未开始 | P2-T1/P2-T2 |
| P3-T1 IdP 安全 HTTP 客户端 | P1 高 | 未开始 | P1-T2 |
| P3-T2 OIDC Adapter | P1 高 | 未开始 | P3-T1 |
| P3-T3 受控通用 OAuth2 Adapter | P2 中 | 未开始 | P3-T2 稳定 |
| P4-T1 Secret 多版本与健康检查 | P1 高 | 未开始 | P1-T3 |
| P4-T2 Definition/Config 管理 API | P1 高 | 未开始 | P4-T1 |
| P4-T3 Provider 目录与可信图标注册表 | P1 高 | 未开始 | P1-T1/P4-T2 |
| P4-T4 租户配置向导与生命周期页面 | P1 高 | 未开始 | P4-T2/P4-T3 |
| P4-T5 Interaction 登录入口与回调体验 | P0 发布门禁 | 未开始 | P2-T3/P4-T3 |
| P5-T1 自助绑定与受控解绑 | P1 高 | 未开始 | P2-T3/P4-T5 |
| P5-T2 AUTO_REGISTER | P2 中 | 未开始 | P5-T1 |
| P5-T3 事件、指标与告警 | P1 高 | 未开始 | P2-T3/P3-T2 |
| P6-T1 Kingbase 重建演练 | P0 发布门禁 | 未开始 | P1-P5 |
| P6-T2 真实 IdP 与多节点灰度 | P0 发布门禁 | 未开始 | P6-T1 |
| P6-T3 旧 callback 与旧 CRUD 退役 | P2 中 | 进行中 | 稳定一个发布周期 |

状态约定：未开始 -> 进行中 -> 已完成；任务完成时必须在对应章节填写完成检查点，不只更新总览表。

---

## 三、P0：架构与 callback 合入门禁

### P0-T1 统一 interaction callback 合入验收

- **目标**：所有 Provider 授权请求使用 `${issuer}/oauth/interactions/social/callback`，callback 只恢复其绑定的 interaction。
- **责任边界**：由当前并行任务实现；本计划负责验收与后续依赖，不重复编辑相同源码。
- **必须验证**：
  1. authorize 传入 Adapter 的 `redirect-uri` 为 interaction callback，token exchange 使用相同 URI。
  2. callback state 与 interaction 内保存值常量时间比较，interaction 原子消费，重复 callback 失败。
  3. callback 前后均校验应用租户、Provider 配置租户和本地身份租户一致。
  4. `AUTHENTICATED` 才建立或轮换授权服务器 SSO Session；取消、绑定缺失、Provider 错误不得建 Session。
  5. 可重试失败清除旧 social state/provider 属性，生成新 state 后才能再次发起。
  6. callback 响应为 302/no-store，不使用 Apollo 通用 JSON 包装，不泄露 code、state、上游 token 或 profile。
- **回归测试**：`ApolloSocialInteractionServiceTest`、`AuthorizationInteractionControllerTest`、`SocialCallbackUriFactoryTest`，新增重复 callback、跨租户、Provider 中途禁用和 SSO Cookie 用例。
- **退出条件**：并行任务合入目标分支；上述测试全绿；真实 JustAuth sandbox 发起与 callback 使用同一 URI。

> 完成检查点
> - 状态：进行中（并行任务）
> - 验收结果：待填写

### P0-T2 ADR、协议边界与威胁模型冻结

- **目标**：冻结 D1-D12，避免 SPI、表结构、品牌契约和前端 schema 在实施中反复变更。
- **产物**：ADR 表、Provider 生命周期状态机、callback 威胁模型、上游 token 数据流、租户信任边界。
- **评审人**：授权服务器负责人、安全负责人、用户域负责人、前端负责人、运维/DBA。
- **退出条件**：本文件第十四章 ADR 全部 Accepted；未决项有明确 owner 和截止日期。

> 完成检查点
> - 状态：未开始
> - 验收结果：待填写

### P0-T3 跨仓库版本矩阵与测试工具链

- **目标**：保证 `spark-iam -> apollo-user-center -> spark-user-web` 的发布顺序可执行。
- **工作项**：
  - 固化 Java 8 Maven toolchain，解决新 JDK 下旧 Lombok `IllegalAccessError`，CI 禁止使用未声明 JDK。
  - 在 `spark-iam` 发布兼容 SPI 版本后，用户中心才编译启用 Definition/OIDC 路径。
  - WireMock 使用本地受控地址，不允许协议测试依赖公网 IdP。
  - 建立 MySQL 与 Kingbase 同构迁移测试环境。
- **退出条件**：兼容矩阵归档；三个仓库各有可重复执行的构建命令；基线测试报告可追溯。

> 完成检查点
> - 状态：未开始
> - 验收结果：待填写

---

## 四、P1：Definition、Adapter SPI 与数据模型

### P1-T1 IdentityProviderDefinition SPI

- **目标**：代码定义“平台支持什么”，数据库配置“租户启用了哪一个实例”。
- **spark-iam 落点**：`iam-social-login`。
- **建议契约**：

```java
public interface IdentityProviderDefinition {
    String code();
    String displayName();
    IdentityProviderCategory category();
    IdentityProviderBrandMetadata brand();
    IdentityProviderAdapterType adapterType();
    int schemaVersion();
    Set<IdentityProviderCapability> capabilities();
    List<IdentityProviderConfigProperty> configProperties();
    IdentityProviderConfigValidation validate(Map<String, Object> settings);
}
```

- **品牌契约**：`category` 首期只允许 `SOCIAL`、`USER_DEFINED`；`brand` 只暴露稳定 `iconKey` 和可选受控样式 key。
  GitHub、GitLab、Gitee、Google、Microsoft、微信、企业微信、钉钉、QQ、支付宝等固定类型由代码 Definition 发布；
  OIDC/OAuth2 使用通用协议图标。后端不下发远程图片地址、SVG 内容、CSS 或品牌色任意值。
- **表单契约**：配置属性除类型、长度、枚举和 `sensitive` 外，允许受控的 `group/order/widget/helpCode` 展示提示；
  不允许 HTML、脚本、任意组件名或任意数据源 URL。
- **约束**：Definition 不依赖 Spring MVC、Apollo Entity、Nacos 或 Secret；`code` 全局唯一且不可复用。
- **测试**：重复 code 启动失败、未知字段拒绝、未知 `iconKey/widget` 安全回退、敏感属性不进入序列化响应、schemaVersion 单调升级。
- **退出条件**：新增一个测试 Definition 不修改 `SocialLoginCoordinator`；旧调用方在没有 Definition Bean 时保持 JustAuth 兼容。

> 完成检查点
> - 状态：未开始
> - 验收结果：待填写

### P1-T2 Adapter Registry 与 JustAuth 兼容

- **目标**：统一 Adapter 选择，核心流程不出现 Google/GitHub/企业微信等 Provider 分支。
- **spark-iam 落点**：扩展现有 Adapter Dispatcher，不重复创建第二个 Gateway。
- **建议契约**：Adapter 负责 authorization request、callback 认证、profile 标准化和可选 refresh/revoke；不查询 Apollo 用户、不决定绑定策略、不签发 Apollo token。
- **JustAuth 落点**：`iam-social-login-justauth` 发布内置 source Definition，自定义 `AuthSource` 只能通过 Spring Bean allowlist 注册。
- **兼容策略**：现有 Provider metadata 继续支持一个发布周期；新 Registry 优先，旧 metadata 路径记录 deprecated 指标。
- **退出条件**：至少两个 JustAuth source 共存；新增 source 不改 Apollo 协调器；无匹配/多匹配 Adapter 均 fail-closed。

> 完成检查点
> - 状态：未开始
> - 验收结果：待填写

### P1-T3 Provider 数据模型扩展

- **目标**：在 03 社交登录表基础上增量扩展，不重写已执行迁移。
- **新增迁移**：`09-identity-provider-platform-p1-{mysql|kingbase}.sql`。
- **字段建议**：

| 表 | 新增/调整 |
| --- | --- |
| `sys_social_provider` | `definition_version`、`definition_digest`、`category`、`icon_key`、`capabilities_snapshot`；`provider_code` 继续作为 definition code，旧 `icon` URL 进入退役 |
| `sys_social_provider_config` | `config_state`、`config_schema_version`、`issuer`、`active_secret_version_id`、`row_version` |
| `sys_social_provider_secret_version` | `provider_config_id/tenant_id/version_no/secret_ref/reference_digest/state/activated_at/retired_at` |

- **状态机**：`DRAFT -> PENDING_SECRET -> READY -> ENABLED -> ROTATING -> ENABLED -> DISABLED -> RETIRED`。
- **兼容**：迁移期 `status/secret_state/client_secret_ref` 双写；运行时切换后观察一个发布周期，再由清理脚本移除旧字段。
- **图标迁移**：内置 Definition 按 `provider_code -> icon_key` 回填；未知旧 URL 不迁移到登录页，统一回退 `identity-provider-generic`，并输出人工核对清单。
- **约束**：MySQL 和 Kingbase 必须表达等价唯一键；每租户最多一个 `AUTO_REDIRECT` 采用数据库约束或锁行命令实现，不能只做前端校验。
- **退出条件**：Kingbase 由 MySQL 结构重建的前滚/回滚演练通过；旧 JustAuth 配置无损读取；未知状态拒绝启用。

> 完成检查点
> - 状态：未开始
> - 验收结果：待填写

---

## 五、P2：运行时收口与 JustAuth 生产闭环

### P2-T1 显式租户 Provider 快照

- **目标**：一次可信查询生成不可变运行时快照，下游不再次读取 Provider、租户或密钥状态。
- **authorization-server 落点**：`AuthorizationSocialProviderFacade`、`ApolloSocialLoginProviderRepository` 及 administration 防腐适配器。
- **契约**：`findEnabled(TenantId tenantId, ProviderConfigPublicId publicId)`；Mapper 使用显式 SQL 和可信键，协议路径不依赖 MyBatis 租户 ThreadLocal。
- **快照内容**：tenant、publicId、definition code/version、display name、category/iconKey、allowed scopes、binding policy、entry mode、已解析 secret、issuer/settings 摘要。
- **入口投影**：interaction 只从快照生成 `providerId/definitionCode/displayName/category/iconKey`；进入浏览器前移除 adapter、issuer、clientId、Secret、callback 和 settings。
- **测试**：跨租户拒绝、禁用/轮换中拒绝、同一交互只查询一次、逻辑删除过滤、MyBatis tenant interceptor 不改变结果。
- **退出条件**：authorize/callback 均只消费快照；Mockito 固定 Repository 调用次数为 1。

> 完成检查点
> - 状态：未开始
> - 验收结果：待填写

### P2-T2 上游 token 持久化策略

- **目标**：消除 `SocialLoginCoordinator` 自动保存 token 与本文 D7 的冲突。
- **spark-iam 落点**：新增向后兼容 `UpstreamTokenPersistencePolicy`，默认 `DISCARD_AFTER_PROFILE`；旧构造器映射为安全默认值。
- **行为**：登录用 access token 获取 UserInfo 后立即释放；refresh token 不落 `sys_social_user`、Redis state、日志或浏览器。
- **扩展路径**：确需访问上游业务 API 时，单独评审 `UpstreamAuthorizedClientStore`，绑定用途、scope、加密密钥、撤销与保留期。
- **测试**：默认 persistence 从不被调用；显式 opt-in 才持久化；异常日志不含 token/code/profile。
- **退出条件**：安全评审通过；默认登录链路数据库和 Redis 均无上游 token。

> 完成检查点
> - 状态：未开始
> - 验收结果：待填写

### P2-T3 JustAuth 生产闭环

- **目标**：用新 Registry 跑通一个真实 Provider，同时不改变 interaction 和本地 token 语义。
- **范围**：优先选择 Gitee 或企业微信 sandbox；保留现有 source allowlist、PKCE 和 profile sanitizer。
- **验收**：成功、取消、code 过期、state 重放、Provider 禁用、secret 解析失败、跨租户、未绑定账号均有确定结果。
- **性能**：单次 callback 外部总耗时上限 15 秒；连接 2 秒、读取 5 秒；超时 fail-closed。
- **退出条件**：真实 callback 验收；多节点下 interaction 只消费一次；旧 metadata 路径关闭后无回归。

> 完成检查点
> - 状态：未开始
> - 验收结果：待填写

---

## 六、P3：通用 OIDC 与受控 OAuth2

### P3-T1 IdP 安全 HTTP 客户端

- **目标**：为 discovery、JWKS、token 和 UserInfo 提供统一出站安全边界。
- **能力**：HTTPS 强制、本地测试例外、DNS/IP 校验、私网与 metadata 地址阻断、重定向限制、响应体大小限制、内容类型校验、连接/读取/总超时、Sentinel/Resilience4j 隔离与指标。
- **DNS 重绑定防护**：解析后的所有地址均须通过 allowlist；连接地址与校验结果绑定，重定向重新校验。
- **缓存**：discovery/JWKS 使用有界缓存、TTL、ETag/Cache-Control；未知 `kid` 只允许强制刷新一次。
- **退出条件**：SSRF 测试覆盖 localhost、RFC1918、link-local、IPv6、本机别名、重定向和 DNS 重绑定模拟。

> 完成检查点
> - 状态：未开始
> - 验收结果：待填写

### P3-T2 OIDC Adapter

- **目标**：接入标准 issuer discovery 的企业 OIDC 和 Google 类 Provider。
- **协议要求**：Authorization Code、上游 PKCE S256、nonce、精确 redirect URI、client authentication、issuer/aud/azp/iat/exp 校验、JWKS 签名校验、ID Token 与 UserInfo `sub` 一致。
- **状态保存**：上游 PKCE verifier 与 nonce 保存在服务端 interaction 属性或其关联的一次性 store；这里 Apollo 是上游 IdP 的 OAuth Client，不等同于替下游应用保存 PKCE verifier。
- **claim 规则**：绑定键只能是 `sub`；email/phone 仅作经验证的候选资料，不自动匹配既有用户。
- **测试**：WireMock 覆盖 discovery、token、userinfo、JWKS 轮换、错误 issuer/aud/nonce、算法降级、过期 token、sub 不一致。
- **退出条件**：企业自建 OIDC sandbox 和一个公网 OIDC 测试租户通过；算法 allowlist 仅允许明确配置值。

> 完成检查点
> - 状态：未开始
> - 验收结果：待填写

### P3-T3 受控通用 OAuth2 Adapter

- **目标**：支持无 OIDC 的标准 OAuth2 Provider，不演变为任意 URL 代理器。
- **约束**：endpoint 必须来自代码 Definition 或安全团队批准的固定模板；租户管理员不能提交任意 authorization/token/userinfo URL。
- **映射**：subject claim path、profile 映射和 token response 格式均由 Definition allowlist 声明。
- **依赖**：只有 P3-T2 稳定一个发布周期后才开始；与 OIDC 共用安全 HTTP 客户端，不共用 ID Token 语义。
- **退出条件**：一个非 OIDC Provider sandbox 通过；错误响应、form/JSON token response 和撤销按契约测试覆盖。

> 完成检查点
> - 状态：未开始
> - 验收结果：待填写

---

## 七、P4：配置生命周期、Secret 与管理端

### P4-T1 Secret 多版本与健康检查

- **目标**：替换同一 Nacos dataId 覆盖写入模式，实现可审计、可回滚的 Secret 切换。
- **流程**：创建 PENDING 版本 -> 写 Secret Store 新版本 -> 解析校验 -> Provider health check -> 数据库事务切换 active pointer -> 旧版本 RETIRING -> 观察窗口后 REVOKED。
- **并发**：配置行 `row_version` 或 `SELECT FOR UPDATE`；同一配置只允许一个 ROTATING 事务。
- **失败策略**：新版本失败不影响旧 active version；Secret Store 成功而数据库失败时记录孤儿引用并告警清理。
- **退出条件**：轮换、并发轮换、DB 回滚、Nacos 超时和旧版本回滚测试通过；API 永不回显 secret/ref 原文。

> 完成检查点
> - 状态：未开始
> - 验收结果：待填写

### P4-T2 Definition/Config 管理 API

目标 API：

| 方法 | 路径 | 权限/语义 |
| --- | --- | --- |
| GET | `/admin/identity-provider-definitions` | 平台发布的 Definition、capability、脱敏 schema |
| GET | `/admin/identity-provider-definitions/{code}` | 单个 Definition |
| POST | `/admin/social-provider-configs` | 当前租户创建 DRAFT/PENDING_SECRET 配置 |
| GET | `/admin/social-provider-configs/{publicId}` | 当前租户读取脱敏配置 |
| PATCH | `/admin/social-provider-configs/{publicId}` | 仅更新 Definition 允许的非敏感属性 |
| POST | `/admin/social-provider-configs/{publicId}/secret-versions` | 近期认证/MFA 后写入新 Secret 版本 |
| POST | `/admin/social-provider-configs/{publicId}/health-check` | 校验 schema、Secret 解析和受控上游连通性，不创建登录 Session |
| POST | `/admin/social-provider-configs/{publicId}/enable` | 完整校验和 health check 后启用 |
| POST | `/admin/social-provider-configs/{publicId}/disable` | 立即停止新授权 |
| DELETE | `/admin/social-provider-configs/{publicId}` | 标记 RETIRED，不物理删除绑定历史 |

- **Definition 投影**：至少返回 `code/displayName/category/iconKey/capabilities/schemaVersion/configProperties`；
  租户接口可附加当前租户 `NOT_CONFIGURED/DRAFT/ENABLED` 摘要，但不得返回全局租户数量或其他租户实例。
- **收口**：禁用自动生成的 Provider/Secret Audit 通用 save/update/delete/import/export 接口；目录 Definition 只允许平台管理员启停展示，不允许租户修改 adapter/schema/brand。
- **错误模型**：管理 API 使用 Apollo 管理面响应；`/oauth/**` callback 保持协议/交互错误模型，两者不得互相复用。
- **退出条件**：越权、跨租户、mass assignment、敏感字段回显和状态机非法跳转测试通过。

> 完成检查点
> - 状态：未开始
> - 验收结果：待填写

### P4-T3 Provider 目录与可信图标注册表

- **目标**：把当前 CRUD 表格改为类似 Keycloak 的可扫描供应商目录，并保证目录、配置详情和登录页使用同一品牌语义。
- **落点**：统一到 `spark-user-web/src/views/identity-source-management/social-login/provider-directory`；迁移路由与权限后删除重复的 `views/social-management` 页面。
- **目录结构**：按服务端 `category` 分为“社交登录”和“自定义协议”；卡片展示本地 SVG 图标、名称、协议/能力标签和当前租户状态。
  固定社交类型只展示平台实际发布的 Definition，不在前端硬编码一份可用 Provider 列表。
- **图标组件**：新增 `components/IdentityProviderIcon` 与 `config/identity-provider-icons.ts`；`iconKey` 只映射到
  `assets/icons/identity-providers/*.svg`，未知 key 回退 `identity-provider-generic`。图标包含可访问名称，装饰场景隐藏于读屏。
- **操作模型**：租户管理员点击卡片只能“配置/查看”；平台管理员只能控制 Definition 是否对租户可见，不能从浏览器新增 adapter source、上传 SVG 或修改 schema。
- **兼容清理**：废弃 `SocialProvider.icon` 任意 URL 输入、`saveSocialProvider` 前端入口和基于数据库 ID 的配置跳转。
- **资产门禁**：首批内置图标逐项核对官方品牌规范与许可证；SVG 构建前去除脚本、外链、事件属性和不必要 metadata。
- **测试/退出条件**：组件测试覆盖已知/未知/缺失 `iconKey`、分类和权限；目录在 320/768/1440 宽度无溢出；CSP 下不产生第三方图片请求；从任一可配置卡片能进入对应配置向导。

> 完成检查点
> - 状态：未开始
> - 验收结果：待填写

### P4-T4 租户配置向导与生命周期页面

- **目标**：让租户管理员不编辑 JSON、不接触实现类即可完成“选择 Definition -> 配置 -> 写 Secret -> 校验 -> 启用”。
- **落点**：`views/identity-source-management/social-login/tenant-config`，使用显式 Vue 组件渲染服务端 schema；移除当前静态 `data-config.json` 的保存/更新 URL 和原始 `adapterSettings` 文本框。
- **向导步骤**：①基本信息与展示名；②Definition schema 公共字段和受控 scope；③单独写入 Secret；④只读复制统一 callback URI 并提示在上游控制台登记；⑤health check 通过后启用。
- **状态展示**：列表和详情直接展示服务端 `DRAFT/PENDING_SECRET/READY/ENABLED/ROTATING/DISABLED/RETIRED`、active Secret 版本、最近健康检查时间/结果和失败关联 ID。
- **交互约束**：敏感输入只存在于当前组件内存，提交成功/失败/关闭均清空；启用、禁用、轮换和退役调用命令 API；不乐观修改状态，不把 Secret 放入 Pinia、URL、日志或浏览器存储。
- **配置预览**：启用前展示“登录页将显示”的名称和本地图标，但最终可用性与排序仍以后端 interaction 投影为准。
- **测试/退出条件**：schema 契约测试、字段联动、非法状态、网络重试和 Secret 清理测试通过；新建一个 Gitee/企业微信配置无需手写 JSON；刷新页面后状态与服务端一致。

> 完成检查点
> - 状态：未开始
> - 验收结果：待填写

### P4-T5 Interaction 登录入口与回调体验

- **目标**：已启用配置能够以一致图标出现在真实授权登录页，并只通过 interaction 发起与恢复登录。
- **后端投影**：扩展 `SocialLoginProviderVO` 为
  `providerId(publicId)/definitionCode/displayName/category/iconKey`；`LoginInteractionVO` 增加服务端裁决的
  `socialPresentation.mode` 与可选 `autoRedirectProviderId`。列表按应用策略、租户、Definition 状态、配置状态、
  active Secret、Provider allowlist 和 `displayOrder` 的交集生成。
- **前端落点**：`views/oauth/login/module/LoginForm.vue` 使用 P4-T3 图标组件渲染入口；loading/error 绑定到单个 Provider，
  防止重复点击。前端只提交 interactionId、CSRF 和服务端返回的 providerId，不提交 tenant、definition、callback 或 return URL。
- **AUTO_REDIRECT**：只接受服务端返回的目标；同一 interaction 最多自动发起一次，callback 取消/失败后回到可选择页面，
  不形成重定向循环。没有可用 Provider 时隐藏社交分区，不能因目录存在而显示不可用入口。
- **回调结果**：`authenticated` 才调用 resume；`canceled/failed` 显示可重试状态并允许更换方式；
  `social_bind_required` 进入 P5 绑定步骤，禁止当前实现那样只显示终止性错误。
- **遗留收口**：目标态删除 `src/api/social-login.ts` 的 `/social-login/entries` 和直接 authorize 调用；门户登录先创建标准 OAuth/OIDC interaction。
- **测试/退出条件**：桌面/移动端组件与 Playwright E2E 覆盖 0/1/多 Provider、未知图标、AUTO_REDIRECT、取消、失败、重试、禁用中途变化和回调恢复；浏览器网络记录只有统一 callback，且没有 Secret、adapter settings 或上游 token。

> 完成检查点
> - 状态：未开始
> - 验收结果：待填写

### P4 前端闭环验收链

| 步骤 | 用户可见结果 | 权威判断 |
| --- | --- | --- |
| 平台发布 Definition | 目录按“社交登录/自定义协议”出现固定图标卡片 | Definition Registry |
| 租户创建配置 | 卡片和配置列表显示 DRAFT | Administration API |
| 写入 Secret 并 health check | 显示版本和 READY，不回显 Secret | Secret version + health result |
| 启用并配置应用登录策略 | 配置显示 ENABLED | 配置状态机 + 应用策略 |
| 用户进入授权登录页 | 只显示最终可用入口及可信图标 | Interaction projection |
| 点击 Provider | 跳转外部 IdP，使用统一 callback | Interaction authorize |
| callback 返回 | 成功恢复授权；未绑定进入绑定；失败可重试 | Interaction callback/state |
| 禁用或退役配置 | 新 interaction 立即不再展示，历史绑定保留 | 快照查询 + 审计 |

---

## 八、P5：绑定、安全与审计

### P5-T1 自助绑定与受控解绑

- **绑定交互**：未绑定身份不把候选 profile 放入 URL，而是在 interaction 保存短期 pending social identity，返回
  `social_bind_required`。前端在同一 `/oauth/**` 交互中展示可信 Provider 名称/图标，允许“绑定已有账号”或“更换登录方式”。
- **已有账号**：复用 interaction 本地账号认证与 MFA；达到所需 assurance 后调用
  `POST /oauth/interactions/social/bind`（interactionId、CSRF、confirm），服务端从 interaction 读取 Provider、tenant、
  本地 subject 和 pending identity 后 compare-and-bind。浏览器不提交外部 subject、email、phone 或 provider 配置。
- **主动绑定**：用户个人设置页发起一个有近期认证要求的标准绑定 interaction；不得复用管理 CRUD 或直接拼接上游 callback。
- **并发**：数据库唯一键 + 插入冲突重读；禁止静默覆盖已有绑定；同一 transaction 完成绑定状态与审计事件。
- **解绑**：本人或授权管理员；近期认证/CSRF；校验仍有密码、WebAuthn、其他 Provider 等有效登录方式；只置无效并记录 `unbound_at`。
- **前端落点**：interaction 绑定步骤位于 `views/oauth/social`；个人绑定位于 `views/user/setting`；管理员脱敏查询/解绑位于
  `identity-source-management/social-login/bindings`。三者复用 `IdentityProviderIcon`，权限和 API 不复用。
- **退出条件**：未绑定用户能在一次 interaction 内完成本地认证/MFA、确认绑定和授权恢复；双用户并发抢绑只有一个成功；
  取消绑定能返回登录选择；解绑后旧 callback 不自动恢复绑定；跨租户绑定/解绑全部拒绝。

> 完成检查点
> - 状态：未开始
> - 验收结果：待填写

### P5-T2 AUTO_REGISTER

- **默认**：关闭；部署开关、Definition capability、Provider config 策略三者同时允许才生效。
- **事务**：本地用户、默认组织/用户类型、最小角色和 `sys_social_user` 绑定在同一事务完成；失败不得留下半注册用户。
- **禁止**：不得通过 email、phone、unionId、昵称自动匹配已有账号；随机密码不返回浏览器并默认不可作为登录凭据。
- **退出条件**：租户默认策略缺失时 fail-closed；重复 callback 幂等；自动注册审计可追溯。

> 完成检查点
> - 状态：未开始
> - 验收结果：待填写

### P5-T3 事件、指标与告警

- **事件**：复用 `sys_auth_server_event`，增加 Provider authorize/callback、bind/unbind、config enable/disable、secret rotate 的事件类型；payload 只含 public ID、flow、result、correlation ID。
- **指标**：`social_login_authorize_total`、`social_login_callback_total`、`social_login_external_latency_ms`、`social_login_state_replay_total`、`social_login_binding_conflict_total`、`social_login_secret_resolution_failure_total`。
- **告警**：单 Provider 5 分钟错误率 > 5%、state replay 增长、secret 连续解析失败、JWKS refresh 失败、p95 callback > 10 秒。
- **退出条件**：指标不含 tenant/user 高基数标签；日志采样检查无 code/state/token/secret/profile。

> 完成检查点
> - 状态：未开始
> - 验收结果：待填写

---

## 九、P6：迁移、灰度与退役

### P6-T1 Kingbase 重建演练（由 MySQL 结构一次性重建）

- **SQL 顺序**：01-08 保持不变；本平台新增 09（Definition/config/secret version）和可选 10（稳定期 cleanup），MySQL/Kingbase 一一对应。
- **预检**：03 已执行、旧 Provider 数量、public ID 唯一、tenant/config 对应、secret 待导入数、绑定唯一键冲突、旧 callback 和非空图标 URL 清单。
- **迁移**：旧 JustAuth 配置映射到已发布 Definition；按 provider code 回填 `icon_key`，未知图标使用通用 key 并进入异常清单；Secret 不复制明文，逐项导入新版本；所有新配置初始 DISABLED。
- **回滚**：09 只新增字段/表并保留旧读路径；10 才删除旧字段和路由，必须稳定一个发布周期并完成备份。
- **退出条件**：Kingbase 重建的前滚、回滚、重复执行和异常清单演练通过，DBA 归档 precheck/postcheck。

> 完成检查点
> - 状态：未开始
> - 验收结果：待填写

### P6-T2 真实 IdP 与多节点灰度

- **顺序**：内部测试租户 -> 单 JustAuth public ID -> 单 OIDC public ID -> 5% 租户 -> 25% -> 全量。
- **开关**：`SOCIAL_LOGIN_IDP_PLATFORM_ENABLED`、`SOCIAL_LOGIN_OIDC_ENABLED`、`SOCIAL_LOGIN_PROVIDER_CONFIG_IDS`、`SOCIAL_LOGIN_AUTO_REGISTRATION_ENABLED`。
- **门禁**：每一级至少观察一个完整业务高峰；错误率、重放、租户不一致、Secret/JWKS 指标无异常才晋级。
- **多节点**：同一 state 并发 callback 只有一次成功；Provider 中途禁用 fail-closed；节点滚动发布不丢 interaction。
- **浏览器验收**：每一级灰度至少执行一次目录 -> 配置 -> 启用 -> interaction 展示 -> callback -> 绑定/恢复全链路，并保存脱敏网络记录和桌面/移动端截图。
- **退出条件**：回滚演练成功；运行手册、告警联系人和 Provider 停用步骤齐全。

> 完成检查点
> - 状态：未开始
> - 验收结果：待填写

### P6-T3 旧 callback 与旧 CRUD 退役

- **前置**：Provider 平台全量稳定一个发布周期；访问日志确认 `/social-login/callback` 流量归零；第三方控制台只登记 interaction callback。
- **清理**：移除直接 callback Controller/Service、旧 ticket 链路和无授权边界的通用 CRUD，不提供 legacy callback 兼容开关；前端移除 `/social-login/entries`、直接 authorize API、任意图标 URL 输入和重复 `social-management` 页面。`sys_social_user` 只作为标准身份绑定表；`sys_third_login_user` 是 BinHub 历史表，不迁移、不承接、不保留兼容 CRUD，仅保留 BinHub 侧调用契约，待业务切换和流量归零后归档删除。`sys_social_login_callback` 与 `sys_social_sso_config` 不再进入用户中心运行时；apollo-auth-server 读取 Nacos callback/app 配置并本地解析 BinHub profile，Map key 即 callbackId。
- **快照边界**：apollo-auth-server 读取 Nacos callback/app 配置、调用 BinHub profile 解析，并在本地组装完整注册快照（本地用户、`sys_third_login_user`、自然人组织/角色、企业与 callback/user 绑定）；用户中心只做快照必要字段校验、持久化、关系维护、按 `appId` 签发 token 和登录成功审计事件发布。`ThirdLoginUserAdministrationOperations` 仅保留快照组装所需的两个精确只读查询。
- **安全**：生产晋升前核验第三方控制台与访问日志；如需代码回滚必须重新走变更审批。不做数据库绑定反向迁移。
- **退出条件**：运行时 `rg` 无旧 callback/直接门户 API 引用；授权交互、密码登录、社交图标入口、绑定和 SSO 回归全绿。

> 完成检查点
> - 状态：进行中（2026-08-16 已删除旧标准社交通用 CRUD、旧管理页面、直接门户 API、用户域对 BinHub 表的删除联动与未消费 BinHub 分页/更新/callback 契约；Provider 配置与 SparkIAM 元数据统一生成 interaction callback，apollo-auth 改用 Nacos callback 配置，运行时仍保留 apollo-auth 实际调用的 BinHub 应用契约）
> - 验收结果：JDK 8 全仓库编译、架构基线 + BinHub HTTP/Dubbo 契约测试、前端类型检查，以及 callback URI/Provider 装配/配置服务 10 项针对性测试通过。2026-08-16 边界收口后，用户中心 API/授权服务/HTTP/Dubbo 客户端 Java 8 编译与 8 项针对性测试通过，覆盖快照保存前置校验、快照租户登录成功事件、三方用户只读路由和 Dubbo 查询契约；apollo-auth Java 8 编译与 Nacos callback 配置、BinHub profile 解析、完整注册快照组装及登录编排 5 项针对性测试通过。跨服务契约不再传递 raw `thirdToken`，生产旧 URI 流量确认、BinHub 流量归零和归档审批未完成

---

## 十、SAML 后续立项门禁

SAML 不属于 P0-P6。满足以下条件后才创建独立计划：

1. 完成 Java 17 / Spring Boot 3 升级 ADR，或确认一个仍受维护且兼容当前运行时的 SAML 库。
2. 明确至少一个真实企业 IdP、metadata/证书轮换要求和互操作测试环境。
3. 单独设计 RelayState、InResponseTo、Audience、Recipient、时钟偏差和 XML Signature 威胁模型。
4. SAML Adapter 不复用 OAuth2 的 token、PKCE、UserInfo 或 callback 参数模型。

---

## 十一、管理与运行时契约边界

| 边界 | 允许 | 禁止 |
| --- | --- | --- |
| Administration | 管理 Definition 展示、租户配置、Secret 版本、绑定与审计 | 处理 callback、读取 interaction store、签发 token |
| Authorization Interaction | 读取可信 Provider 快照、发起上游认证、callback、绑定本地 subject、恢复授权 | 直接读取管理 Entity/Mapper、接受浏览器 tenant/callback |
| spark-iam | Provider/Adapter/Definition 契约、协议操作、统一结果 | 依赖 Apollo 表、Nacos、租户管理 API |
| Web/BFF | 展示 Definition/配置状态与 interaction 最小投影；用本地图标注册表渲染；提交服务端返回的 public ID | 保存上游 code/token、构造 callback/tenant/provider 元数据、加载任意远程图标或自行裁决入口 |
| External IdP | 标准 authorize/token/userinfo/JWKS | 决定 Apollo 租户、本地用户或授权结果 |

新增 ArchUnit 规则：`authorization..sociallogin` 不依赖 `administration..entity/mapper/repository`；只允许依赖自身
domain port、稳定 contract 和基础设施适配器。`user-web-bff` 不依赖 interaction store 或 SSO 内部类型。

---

## 十二、数据迁移与兼容策略

### 12.1 发布顺序

| 顺序 | 仓库 | 最低交付 | 兼容策略 |
| --- | --- | --- | --- |
| 1 | `spark-iam` | Definition/Adapter SPI、token persistence policy、OIDC Adapter 依赖能力 | 新 SPI 有安全默认实现，旧 JustAuth 调用方可运行 |
| 2 | `apollo-user-center` | 09 DDL、Registry 装配、运行时快照、管理 API、功能开关 | 先双读旧字段，Provider 默认 disabled |
| 3 | `spark-user-web` | Definition 目录、图标资产、配置向导、interaction 登录/绑定、审计页面 | 后端能力未就绪时入口隐藏或只读；未知 iconKey 安全回退 |

### 12.2 兼容原则

- `provider_code` 继续作为 Definition code，不再引入第二个语义重复字段。
- `public_id` 对外稳定，数据库主键不进入 URL、state 或日志。
- 03 迁移生成的配置原样保留；09 只回填 Definition 版本与新状态，不重建绑定。
- 旧 `status/secret_state/client_secret_ref` 在一个发布周期内双写，10 cleanup 前不得删除。
- 旧 callback 不提供兼容开关；存量第三方控制台必须核验并切换到 interaction callback 后才能晋级全量。
- 任何无法映射 Definition、缺 Secret、未知 scope 或绑定冲突的数据进入异常清单，不静默启用。

---

## 十三、风险与回滚

| 风险 | 影响 | 缓解与回滚 |
| --- | --- | --- |
| 并行 callback 改造接口继续变化 | 后续任务反复适配 | P0 冻结 `SocialInteractionCallbackResult` 与 callback 契约后再进入 P1 |
| Adapter 异常拖垮授权服务器 | 全局登录受影响 | Provider 级超时/熔断/隔离、allowlist 移除、单 Adapter 回滚 |
| OIDC SSRF 或算法降级 | 内网探测、身份伪造 | 统一安全 HTTP 客户端、issuer/alg allowlist、负向安全测试 |
| Secret 切换出现双失效 | Provider 无法登录 | 新版本 health check 后原子切换，旧版本保留观察窗口 |
| 上游 token 被默认保存 | 凭据泄漏与合规风险 | P2-T2 设为发布阻塞，默认 DISCARD，日志/存储扫描 |
| 跨租户 Provider 或绑定复用 | 账号接管 | state、快照、身份三方 tenant 一致；显式 SQL；唯一键与并发测试 |
| AUTO_REGISTER 配置不完整 | 孤儿用户或越权 | 默认关闭，同事务创建，默认组织/角色缺失 fail-closed |
| 任意图标 URL/SVG 进入页面 | XSS、跟踪请求、CSP 绕过或品牌混乱 | Definition `iconKey` + 本地净化 SVG 注册表；未知 key 使用通用图标 |
| 管理端显示已启用但登录页无入口 | 配置人员误判发布结果 | 配置预览只作展示，interaction 投影为权威；增加配置到登录 E2E 和差异诊断 ID |
| AUTO_REDIRECT callback 失败后循环 | 用户无法更换登录方式 | 服务端裁决目标、interaction 单次自动发起标记、失败后强制回到 SELECT |
| MySQL/Kingbase 行为差异 | 重建后唯一约束或类型行为差异 | 以 MySQL 结构为唯一来源重建 Kingbase、容器化重建测试、DBA 预检 |
| 旧 callback 过早删除 | 存量 Provider 登录中断 | 第三方控制台核验全部切换 + 访问日志确认旧 URI 流量归零 + 一个发布周期观察 |

回滚顺序：移除 Provider `public_id` allowlist -> disable 配置 -> 关闭 OIDC/平台开关 -> 恢复上一 Adapter 版本 ->
恢复旧 active Secret。绑定和审计不回滚、不物理删除；如需恢复旧 callback，必须重新走变更审批并发布对应兼容实现。

---

## 十四、P0 ADR 门禁

P0 评审必须把下表状态从 Proposed 改为 Accepted；任一项未决，不进入对应阶段。

| ADR | 决策 | 建议方案 | 验收产物 |
| --- | --- | --- | --- |
| ADR-IDP-001 | Provider 运行时边界 | 模块化单体 + Spark IAM SPI | ArchUnit 规则、依赖图、触发拆分条件 |
| ADR-IDP-002 | 社交 callback 所有权 | interaction 唯一 callback，旧路径仅迁移兼容 | callback 契约、重放/SSO/失败测试 |
| ADR-IDP-003 | Definition 与配置 | 代码 Definition + 租户实例 + schema version | SPI 契约、schema 升级测试 |
| ADR-IDP-004 | 上游 token | 默认不持久化，业务授权另立存储 | 数据流图、存储/日志扫描 |
| ADR-IDP-005 | OIDC 出站安全 | 统一安全 HTTP 客户端与 issuer allowlist | SSRF、redirect、JWKS 轮换测试 |
| ADR-IDP-006 | Secret 生命周期 | 版本表 + Secret Store + active pointer | 轮换/回滚/孤儿引用演练 |
| ADR-IDP-007 | 账号绑定 | 配置实例 + subject HMAC；不按 email/phone 自动匹配 | 并发绑定、解绑、跨租户测试 |
| ADR-IDP-008 | SAML | 延后到 JDK 升级后独立实施 | JDK/库兼容性决策 |
| ADR-IDP-009 | Provider 品牌与登录展示 | Definition `iconKey/category` + 前端本地资产；interaction 裁决最终入口 | 品牌资产清单、CSP 测试、0/1/多入口与自动跳转 E2E |

---

## 十五、非功能、测试与发布门禁

### 15.1 非功能需求

- **性能**：纯内部 Provider 列表/配置 API p95 < 200 ms；callback 外部总耗时 < 15 秒；单节点基线 50 callback/s。
- **可用性**：用户中心、Redis、数据库按 99.9% 部署；Redis/Secret Store 不可用时社交登录 fail-closed，不降级内存。
- **可靠性**：state/interaction 重放成功率为 0；绑定最多一次；配置与绑定 RPO <= 15 分钟，RTO <= 1 小时。
- **安全**：TLS、256-bit state、OIDC nonce、上游 PKCE S256、精确 redirect URI、subject HMAC + AES-GCM、Secret 版本化。
- **可观测性**：Provider/operation/result 指标、correlation ID、180 天审计；禁止 user/tenant 高基数指标标签。
- **容量**：支持 1000 个 Definition、每租户 100 个 enabled 实例；缓存必须有界并可观测。
- **前端体验**：目录首屏 p95 < 2 秒（内网基线）；本地图标不触发第三方网络请求；320-1440 px 无文字/控件重叠；
  Provider 入口支持键盘焦点、可访问名称和不依赖颜色的状态表达。

### 15.2 测试矩阵

| 层级 | 必测内容 |
| --- | --- |
| 单元 | Definition/schema、Adapter 选择、state、tenant、nonce/JWT、profile sanitizer、绑定状态机 |
| 契约 | Spark IAM SPI 默认实现、JustAuth/OIDC Adapter、管理 API 脱敏与权限 |
| 前端组件 | iconKey 映射/回退、schema widget、配置状态机、Secret 清理、0/1/多入口、逐 Provider loading/error |
| 集成 | Redis 原子消费、Nacos Secret 版本、MySQL/Kingbase 唯一键、Spring 多 Adapter 装配 |
| 协议 | authorization code、PKCE、OIDC discovery/JWKS/nonce/UserInfo、错误与取消 |
| 安全 | SSRF、DNS 重绑定、跨租户、重放、mass assignment、日志/响应敏感数据扫描 |
| E2E | Definition 目录 -> 租户配置 -> Secret/health check -> enable -> interaction 图标入口 -> IdP -> callback -> 绑定/SSO -> consent/code；失败后重试 |
| 灰度 | 多节点、滚动发布、Provider 禁用、Secret/JWKS 轮换、回滚演练 |

### 15.3 发布门禁

1. P0 ADR、兼容矩阵、威胁模型已评审。
2. callback 并行任务已合入且目标测试全绿。
3. MySQL/Kingbase 09 脚本前滚、回滚和重复执行验证通过。
4. 浏览器、日志、数据库、Redis、事件 payload 不含 code/token/secret/raw profile。
5. 一个真实 JustAuth 和一个真实 OIDC Provider 完成 sandbox 验收。
6. state 重放、跨租户、Provider 中途禁用、Secret/JWKS 轮换、多节点回调测试通过。
7. 灰度与回滚手册实操完成，告警联系人确认。
8. 固定社交类型在目录、配置预览和登录页使用同一 `iconKey`；CSP/网络记录无任意外部图标请求。
9. 至少一个真实 Provider 完成“新建配置到首次登录”的浏览器 E2E；AUTO_REDIRECT 失败不循环，未绑定账号能完成绑定或取消。

---

## 十六、里程碑与负责人

| 里程碑 | 退出标准 | Owner 角色 | 建议完成时间 |
| --- | --- | --- | --- |
| M0 架构冻结 | P0 全部完成 | 架构/授权服务器/安全 | 第 1 周 |
| M1 SPI 稳定 | P1 Definition、Adapter、DDL 契约完成 | Spark IAM + 后端 | 第 3 周 |
| M2 JustAuth 闭环 | P2 真实 Provider 通过 | 后端 + QA | 第 5 周 |
| M3 OIDC 闭环 | P3-T1/T2 sandbox 通过 | 后端 + 安全 + QA | 第 8 周 |
| M4 配置与登录闭环 | P4 目录、图标、配置向导、Secret、interaction 登录通过 | 后端 + 前端 + DBA | 第 12 周 |
| M5 绑定闭环 | P5 安全与并发测试通过 | 用户域 + 安全 + QA | 第 14 周 |
| M6 生产灰度 | P6 灰度稳定并完成回滚演练 | 发布负责人 + 运维 | 第 16 周 |

按 2 名后端、1 名前端、1 名 QA，并由安全/DBA 兼职评审估算，P0-P6 约 13-16 周。若只有 1 名后端，
OIDC、Secret 生命周期和绑定并发不可压缩，计划应按约 19-23 周重排。SAML 不计入本估算。
