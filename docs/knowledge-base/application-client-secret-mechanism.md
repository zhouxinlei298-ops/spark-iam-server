# 应用客户端密钥（Client Secret）机制

> 适用范围：服务端应用（`AppTypeEnum.SERVER`）的客户端密钥签发、轮换、吊销、到期整理与 OAuth 认证。
> 流程与状态机图见 [密钥轮换与认证](../diagrams/process/application-management/client-secret-rotation/client-secret-rotation-and-authentication.svg) 与 [密钥状态机](../diagrams/process/application-management/client-secret-rotation/client-secret-state-machine.svg)。
> 相关架构决策：[ADR-0018](oauth-server-ddd/adr/0018-application-client-secret-plaintext-mirror.md)。

## 1. 结论

- **两处存储，一个权威**：认证只认 `sys_application_client_secret` 的哈希行；`sys_application.app_secret` 是 ACTIVE 密钥的明文镜像，只服务详情页展示与下载，读时按哈希门控（ADR-0018）。
- **算法**：明文 = `SecureRandom` 32 字节 → Base64URL 无填充（43 字符）；摘要 = SHA-256 小写 hex 加 `{sha256}` 前缀；比对用常量时间比较。
- **状态机**：`ACTIVE → RETIRING（宽限 24h）→ REVOKED`；吊销 ACTIVE 时回滚恢复上一把宽限期内的密钥。
- **认证链路**：有效哈希行 → `RegisteredClient.clientSecretHashes` → Spring Authorization Server `DefaultClientSecretVerifier` 逐条比对。

## 2. 存储与职责

| 存储 | 关键列 | 角色 |
| --- | --- | --- |
| `sys_application_client_secret` | `secret_hash`（`{sha256}<hex>`）、`secret_hint`（明文尾 4 位）、`status`、`issued_at`、`expires_at` | 凭证权威；每应用可有多行（ACTIVE / RETIRING / REVOKED） |
| `sys_application.app_secret` | 当前 ACTIVE 密钥明文 | 展示/下载镜像；读时重算哈希并比对有效行，不一致即拒绝 |

## 3. 算法

### 3.1 明文生成

```java
// ApplicationClientSecretServiceImpl#randomSecret
byte[] bytes = new byte[32];            // 256 bit
RANDOM.nextBytes(bytes);                // SecureRandom
Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);  // 43 字符
```

字符集为 Base64URL（`A-Z a-z 0-9 - _`），无填充，可直接出现在 URL、文件名与 TOML/YAML 值中。

### 3.2 摘要与格式

- 格式：`{sha256}` + `SHA-256(明文 UTF-8)` 的小写十六进制，共 71 字符。
- 唯一定义在 `ClientSecretHashes#sha256`，签发、策略播种、镜像门控共用同一实现，避免多份拼接漂移。
- **不加盐、确定性**：展示门控与镜像一致性需要"同一明文可重复算出同一哈希做等值比对"；BCrypt 的随机盐无法等值比较，因此这里使用固定格式的 SHA-256。
- 比对用 `MessageDigest.isEqual`（常量时间），任一侧为空即不匹配。

### 3.3 认证侧消费

`DatabaseRegisteredClientSnapshotQueryAdapter#verifiers` 以
`status IN ('ACTIVE','RETIRING') AND (expires_at IS NULL OR expires_at > now)`
取可用哈希行（并校验租户一致、哈希非空），填入 `RegisteredClient.clientSecretHashes`；
公共应用不使用密钥（空集合 + `none` 认证 + 强制 PKCE `S256`）。

## 4. 状态机

| 迁移 | 触发 | 语义 |
| --- | --- | --- |
| ACTIVE → RETIRING | 轮换 | `expires_at = max(原到期, now+24h)`；原值为 NULL 时必填宽限截止 |
| RETIRING → REVOKED | 到期整理 / 吊销 | 认证侧本就按到期过滤，整理只闭合状态 |
| ACTIVE → REVOKED | 吊销 | 若存在宽限期内的 RETIRING，立即回滚为 ACTIVE（否则应用无可用密钥） |

要点：

- 宽限期常量 `RETIRED_GRACE_PERIOD_HOURS = 24`；宽限期内**新旧两把均可认证**，形成客户端替换窗口。
- 到期整理是**惰性**的：管理面列表/下载读路径顺带执行 `UPDATE ... SET status='REVOKED' WHERE app_id=? AND status='RETIRING' AND expires_at <= now`；`expires_at` 为空的行不处理。
- 所有迁移都是**条件更新**（状态 + 到期双条件），并发吊销、整理与回滚互不覆盖。

## 5. 流程

### 5.1 首次生成（`POST /admin/application/application-client-secret/generate`）

1. `requireMutableSecretApplication`：服务端应用、同租户、**master 双重判定**（入参 + 库中规范标识各判一次，防大小写/空白别名绕过），全部先于任何写入。
2. 校验该应用不存在任何密钥行（有则要求使用轮换）。
3. `issue()`：生成明文 → SHA-256 入库为 ACTIVE → 返回明文一次。
4. 镜像写入 `app_secret`。

### 5.2 轮换（`POST /admin/application/application-client-secret/rotate`）

1. 同 5.1 的鉴权与 master fail-closed。
2. `UPDATE ... SET status='RETIRING', expires_at = CASE WHEN expires_at IS NULL THEN :deadline WHEN expires_at > :deadline THEN expires_at ELSE :deadline END WHERE app_id=? AND status='ACTIVE'`（`CASE WHEN` 为四库通用写法）。
3. 签发新密钥为 ACTIVE（可带 `expires_at`）。
4. 镜像 `app_secret` 更新为新明文；返回新明文一次。

### 5.3 客户端认证（`POST /oauth/token` 等）

1. 客户端提交 `client_secret`。
2. 按 `app_id` 组装 `RegisteredClient`，`clientSecretHashes` 只含有效行。
3. `DefaultClientSecretVerifier` 对每条哈希执行 `matches(明文, 哈希)`；命中即通过，否则 `invalid_client`（统一错误，不区分状态以避泄露）。

### 5.4 吊销与回滚（`POST .../{id}/revoke`）

1. 读出归属后、任何写入之前判定 master 保护。
2. 置 REVOKED（条件更新）。
3. 若吊销的是 ACTIVE（轮换产物）且存在宽限期内 RETIRING：恢复签发时间最新的一行（`restoreRetiring`，条件含状态与到期），镜像清空（回滚后明文不可再得）。
4. 被吊销行若正是镜像所指：清空镜像。

### 5.5 下载（`GET /admin/application/application/downloadSecret`）

读出镜像明文 → 重算 SHA-256 → 命中「ACTIVE 且未到期」集合才下发 `appId=...\nclientSecret=...`；
否则拒绝并提示「当前没有可下载的有效密钥明文，请轮换密钥后重新下载」。

## 6. 保护与边界

- **master 内置客户端 fail-closed**：generate/rotate/revoke 一律拒绝（`A0415` 信封，`errorMessage` 说明原因）；它是 BFF 登录凭证，明文在部署配置中，库内轮换会让管理端立即无法登录。
- **公共应用**不参与密钥管理（`clientAuthenticationMethod=none` + PKCE `S256`）。
- **明文不落日志**；管理面操作只记录应用标识与操作类型。
- 下载文件名为 `client-secret-<appId>.txt`，`appId` 经白名单字符收敛后才进入响应头。

## 7. 代码位置

| 职责 | 位置 |
| --- | --- |
| 生成/轮换/吊销/列表/下载 | `authorization-server/.../administration/oauth/application/service/ApplicationClientSecretServiceImpl.java` |
| 哈希算法与常量时间比对 | `.../administration/oauth/domain/model/ClientSecretHashes.java` |
| 明文镜像维护与读时门控 | `.../administration/oauth/application/service/ApplicationClientSecretMirrorServiceImpl.java` |
| 退役/整理/回滚 SQL | `.../administration/oauth/infrastructure/mapper/ApplicationClientSecretMapper.java` |
| 协议侧哈希消费 | `.../administration/oauth/infrastructure/adapter/DatabaseRegisteredClientSnapshotQueryAdapter.java` |
| 端点 | `.../administration/oauth/interfaces/ApplicationClientSecretController.java`（列表/生成/轮换/吊销）、`ApplicationController#downloadSecret` |
