# SparkIAM KT1 Apollo 受管签名密钥生命周期记录

## 状态

Apollo 后端、平台管理前端与定向验证已完成；目标数据库迁移、多节点轮换演练和平台 RBAC 证据仍待环境完成。

生产操作、轮换窗口、多节点刷新、故障处理、孤立文件清理和回退流程见 [KT1 Apollo 受管签名密钥运维 Runbook](spark-iam-productization-kt1-signing-key-runbook-20260815.md)。

## 本轮实现

- 复用 `org.apollo.oauth.iam.protocol` 既有 `IamSignKey` / `sys_iam_sign_key` 映射，修正 `state_version` 和 `updated_at` 的类型，并移除通用 CRUD 管理语义。
- 平台 API 固定为 `/admin/platform/signing-keys`，只支持发布、激活、退役、撤销、列表。发布请求包含单个私有 JWK 但绝不包含文件路径；服务端校验 kid、kty、alg 和私钥有效性后先原子写入受限根目录，再保存元数据。所有响应均不含 JWK、私钥参数、文件路径或摘要。
- 生命周期为 `PUBLISHED -> ACTIVE -> RETIRED -> REVOKED`。激活在同一事务中条件退役旧 `ACTIVE` 再条件激活新 Key；`RETIRED -> ACTIVE` 仅接受 `ROLLBACK_` 原因码；`REVOKED` 不可恢复；`ACTIVE` 必须先激活替换 Key 才能退役/撤销。
- 每一次状态变更写入 `SIGNING_KEY_STATE_CHANGED`。只写 `KEY_ID`、`KEY_ALGORITHM`、前后状态、`REASON_CODE` 及可选 opaque actor/correlation；安全审计启用时 Outbox 失败会回滚事务。
- 默认 `apollo.authorization-server.signing-key.managed.enabled=false`，继续使用受控 `jwk-set-file` Provider。启用后数据库文件 Provider 仅加载 `ACTIVE` 私钥和 `RETIRED` 公钥，并强制 ACTIVE Key 排在 JWKS 首位；拒绝重复 ACTIVE 算法、`classpath:`、相对路径、受限根目录外路径、文件缺失、摘要不匹配与 JWK 元数据不一致。启动失败不会回退 `jwks.json`；主动刷新失败保留最近有效快照，并由 `lastRefreshError()` 暴露错误类型。
- 生命周期状态事务提交后会触发本节点 Provider `refresh()`。刷新失败不回滚已提交状态，也不替换运行时快照；错误从 after-commit 回调向外传播，Provider 通过 `lastRefreshError()` 暴露稳定错误类型。该行为只覆盖本节点，跨节点仍需外部刷新通知或部署编排。
- `apollo-user-web` 已在平台管理下提供「IAM 签名密钥」页面，路由为 `/platform/signing-keys`。页面支持元数据列表、发布、激活与撤销；发布仅一次性读取本地私有 JWK 文件，前端校验 `kid/kty/alg/d` 且不显示、缓存或持久化私钥内容。`ACTIVE` Key 只展示自动退役规则，不提供必然失败的手动退役入口。
- 本地 Spring 装配测试已固定 managed mode 关闭时旧文件 Provider 优先、开启时数据库 Provider 生效、缺少 root 或无 ACTIVE Key 时启动失败且不回退；BFF 测试已固定签名密钥平台路由映射与无会话 401。

## 私钥操作与孤立文件

`publish` 接受 `kid` 和单个私有 JWK，不接受文件路径。服务先原子写入 `${private-key-root}/${kid}.json`，再插入 PUBLISHED 元数据。文件写入成功但数据库或审计 Outbox 写入失败时，文件作为孤立受限文件保留，运行时不会加载它；运维按 `kid` 确认没有元数据记录后手工删除，不能由应用自动删除可能被并发重试使用的文件。

## 仍待完成

- `apollo-user-web` 路由当前限定 `admin` 角色，浏览器请求仍经既有 `/bff/admin/**` 会话与 CSRF 链路。现有后端项目没有明确的平台 RBAC 注解模式，本轮未引入新安全框架；控制器遵循现有 `/admin/platform/**` 边界，生产启用前需由既有管理鉴权链路补充端到端权限证据。
- 未实现跨节点刷新触发与生产 KMS/Vault/HSM；生产按当前决定继续使用受限文件路径。多节点部署必须通过部署编排或后续控制面通知逐节点刷新，不能假设数据库变更自动传播。
- 需在 MySQL/KingbaseES 执行 `0006-iam-binhub-baseline`（包含历史 Section 0012/0013），验证唯一 `active_key_marker` 竞争、事务回滚与轮换重叠窗口；执行和验收要求见运维 Runbook。
