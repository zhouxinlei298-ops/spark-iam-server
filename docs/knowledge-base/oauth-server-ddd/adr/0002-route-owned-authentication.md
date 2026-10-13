# ADR-0002：认证机制由路由所有权决定

## Status

Proposed

## Context

当前管理拦截器会根据请求是否存在 BFF/SSO Cookie，在 Cookie Token 与 Bearer Token 之间动态选择。
浏览器会自动携带 Cookie，导致调用方无法可靠选择认证方式，也可能让显式 Bearer 被 Cookie 抢占。

## Decision

- `/admin/**` 只使用 Bearer Authentication。
- `/bff/admin/**` 只使用 BFF Cookie、Session 和 CSRF。
- `/oauth/**` 只执行 OAuth/OIDC 协议或授权交互认证。
- 不允许任何组件使用“有 Cookie 则 BFF，否则 Bearer”的选择逻辑。

## Consequences

### Positive

- 每个路由的攻击面和认证语义可以独立审计。
- 外部客户端永远不会因为同域 Cookie 触发 BFF。
- BFF 可在不修改 Administration 认证逻辑的情况下独立部署。

### Negative

- `apollo-user-web` 必须迁移到 `/bff/admin/**`。
- 需要独立实现 Bearer Interceptor 和 BFF Filter。

## Alternatives Considered

- Cookie 优先、Bearer 回退：认证结果依赖浏览器状态，拒绝采用。
- Bearer 优先、Cookie 回退：仍然允许同一路由两种认证，边界不清晰。

## References

- [认证与 BFF 边界](../02-authentication-and-bff-boundaries.md)
