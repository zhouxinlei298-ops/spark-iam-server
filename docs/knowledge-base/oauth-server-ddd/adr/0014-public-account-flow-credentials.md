# ADR-0014：匿名账号流程短期凭证与既有领域边界

## 当前实施约束（2026-10-19 修订）

保留七类 SecurityKeyPurpose，不新增根密钥、派生子密钥或用途。动作凭证确定采用 32 字节随机 opaque 值，Redis 仅保存其 SHA-256 摘要与动作、序号和绑定；不采用 MAC 票据。验证码通过既有公开 VerificationSecretCipher 的 VERIFICATION_SECRET_ENCRYPTION 用途保护，并将完整流程绑定装入加密明文，在解密后复核，防止跨记录替换。

含密码幂等比较使用独立随机盐的 PBKDF2-HMAC-SHA256 校验值（初始 600000 次、32 字节盐、32 字节输出，实施时本地基准验证并限制并发）；输入为长度前缀编码的租户、用途、流程、规范化业务字段及完整 UTF-8 密码。不使用 BCrypt 做完整请求比较，避免其 72 字节截断语义。数据库保存盐、算法版本及校验值，短期保留并清除；其剩余离线猜测风险按密码验证器处理，不能宣称等同于独立服务端秘密保护。高熵票据、Cookie 与 CSRF 可保存普通摘要；低熵账号标识的摘要仅用于关联，不宣称隐匿性。

管理 SDK 签名、BFF 租户签名迁移、OAuth/OIDC、Apollo SDK、网关和 spark-signature 均不在范围内。此处锁定可本地实施的密码与状态契约；环境来源、供应商、阈值和撤销窗口尚未验收，入口不能据此宣称公网可用。旧 MAC 向量已撤回，只作历史参考，不参与当前验收。



- 日期：2026-10-19
- 状态：本地实施修订中；用户已授权分阶段实施，代码完成与环境接受分别记录。
- 所属：现有 administration.principal；不新增子领域。

## 背景与约束

公开注册与恢复没有已登录主体；浏览器不能保护长期签名密钥。现有接口属于 administration.principal，不能为安全加固再拆领域。

## 决策提议

1. 保留 administration.principal 的接口、应用编排、模型与基础设施分层；不新增子领域、Maven 模块或通用安全平台。
2. 采用安全匿名 Cookie、独立 CSRF、短期 opaque 动作凭证 与 Redis 权威状态。票据表示当前流程动作许可，不表示身份、真人或邮箱所有权。
3. 密码、邮箱注册和重置统一初始化；复用现有 start 路径，不新增重复 bootstrap 创建入口。验证码随 complete 提交，验证与 PROCESSING 占位在同一脚本完成，不新增公开 verify 入口。
4. security-crypto 仅复用既有 VerificationSecretCipher 公开能力；业务字段、租户和状态保留 principal，七类用途保持不变。

## 备选方案与取舍

浏览器 AK/SK：拒绝，密钥可提取。只验凭证：拒绝，不能撤销/防重放。完全 opaque 服务端票据：采用，依赖 Redis 原子校验与一次消费，不增加密钥治理面。MAC 票据：撤回，额外密钥用途不符合当前约束。

## 影响与剩余风险

增加匿名状态与恢复复杂度；opaque 凭证不保护被同源 XSS 控制的浏览器。无法部署 host-only Cookie 的跨站拓扑必须另行评审，不能自动改为 SameSite=None。

## 验证与接受条件

对应详细设计 D1、D2、D3、D4；T01、T02、T03、T04。需完成当前凭证契约、接口契约及负向/并发验证，明确配置与环境未决项后记录接受人及日期；实现完成、发布和环境验收分别登记，不自动改变本 ADR 状态。

## 关联

- [详细设计](../../../architecture/public-registration-security/detailed-design.md)
- [专项导航](../../../architecture/public-registration-security/README.md)
- [实施计划 047](../../../implementation-plans/047-public-registration-security-plan-20261019.md)
- [既有 keyring 决策](0013-runtime-security-keyring.md)
