# 公开注册与密码重置安全设计包

## 当前实施约束（2026-10-19 修订）

保留七类 SecurityKeyPurpose，不新增根密钥、派生子密钥或用途。动作凭证确定采用 32 字节随机 opaque 值，Redis 仅保存其 SHA-256 摘要与动作、序号和绑定；不采用 MAC 票据。验证码通过既有公开 VerificationSecretCipher 的 VERIFICATION_SECRET_ENCRYPTION 用途保护，并将完整流程绑定装入加密明文，在解密后复核，防止跨记录替换。

含密码幂等比较使用独立随机盐的 PBKDF2-HMAC-SHA256 校验值（初始 600000 次、32 字节盐、32 字节输出，实施时本地基准验证并限制并发）；输入为长度前缀编码的租户、用途、流程、规范化业务字段及完整 UTF-8 密码。不使用 BCrypt 做完整请求比较，避免其 72 字节截断语义。数据库保存盐、算法版本及校验值，短期保留并清除；其剩余离线猜测风险按密码验证器处理，不能宣称等同于独立服务端秘密保护。高熵票据、Cookie 与 CSRF 可保存普通摘要；低熵账号标识的摘要仅用于关联，不宣称隐匿性。

管理 SDK 签名、BFF 租户签名迁移、OAuth/OIDC、Apollo SDK、网关和 spark-signature 均不在范围内。此处锁定可本地实施的密码与状态契约；环境来源、供应商、阈值和撤销窗口尚未验收，入口不能据此宣称公网可用。旧 MAC 向量已撤回，只作历史参考，不参与当前验收。



日期：2026-10-19。状态：设计修订与 R1/R2/R3/R4 部分实现；未发布、未通过目标环境验收。领域仍归属现有 administration.principal，不新增子领域。此目录只组织文档，不对应新的业务模块。

## 阅读顺序

1. [阶段总计划 047](../../implementation-plans/047-public-registration-security-plan-20261019.md)：R0–R6 任务与边界。
2. ADR：[0014 匿名凭证与领域边界](../../knowledge-base/oauth-server-ddd/adr/0014-public-account-flow-credentials.md)、[0015 状态与一致性](../../knowledge-base/oauth-server-ddd/adr/0015-public-account-state-consistency.md)、[0016 防滥用与切换](../../knowledge-base/oauth-server-ddd/adr/0016-public-account-abuse-rollout.md)。0014–0016 均为提议，不冒充已接受决策。新增 [0017 独立凭据世代与在线失效](../../knowledge-base/oauth-server-ddd/adr/0017-public-reset-credential-generation.md) 已获用户确认方向，具体联动实施中。
3. [详细设计 D1–D8](detailed-design.md)：接口/字段、状态、opaque 凭证、Redis 原子契约、数据库与恢复、配置、防御顺序、文件级步骤及 T01–T11 验收映射。
4. [ALTCHA 人机挑战适配器设计](altcha-challenge-adapter-design.md)（2026-10-23 定稿，待实施）：挑战供应商选型、v2 协议自实现范围、端口扩展与 fail-closed 装配；时序图见 [docs/diagrams](../../diagrams/process/registration/altcha-challenge/altcha-challenge-sequence-20261023.svg)。
5. 以下图册（图源在 [docs/diagrams](../../diagrams/)，前缀 `public-registration-security-`）：先边界，再注册/重置，再状态和故障防御；详细异常条件以 D2–D7 表格为准。
6. 已撤回的历史 MAC 提议：[公开测试向量](vectors/public-account-action-v1.json)与[离线校验脚本](vectors/verify_vectors.py)。不得作为当前验收依据。

[恢复渠道与双数据库契约](recovery-database-contract.md)记录固定主体/版本、默认拒绝的渠道读取和 MySQL/PostgreSQL 的验证范围。

## 可编辑图册

| 图 | 可编辑源文件 | 预览 | 内容与限制 |
| --- | --- | --- | --- |
| 01 信任与职责边界 | [drawio](../../diagrams/process/registration/registration-01-trust-boundaries/public-registration-security-01-trust-boundaries.svg) | [PNG](../../diagrams/process/registration/registration-01-trust-boundaries/public-registration-security-01-trust-boundaries.svg) | 职责与依赖示意，不代表网络部署顺序或新增领域 |
| 02 注册交互流程 | [drawio](../../diagrams/process/registration/registration-02-registration-flow/public-registration-security-02-registration-flow.svg) | [PNG](../../diagrams/process/registration/registration-02-registration-flow/public-registration-security-02-registration-flow.svg) | 邮箱/纯密码方式及拒绝控制；不是精确时延时序图 |
| 03 重置交互流程 | [drawio](../../diagrams/process/registration/registration-03-reset-flow/public-registration-security-03-reset-flow.svg) | [PNG](../../diagrams/process/registration/registration-03-reset-flow/public-registration-security-03-reset-flow.svg) | 所有权证明、事务及撤销保证 |
| 04 状态迁移 | [drawio](../../diagrams/process/registration/registration-04-state-transitions/public-registration-security-04-state-transitions.svg) | [PNG](../../diagrams/process/registration/registration-04-state-transitions/public-registration-security-04-state-transitions.svg) | 主路径、纯密码跳转、错误锁定与终态；重发/恢复规则以旁注及 D3 为准 |
| 05 防御与故障恢复 | [drawio](../../diagrams/process/registration/registration-05-defense-recovery/public-registration-security-05-defense-recovery.svg) | [PNG](../../diagrams/process/registration/registration-05-defense-recovery/public-registration-security-05-defense-recovery.svg) | 廉价检查先行、预算、提交前后恢复与关闭 |

[图表规格](diagram-spec.md)记录布局与阅读约定；[设计检查记录](verification.md)区分文档检查与未执行的运行验证。

## 尚未冻结的实施输入

生产来源/代理拓扑、挑战供应商合规/无障碍路径（2026-10-23 已选定 ALTCHA 自托管为接入方案，无障碍与最终合规路径仍待核对）、密码算法与账号规范化、现有数据库字段/唯一约束、角色白名单、纯用户名公网策略、存在性泄露接受范围、撤销时效与离线令牌暴露窗口、实际预算与运营 owner。SQL 是字段级逻辑设计，需实施前核对迁移序号与真实类型；未生成或执行环境迁移。不能因为设计包已交付就认为 R0 已全部关闭。


2026-10-20 最新检查点：撤销待办已补齐[系统跨租户有界扫描与调度](recovery-database-contract.md#有界扫描与调度2026-10-20)，专用单 worker、零积压、完整键轮转。真实版本感知撤销与离线 Token 窗口仍待关键决策，R3/R5/R6 未整体验收；最新本地证据见[验证记录](verification.md)。
