# ADR-0015：公开账号流程状态、幂等与跨存储恢复

## 当前实施约束（2026-10-19 修订）

保留七类 SecurityKeyPurpose，不新增根密钥、派生子密钥或用途。动作凭证确定采用 32 字节随机 opaque 值，Redis 仅保存其 SHA-256 摘要与动作、序号和绑定；不采用 MAC 票据。验证码通过既有公开 VerificationSecretCipher 的 VERIFICATION_SECRET_ENCRYPTION 用途保护，并将完整流程绑定装入加密明文，在解密后复核，防止跨记录替换。

含密码幂等比较使用独立随机盐的 PBKDF2-HMAC-SHA256 校验值（初始 600000 次、32 字节盐、32 字节输出，实施时本地基准验证并限制并发）；输入为长度前缀编码的租户、用途、流程、规范化业务字段及完整 UTF-8 密码。不使用 BCrypt 做完整请求比较，避免其 72 字节截断语义。数据库保存盐、算法版本及校验值，短期保留并清除；其剩余离线猜测风险按密码验证器处理，不能宣称等同于独立服务端秘密保护。高熵票据、Cookie 与 CSRF 可保存普通摘要；低熵账号标识的摘要仅用于关联，不宣称隐匿性。

管理 SDK 签名、BFF 租户签名迁移、OAuth/OIDC、Apollo SDK、网关和 spark-signature 均不在范围内。此处锁定可本地实施的密码与状态契约；环境来源、供应商、阈值和撤销窗口尚未验收，入口不能据此宣称公网可用。旧 MAC 向量已撤回，只作历史参考，不参与当前验收。



- 日期：2026-10-19
- 状态：本地实施修订中；用户已授权分阶段实施，代码完成与环境接受分别记录。
- 所属：现有 administration.principal；不新增子领域。

## 背景与约束

Redis 流程门禁与 MySQL/PostgreSQL 业务提交不能原子提交；网络重试不能导致重复建号、重复改密或验证码无限重用。

## 决策提议

1. Redis 单流程同槽 Lua 管状态、预算内尝试和动作一次消费；固定硬截止，重发不清累计失败。
2. 数据库唯一操作记录与用户写入同一本地事务；PROCESSING 后不再次消费验证码。数据库提交结果是最终事实，Redis 完成标记可修复。
3. 数据库操作记录保留 executionVersion。当前实现通过 executionVersion/status CAS 取得执行权后，在同一数据库事务内同步执行；业务与结果提交，回调失败一起回滚。竞争失败者只读恢复同绑定已完成结果或拒绝，不凭 Redis 租约接管。执行版本只在该事务内有效，不能授权异步或事务外写入；Redis 租约不能作为数据库 fencing。
4. 请求幂等比较采用随机盐 PBKDF2-HMAC-SHA256 的完整请求校验值，不保存密码裸哈希。完成仅返回最小稳定结果；恢复接口不重发邮件、不重置密码。
5. 密码重置的凭据版本与 outbox 同事务；既有认证路径若不能识别版本且不能达到约定撤销时效，公网重置不得启用。

## 备选方案与取舍

先删 Redis 再写 DB：拒绝，故障丢失恢复证据。先写 DB 再做防重放：拒绝，副作用前无门禁。引入通用分布式事务平台：拒绝，超出本专项。

## 影响与剩余风险

增加操作记录、清理和恢复任务；必须真实数据库/Redis 并发测试。故障可能保守锁住流程，需要状态恢复而非自动重置验证码预算。

## 验证与接受条件

对应详细设计 D3、D5、D6；T05、T06、T07。需完成当前凭证契约、接口契约及负向/并发验证，明确配置与环境未决项后记录接受人及日期；实现完成、发布和环境验收分别登记，不自动改变本 ADR 状态。

## 关联

- [详细设计](../../../architecture/public-registration-security/detailed-design.md)
- [专项导航](../../../architecture/public-registration-security/README.md)
- [实施计划 047](../../../implementation-plans/047-public-registration-security-plan-20261019.md)
- [既有 keyring 决策](0013-runtime-security-keyring.md)

## 2026-10-19 实现进展

操作记录基础实现使用 MyBatis-Plus Mapper 和同数据源 Spring 事务；预留的首次请求绑定单独提交，业务与完成结果在第二个版本条件更新事务中提交。该基础尚未接入 Redis PROCESSING 及浏览器恢复，不能视为端到端幂等完成；外部撤销和投递不在此本地事务的原子保证内。

## 2026-10-29 预留语句通用化

预留不再使用 databaseId 区分 MySQL/PostgreSQL 的 `ON DUPLICATE KEY`/`ON CONFLICT` 方言，改为通用插入语句；并发首预留由联合主键重复键异常在 `PublicAccountOperationTransactions` 事务边界外仲裁，已有绑定先经 `findOperation` 幂等跳过，绝不覆盖原证明或截止时间。`PublicAccountDatabaseConfiguration` 已删除。决策依据：跨数据库实现优先通用 SQL，方言隔离仅保留给确有必要的场景；KingbaseES 作为发布目标需独立完成 db-type 配置与双库验收，通用语句可执行不构成兼容证据。
