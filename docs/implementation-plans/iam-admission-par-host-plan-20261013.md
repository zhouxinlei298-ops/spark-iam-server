# IAM 准入与 PAR 宿主实施计划（2026-10-13）

> 状态：待评审。  
> 关联主计划：[`apollo-iam-server` 实施计划](../../../apollo-iam-server/docs/implementation-plans/apollo-iam-server-implementation-plan-20261013.md)

## 1. 目标

在 `spark-iam-server` 内完成 PAR 宿主能力，使 `apollo-iam-server` 可以只做准入与显式转发，而不持有 OAuth 授权请求状态。

## 2. 范围

### 范围内

- RFC 9126 `POST /oauth/par`；
- `request_uri` 生成、存储、TTL、一次性消费、重放控制；
- `/oauth/authorize` 支持 `request_uri`；
- Discovery 元数据：
  - `pushed_authorization_request_endpoint`
  - `require_pushed_authorization_requests`
- 客户端认证要求与错误语义；
- interaction 与 PAR 的衔接；
- 审计与可观测性；
- 向量与契约测试。

### 范围外

- Apollo 准入签名；
- AWS SigV4 验签与任何准入签名头处理；
- `X-Apollo-Authorization` carrier；
- 业务用户管理、注册、企业认证；
- Discovery / JWKS 对第三方开放决策；
- ES256 / 非对称签名。

边界：

- 签名验证在 `apollo-iam-server` 终止；
- `spark-iam-server` 不依赖 `spark-signature`；
- 转发进入 `spark-iam-server` 的请求不得包含 `X-Apollo-Authorization`、`X-Amz-*` 或 AWS4 scheme 等准入材料；
- `spark-iam-server` 只处理 OAuth/OIDC 协议语义，如 `Authorization: Bearer` / `Basic`、form body、interaction 请求。

## 3. 关键决策

| 编号 | 决策 |
| --- | --- |
| D-01 | PAR 属于授权服务器能力，由 `spark-iam-server` 提供 |
| D-02 | `apollo-iam-server` 只显式转发，不持有 `request_uri` |
| D-03 | 外部客户端 PAR-only，不保留旧 authorize 兼容路径 |
| D-04 | `request_uri` 由 `spark-iam-server` 签发与消费 |
| D-05 | 经典 `/oauth/authorize` 可保留给内部第一方 BFF，外部三方强制 PAR |

## 4. 端点与契约

### 4.1 `POST /oauth/par`

请求：

- OAuth 授权参数；
- OAuth 客户端认证；
- `Content-Type: application/x-www-form-urlencoded`。

响应：

```json
{
  "request_uri": "urn:ietf:params:oauth:request_uri:...",
  "expires_in": 60
}
```

错误：

- RFC 6749 原生错误；
- 不套平台 `R`。

### 4.2 `GET /oauth/authorize`

- 支持 `request_uri`；
- 消费后按一次性语义处理；
- 继续支持现有 interaction、Consent、MFA、Recovery。

### 4.3 Discovery

新增：

```json
{
  "pushed_authorization_request_endpoint": "https://issuer/oauth/par",
  "require_pushed_authorization_requests": true
}
```

Discovery / JWKS 是否对第三方暴露由部署契约决定，`apollo-iam-server` 不自行提供。

## 5. 数据与存储

| 数据 | 建议 |
| --- | --- |
| `request_uri` | Redis，短 TTL，一次性消费 |
| 请求对象 | Redis / DB，按安全与审计要求 |
| 并发控制 | `SET NX` 或等价唯一约束 |
| 审计 | 签发、消费、过期、重放 |

约束：

- 存储故障 fail-closed；
- 重放必须可见、可告警；
- TTL、一次性、绑定字段必须可测试。

## 6. 客户端认证

PAR 端点必须要求客户端认证：

- `client_secret_post`；
- `private_key_jwt`；
- mTLS；
- 允许的公开客户端策略按 OAuth 2.1 与项目基线确定。

`client_secret_basic` 是否允许由与 IAM carrier 的部署组合决定；如果同请求要携带 `X-Apollo-Authorization`，`Authorization` 可以继续承载 Basic。

## 7. 工作分解

| 阶段 | 任务 | 交付物 | 验收 |
| --- | --- | --- | --- |
| S0 | PAR ADR 与契约冻结 | ADR、接口、错误码 | 评审通过 |
| S1 | `request_uri` 存储 | Store、TTL、一次性 | 并发与重放测试通过 |
| S2 | `/oauth/par` | Controller、校验、响应 | 正向与负向矩阵通过 |
| S3 | `/oauth/authorize` 消费 | `request_uri` 解析 | 授权码流程通过 |
| S4 | Discovery | 元数据字段 | Discovery 契约测试通过 |
| S5 | interaction 衔接 | 页面落点、Consent、MFA | E2E 通过 |
| S6 | 灰度与审计 | 开关、指标、日志 | 预发验收通过 |

## 8. 验收

- PAR-only 客户端可完成 Authorization Code + PKCE S256；
- `request_uri` 过期、重放、跨 client、跨 tenant 均拒绝；
- 未启用 PAR 的客户端策略明确；
- interaction、Consent、MFA、Recovery 不回归；
- Discovery 与错误契约保持原生；
- 审计可区分签发、消费、过期、拒绝原因。
- 下游断言：`spark-iam-server` 收到的请求不包含任何准入签名头。

## 9. 关联

- [`spark-iam` PAR 与客户端协议能力计划](../../../spark-iam/docs/implementation-plans/par-and-client-protocol-capability-plan-20261013.md)
- [`spark-signature` OAuth carrier 计划](../../../spark-signature/docs/implementation-plans/oauth-admission-signature-carrier-plan-20261013.md)

