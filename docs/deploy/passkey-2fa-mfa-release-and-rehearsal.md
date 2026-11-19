# Passkey 与附加验证：维护窗口发布、演练与验收门禁

## 文档信息

| 项目 | 内容 |
| --- | --- |
| 文档状态 | 待执行（需目标环境与维护窗口） |
| 关联计划 | [014-passkey-2fa-mfa-implementation-plan.md](../implementation-plans/014-passkey-2fa-mfa-implementation-plan.md) |
| 关联记录 | [现行专题：passkey-2fa-mfa-implementation-plan](../implementation-plans/014-passkey-2fa-mfa-implementation-plan.md) |
| 执行清单 | [passkey-2fa-mfa-rehearsal-checklist.md](passkey-2fa-mfa-rehearsal-checklist.md) |
| 关联 ADR | [ADR-0012](../knowledge-base/oauth-server-ddd/adr/0012-passkey-authenticator-yubico-boundary.md) |
| 适用项目 | `spark-iam`、`apollo-user-center`、`spark-user-web` |

本文档只描述可执行步骤与判定标准。未在目标环境执行前，不得声称迁移、灰度、回滚或真实设备验收已完成。

## 1. 发布前置检查

| 检查项 | 命令 | 通过标准 |
| --- | --- | --- |
| SparkIAM 构建与安装 | `export JAVA_HOME=$(/usr/libexec/java_home -v 1.8); mvn -o install -DskipTests` | 模块全部 SUCCESS；Boot3 线改用 JDK 17/21 单独构建 |
| Apollo 后端回归 | `mvn -o test -pl authorization-server` | 全部通过（既有 introspection golden vector 用例除外） |
| Apollo Web 静态检查 | `pnpm run type-check`、`pnpm exec vitest run` | 类型检查通过、vitest 全绿 |
| 路由契约 | `VerificationCredentialControllerTest`、`PasskeyManagementControllerTest`、`AuthenticationLayeringGuardTest` | 类级 `@RequestMapping` 断言通过 |
| 依赖边界 | `mvn dependency:tree`（`iam-authentication`、`iam-webauthn`） | 前者只依赖 `iam-core`；Yubico 只在 `iam-webauthn` |
| 敏感数据 | 日志与审计抽样 | 无 proof、验证码、恢复码、TOTP secret、完整 assertion |

## 2. 备份

1. 数据库全量可恢复备份（MySQL 与 KingbaseES 各自环境）。
2. 应用侧备份：当前发布包、`spark-iam.*` 与 `spark.iam.deployment.*` 等配置、Flow 定义（默认与租户自定义）、迁移状态表。
3. 归档备份路径、校验值、执行人与时间，并至少验证一次可恢复性。

## 3. 维护窗口执行顺序

```text
发布前构建与回归
  -> 备份 DB / Flow 定义 / 配置 / 迁移状态
  -> 预检：应用验证策略、Flow 拓扑校验、废表代码引用为零
  -> 停止新授权交互
  -> 等待或强制过期活跃 interaction / Flow session
  -> 执行 0020 DDL（MySQL 与 Kingbase 各一次，含 DROP TABLE sys_user_mfa）
  -> 迁移应用策略到 sys_application_verification_policy
  -> 撤销旧 trusted device（第一版全量失效，只留审计）
  -> 同批发布 SparkIAM / Apollo 后端 / Apollo Web
  -> 核心认证回归（§5）
  -> 解除冻结
  -> Passkey 按租户 / 应用灰度（§6）
```

要点：

- SparkIAM 交互上下文用 `verificationChallengeId` 取代 `mfaChallengeId`，活跃 interaction 必须过期，避免旧 JSON 反序列化留下空挑战引用。
- 0020 脚本可重复执行（`CREATE TABLE IF NOT EXISTS` + `INSERT ... WHERE NOT EXISTS`），但 `DROP TABLE sys_user_mfa` 不可回滚，必须先确认备份完成。
- 前后端必须同批发布：`LoginInteractionVO` 已移除 `mfaRequired` / `mfaChannel` / `mfaMaskedTarget`，交互结果类型只保留 `verification_required`。
- 旧 `/oauth/interactions/mfa/*`、`/admin/personal/mfa/*`、`/admin/user-mfa/resetTotp` 已下线，前端同批切换。

## 4. 回滚

| 场景 | 动作 | 数据影响 |
| --- | --- | --- |
| 仅 Passkey 问题 | 关闭租户 / 应用 Passkey 开关，隐藏前端入口，保留已注册凭据 | 无数据丢失 |
| 附加验证模型整体失败 | 恢复迁移前数据库备份 + 上一版发布包，不做运行时双链路回退 | 丢弃窗口期内新增 Passkey 与新绑定 |
| 部分保留新表重升 | 新表标记 quarantine，禁止旧代码或重升级代码直接信任 | 需人工核对 |

回滚后必须重跑：密码、Passkey、社交、TOTP、短信、恢复码、Consent、Token 生命周期、撤销、JWKS。

## 5. 核心认证回归（窗口内必做）

| 场景 | 期望 |
| --- | --- |
| 密码登录（无 2FA 策略） | 直接签发 authorization code |
| 密码 + TOTP 策略 | 进入 `verification_required`，TOTP 通过后签发 code；Passkey 不触发 2FA |
| 密码 + 短信策略 | 首次发送、重发冷却、错误码、过期码分别验证 |
| 恢复码 | 一次性消费；重复使用被拒绝；重新生成后旧码立即失效 |
| Passkey 登录 | iCloud Keychain / 平台认证器 / USB 密钥各一次；撤销后立即不可用 |
| 社交登录 | 已有绑定直接完成；无绑定进入 `ACCOUNT_BINDING_REQUIRED` |
| Consent / Token | 授权码 + PKCE、refresh 轮换、撤销、introspection、JWKS 与迁移前一致 |
| 错误路径 | 未知 method、跨租户 credential、跨应用 RP 冲突、过期 challenge 全部 fail-closed |

## 6. 按租户 / 应用灰度

1. 先在 1 个内部租户开启 Passkey，只展示登录入口，不设为唯一登录方式。
2. 观察登录成功率、取消率、失败分类（`verification_code_invalid`、`invalid_verification`、`challenge_*`）、平均耗时、challenge 争夺次数与 `iam_authorization_server_verification_failures_total`。
3. 密码登录与既有恢复方式保持可用；Passkey 管理页只允许已认证用户注册。
4. 无异常后按租户 / 应用分批扩大，每批保留回滚开关。

## 7. 并发与多节点验证（需多实例环境）

| 用例 | 方法 | 通过标准 |
| --- | --- | --- |
| WebAuthn challenge 双节点竞争 | 两实例同时 claim 同一 `challengeId` | 只有一个条件更新命中，另一个失败且状态一致 |
| 短信 challenge 双节点竞争 | 同上，作用于 `sys_verification_challenge` | 只有一次消费成功，重放被拒绝 |
| claim 后实例崩溃 | 认领后终止实例并等待超时任务 | challenge 从 `VERIFYING` 进入终态，不长期悬挂 |
| 恢复码并发消费 | 两实例同时提交同一恢复码 | 只有一次成功 |
| Passkey sign count 并发更新 | 两实例同时更新同一凭据 | 乐观锁 `version` 生效，不丢更新 |
| Flow session resume 重放 | 同一 session 两次 resume | 只有一次成功 |
| RP 配置缓存刷新 | 修改租户 RP 配置并观察多实例 | 最终一致，原子替换 |

本机已覆盖的进程内等价证据：`iam-webauthn` 双线程 claim、`ApolloVerificationChallengeStoreTest`、`RecoveryCodeRepositoryImplTest`、`UserVerificationCredentialRepositoryImplTest`。多节点与真实 Redis 需在目标环境补测。

## 8. 真实设备验收（需人工执行）

| 设备 / 通道 | 检查点 |
| --- | --- |
| macOS Safari + iCloud Keychain | 注册、登录、跨设备同步凭据可用、sign count 不误判 |
| iOS Safari + iCloud Keychain | 布局、Face ID / Touch ID 解锁、取消后重试 |
| Chrome / Edge 桌面平台认证器 | Windows Hello / Touch ID、提示文案正确 |
| 跨设备 hybrid | 扫码 / 蓝牙通道可用，超时提示明确 |
| USB 安全密钥 | 需要 PIN 与不需要 PIN 两种路径 |
| 删除与恢复 | 撤销后立即失效；恢复码可用；可重新注册 |

必测负例：origin 不匹配、RP ID 不匹配、挑战过期、重复提交、撤销后使用旧凭据，均须 fail-closed 且不泄露用户存在性。

## 9. §14 门禁对照

| 门禁项 | 状态 | 证据 / 待办 |
| --- | --- | --- |
| SparkIAM 单元测试 | 已完成 | 见实施记录的模块测试计数 |
| SparkIAM Flow 测试 | 已完成 | `AuthenticationAndVerificationTaskTest` 等 |
| Apollo 集成测试 | 部分完成 | 单测覆盖交互、凭据、撤销与 CSRF；真实 DB 与双库 DDL 待执行 |
| Web 测试 | 部分完成 | 类型检查与 vitest 通过；真实浏览器 ceremony 待执行 |
| 并发与多节点 | 待目标环境 | 见 §7 |
| 真实设备 | 待人工 | 见 §8 |
| 迁移与回滚 | 待目标环境 | 见 §2 至 §4 |
| 灰度 | 待目标环境 | 见 §6 |
