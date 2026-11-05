# PAR 方案（三）：受信内部内省实施计划（2026-10-14）

> 文档有效性（2026-10-19）：有效专项 / 契约或操作参考；具体完成状态须结合本页较新记录与当前源码。旧轮次的提交、环境与测试状态保留为历史证据，不自动代表当前状态。
> 当前事实见 [基线核对](../verification/current-document-baseline-20261019.md)，环境门禁见 [验收台账](../deploy/current-environment-acceptance-20261019.md)。

> 状态：**部分实施（2026-10-15 回填）**。T1–T3 与 R-04 已实现并提交，默认关闭；
> T4–T8 待办。落点、配置键、回滚与验证证据见
> [现行专题：par-trusted-introspection-plan-20261014](033-par-trusted-introspection-plan-20261014.md)。
> 定位：本计划是 **PAR 方案的第三部分**，与 PAR 客户端能力、PAR 宿主能力并列。
> 落位：本文放在 `spark-iam-server`，作为**跨仓库可见版本**；其中 `apollo-iam-server` 侧的引用链接指向其
> 仓库路径（该仓库的 `docs/` 属个人设计文档，未纳入版本控制）。

PAR 方案由三部分组成：

| 部分 | 仓库 | 交付 | 计划 |
| --- | --- | --- | --- |
| ① 客户端能力 | `spark-iam` | PAR / introspection / revocation 客户端、共享客户端认证 | [`par-and-client-protocol-capability-plan-20261013.md`](../../../spark-iam/docs/implementation-plans/011-par-and-client-protocol-capability-plan-20261013.md) |
| ② 宿主能力 | `spark-iam-server` | PAR 端点、`request_uri` 生命周期、Discovery、`/authorize` 消费 | [`032-iam-admission-par-host-plan-20261013.md`](032-iam-admission-par-host-plan-20261013.md) |
| **③ 内省授权策略（本计划）** | `spark-iam` + `spark-iam-server` + `apollo-iam-server` | 受信调用方的范围化内省 | 本文件 |

关联：

- 主计划 [`apollo-iam-server-implementation-plan-20261013.md`](../../../../work-apollo/apollo-iam-server/docs/implementation-plans/apollo-iam-server-implementation-plan-20261013.md) §8「PAR 与协议能力」；
- 阻塞登记 [`standalone-implementation-plan-20261014.md`](../../../../work-apollo/apollo-iam-server/docs/implementation-plans/standalone-implementation-plan-20261014.md) §8.1「内省跨客户端语义」；
- 第三方 userinfo 投影 [`third-party-userinfo-profile-plan-20261014.md`](../../../../work-apollo/apollo-iam-server/docs/implementation-plans/third-party-userinfo-profile-plan-20261014.md)。

## 1. 背景

### 1.1 现象

第三方按 PAR-only 完成**完整接入**（登记 appId / client / tenant / scope / audience → PAR → authorize 用户登录与 Consent → token）后，携带 Bearer 调 `POST /api/oauth/userinfo`，IAM 无法确认该 token 的有效性，只能 fail-closed 拒绝。

注意：这不是「任意 token」问题。token 由 `spark-iam-server` 完成整套授权流程后签发给**该第三方 client**，合法性由授权服务器保证；IAM 侧另有准入签名、Bearer、`appId ↔ client/tenant/scope/aud` 绑定、字段投影四层校验。

### 1.2 根因

卡点是「IAM 用谁的身份去问 token 状态」，不是 token 合法性。

框架内省的授权判定（`spark-iam/iam-authorization-server/.../revocation/TokenIntrospectionHandler.java`）：

```java
public TokenIntrospectionResponse introspect(String token, String tokenTypeHint,
                                             String authenticatedClientId) {
    ...
    if (!match.isPresent() || !belongsToClient(match.get(), authenticatedClientId)) {
        return TokenIntrospectionResponse.inactive();
    }
}

private boolean belongsToClient(Authorization auth, String authenticatedClientId) {
    return StringUtils.isBlank(authenticatedClientId)
            || authenticatedClientId.equals(auth.registeredClientId());
}
```

调用方身份来自端点的客户端认证结果（`.../web/server/mvc/OAuth2TokenIntrospectionEndpointController.java:67`）：

```java
RegisteredClient client = endpointSupport.authenticateClient(request);
TokenIntrospectionResponse result = introspectionHandler.introspect(token, tokenTypeHint,
        client.clientId());
```

即：**内省的授权判定是「认证客户端必须是 token 的 client」**。第三方 token 的 client 是第三方，而 IAM 的自省身份是 IAM 自己的客户端（`spark.iam.introspection-client-id`）→ 一律 `active=false`。

### 1.3 不能靠其他办法绕过

| 备选 | 否掉的原因 |
| --- | --- |
| 第三方本地验签 | 默认接入契约不需要它；第三方身份使用 Apollo 字段投影，token 状态使用受信 introspection。2026-10-15 起，这不是通过按调用方隐藏同一 issuer 的 JWKS/Discovery 实现，标准 JWT/OIDC profile 的协议面由 issuer capability 决定，见 [协议面能力与 Token 受众绑定设计计划](034-protocol-plane-token-binding-plan-20261015.md) |
| IAM 采信调用方自证 | 违反准入与凭据解耦原则，等于把校验权交给被校验方 |
| IAM 对该接入形态改用无 introspection 的本地验签 | 反映不了吊销、轮换与禁用，且要自建吊销感知；RFC 7662 本就是为「服务端判定」设计。若未来启用标准 JWT profile，本地验签只能作为资源面优化，敏感操作仍 introspect |

## 2. 范围

### 范围内

- 内省授权策略的**显式化与范围化**（框架端口 + 宿主策略实现）；
- IAM 自省身份独立化（新登记客户端，与 BFF 客户端解耦）；
- 审计、限流、开关；
- 跨仓库验收与负向矩阵。

### 范围外

- PAR 端点、`request_uri`、Discovery 元数据（属于 ②）；
- 客户端 SDK 形态与共享客户端认证组件（属于 ①）；
- 对外 `/api/oauth/introspect` 的第三方语义（第三方自省自己的 token，契约与行为不变）；
- 第三方 userinfo 的身份来源切换与字段聚合（属 [userinfo 计划](../../../../work-apollo/apollo-iam-server/docs/implementation-plans/third-party-userinfo-profile-plan-20261014.md) §5.1；本计划只保证内省结果提供可信 `sub`）；
- 准入签名与 `spark-signature` carrier；
- 生产发布与目标环境验收。

## 3. 合规基线（不可越线）

| 要求 | 出处 | 本计划的落法 |
| --- | --- | --- |
| 内省端点必须被保护，必须要求「某种授权」以防 token 扫描 | RFC 7662 §2.1 | 沿用现有客户端认证，新增范围策略；范围最小化 + 限流 + 审计 |
| 凭据的管理与校验方式不在规范范围内 | RFC 7662 §2.1 | 为受信调用方新增授权形态属于实现自由度，不是绕过标准 |
| 「调用方无权自省该 token」→ HTTP 200 + `active:false` | RFC 7662 §2.2 | **范围外一律 200 + `active:false`**，与「未知 / 过期 / 已撤销」不可区分 |
| 不得泄露 token 存在性 | RFC 7662 §2.2 / §4 | 禁止用 4xx 表达「无权自省」 |
| 响应不含 token 原文、禁止缓存 | RFC 7662 §2.2 | 沿用现有 contract（`Cache-Control: no-store`） |
| 客户端认证方式 | RFC 6749 §2.3、RFC 8705 | 第一版固定 `client_secret_post`；mTLS / `private_key_jwt` 作为后续升级 |
| 授权输入只能是调用方身份与登记数据 | — | **不得**以请求参数（如自报 `client_id`）作为授权依据 |

## 4. 方案

采用「框架出显式策略端口 + 宿主提供策略实现 + IAM 只改配置」：默认行为不变，逐点放开。

### 4.1 框架 `spark-iam`（唯一共享核心 `iam-authorization-server`，Boot2 / Boot3 两条发行线共用）

1. 新增端口，只回答一个问题——「调用方能不能自省这个 token」：

```java
public interface TokenIntrospectionScopePolicy {
    boolean allows(String callerClientId, String tokenClientId);
}
```

2. 默认实现 `SameClientIntrospectionScopePolicy` = 现有相等语义；`callerClientId` 为空时保留既有放行行为（框架内部路径，端点不会触发）。
3. `TokenIntrospectionHandler` 增加接收策略的构造重载（不传则用默认实现），`belongsToClient` 改为委托策略。
4. `IamAuthorizationServerAutoConfiguration#tokenIntrospectionHandler` 注入 `ObjectProvider<TokenIntrospectionScopePolicy>` 并传入；**保留 `@ConditionalOnMissingBean`**，宿主仍可整体覆盖。
5. **不变量（本计划的硬护栏）**：默认行为零变化——既有共享 golden `introspection-foreign-client-inactive`（`OAuth2ProtocolMvcGoldenTest`，Boot2 / Boot3 各一份）与 `TokenIntrospectionHandlerTest` 必须原样通过。任何人误改默认策略，golden 立即变红。

**不采用**「宿主覆盖 bean 后调用不传 clientId 的重载」这类写法：该分支当前没有生产调用方，属于隐式放行路径，不应作为跨客户端自省的支点，且框架一旦收紧会静默失效。

### 4.2 宿主 `spark-iam-server`

1. 策略范围来自**登记数据**，两级：
   - 默认：**同租户**（caller 的 `tenant_id` == token client 的 `tenant_id`）。宿主多处已在使用 `client.attributes().get("tenant_id")`，不需要新增 DDL；
   - 可选收紧：登记里为 caller 配「允许自省的 client 集合」，配了就只认该集合。
2. 仅对**受信调用方白名单**生效；不在白名单的调用方维持默认「同 client」，即默认最严、逐点放开。
3. 审计：命中跨客户端自省时写 `sys_iam_audit_record`（caller client、目标 client、`active`、时间与 correlation id；**绝不记录 token 原文**）。
4. 限流：对跨客户端自省单独限流，防止成为 token 扫描入口（RFC 7662 §4）。
5. 开关（Nacos `spark-iam-server.yaml`）：

```yaml
iam:
  introspection:
    scope:
      enabled: false            # 默认关闭 = 现状
      trusted-callers: [apollo-iam-server]
      client-allow-list: []     # 非空时只认该集合（更紧）
```

### 4.3 `apollo-iam-server`（只改配置，代码零改动）

1. 自省身份独立化：在 `spark-iam-server` 新登记一个 IAM 自省专用客户端，并加入宿主白名单；不再复用管理端 BFF 客户端。
2. 配置变化（dev 契约）：

```yaml
spark:
  iam:
    introspection-client-id: <IAM 自省专用 client>
    introspection-client-secret: <专用凭据>
apollo:
  iam-server:
    bff:
      client-id: AP20261014103          # 管理端 BFF 登录，保持独立
      client-secret: <BFF 凭据>
```

3. 代码不动：`SparkIamIntrospectionClient` 的调用形状（`POST /oauth/introspect` + `client_secret_post`）与三处消费点（`BffApplicationServiceImpl:51`、`BffOidcApplicationServiceImpl:159`、`ThirdPartyUserInfoApplicationServiceImpl:68`）保持。
4. 文档同步：`../configuration/nacos-configuration.md` §4 现有「两个键必须同值」改为「必须独立登记」。

## 5. 责任划分

| 交付物 | `spark-iam` | `spark-iam-server` | `apollo-iam-server` |
| --- | --- | --- | --- |
| 策略端口与默认实现 | ✅ | — | — |
| 自动配置注入 | ✅ | — | — |
| 宿主策略实现（租户 / allow-list） | — | ✅ | — |
| 审计与限流 | — | ✅ | — |
| 内省专用客户端登记 | — | ✅ | 提出需求 |
| 配置切换与文档 | — | — | ✅ |
| 端到端联调与负向矩阵 | 参与 | 参与 | ✅ 主责 |

外部两个仓库本轮**只出改造清单、不动代码**；清单见 §7 的 T1 / T2 / T3。

## 6. 配置与登记

| 项 | 位置 | 说明 |
| --- | --- | --- |
| 宿主范围策略开关 | `spark-iam-server.yaml` | 关闭即回到现状，可单点回滚 |
| 受信调用方白名单 | 宿主配置 | 只有名单内调用方可获得范围化内省 |
| 可选 client allow-list | 宿主配置或登记数据 | 非空时覆盖同租户默认，范围更紧 |
| IAM 自省凭据 | `apollo-iam-server-runtime.yaml` | 独立于 BFF 凭据；不写入仓库 |
| PAR 强制开关（AS 级） | `spark-iam-server` discovery `require_pushed_authorization_requests` | 全局是否只接受 PAR；缺省 `false`，两个 BFF 改造完成后再评估打开 |
| PAR 强制开关（客户端级） | `sys_application_client_policy.require_pushed_authorization_requests` | **方案 A**：新增列，缺行 = `false`；三方 `true`，第一方 BFF 过渡期 `false` |
| 第一方 BFF 的 PAR 改造 | `spark-iam-server` 的 `user-web-bff` + `apollo-iam-server` 的 `/bff/**` | **两个 BFF 都要支持 PAR**，"裸 authorize 仅限第一方"不是终态 |

### 6.1 内省专用客户端登记清单

在 `spark-iam-server` 登记一个**独立的服务端应用**（不要与 BFF 客户端 `AP20261014103` 复用），登记值依据宿主现有校验规则确定：

| 字段 | 建议值 | 依据 |
| --- | --- | --- |
| 租户 | 与待自省 token 同租户（dev：`zj-platform`） | `PolicyEnforcingClientAuthenticationProvider` 要求 `RegisteredClient.attributes.tenant_id` 非空，否则 `invalid_client`；且请求绑定上下文的租户必须与之一致 |
| 应用类型 | `server` | `AppTypeEnum` 仅 `server` 可签发/管理客户端密钥（`ApplicationClientSecretServiceImpl` 断言），`pc` / `app` / `wap` 属公开客户端无密钥 |
| protocol | `oidc`（或 `oauth`） | 与现有登记惯例一致 |
| `grant_types` | 至少一个，建议 `client_credentials` | `ApolloClientSpecification.structuralFailure` 要求非空且全部属于 `APPROVED_SERVER_GRANTS`；`client_credentials` 是其中最小的机器凭证。不要给 `authorization_code` / `refresh_token` / `extension_*` |
| `redirect_uri` / `logout_redirect_uri` | 留空 | 只有含 `authorization_code` 的客户端才校验并强制必填 |
| `response_types` | 留空 | 非授权码流程 |
| `scopes` | 最小或留空 | 自省不消费 scope |
| `enable_pkce` | 关闭 | 无授权码流程 |
| `token_endpoint_auth_method` | `client_secret_post` | `ApolloClientSpecification.AUTHENTICATION_METHODS` 仅允许 `client_secret_post` / `private_key_jwt`，且 `clientAuthenticationMethod()` 默认回落 `client_secret_post`，与 IAM 侧实现一致 |
| `subject_type` | 留空 | 填 `pairwise` 会强制要求 `sector_identifier_uri` |
| 客户端密钥 | 必须签发 | `serverClientFailure` 要求已配置凭据；使用**客户端密钥**（`sys_application_client_secret`），不是应用 `app_secret` |

本计划新增、现有登记模型没有的部分（T2 / T4 交付）：受信调用方白名单、可自省范围、审计与限流。

**配置错误的症状（排查要点）**

| 症状 | 原因 |
| --- | --- |
| `invalid_client`（`Client authentication failed`） | 客户端 `tenant_id` 属性缺失、上下文租户与客户端租户不一致、凭据错误 |
| 异常 / 500 而非 `invalid_client` | 违反 `ApolloClientSpecification`（空 grant、未配凭据、非法认证方式、pairwise 无 `sector_identifier_uri`）会抛 `RegisteredClientRejectedException`，该异常不被认证 Provider 捕获；查宿主日志 `SparkIAM rejected registered client [<clientId>]: <reason>` |
| `Client authentication temporarily unavailable` | 连续认证失败触发 `ClientAuthenticationSecurityGuard` 的失败计数/临时锁定，不要用错误密钥反复重试 |
| 第三方 token 仍 `active=false` | 范围策略尚未落地（现状即如此），不是配置错误 |

**命名与卫生**：`app_id` 用固定语义名（如 `apollo-iam-server-introspect`），`app_name` 写明用途便于审计；该客户端**不得**加入任何第三方 `appId` 的准入绑定，避免其签发的 token 通过 IAM 端点。

## 7. 工作分解

| 阶段 | 归属 | 任务 | 交付物 | 验收 |
| --- | --- | --- | --- | --- |
| T0 | 三方共同 | 策略语义与范围模型评审（含 ADR 草案） | 端口定义、范围模型 | 三方评审通过 |
| T1 | `spark-iam` | 策略端口 + 默认实现 + 自动配置注入（建议挂在 `spark-iam` 计划 F2 之后） | 端口、默认实现、单测 | 共享 golden 与 `TokenIntrospectionHandlerTest` 原样通过；Boot2 / Boot3 双线绿 |
| T2 | `spark-iam-server` | 宿主策略实现 + 白名单 + 开关 | 策略 Bean、配置键 | 单测：同租户放行 / 跨租户拒绝 / 白名单外走默认 |
| T3 | `spark-iam-server` | 审计与限流 | 审计记录、限流配置 | 审计可查且不含 token 原文；限流生效 |
| T4 | `spark-iam-server` + IAM | 内省专用客户端登记 | 登记数据、凭据 | 客户端认证通过、范围生效 |
| T5 | `apollo-iam-server` | 配置切换与文档 | `spark.iam.introspection-client-*`、配置契约文档 | `mvn -o clean install` 通过、配置契约测试通过 |
| T6 | 三方 | dev 联调 + 负向矩阵 | 证据记录 | §8 全绿 |
| T7 | `spark-iam-server` | PAR 强制开关落登记（方案 A） | `sys_application_client_policy` 新列 + 管理面 CRUD + 快照字段；框架 `RegisteredClient` 有类型字段 | 缺行回落 `false`；按 client 分级生效 |
| T8 | `spark-iam-server` + `apollo-iam-server` | **两个第一方 BFF 走 PAR** | `user-web-bff` 与 `/bff/**` 改为"先 PAR 再跳转" | 两个 BFF 登录链路 E2E 通过；关闭裸 authorize 不回归 |

**T8 前置条件（已定事项，避免遗漏）**

- 采用 **B1：两个 BFF 都复用框架客户端**（`OAuth2ParClient` + `OAuth2ClientRegistration`），不再自己拼授权 URL；
  见 `spark-iam` 客户端能力计划 D-07 / §4.1；
- **`user-web-bff` 必须先接入客户端凭据**（现状 `iam-bff-parent` 内无 `clientSecret`，而 PAR 必然要求客户端认证）；
  我们 `apollo-iam-server` 的 BFF 已有 `clientSecret`，只需把"拼 URL"换成"先 PAR"；
- 注册模型扩展只落在 `OAuth2ClientRegistration`（`parEndpoint` + `requirePar`）与 OIDC discovery 两字段；
  `BffClientRegistration` 不新增 PAR 字段。

## 8. 验收

### 8.1 正向

- 第三方完整接入后，`PAR → authorize → token → POST /api/oauth/userinfo` 全链路打通；
- 第一方 BFF 会话链路（`/bff/me`、`/bff/callback`）不回归；
- IAM 自省凭据独立后，BFF 登录链路仍使用原 BFF 客户端。

### 8.2 负向矩阵

| 场景 | 期望 |
| --- | --- |
| token 的 client 不在 caller 允许范围 | `200 + active:false`，与未知 token 不可区分 |
| 跨租户 token | `200 + active:false` |
| token 过期 / 已撤销 / 已轮换 | `200 + active:false` |
| 未知 token | `200 + active:false` |
| 调用方未在白名单 | 走默认「同 client」语义，跨客户端一律 inactive |
| 调用方客户端认证失败 | `401 + WWW-Authenticate`（不得返回 `active:false`） |
| 未授权 appId / 绑定不符（IAM 侧） | `iam_admission_endpoint_denied` / `iam_admission_binding_denied` |

### 8.3 合规回归断言（必须显式断言，不可只靠人工）

- 范围外 / 未知 / 过期 / 撤销一律 `200 + active:false`；
- 认证失败为 401，不泄漏存在性；
- 响应体不含 token 原文，且 `Cache-Control: no-store`；
- 授权输入只来自调用方身份与登记数据，不采信请求参数；
- 审计与限流生效。

### 8.4 待核对项（与宿主确认，纳入 T2 / T6）

IAM 侧 `SparkIamIntrospectionClient` 依赖内省响应的 `client_id` / `tenant_id` / `scope` / `aud`。框架 `TokenIntrospectionResponse` 自带 `client_id` / `scope` / `sub` / `iss` / `exp` / `iat` / `username` / `token_type`，而 `tenant_id` / `aud` 只能通过 `additionalFields` 扩展位返回，且 `IntrospectionEndpointRenderer` 要求扩展名**先在响应策略里注册**，否则直接抛 `unknown introspection extension`。

需确认：`tenant_id` / `aud` 是否已在真实内省响应中返回并注册。若未返回，IAM 侧 `checkTokenBinding` 会取到空值并 fail-closed 拒绝，第三方 userinfo 依旧不可用。

同时确认 **`sub`**：第三方 userinfo 的身份来源一旦切换为 IAM 自行聚合（见 [userinfo 计划 §5.1](../../../../work-apollo/apollo-iam-server/docs/implementation-plans/third-party-userinfo-profile-plan-20261014.md)），管理面查询必须只以 token 的 `sub` 作为可信主体键，因此内省结果要携带 `sub`。框架响应已包含 `sub`，但 IAM 侧 `TokenIntrospection` 当前只解析 `client_id` / `tenant_id` / `scope` / `aud`，需一并扩展（IAM 侧改动，不涉及下游）。

## 9. 灰度与回滚

- 框架改动默认行为不变 → 对现有所有调用方零影响；
- 宿主开关关闭 = 现状；移除白名单条目 = 单点回滚；
- 回滚方向始终「更严」，不存在回滚后变宽松的路径（全程 fail-closed）。

## 10. 风险与未决

| 编号 | 风险 | 处理 |
| --- | --- | --- |
| R-01 | 框架默认策略被误改 | 共享 golden `introspection-foreign-client-inactive` 作护栏 |
| R-02 | 范围过宽，等同开放 token 扫描 | 白名单 + 同租户默认 + 可选 allow-list + 限流 + 审计，四层收敛 |
| R-03 | 认证方式升级（mTLS / `private_key_jwt`）后 IAM 侧校验与表单构造需适配 | 第一版固定 `client_secret_post`；升级另开计划（`secret` 可能为空，需放开 `SparkIamIntrospectionClient.requireClientCredentials()` 与 BFF 启动校验） |
| R-04 | 内省响应缺 `tenant_id` / `aud` | 见 §8.4，作为 T2 / T6 阻塞项 |
| R-05 | 用 4xx 表达「无权自省」 | 违反 RFC 7662 §2.2，纳入 §8.3 自动化断言 |
| R-06 | 第一方 BFF 走 PAR 后，`request_uri` 的调用路径 | **已定 B1**：BFF 复用框架客户端（`OAuth2ParClient` + `OAuth2ClientRegistration`）；调用落点复用**现有** `SparkIamOAuthPort` / `SparkIamHttpClient`（与 BFF 兑换 token 同形），直连下游 PAR 端点——**不走自己的 `/oauth/par` HTTP 入口**，因此不需要给 BFF 登记 appId 与准入签名凭据 |
| R-07 | 交互恢复与 PAR 共存 | 框架 `AuthorizationInteractionRecoveryService` 的 `recovery_token` 已按 PAR `request_uri` 的一次性引用形态设计（ADR-0004 D2.b）；强制 PAR 后同一个 `/authorize` 上会同时出现 `request_uri` 与 `recovery_token`，**共存语义必须先定**，否则恢复路径失效。建议决议见 [SparkIAM 双仓库总体实施方案](036-spark-iam-overall-implementation-plan-20261015.md) §10.1 |
| R-08 | 打开 AS 级开关的时机 | 只有两个第一方 BFF 都完成 PAR 改造后才可评估；此前只按客户端分级，豁免必须显式登记 |
| — | 范围模型先落「同租户」还是先落「显式 client 集合」 | 建议先落同租户（数据现成），allow-list 作为可配收紧项 |

## 11. 关联

- [`apollo-iam-server` 实施计划 §8](../../../../work-apollo/apollo-iam-server/docs/implementation-plans/apollo-iam-server-implementation-plan-20261013.md)
- [独立实施计划 §8.1 阻塞登记](../../../../work-apollo/apollo-iam-server/docs/implementation-plans/standalone-implementation-plan-20261014.md)
- [第三方 userinfo 字段投影计划](../../../../work-apollo/apollo-iam-server/docs/implementation-plans/third-party-userinfo-profile-plan-20261014.md)
- [`spark-iam-server` PAR 与准入宿主计划](032-iam-admission-par-host-plan-20261013.md)
- [`spark-iam` PAR 与客户端协议能力计划](../../../spark-iam/docs/implementation-plans/011-par-and-client-protocol-capability-plan-20261013.md)
- [Nacos 配置契约](../../../../work-apollo/apollo-iam-server/docs/configuration/nacos-configuration.md)
- [ADR 索引](../../../../work-apollo/apollo-iam-server/docs/adr/README.md)
