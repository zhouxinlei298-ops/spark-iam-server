# SparkIAM 双仓库集成：当前基线与剩余工作

- 状态：**现有集成能力已有源码与历史本地验证；环境验收与若干范围收敛仍未闭环**。
- 核对日期：2026-10-19；主仓 HEAD `4e286ac2089c4babbc55e4236f3c9a0054b0601b`。
- 范围：`spark-iam` 通用协议内核与 `spark-iam-server` 宿主；OSS 框架仅作为直接依赖。前端及其他 BFF/消费方分仓实施。
- [现行专题：spark-iam-overall-implementation-plan-20261015](036-spark-iam-overall-implementation-plan-20261015.md) 保留早期任务编号与决策过程，旧待办不直接继承。

## 1. 本次核实的能力

| 能力 | 现有证据 | 当前结论 |
| --- | --- | --- |
| 资源目录 → 客户端 → 运行时 | DatabaseRegisteredClientSnapshotQueryAdapter 与 RegisteredClientSnapshotAssembler 已映射 resourceIndicators | 不再列为未实现；目标环境策略需验收 |
| PAR 存储与 BFF 交付 | 宿主 PushedAuthorizationRequestStoreConfiguration、本仓 BffAuthenticationApplicationService；相邻框架 RedisPushedAuthorizationRequestStore | 接线存在，当前运行环境需单独核对 |
| PAR 恢复原子提交 | 相邻框架 PushedAuthorizationRequestStore / Redis 实现已有 bindRecoveryAndIssue | R-07 不再标成只有草案 |
| 内省资源策略 | ApolloTenantIntrospectionScopePolicy 已接收 TokenIntrospectionScopeContext，callerAudienceMatch 默认 false | 已有实现，跨客户端范围仍受配置约束 |
| 揭示审计 Dubbo 准入 | ProtectedFieldRevealAuditAdministrationOperationsDubboImpl 派生 caller 并验证 registry | 原“审计面无调用方登记”缺口已在源码关闭；运行期仍需验收 |
| Administration SDK | API POM 与架构守卫保留 `1.0.0-SNAPSHOT`，源码分包已收敛 | 不重新引入旧 1.1.0 版本建议；发布制品另核对 |
| OSS 托管模式 | 相邻框架有 NONE，宿主有快照运行时与健康检查 | 源码能力存在，不能据此判定快照已发布 |
| 企业 SDK 契约面 | SDK/Dubbo 契约已退役；HTTP 管理面、企业表与前端页面保留 | 最终口径见 031（2026-10-25 收窄） |

源码证据与测试文件入口集中在 [当前事实与文档治理记录](../verification/current-document-baseline-20261019.md)。历史测试结果只作为指定版本证据，本次没有重跑构建。

## 2. 当前有效决策

- OAuth/OIDC 通用语义与 `spark-iam.*` 属性归框架；宿主管理、可信 Snapshot 与部署策略归本仓。
- 既定 Profile 为 `apollo-projected`、`standard-jwt-oidc`、`introspection-only`；后者是校验策略，不承诺 opaque Token 格式。
- 应用 Profile/资源目录与绑定由服务端维护；运行期不接受前端任意伪造 resource/audience。
- JWKS/Discovery 按 issuer capability 提供，不按调用方返回不同协议内容；issuer 使用显式外部地址。
- PAR 保持已冻结的机密客户端认证边界；BFF 自管 state/nonce/PKCE 和应用会话，AS 不接管客户端材料。
- Redis 与关键身份上下文失败关闭；不因分析、存储或 Provider 不可用伪造会话。
- 受信内省显式登记、默认关闭、限流与审计；敏感揭示及其审计查询由服务端派生调用方并校验登记。
- 本服务不接入旧 apollo-auth-server 与 quota/dataflow/purchase 消费链路；其历史整改不自动取消。
- OSS 仅方案 A `register: none`，不保留占位凭证回退或宿主临时 factory 主路径。
- SQL 唯一入口为 `scripts/sql/README.md` 与 v1 manifest；旧 Kingbase 双方言和旧迁移编号不作为当前执行任务。
- 真机、多实例、真实 Provider、性能及生产回滚属于对应发布的环境门禁，延后不等于取消。

## 3. 保留的执行入口

| 工作 | 权威入口 | 下一步 |
| --- | --- | --- |
| 身份源/应用能力 | [008 身份源](008-identity-provider-platform-execution-plan.md)、[009 应用能力](009-application-capability-management-execution-plan.md) | 仅执行当前未完成阶段，旧提案先对照已有实现 |
| 认证/租户/多前端 | [014 Passkey](014-passkey-2fa-mfa-implementation-plan.md)、[025 租户边界](025-tenant-auth-management-boundary-plan-20261007.md)、[028 多前端](028-multi-frontend-landing-and-deployment-contract-plan-20261010.md) | 保留真实设备、Provider 与跨仓验收 |
| 企业退役差距 | [031](031-enterprise-capability-retirement-plan-20261015.md) | 先完整核对使用面与依赖，再实施收敛 |
| PAR/受众/内省契约 | [037 恢复契约](037-par-recovery-r07-contract-step4-20261016.md)、[038 协议面](038-spark-iam-step10-protocol-plane-20261016.md)、[033 内省](033-par-trusted-introspection-plan-20261014.md) | 已实现路径不重复开发，补当前环境负向矩阵 |
| OSS 快照闭环 | [021 OSS](021-oss-storage-file-upload-plan-20261006.md)、[035 托管模式](035-oss-register-none-managed-only-handoff-20261015.md) | 验证快照发布、订阅、有效期和上传 |
| 留存与归档 | [0001 留存（原 020）](pending/0001-audit-retention-implementation-plan.md)、[0002 归档（原 023）](pending/0002-audit-archive-history-query-plan-20261006.md) | 按前置实施，与登录分析保留策略协调 |
| 本次下一阶段 | ~~0003–0008 里程碑组（原 041–046）~~ 已于 2026-11-15 整体退役（见 [pending/README 退役记录](pending/README.md)） | 剩余需求点在退役记录登记，未来立项从残留点起步 |
| 环境门禁 | [发布就绪](039-spark-iam-release-readiness-20261016.md)、[验收台账](../deploy/current-environment-acceptance-20261019.md) | 按指定制品和环境逐项验收 |

## 4. 完成定义

分别记录源码具备、相关测试通过、跨仓集成通过与指定环境通过；本地历史报告、源码存在和 Git 提交均不能单独证明部署可用。当前未完成项以环境台账和各有效专项为准，不恢复旧执行提示词或已取消功能。
