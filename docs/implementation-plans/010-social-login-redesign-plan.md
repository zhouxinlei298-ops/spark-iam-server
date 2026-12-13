# 社交登录重构最终方案与实施计划

> 文档有效性（2026-10-19）：有效专项 / 契约或操作参考；具体完成状态须结合本页较新记录与当前源码。旧轮次的提交、环境与测试状态保留为历史证据，不自动代表当前状态。
> 当前事实见 [基线核对](../verification/current-document-baseline-20261019.md)，环境门禁见 [验收台账](../deploy/current-environment-acceptance-20261019.md)。

> 说明：本文档写在服务独立拆分之前，正文中的 `scripts/sql/spark-iam-migration/**`（0019–0049 等旧编号）已随旧脚本集废弃；当前脚本口径为 `scripts/sql/v1/`（执行顺序见 `scripts/sql/v1/execution-manifest.json`），Kingbase 库由 MySQL 结构一次性重建，不再维护第二方言脚本。

## 状态与范围

**状态：定稿，待按实施阶段发布。**

本计划将 Apollo 的社交登录拆分为两个边界：

- **标准社交登录**：Gitee、企业微信、新钉钉等 OAuth/OIDC 类供应商，由
  `apollo-user-center/authorization-server` 持有配置和身份绑定，身份资料保存到新建的
  `sys_social_user`，并使用 `iam-social-login` 与 `iam-social-login-justauth`。
- **BinHub（范围外）**：`binComSz`、`binGovHs`、`binGovSz` 是
  `apollo-auth-server` 的独立 token 回调能力，不是本次标准社交登录改造对象。`sys_third_login_user`
  与新的 `sys_social_user` 是两个概念：前者是 BinHub 专用运行时表，不迁移、不承接、不保留通用 CRUD；
  仅保留 BinHub 侧调用契约与数据持久化，不纳入标准社交 cleanup。

![标准社交登录直连流程](../diagrams/process/identity-provider/provider-config-login-loop/供应商配置到登录闭环.svg)

> 2026-08-16 执行边界：上图与下文早期“直连 flow / `/social-login/*`”设计仅保留为历史实施记录。
> 当前有效实现不保留旧标准直连门户 API 和独立回调；社交登录必须先创建 authorization interaction，
> 第三方平台只登记 `/oauth/interactions/social/callback`。

## 需求与约束

### 功能需求

1. 一个租户可配置多个标准供应商配置；已启用配置作为该租户所有登录入口的可选身份源，不以应用范围复制或筛选。
2. 同一标准外部身份只能绑定到一个本地用户；一个本地用户可以绑定多个标准外部身份。
3. 授权开始与回调必须以服务端保存的一次性 state 关联，不能由静态数据库 state 或浏览器参数决定应用。
4. 配置变更、密钥轮换和身份解绑必须可审计；管理 API 不返回密钥、原始 token 或完整上游响应。

### 非功能需求

- 所有授权和回调关键查询必须显式携带可信的应用、供应商配置或租户键，不能依赖 MyBatis 租户 ThreadLocal。
- 配置热更新必须原子切换；已开始的授权交互按保存的供应商配置 ID 和 state 继续完成。
- 社交登录失败不泄露上游 token、签名材料、密钥引用或原始响应。
- 身份绑定写入需要 compare-and-bind 语义，以应对重复回调和并发绑定。

## ADR-001：使用供应商配置实例作为 IAM provider ID

### 背景

`iam-social-login` 的 identity binding 键为 `providerId + providerUserId`。现有模型用
`platform_id` 作为 provider 标识，且通过隐式租户条件选择配置；同一平台跨租户或不同应用
配置时存在歧义。

### 决策

`sys_social_provider_config.public_id` 是稳定的、不可复用的供应商配置标识，并作为
`SocialLoginProvider.providerId`。目录中的 `provider_code` 仅用于选择 JustAuth source。

### 后果

- 优点：供应商配置、凭据、租户和身份绑定边界明确；密钥轮换不丢失绑定。
- 代价：管理查询需解析租户供应商配置及其入口策略；前端 provider ID 从平台编码改为配置实例 ID。
- 不采用：继续以 `platform_id` 作为 provider ID；该方案无法正确表达多租户供应商配置。

## ADR-002：标准供应商配置不保存任意 endpoint 或静态 state

`DefaultJustAuthOperations` 当前只使用客户端凭据、回调 URI、scope、`agentId`、PKCE 和少量
校验开关。标准 callback URI 从授权服务器部署配置派生，例如
`https://iam.example.com/social-login/callback`，不得由管理端随意设置。

因此：

- 不迁移 `sys_social_sso_endpoint` 到新标准模型。
- 不迁移 `sys_social_sso_config.state`；标准直连流程由 Redis `SocialLoginStateStore` 产生、保存和
  一次性消费 state，不依赖 OAuth `AuthorizationInteractionStore`。
- 自定义 endpoint 仅在以后新增非 JustAuth 的通用 OIDC adapter 时，以受 schema 校验的
  adapter settings 扩展；不提前建无使用方的端点表。

## ADR-003：密钥引用与社交回调分离配置

### 状态

已接受，作为新供应商配置启用的前置条件。

### 背景

旧 `sys_social_sso_config` 将 `client_secret` 和每个供应商配置的 `redirect_uri` 直接保存在数据库，
并由 `ApolloSocialLoginProviderRepository` 直接传给 JustAuth。该方式会使数据库备份、管理 API
和旧后台表单成为凭据泄露面，也允许每个供应商配置设置不受控的回调地址。

### 决策

1. `sys_social_provider_config.client_secret_ref` **只保存引用，不保存真实密钥、密文或
   Base64 值**。例如：
   `vault:kv/apollo/oauth/social/tenant-a/gitee#client-secret`；如暂未接入 Vault/KMS，可使用
   `nacos:apollo-oauth-social-secrets.yaml#/social-login/secrets/tenant-a-gitee/client-secret`。
2. 真实密钥由 `SocialLoginSecretResolver` 在用户中心进程内按引用解析；优先使用 Vault/KMS。
   采用 Nacos 时，密钥置于用户中心可读取的独立加密 data ID，Nacos ACL 只授予用户中心运行账号
   读取、受控运维账号写入。数据库、浏览器、日志、Dubbo DTO 和普通管理查询均不得出现真实值。
3. 标准 JustAuth 供应商的回调地址固定为
   `${spark-iam.authorization-server.issuer}/social-login/callback`。在部署环境的
   Nacos/启动配置中设置可信的公网 `spark-iam.authorization-server.issuer`，再将该完整 URL 登记到
   第三方开放平台的“授权回调地址”；它不是后台每条供应商配置可编辑的字段。

### 回调接口与页面职责

- 第三方平台回跳的是 HTTP 接口：`GET /social-login/callback?code=...&state=...`，由独立的
  `SocialLoginController` 接收。它校验并一次性消费服务端 state、换取 profile、解析绑定后 302 到
  统一结果页；它不是可配置的前端页面，也不先进入 OAuth 登录交互。
- 浏览器最终回到登录页或统一结果页：成功时使用短时效、一次性 `login_ticket` 由前端换取登录结果；
  用户未绑定、授权取消或供应商配置禁用时，回到受控的绑定/错误页面。页面只消费 ticket 或错误码，不接收或
  展示 code、state、上游 token、原始 profile。
- 后台“租户社交配置”页面只读展示由 `issuer` 推导出的回调 URL，并提供复制按钮；不提供 `redirectUri`、
  `tokenUrl`、`userinfoUrl`、`authorizationUrl` 或 `ignoreCheckState` 编辑控件。密钥输入框仅用于写入
  密钥系统，保存后只显示 `hasSecret`、更新时间和版本。

### 实现后果

需要以 `SocialLoginSecretResolver` 替换旧 repository 对 `getClientSecret()` 的直接读取，并以
`SocialCallbackUriFactory` 替换对旧 `getRedirectUri()` 的直接读取；缺少密钥引用、密钥解析失败、
issuer 非 HTTPS（本地开发例外）或回调 URI 与供应商登记值不一致时，供应商配置必须保持禁用。

## 目标数据模型

![标准社交登录数据模型](../diagrams/process/identity-provider/social-login-data-model/social-login-data-model.svg)

可编辑源文件见[draw.io 图表](../diagrams/process/identity-provider/social-login-data-model/social-login-data-model.svg)。

### `sys_social_provider`

全局供应商目录，只存非敏感、代码受控的数据：

| 字段 | 含义                                      |
| --- |-----------------------------------------|
| `provider_code` | 唯一业务编码，如 `gitee`、`dingtalk-v2`          |
| `adapter_type` | 初期固定为 `JUSTAUTH`，为后续其他 adapter 预留       |
| `adapter_source` | JustAuth source，如 `GITEE`、`DINGTALK_V2` |
| `display_name` / `icon` | 默认展示信息                                  |
| `status` | 目录是否可新增、可启用                             |

供应商目录不是租户配置，不保存 `client_id`、`client_secret`、扫描包或反射类名。

### `sys_social_provider_config`

一条租户供应商配置对应一个供应商目录的一组真实凭据。`public_id` 供登录流程使用，数据库内部关联仍用
`id`。`client_secret_ref` 仅保存 KMS/Vault/Nacos 加密条目的引用；迁移脚本不会复制旧表明文
secret。

`adapter_settings` 是受 provider schema 校验的 JSON 文本。JustAuth 初期只允许：
`agentId`、`enablePkce`、`ignoreCheckRedirectUri`。`ignoreCheckState` 固定为 false，不能成为
后台可编辑开关。

`display_name`、`display_order`、`entry_mode`、`binding_policy` 与 `status` 共同定义该租户的
实际社交登录入口。一条配置就是一个可管理的身份源实例；同一租户需要不同凭据或不同登录行为时，
创建多个配置，不通过应用范围复制身份源。

### 入口模式

| `entry_mode` | 行为 |
| --- | --- |
| `SELECT` | 默认值；作为可选登录入口展示，由用户明确选择。 |
| `DEFAULT` | 在多个入口中高亮为默认选项，仍须由用户点击确认。 |
| `AUTO_REDIRECT` | 直接登录入口加载后由服务端跳转该来源；同一租户最多一个，且必须保留回到入口选择页的受控路径。 |

| `binding_policy` | 行为 |
| --- | --- |
| `REQUIRE_EXISTING` | 默认；未绑定返回 `social_bind_required` |
| `SELF_SERVICE_BIND` | 用户在已登录会话中完成绑定，不自动创建用户 |
| `AUTO_REGISTER` | 仅经专门策略批准的供应商可用；创建用户与绑定必须同一事务 |

### 新建 `sys_social_user`

新表只表达一个**标准**外部 identity 到一个本地用户：

- `provider_subject_hmac` 用服务器 HMAC 密钥计算，用于唯一索引和查找；
- `provider_subject_ciphertext` 保存可轮换加密后的原始 subject；
- `bound_user_id` 是标准社交登录唯一的本地用户绑定；
- `profile_snapshot` 和通用展示资料仅保存业务许可的最小资料快照；
- 一条 active 标准 identity 不能被静默覆盖，解绑与改绑必须走 compare-and-bind。

### 社交用户资料治理

`sys_social_user` 不是 JustAuth `AuthUser` 或上游 JSON 的镜像表。身份解析只使用
`provider_config_id + provider_subject_hmac`；不为 `uuid`、`openId`、`uid`、`source` 建立重复列：前
三者在 adapter 中归一为 subject，供应商来源由 `provider_config_id` 和 `provider_code` 确定。

| IAM `SocialUserProfile` 字段 | 持久化位置 | 规则 |
| --- | --- | --- |
| `providerUserId` | `provider_subject_hmac` / `provider_subject_ciphertext` | 仅用于身份查找；密文不得通过管理 API、Dubbo 或浏览器返回。 |
| `username` / `displayName` / `avatarUrl` | `user_name` / `nick_name` / `avatar` | 仅在租户资料处理策略允许时写入，管理和账号安全页面按最小展示原则返回。 |
| `email` / `phoneNumber` | `email_masked` / `mobile_masked` | 仅保存脱敏展示值，不能作为查找、自动关联或账号接管依据。 |
| provider allowlist 的 `gender` / `location` | `gender` / `location` | 默认不采集；仅当供应商 schema 与业务用途均获批准时写入。 |
| 受控扩展资料 | `profile_snapshot` / `additional` | 仅写入 versioned allowlist 字段，禁止写入原始响应、未知键或嵌套的敏感对象。 |

`profile_snapshot` 必须包含 `schemaVersion`，并且只允许保存经审查的展示字段及其脱敏值；
`additional` 必须由 provider schema 定义键名、类型和最大大小。`AuthUser.rawUserInfo`、
`SocialUserProfile.attributes` 及其未知字段在进入持久层前一律丢弃，尤其不得保存 token、授权 code、
`id_token`、证件号、地址、联系人或企业资料。资料处理策略变更时，须通过新的 schema version 兼容读取，
不得回填或重新收集历史原始响应。

`email_masked` 与 `mobile_masked` 只用于展示。`AUTO_REGISTER` 只能消费 provider schema 标记为
已验证的声明，在创建本地用户和绑定的同一事务内使用；不得依据上游邮箱、手机号与既有本地账号自动匹配。
需要长期保存已验证联系方式的，由本地用户资料域按其加密、同意和审计规则持有，不复制到社交绑定表。

`unionId` 不作为当前版本的绑定键、自动关联依据或普通扩展资料保存。仅当某个 provider 书面保证其
跨配置稳定性，且业务确有配置迁移或身份归并需求时，才以独立设计新增带密钥版本的 HMAC 与密文字段、
冲突处理流程和专项迁移；不得以明文 `unionId` 或无约束 JSON 实现该能力。

资料仅在身份已绑定并完成认证，或自助绑定/自动注册事务提交成功后写入或刷新；`BIND_REQUIRED`、授权失败
和取消场景只在短期绑定上下文中保留必要资料。`profile_updated_at` 记录最后一次成功刷新，解绑后保留的
资料仅限审计所需的脱敏快照。生产实现以 `sys_social_user` 仓储提供持久化的
`SocialIdentityProfileStore`，不得使用进程内缓存作为资料的唯一存储。

历史 `sys_third_login_user` 中的 `user_data` 与 `user_ids` 不进入新 `sys_social_user`，也不在
标准社交登录任务中被读取、写入或转换。该表继续作为 BinHub 专用运行时数据保留；
运行时一对一 callback/user 关系由 `sys_third_login_user_binding` 承载。

不会把 provider access token 放入该表。确有代表用户调用上游 API 的业务时，另建加密的
`sys_social_authorized_client` 并实现 `OAuth2AuthorizedClientPersistence`。

## 运行时职责

### 标准社交登录

1. `spark-user-web/src/views/login` 调用 `GET /social-login/entries`；用户中心通过可信的登录域名、
   已选择的租户上下文或服务端门户配置解析租户，返回启用配置的 `public_id`、展示名称、图标和入口模式。
2. 用户点击入口，浏览器直接访问 `GET /social-login/{publicId}/authorize`；服务端校验配置归属租户和
   入口状态，创建随机 state，并保存 `tenantId + providerConfigId + returnTarget + optionalContinuation`。
3. `SocialLoginProviderRepository.findByProviderId(publicId)` 显式读取启用供应商配置，解析
   `client_secret_ref`，装配 `SocialLoginProvider` 和 JustAuth metadata。
4. 回调仅从已消费的 state 取得供应商配置 ID；`SocialLoginCoordinator` 调用
   `SocialIdentityBindingStore` 与 `SocialLoginPrincipalLoader`。
5. `AUTHENTICATED` 时用户中心校验本地用户与 state 租户一致，写入短时效一次性登录 ticket；
   `BIND_REQUIRED` 时回到受控绑定/注册页面，不能签发 token。若 state 带有可信 OAuth continuation，
   成功后恢复该授权请求；否则完成门户的直接登录。

### 登录入口与发起判定

社交配置“已创建”或“已启用”不等于可以发起授权。标准社交登录由用户点击明确入口后直接发起，
不要求预先创建 OAuth authorization interaction。判定顺序为：

1. 用户中心通过可信登录上下文解析 tenant，不能信任浏览器任意传入的 tenant、return URL 或 provider。
2. 用户中心按 tenant 查询 `sys_social_provider_config`。普通账号密码登录和社交登录都是租户登录策略
   的一部分，不由“应用范围”决定。
3. 仅返回同时满足以下条件的配置：配置已启用、供应商目录已启用、`secret_state=READY` 且
   `client_secret_ref` 能解析。没有可用配置时，页面不展示社交入口。
4. 用户点击某一入口后，浏览器只携带 `providerConfig.public_id` 访问直接授权端点；服务端从登录上下文
   重新取得租户，二次校验配置后生成一次性 state 并重定向到第三方授权页。
5. 回调只按 state 恢复已保存的租户、供应商配置和目标页，不接受浏览器传入的 app、tenant、provider 或
   redirect URI。配置在授权期间被停用、配置密钥失效或 state 已消费时，回调必须拒绝。

入口选择同样由服务端返回的租户社交配置决定：全部为 `SELECT` 时，按 `display_order` 返回并由
用户选择；存在 `DEFAULT` 时，仅高亮该项；存在唯一有效 `AUTO_REDIRECT` 时，服务端在创建
直接登录上下文后开始该来源授权。应用服务必须在保存时校验同一租户最多一个
`AUTO_REDIRECT`，并拒绝以用户名、手机号、浏览器来源或前端 provider 参数推断社交源。

`binding_policy` 仅决定标准第三方身份返回后的“查已绑定用户、引导绑定还是允许自动注册”，不参与是否
展示入口和发起第三方授权的判定。

### BinHub 范围说明

BinHub 的 token 回调、`ApiDockingClientManager` 调用与应用 token 签发属于 `apollo-auth-server`
独立任务。`sys_social_login_callback` 不再由用户中心持有表和跨服务契约，apollo-auth-server 直接
从自身 Nacos 配置读取；Map key 即 `callbackId`：

```yaml
apollo:
  auth:
    third-login:
      callbacks:
        regulatory-platform-engg:
          tenant-id: tenant-a
          platform-id: binComSz
          app-id: AP123
          login-uri: https://binhub.example.test/login
          status: true
```

本计划不依赖、不修改、也不验收该链路；标准社交登录的任何页面、接口和后台配置均不得引用
BinHub。除 BinHub 侧调用契约外，`sys_third_login_user` 相关通用查询、管理和 CRUD 不属于保留范围。

## 前端改造范围

社交登录重构不是单纯替换后端表和接口。`spark-user-web/src/views/login` 是标准社交登录的主入口：
它动态读取租户可用身份源，用户点击后直接开始第三方授权；OAuth 登录交互页只在下游 OAuth 授权
需要 continuation 时承接恢复。后台的“社会化身份源”和“单点登录 SSO”则直接暴露旧表模型、明文密钥
和任意 endpoint 配置，必须退役或替换。

### 用户登录与绑定页面

| 页面 | 改造 | 关键约束 |
| --- | --- | --- |
| 用户门户登录页 `src/views/login` | 删除硬编码的钉钉、码云页签；加载租户社交源列表，点击具体身份源即直接跳转第三方授权 | 页面不得拼接授权 URL、tenant、回调地址或 state；身份源列表和跳转地址均由用户中心返回 |
| OAuth 登录页 | 仅用于下游 OAuth authorization continuation；当 continuation 要求用户选择社交源时复用同一租户入口列表 | 不成为门户社交登录的前置页面，不直接读取密钥、provider settings 或任意 return URL |
| 社交回调/结果页 | 新增或复用统一结果页，凭一次性 `login_ticket` 换取登录结果，处理 `BIND_REQUIRED`、绑定冲突、已禁用配置和授权取消 | 不展示外部 access token、原始 profile、密钥引用或服务端错误堆栈；错误状态可安全重试或回到登录页 |
| 账号安全/第三方账号 | 新增“已绑定账号”列表及已登录绑定、解绑确认页面 | 仅显示供应商、展示昵称、绑定时间和脱敏 subject；解绑必须二次确认，并禁止解绑唯一可用登录方式 |

`src/views/login` 当前的钉钉、码云和 OAuth 按钮都调用同一个 `startAuthorization()`，不具备供应商
选择语义。改造时删除 `LoginMethod.DINGTALK`、`LoginMethod.GITEE` 等硬编码登录方式及对应图片/文案，
以 `GET /social-login/entries` 返回的 `publicId` 动态渲染按钮；点击后导航到服务端返回的直接授权 URL。
社交配置关闭后入口自动消失。`src/views/oauth/login/module/LoginForm.vue` 不再承担门户入口选择，只在
OAuth continuation 场景中复用同一组件或跳转到主登录页。

### 管理后台页面

在 `spark-user-web` 新增独立一级“社交登录管理”菜单组，替换新流程入口；“身份源管理”保留现有“社会化身份源”只读灰度页面；
不在“应用管理”下新增入口。社交配置直接表达租户身份源与入口策略，避免恢复旧三步向导的耦合模型：

| 页面/页签 | 读写资源 | 表单字段与动作 |
| --- | --- | --- |
| 供应商目录 | `sys_social_provider` | 展示受支持的 JustAuth provider、名称、图标、状态；目录由平台管理员维护，不填写供应商配置密钥 |
| 租户社交配置 | `sys_social_provider_config` | 选择供应商、配置名称、client ID、展示名称、排序、入口模式、scope、绑定策略、密钥写入/轮换和启停；密钥仅允许提交，不允许回显或复制 |
| 标准社交绑定 | `sys_social_user` | 按用户、供应商配置、状态和时间检索；提供受权限控制的解绑/审核入口，外部 subject 与资料均脱敏展示 |

原“社会化身份源”页面在灰度期作为该菜单组内的“旧配置迁移”只读页展示；原“单点登录 SSO”页面
从“应用管理”菜单移除，只保留迁移跳转入口。新建、编辑、删除入口关闭。它们依赖的
`scanPackages`、`exclusionClassNames`、任意 `tokenUrl`/`userinfoUrl` 和 `ignoreCheckState` 字段不进入
新页面。其中 `ignoreCheckState` 必须固定为 `false`，不提供管理开关。迁移验收完成后删除对应路由、
API 模块和菜单权限。

### 前后端接口契约

1. `GET /social-login/entries` 只返回社交供应商配置的 `{ publicId, displayName, icon, entryMode }`，
   不返回 `clientId`、secret、回调地址或 provider settings；BinHub connector 不在该接口中出现。
2. `GET /social-login/{publicId}/authorize` 直接开始授权；服务端从可信登录上下文解析 tenant 和
   allowlist return target，拒绝前端透传 tenant、app、回调地址或 state。
3. 管理端读取供应商配置时以 `hasSecret`、`secretUpdatedAt`、`secretVersion` 等状态字段代替 secret；更新
   密钥使用单独的写入 DTO 和审计事件，空值表示“不变”而不是清空。
4. `GET /social-login/callback` 仅消费 state 并 302 到结果页；结果页调用
   `POST /social-login/tickets/exchange` 通过一次性 `login_ticket` 交换登录结果。用户绑定接口必须基于
   已登录会话和一次性绑定上下文；解绑接口需校验当前绑定、用户权限和剩余登录方式，不能只按前端传入的
   binding ID 删除。
   `social-login.direct.client-id` 必须显式指定已启用的门户 client。PC/APP/WAP 公共 client 可在保留
   无 secret、PKCE S256 和 `authorization_code` 的前提下额外声明 `social_login`；该 grant 仅由服务端
   校验一次性 ticket 后内部签发，不能作为浏览器可直接调用的 token endpoint grant。
5. `GET /admin/social-user-bindings` 和账号安全的“已绑定账号”列表只返回供应商、展示昵称、头像、
   脱敏 subject、绑定时间与 `profileUpdatedAt`；不得返回 `provider_subject_ciphertext`、完整邮箱/手机号、
   `profile_snapshot`、`additional` 或任何未脱敏的上游资料。

### 用户中心管理 API 边界

新接口由 `apollo-user-center/authorization-server` 提供，`spark-user-web` 是唯一的业务管理前端；它们与
旧 `/admin/social_identity_source`、`/admin/social_sso_config` 并行一个灰度周期后替换。新接口采用
资源 URI，供应商配置以不可复用的 `public_id` 作为外部标识：

| 方法与资源 | 用途 | 敏感数据规则 |
| --- | --- | --- |
| `GET/POST /admin/social-providers`、`GET/PATCH /admin/social-providers/{code}` | 管理 JustAuth 供应商目录、显示信息和可用状态 | `adapter_source` 必须来自服务端 JustAuth allowlist，禁止上传实现类、包名或自定义 endpoint |
| `GET/POST /admin/social-provider-configs`、`GET/PATCH/DELETE /admin/social-provider-configs/{publicId}` | 管理当前租户的供应商配置、client ID、scope、adapter settings 和启停 | 详情只返回 `hasSecret`、`secretState`、`secretVersion`、`secretUpdatedAt` 和固定回调 URL |
| `POST /admin/social-provider-configs/{publicId}/secret-versions` | 首次录入或轮换 client secret，写入 `SecretStore` 并原子更新 `client_secret_ref` 与版本状态 | 请求体仅含一次性 `clientSecret`；禁用请求体日志、响应不回显、审计只记录操作者/配置/版本/结果 |
| `GET /admin/social-user-bindings`、`DELETE /admin/social-user-bindings/{id}` | 查询标准社交绑定、执行受控解绑 | 外部 subject 和资料脱敏；解绑校验剩余登录方式并记录审计 |

供应商配置创建时先生成 `public_id` 和确定性的密钥引用位置，状态为 `PENDING_IMPORT`；页面随后调用
`secret-versions` 写入真实密钥。只有引用解析成功、回调 URL 已登记且租户供应商配置完整时，后端才允许
将配置改为 `READY` 和启用。删除配置先停用登录入口，再删除 Secret Store 中对应版本；失败时保留
禁用配置及审计记录，禁止数据库与密钥存储静默双写不一致。

管理权限至少区分供应商目录、供应商配置、密钥写入和绑定审计四类；密钥写入要求近期登录或
MFA，按操作者和供应商配置限流。所有租户范围从已认证管理会话解析，普通租户管理员不能通过请求参数切换
`tenantId`。Nacos 仅作为 `SecretStore` 的后端实现，不向浏览器暴露 Nacos 地址、账号或 data ID。

## 数据迁移策略

### 自动迁移

| 旧表 | 新目标 | 规则 |
| --- | --- | --- |
| `sys_social_identity_source` | provider 展示信息 | 不自动依赖该表；管理员补齐图标和名称即可 |
| 历史 `sys_social_user` | `sys_third_login_user` / `sys_third_login_user_binding` | 旧表数据全部属于 BinHub 历史数据，不迁入新的标准 `sys_social_user`；已重命名为 `sys_third_login_user` 的环境继续保留为 BinHub 运行时数据 |

### 必须人工处理

- `sys_social_provider`、`sys_social_provider_config`：不从 `sys_social_sso_config` 迁移。管理员按受支持的 JustAuth source 新建目录和租户配置，写入受控密钥引用后再启用。
- 明文 `client_secret`：写入 KMS/Vault/Nacos 加密项后更新 `client_secret_ref`，再启用供应商配置。
- `sys_third_login_user` 的所有历史数据都不参与标准社交登录迁移；它们不能当作 JustAuth 标准 identity 复制，继续作为 BinHub 专用运行时表保留。
- BinHub 新链路启用前，需执行 `0007-binhub-username-normalization` 的全部预检：检查
  `sys_third_login_user.uuid` 空值、`platform + uuid` 重复、`user_data` 结构、callback/user
  关系，以及 `callbackId + uuid` 生成 username 的长度与目标库/应用约束；不能仅凭代码校验
  推断存量数据完整。
- `callbackId` 是 Nacos callback map 的全局稳定键。由于 username 规则省略 platform，
  不得在不同平台或租户复用相同 `callbackId`。
- 历史 `user_ids` 是 callback 绑定的汇总列表，可能包含多个本地用户，不能用它把多个
  `sys_users.username` 直接更新为同一个 `platform + uuid`。归一化脚本必须解析
  `user_data` 的 `callbackId + userId` 明细，并按 `callbackId + uuid` 生成候选 username；
  同一 callback 绑定多个用户时预检失败并转为账号合并或人工拆分；同一用户绑定多个 callback
  是合法多入口关系，脚本保留全部 binding，选择字典序最小的候选值作为 canonical username，
  并按结构化 binding 去重回写 `user_ids` 汇总字段。username 占用检查仅针对未删除用户；
  同名软删除历史账号不阻塞归一化，其 MFA 凭据也不能被误迁移到目标用户。归一化前将
  `sys_users.username` 与 `sys_user_mfa.username` 统一为 `VARCHAR(128)`；超过上限的
  `callbackId + uuid` 必须先修正数据，不得截断。
- `sys_social_sso_endpoint` 自定义端点不进入标准模型，进入 migration exception 由业务人工确认。

标准社交登录 03 迁移脚本仅创建 exception 辅助表，用于记录旧标准配置中待人工处理的密钥引用和
endpoint。BinHub 历史身份不迁入新 `sys_social_user`；14 迁移先将 `user_data` 明细回填到
结构化绑定表，再修正本地用户 username，并同步按 username 关联的 MFA 数据。

## 实施计划

| 阶段 | 工作内容 | 交付物与退出条件 |
| --- | --- | --- |
| 1. 基线与冻结 | 备份旧表；登记生产回调域名与 Secret Store；冻结旧标准社交后台新增和修改入口 | 完成备份演练；所有生产回调域名在第三方开放平台可登记；回滚负责人明确 |
| 2. 数据库与迁移准备 | 执行对应 MySQL/Kingbase 脚本；将旧 `sys_social_user` 改名为 `sys_third_login_user`；生成标准配置 exception | `sys_social_migration_exception` 已审阅；所有新标准配置为禁用且 `PENDING_IMPORT`；BinHub 表和配置未被处理 |
| 3. 密钥与配置底座 | 实现 `SecretStore`、`SocialLoginSecretResolver`、`SocialCallbackUriFactory`；配置用户中心标准社交密钥 | 管理/查询 API 不返回密钥；密钥轮换可审计；标准回调 URL 与开放平台登记值一致 |
| 4. 标准社交后端 | 实现 provider/config/user binding 仓储、持久化 `SocialIdentityProfileStore` 与管理 API；实现 `SocialLoginDirectCoordinator`、Redis `SocialLoginStateStore`、`login_ticket` 交换和直接回调接口 | `entries → authorize → callback → ticket exchange` 全链路通过；state/ticket 重放、跨租户和失效配置均被拒绝；资料仅在绑定成功后按 allowlist 持久化 |
| 5. IAM 与绑定策略 | 接入 `iam-social-login`、`iam-social-login-justauth`，实现 binding store、principal loader、`REQUIRE_EXISTING` / `SELF_SERVICE_BIND` / 已批准的 `AUTO_REGISTER` | 并发绑定不重复；解绑、绑定冲突和自动注册事务测试通过；上游 token、原始 profile 和未知 attributes 不落浏览器、普通日志或 `sys_social_user` |
| 6. 用户中心管理与门户页面 | 在“身份源管理”新增供应商目录、租户社交配置、标准绑定页面；改造 `src/views/login` 动态展示直连入口及结果页 | 密钥不可回显；旧页面只读；门户不再硬编码钉钉/码云，也不先跳 OAuth 登录交互 |
| 7. 数据导入与灰度 | 导入 secret reference，合并重复租户配置；按**租户社交配置**与 feature flag 小范围启用 | 每个启用配置完成真实第三方回调验收；exception 清单清零或有审批；不对旧 BinHub 数据双写 |
| 8. 退役与稳定期 | 一个发布周期监控成功率、回调错误和 state 重放；删除旧标准社交 CRUD、旧路由及废弃配置表；保留 BinHub 专用 `sys_third_login_user` 与绑定表 | 监控无异常；回滚窗口结束；完成旧标准社交代码、旧菜单清理审批；BinHub 新调用契约验收 |

### 已完成的实施进度

- **2026-07-18：三张标准社交表的基础代码已生成。** 已为
  `sys_social_provider`、`sys_social_provider_config` 与新 `sys_social_user` 生成
  `SocialProvider`、`SocialProviderConfig`、`SocialUser` 的实体、DTO/VO、Convert、Mapper/XML、
  Repository、应用服务和 Controller 基线代码。
- 此项完成了阶段 2 至阶段 4 之间所需的数据访问与基础 CRUD 起点；不表示数据库迁移脚本已在目标环境执行，
  也不表示 `SocialLoginDirectCoordinator`、`SocialLoginStateStore`、密钥解析、资料快照持久化或标准社交
  回调链路已经完成验收。后续阶段仍按本计划的退出条件推进。
- **2026-07-18：阶段 3 的密钥代码底座已实现。** `NacosSocialLoginSecretStore` 在独立 Nacos
  data ID 中仅写入 AES-GCM 密文；`/admin/social-provider-config/{id}/secret` 专门用于初始密钥写入和轮换，
  且不记录请求体。数据库仅保存 `client_secret_ref`，配置在写入期间保持禁用。密钥审计实体、仓储与
  数据库表由项目方生成后再接入写入流程。部署时仍须配置 `SOCIAL_LOGIN_NACOS_SECRET_STORE_ENABLED=true`、
  `SOCIAL_LOGIN_NACOS_SECRET_ENCRYPTION_KEY`，并完成独立 Nacos group 的加密、ACL 与运维授权；未完成这些
  环境前置条件不得启用供应商配置。**2026-07-19：** 该 Store 的生产构造器已显式标注为 Spring 注入构造器，
  避免测试专用构造器造成的无参构造回退；JDK 8 离线容器测试验证 `NacosConfigManager` 与密钥属性可正确装配。


- **2026-07-18：阶段 4 供应商运行时映射与阶段 5 绑定解析、绑定写入已实现。** SparkIAM
  供应商仓储改为按 `publicId` 读取 `sys_social_provider_config`（仅 `READY` 且启用），
  通过 `SocialLoginSecretResolver` 解析 Nacos 密钥，回调地址由 `SocialCallbackUriFactory`
  从 issuer 固定派生；不再依赖旧 `SocialSsoConfig` 的明文密钥、`appId` 范围或可配 `redirectUri`。
  回调 `resolveBoundSubject` 用 `SocialUserBindingStore` 按
  `provider_config_id + provider_subject_hmac + tenant_id + status=1` 解析同租户有效绑定，
  无绑定返回 `social_bind_required`。`SocialUserBindingService` 提供 compare-and-bind 写入
  （`sys_social_user` 唯一键兜底并发冲突）与解绑；`SocialSubjectHmacService` 生成查找摘要，
  `SocialSubjectEncryptionService` 用 AES-GCM 加密上游 subject。已修正 codegen 将
  `subject_hmac_key_version`、`profile_schema_version` 误标为 `Boolean` 的问题。25 项针对性测试通过。
  `SELF_SERVICE_BIND`、`AUTO_REGISTER` 的编排入口与绑定管理接口仍待阶段 6 接入。

- **2026-07-18：阶段 5 绑定策略对齐 SparkIAM SPI。** Apollo 实现
  `SocialLoginPrincipalLoader`（委托 `ApolloUserDetailsService.loadBySubject`）与
  `SocialIdentityBindingStore`（以 `sys_social_user` 为后端，按 `publicId→provider_config_id` 与
  `provider_subject_hmac` 解析，compare-and-bind 由唯一键兜底并发赢家），并通过
  `ApolloSocialLoginOutcomeResolverFactory` 装配 `AccountBindingSocialLoginOutcomeResolver`。
  回调 `resolveBoundSubject` 改用该 resolver：`REQUIRE_EXISTING`/`SELF_SERVICE_BIND` 缺失绑定返回
  `social_bind_required`，跨租户主体同样拒绝；自动注册策略为可选 bean，已批准的 `AUTO_REGISTER` 可后续接入
  `SocialAutoRegistrationStrategy` 而无需改动回调。新增适配器与 resolver 共 32 项针对性测试通过。

- **2026-07-18：AUTO_REGISTER 策略已实现。** `ApolloSocialAutoRegistrationStrategy` 实现 SparkIAM
  `SocialAutoRegistrationStrategy`，双重受控：仅在 `social-login.auto-registration.enabled=true` 时注册为 bean，
  且仅对 `binding_policy=AUTO_REGISTER` 的启用配置生效。默认值（用户类型、RBAC 模型、默认组织）可配置；
  任一前置缺失时策略返回空，由 resolver 降级为 `bindRequired`，绝不以不安全占位值创建用户。自动注册用户名带高熵后缀、
  密码为强随机值且只用于满足必填约束（自动注册用户经社交绑定登录，随机密码不写入 `sys_social_user` 也不返回调用方）。
  并发同身份注册由 `sys_social_user` 唯一键兜底，败者降级为 `bindRequired`，由 resolver 重读赢家主体。
  端到端用真实 `AccountBindingSocialLoginOutcomeResolver` 链验证通过，社交登录全量共 39 项测试通过。

- **2026-07-18：阶段 6 门户入口、绑定查询、直连流程编排与解绑已实现。** `SocialLoginEntryService` 与 `GET /social-login/entries` 仅返回启用配置的 `{publicId, displayName, icon, entryMode}`，租户取自可信请求上下文、空租户返回空。`SocialUserBindingQueryService` 与 `GET /admin/social-user-bindings/page` 返回脱敏绑定行（subject 仅显示后4位），剔除 ciphertext/snapshot/additional/HMAC。`ApolloSocialLoginService` 编排直连链路 `authorize → callback → ticket exchange`：一次性 state（高熵、服务端生成、Redis GETDEL 原子消费）绑定租户与供应商配置，回调把 `callback → outcome → AUTHENTICATED 持久化` 委托给 spark-iam `SocialLoginCoordinator`（上游 token 持久化与资料快照走协议层统一入口），Apollo 层只保留 state/租户一致性/不透明 ticket/一次性令牌签发；跨租户主体、state 重放、配置禁用、协议层异常均 fail-closed，浏览器只见 ticket 不见 token/profile。`SocialUserBindingAdminService` 与 `DELETE /admin/social-user-bindings/{id}` 按租户上下文与 id 解绑，校验用户至少保留一种登录方式（密码或其它有效绑定）并写 UNBIND 审计。`JustAuthSourceAllowlist` 与 `SocialProviderServiceImpl` 校验供应商目录 `adapter_source` 必须命中服务端 JustAuth source（内置枚举 getName 或已注册自定义 source），拒绝实现类名/包名/任意端点 URL；`adapter_type` 必须为 justauth。社交登录全量共 76 项测试通过。前端动态入口、供应商配置详情补 `secretVersion/secretUpdatedAt`、管理后台菜单组仍待阶段 6 后续推进。

- **2026-07-19：阶段 6 门户与管理页面已收尾。** `SocialProviderConfigVO` 的详情在不返回密钥或密钥引用的前提下补齐 `secretVersion` 与 `secretUpdatedAt`：仅复用既有密钥写入审计记录推导状态，未新增 `SocialProviderSecretAudit` 代码。门户登录页删除钉钉、码云硬编码，改为调用 `GET /social-login/entries` 动态渲染入口，并通过服务端返回的直接授权地址跳转；新增 `social-login-result` 页面只凭一次性 ticket 调用 `POST /social-login/tickets/exchange`，不接触上游 token 或 profile。后台在“身份源管理”下新增“社交登录”菜单组，提供供应商目录、租户社交配置（密钥仅写入/轮换）和标准社交绑定（脱敏查询、受控解绑）；旧“社会化身份源”和“单点登录 SSO”移入该组作为只读灰度迁移页，SSO 已从“应用管理”移除。`spark-user-web` 的 `pnpm type-check` 通过。

- **2026-07-19：阶段 7 灰度护栏与脚本一致性已准备。** 直接社交门户除总开关 `social-login.direct.enabled` 外，新增不可复用 `publicId` 的 allowlist `social-login.direct.enabled-provider-config-ids`；allowlist 为空时即使总开关已开也不展示、不发起任何配置。入口查询、授权发起和回调二次校验均执行该 allowlist，配置在授权期间被移出灰度范围时 fail-closed。`SocialLoginPortalController` 与直接服务使用同一总开关条件，避免总开关关闭时出现半装配。MySQL 脚本已与 Kingbase 和本方案对齐，排除旧 `dingtalk` 及三个 BinHub provider；未执行任何真实数据库导入、密钥写入或供应商启用。供应商目录移除了无实现、也不应对受控 JustAuth 白名单开放的 Excel 导入/导出端点，恢复了编译一致性；JDK 8 离线 Maven 通过 `SocialLoginEntryServiceTest`（4 项）和 `ApolloSocialLoginServiceTest`（16 项），并通过全部 `*Social*` 测试与 `authorization-server` 全量测试。当前 macOS/JDK 8 的 Surefire forked JVM 会在非社交 TOTP 测试启动时中止；同一全量测试以 `-DforkCount=0` 通过，未发现断言失败。

- **2026-07-19：阶段 6 直连协调器的部署装配缺口已上移 IDM 修复。** `IamSocialLoginAutoConfiguration` 不再以 `OAuth2ClientRegistrationRepository` 作为类级前置；默认供应商仓储和 `DefaultSocialLoginProviderGateway` 分别保留 OAuth2 属性、注册仓储及协议依赖的方法级条件，而 `SocialLoginCoordinator` 仅在存在 `SocialLoginProviderGateway` 时装配。因此 Apollo 的数据库/JustAuth 网关与既有 outcome resolver 可直接复用 IDM 协调器，已删除 Apollo 临时配置。整个链路仍受 IDM 的 `spark-iam.social.enabled` 功能开关控制，用户中心通过 `SPARK_IAM_SOCIAL_ENABLED` 暴露部署控制。JDK 8 离线测试验证无 `OAuth2ClientRegistrationRepository` 仍可装配、关闭 social 功能时不装配；IDM 社交自动配置与条件矩阵通过，Apollo 全部 `*Social*` 测试共 78 项通过。

- **2026-07-19：IDM 社交桥接已支持可选网关与资料存储。** `spark-iam.social.gateway-mode` 支持 `auto`、`oauth2`、`justauth`、`custom`：`auto` 优先通用 OAuth2 网关并在其依赖缺失时回退 JustAuth adapter 网关，`custom` 禁用所有默认网关，由应用提供实现；存在多个非主网关时协调器 fail-fast。JustAuth bridge 不再依赖 OAuth2 注册仓储。`spark-iam.social.profile-store-mode` 支持 `in-memory`、`none`，协调器对 `SocialIdentityProfileStore` 采用可选依赖，业务持久化实现优先。Apollo 明确使用 `custom` 与 `none`，防止默认内存资料快照进入生产链路；可通过 `SPARK_IAM_SOCIAL_GATEWAY_MODE`、`SPARK_IAM_SOCIAL_PROFILE_STORE_MODE` 覆盖。JDK 8 离线 adapter、JustAuth 自动装配、IDM social 自动配置和 Apollo 社交链路测试均通过；未执行真实第三方授权、密钥写入或迁移。

- **2026-07-19：阶段 6 管理页操作闭环与装配护栏补齐。** “身份源管理 → 社交登录”下的供应商目录仅允许编辑展示名称/图标与启停，始终回传服务端受控的 JustAuth source，不能修改适配器、实现类或端点；租户社交配置支持新建、编辑、密钥写入/轮换、删除及受控启停，服务端拒绝未处于 `READY` 状态的配置启用。标准社交绑定支持按本地用户、供应商、状态和绑定时间分页检索，并保留脱敏与服务端解绑校验。直接门户服务和控制器同时受 `spark-iam.enabled`、`spark-iam.social.enabled`、`social-login.direct.enabled` 约束，关闭 IDM 社交功能时不会再创建依赖 `SocialLoginCoordinator` 的 Bean。JDK 8 离线验证 `SparkIamSocialLoginAssemblyTest`、`NacosSocialLoginSecretStoreTest`、配置启停与绑定查询测试共 11 项通过，`spark-user-web` 类型检查通过。
- **2026-08-02：社交登录 Flow 从 11 步精简为 3 步。** spark-iam 删除 7 个旧 SPI（`SocialAccountLookup`、`SocialLocalAccountLookup`、`SocialAccountRegistration`、`SocialAccountBinder`、`SocialAutoRegistrationPolicy`、`SocialManualBindingService`、`SocialLoginPolicy`、`SocialIdentityProfileStore`）和 8 个旧 Task，新增 `SocialPrincipalResolver`（`@FunctionalInterface`，解析社交身份到本地主体：查绑定 + 自动注册）和 `SocialBindingPersister`（`@FunctionalInterface`，幂等 upsert 绑定 + 资料刷新）两个消费函数式接口，以及合并 Task `SocialAccountPersistenceTask`（REQUIRED）。默认 SOCIAL_LOGIN 流程从 11 个 execution 降为 3 个：加载资料 → 持久化账号 → 签发票据。`profile-store-mode` 配置项已删除。Apollo 删除 7 个旧 SPI 实现和 `SocialLoginFlowTaskConfiguration`，新增 `ApolloSocialPrincipalResolver` 和 `ApolloSocialBindingPersister`，`SocialUserBindingService` 新增 `bindOrUpdate` 幂等方法（已有绑定时刷新 `nick_name`/`avatar`/`email_masked`/`mobile_masked` + `profile_updated_at`）。解决了原架构中已绑定用户重复登录因 `bindFirst` 唯一约束冲突崩溃的问题，同时实现了每次登录刷新资料的语义。JDK 8 离线编译通过，spark-iam 8 项 + Apollo 60 项 `*Social*` 测试通过。

- **2026-08-16：旧标准社交链路代码清理与 BinHub 注册快照边界已执行。** 删除旧社会化身份源、SSO 配置/端点、社交用户与三方用户通用管理 Controller/Service/DTO/VO/转换器及对应前端 API、路由、页面和菜单文案；工作台统计改用 `sys_social_provider` 与标准 `sys_social_user`。Provider 配置展示与 SparkIAM 元数据不再生成 `/social-login/callback`，统一使用 `/oauth/interactions/social/callback`；用户删除不再联动修改 `sys_third_login_user`。`ThirdLoginUserAdministrationOperations` 收窄为 apollo-auth 组装快照所需的 `platform + uuid`、`platform + mobile` 两个只读查询，移除未消费的分页、更新和 callback 查询能力。apollo-auth-server 负责 Nacos callback/app 配置、BinHub profile 解析、平台分支、初始密码、用户名、组织/角色、企业区域和 callback/user 绑定等完整注册快照构建；用户中心仅校验快照、持久化用户/组织/企业/三方历史表、维护关系、按 `appId` 签发 token 并发布携带快照租户的登录成功审计事件。跨服务契约不传递 raw `thirdToken`。后续边界修订明确：cleanup 仅处理 `sys_social_identity_source`、`sys_social_sso_endpoint`、`sys_social_sso_config`、`sys_social_login_callback`，不删除 BinHub 专用 `sys_third_login_user` 与 `sys_third_login_user_binding`。
- **2026-08-16：BinHub username 与 uuid 匹配口径已修订。** 新建 BinHub 本地用户
  `username` 使用 `callbackId + uuid`，不再用自然人身份证号、`G/Z + 身份证号` 或企业
  信用代码创建账号。三个 BinHub profile 解析分支分别强制读取上游 `userId/accountId`
  为 `externalUserId`，resolver 统一校验非空；注册组装器和用户中心入库前再次校验
  `uuid`，因此新链路代码层面 fail-closed。已有用户先按 callback/user 绑定复用，再按
  `callbackId + uuid` username 查找；只有存在对应 `sys_third_login_user` 历史记录时，
  才回退旧 username，避免无三方记录的新身份凭敏感标识误绑本地账号。目标库仍需按上文
  要求检查历史空值、重复和长度。已提供 MySQL/Kingbase `0007-binhub-username-normalization`
  脚本，执行后需完成后验并清理用户缓存。apollo-auth 7 项针对性测试通过。

### 发布与回滚门槛

- 2026-08-16 边界修订：`sys_third_login_user` 与 `sys_social_user` 是两个概念。前者是 BinHub
  专用运行时表，不迁移、不承接、不保留通用管理 CRUD；保留 BinHub 侧调用契约、历史身份数据和
  结构化绑定数据，不进入标准社交 cleanup。标准社交旧 CRUD、旧路由和废弃配置表不再作为兼容能力保留。
- 阶段 2 至 6 均以 feature flag 保持新标准直连流程关闭；阶段 7 仅允许将已完成验收的配置 `public_id` 同时加入 `social-login.direct.enabled-provider-config-ids` 并启用其租户供应商配置。allowlist 为空即不开放任何入口。
- 任一标准供应商配置异常时，先禁用该 `sys_social_provider_config`，不删除绑定或回写
  `sys_third_login_user`；门户自动隐藏该入口。
- 只有阶段 7 验收完成并稳定一个发布周期后，才执行阶段 8 的旧标准社交物理删除；
  `sys_third_login_user` 与 `sys_third_login_user_binding` 仍服务于 BinHub 运行时，不在阶段 8 删除。

## 验收与回滚

### 必测场景

- 标准 provider：授权 URL、state 重放、错误回调、同身份并发绑定、跨租户拒绝、禁用供应商配置、PKCE。
- 数据：每个 active binding 唯一、无明文 secret、exception 清单为零或有审批记录；资料快照符合
  allowlist 与 schema version，邮箱和手机号仅存脱敏展示值。
- 安全：浏览器与 Dubbo 响应不包含上游 token/原始响应；管理 API 不返回 `client_secret_ref` 细节、完整
  上游 subject、邮箱/手机号、`profile_snapshot` 或 `additional`。针对含未知字段和敏感字段的
  `rawUserInfo`，持久化后必须验证这些字段已被丢弃。
- 页面：门户社交入口仅来自当前租户的直接登录列表；供应商配置密钥无法回显；`ignoreCheckState`、任意 endpoint
  和实现类包字段不再可编辑；解绑和绑定冲突具备明确、脱敏的受控提示。

### 回滚原则

- 在旧表删除前，关闭新租户供应商配置或 feature flag 即可停止新标准流程；不回写 `sys_third_login_user`。
- 只有在迁移验收、密钥导入和至少一个发布周期稳定后，才删除旧标准社交配置/callback 表；
  `sys_third_login_user` 与 `sys_third_login_user_binding` 仍是 BinHub 运行时数据，不删除。

## 脚本使用顺序

1. 部署时保持 `SOCIAL_LOGIN_DIRECT_ENABLED=false`，且不设置 `SOCIAL_LOGIN_DIRECT_PROVIDER_CONFIG_IDS`；在备份后的目标环境执行 `scripts/sql/spark-iam-migration/mysql/0003-social-application-capability-mysql.sql` 或 `scripts/sql/spark-iam-migration/kingbase/0003-social-application-capability-kingbase.sql`。（旧脚本集已废弃）
2. 审阅并处理 `sys_social_migration_exception`；不得处理或导出 BinHub 历史数据。
3. 通过受控密钥写入接口为单个候选配置导入真实密钥，执行回调地址和第三方授权验收；所有候选配置在验收完成前保持禁用。
4. 仅将已验收配置的 `public_id` 加入 `SOCIAL_LOGIN_DIRECT_PROVIDER_CONFIG_IDS`，再开启 `SOCIAL_LOGIN_DIRECT_ENABLED=true`；一次只加入一个配置。发生异常时先从 allowlist 移除该 `public_id`，再禁用数据库配置，不回写 `sys_third_login_user`。
5. BinHub 新链路切换维护窗口中，先停止 BinHub 登录流量并完成外部数据库备份，再执行 `0006-iam-binhub-baseline` 回填与后验，随后执行 `scripts/sql/spark-iam-migration/mysql/0007-binhub-username-normalization-mysql.sql` 或 `scripts/sql/spark-iam-migration/kingbase/0007-binhub-username-normalization-kingbase.sql`。全部预检、更新、后验通过并提交后，清理用户缓存或重启 `apollo-user-center`。（旧脚本集已废弃）
6. 恢复并验收 BinHub 新链路；旧标准社交配置/callback 表完成流量归零和归档审批后，执行 `scripts/sql/spark-iam-migration/mysql/0008-social-login-legacy-mysql.sql` 或 `scripts/sql/spark-iam-migration/kingbase/0008-social-login-legacy-kingbase.sql`。该脚本不删除 `sys_third_login_user` 与 `sys_third_login_user_binding`，也不得用它替代标准社交登录 03 迁移脚本。（旧脚本集已废弃）
