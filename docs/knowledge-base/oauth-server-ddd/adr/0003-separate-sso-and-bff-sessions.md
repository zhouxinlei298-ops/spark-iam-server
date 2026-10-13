# ADR-0003：授权服务器 SSO 与 BFF Session 分离

## Status

Proposed

## Context

授权服务器 SSO 表示用户在认证中心的登录状态；BFF Session 表示 `apollo-user-web` 持有服务端 Token
的应用会话。两者的所有者、生命周期、Logout 和攻击面不同。复用 Cookie 或 Session ID 会导致应用
退出破坏全局 SSO，并阻碍 BFF 独立部署。

## Decision

- Authorization Server 使用 `SPARK_IAM_SSO` 和独立 SSO Store。
- Web BFF 使用 `__Host-apollo-bff` 和独立 BFF Store。
- 两者不共享 Session ID、Redis Key、Token、CSRF 或 Logout 处理。
- BFF 通过标准 OIDC HTTP 流程获得 Token，不调用授权服务器内部 Session/Token Service。

## Consequences

### Positive

- 应用 Logout 与全局 Logout 语义清晰。
- BFF 会话泄露不会直接等价为授权中心 SSO Session 泄露。
- 同进程和独立部署采用相同协议边界。

### Negative

- 用户浏览器同时持有两套用途不同的 Cookie。
- 需要独立 Session Store、过期策略和测试矩阵。

## Alternatives Considered

- 复用 `SPARK_IAM_SSO`：边界错误且无法安全保存 BFF Token，拒绝采用。
- BFF 直接读取授权服务器 Store：形成内部耦合并阻断物理拆分，拒绝采用。

## References

- [认证与 BFF 边界](../02-authentication-and-bff-boundaries.md)
