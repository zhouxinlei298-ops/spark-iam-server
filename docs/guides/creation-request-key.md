# 创建请求键与派生标识

## 契约

`POST /admin/application/save` 和 `POST /admin/tenant/bootstrap` 使用 `Idempotency-Key` 请求键表达“同一次创建请求”。应用留空 `appId` 时该 Header 必填；租户聚合初始化始终必填。

- 请求键为 8–128 位可见字符，字母或数字开头；推荐使用浏览器 `crypto.randomUUID()`。
- 同一次业务请求的网络重试必须复用同一个请求键。
- 用户明确要创建第二个资源时必须换新请求键。
- 请求键只进入派生输入，不落业务表；响应成功时通过 `X-Created-App-Id` / `X-Created-Tenant-Id` 返回资源标识。

## 派生

`RequestKeyDeriver` 是通用组件，只负责规范化请求键和按 `operation/scope/branch` 派生稳定摘要；不包含租户、应用等业务常量。

| 资源 | operation | scope | branch | 结果 |
|---|---|---|---|---|
| 应用 | `application:create` | 当前可信租户 | 无 | `AP + 64bit unsigned decimal` |
| 租户 | `tenant:bootstrap` | 无 | 无 | `t- + 128bit lowercase hex` |
| 租户初始化应用 | `application:create` | 派生租户 ID | `pc` / `wap` | `AP + 64bit unsigned decimal` |

组件不使用部署级密钥。业务边界负责校验格式、保留命名空间和数据库唯一约束。

## 冲突与边界

派生标识冲突返回 HTTP 409、错误码 `CREATION_REQUEST_ALREADY_SUBMITTED`，响应体和 Header 都包含已存在资源标识。该语义表示“可能已提交”，不是静默返回首次成功结果。

`tenant_info.tenant_id` 使用全局单列唯一索引兜底并发；显式租户 ID 统一 lowercase，且禁止占用自动派生命名空间。租户初始化的 MFA evidence 参数包含请求键，确保确认证据绑定同一创建请求。
