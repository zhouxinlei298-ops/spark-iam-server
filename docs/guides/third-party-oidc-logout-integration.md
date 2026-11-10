# 三方应用接入标准 OIDC 退出（RP-Initiated Logout）

> 适用：接入 SparkIAM 的三方应用（RP）实现「退出登录」。
> 规范依据：[OpenID Connect RP-Initiated Logout 1.0 §2](https://openid.net/specs/openid-connect-rpinitiated-1_0.html)、[RFC 7009](https://www.rfc-editor.org/rfc/rfc7009)。
> 权威设计：[054 标准 OIDC 退出收敛方案](../implementation-plans/054-standard-oidc-logout-plan-20261110.md)。

## 1. 端点与参数

`end_session_endpoint` 由 Discovery 暴露（`/.well-known/openid-configuration`），部署值形如
`https://<issuer>/oauth/logout`。

请求（GET 顶层导航）：

| 参数 | 必填 | 说明 |
| --- | --- | --- |
| `client_id` | 是 | 已登记 client id；与 `id_token_hint` 的 `aud`/`azp` 交叉校验 |
| `id_token_hint` | `CONFIRMATION_NOT_REQUIRED` 时必填 | 登录时获得的 ID Token；可过期，但必须签名有效且与当前 SSO 会话一致 |
| `post_logout_redirect_uri` | 需要回跳时必填 | **必须与登记值逐字符一致**，不做前缀/通配/参数忽略匹配 |
| `state` | 建议必填 | RP 生成的高熵值，Provider 原样回传；RP 负责在回调侧校验 |

响应：

- 成功：`302` 到 `post_logout_redirect_uri`（附加原样 `state`），`Cache-Control: no-store`、`Referrer-Policy: no-referrer`；
- 失败：OIDC 标准 JSON 错误（`invalid_request` / `invalid_client` / `server_error`），不跳转未登记地址；
- 未携带 `post_logout_redirect_uri` 时跳 Provider 默认地址（通常为 `/`）。

## 2. 登记要求

1. 在管理端登记该 client 的 **退出回调地址**（`sys_application_client.logout_redirect_uri`），
   支持多值时按换行/空格分隔；Provider 只做精确匹配。
2. 生产必须是 HTTPS；HTTP 只允许 localhost/127.0.0.1 或与 issuer 同源的内部地址。
3. 回调地址不得含 fragment。
4. 修改登记值后立即生效（Provider 每次请求读库，无缓存）。

## 3. 确认策略（由 Provider 配置，不由请求控制）

| 策略 | 行为 | 适用 |
| --- | --- | --- |
| `CONFIRMATION_REQUIRED` | 浏览器进入 Provider 确认页；用户确认后撤销当前 SSO 会话并回跳 | 需要显式确认的客户端 |
| `CONFIRMATION_NOT_REQUIRED` | 不进入确认页；**必须**提供合法 `id_token_hint`，且 `sub`/`sid` 与当前浏览器 SSO 会话一致，才撤销该会话 | 普通三方应用、第一方管理端 |

策略由 `sys_application_client_policy.logout_confirmation_policy` 配置，新建应用默认
`CONFIRMATION_NOT_REQUIRED`。请求参数、`logout_intent` 之类的自定义参数都**不能**改变策略
（自定义参数已删除，传入无任何效果）。

## 4. `id_token_hint` 要求（免确认时必须）

Provider 校验顺序：

1. 签名（JWKS）与 `iss` 必须匹配部署 issuer；
2. `aud` 必须包含 `client_id`；存在 `azp` 时必须等于 `client_id`；
3. **多值 `aud` 且无 `azp` 一律拒绝**；
4. `sub` 必须等于当前浏览器 SSO 会话主体；
5. `sid` 必须存在且等于当前 SSO 会话标识；
6. 允许已过期（logout hint 放宽 `exp`），但不得放宽以上任一绑定。

失败处理：`CONFIRMATION_NOT_REQUIRED` → `invalid_request`（**不会**退回确认页）；
`CONFIRMATION_REQUIRED` → 未提供 hint 时进入确认页，提供了但无效时 `invalid_request`。

实现建议：ID Token 保存在 RP 服务端会话（不要在浏览器 localStorage/sessionStorage 保存，
不要写日志、不要返回给前端脚本）；退出时用服务端副本拼退出地址。若本地会话已无 ID Token，
只能做本地退出，不得宣称已完成全局退出。

## 5. `state` 校验责任

- Provider 只原样回传，不解释、不改写、不校验业务含义；
- **RP 必须**：生成高熵 `state` → 存服务端（绑定当前浏览器/事务）→ 回调时原子消费并比对；
  缺失、过期、重放或浏览器不匹配一律拒绝，且不得跳转到用户可控地址；
- 回调端点应匿名可访问（此时 RP 本地会话可能已删除），但只允许固定的安全落地页。

## 6. 退出范围（重要）

一次退出只保证：

1. RP 本地会话/令牌撤销；
2. 当前浏览器在 Provider 的 SSO 会话（按 `sessionId + generation` 固定撤销）。

**不保证**其他应用、其他设备、其他浏览器的会话同时失效。需要全局登出时属后续能力（见 §7）。

## 7. Front-Channel / Back-Channel Logout 边界（未实现）

- 当前**未实现** OIDC Front-Channel Logout 与 Back-Channel Logout；Provider 不在 Discovery 中声明
  `frontchannel_logout_supported` / `backchannel_logout_supported`。
- 因此 RP 不能依赖 Provider 主动通知其清理会话；如需强一致，RP 应缩短本地会话 TTL 或在每次
  请求校验业务令牌有效期。
- 后续若实现 Back-Channel Logout，需要新增：RP 登记 `backchannel_logout_uri`（可选
  `backchannel_logout_session_required`）、Provider 侧 logout token 签名/传递契约、失败重试与
  幂等要求；该能力须单独立项并更新本指南，届时 `sid` 已是现成关联键。

## 8. 自检清单

- [ ] 已登记精确的 `post_logout_redirect_uri`，且生产为 HTTPS；
- [ ] 退出地址只使用四个标准参数，不附加自定义参数；
- [ ] ID Token 只存服务端；退出时作为 `id_token_hint`；
- [ ] `state` 服务端保存并一次性消费；
- [ ] 回调只落到固定页面，不接受 `return_url` 等用户输入；
- [ ] 免确认 client 已用真实 ID Token 验证；删掉 hint 应得到 `invalid_request`；
- [ ] 页面文案不把「已回到退出页」等同于「所有会话已失效」。
