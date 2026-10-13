# SparkIAM 产品化 KT1 密钥轮换 MVP 实施记录

## 文档信息

| 项目 | 内容 |
| --- | --- |
| 状态 | SparkIAM 通用内核 code complete；Apollo 控制面适配未开始 |
| 实施时间 | 2026-08-15 |
| 记录范围 | KT1 文件型受管签名密钥状态机、快照刷新、旧接口兼容、轮换与回退契约 |
| 代码基线 | 基于 SparkIAM ST1 `130e2861acf7a6f39587b83585379495735c745e` 的后续工作树实现；Apollo User Center 与 Apollo Web 无源码改动 |
| 关联计划 | [SparkIAM 产品化扩展与治理实施计划](spark-iam-productization-roadmap.md) |

## 实现范围

SparkIAM 新增 `ManagedSigningKeyProvider`、不可变的 `ManagedSigningKeySnapshot`、状态枚举和
`ManagedAuthorizationServerJwkSource` 适配器。旧 `AuthorizationServerJwkSource` 及既有 JWT 签发、验签、
Discovery、JWKS 接口保持不变。

| 能力 | 代码证据 | 行为 |
| --- | --- | --- |
| 状态与快照约束 | [ManagedSigningKeyState](../../../spark-iam/iam-authorization-server/src/main/java/com/github/sparkzxl/iam/server/jwk/managed/ManagedSigningKeyState.java)、[ManagedSigningKeySnapshot](../../../spark-iam/iam-authorization-server/src/main/java/com/github/sparkzxl/iam/server/jwk/managed/ManagedSigningKeySnapshot.java) | `PUBLISHED -> ACTIVE -> RETIRED -> REVOKED`；`kid` 唯一；每个算法恰有一个 `ACTIVE` Key；无活动 Key 或重复活动算法均拒绝加载。 |
| 私钥与 JWKS 分离 | [ManagedSigningKey](../../../spark-iam/iam-authorization-server/src/main/java/com/github/sparkzxl/iam/server/jwk/managed/ManagedSigningKey.java)、[Jwk](../../../spark-iam/iam-oidc-protocol/src/main/java/com/github/sparkzxl/iam/oidc/client/jwks/Jwk.java) | 签名视图仅使用 `ACTIVE` 私钥；`PUBLISHED` 和 `RETIRED` 在兼容 JWK 集合中仅保留公开 JWK；`REVOKED` 不发布。 |
| 向后兼容 | [ManagedAuthorizationServerJwkSource](../../../spark-iam/iam-authorization-server/src/main/java/com/github/sparkzxl/iam/server/jwk/managed/ManagedAuthorizationServerJwkSource.java) | 以适配器实现旧接口，不改变现有应用的 `AuthorizationServerJwkSource` SPI。 |
| 生命周期与审计上下文 | [InMemoryManagedSigningKeyProvider](../../../spark-iam/iam-authorization-server/src/main/java/com/github/sparkzxl/iam/server/jwk/managed/InMemoryManagedSigningKeyProvider.java)、[ManagedSigningKeyAuditRecord](../../../spark-iam/iam-authorization-server/src/main/java/com/github/sparkzxl/iam/server/jwk/managed/ManagedSigningKeyAuditRecord.java) | 预发布、激活、退役和撤销记录操作人、原因、correlationId、前后状态与时间；可回退 `RETIRED` Key，禁止恢复 `REVOKED` Key。 |
| 文件快照刷新 | [FileManagedSigningKeyProvider](../../../spark-iam/iam-authorization-server/src/main/java/com/github/sparkzxl/iam/server/jwk/managed/FileManagedSigningKeyProvider.java) | 从受控 Properties 快照加载 JWK；先校验再原子替换；加载失败不覆盖最后有效快照；支持本节点刷新监听器。 |

文件格式、装配、轮换与回退步骤见 [受管签名密钥指南](../../../spark-iam/docs/getting-started/06-managed-signing-keys.md)。示例不包含真实私钥；文件 Provider 只读，生产写入、审批、原子发布与跨节点调用 `refresh()` 由应用控制面负责。

### 当前资源密钥决策

2026-08-15，用户明确决定当前部署暂不使用 Secret Store、KMS 或 Vault。Apollo 因此生成并使用
`authorization-server/src/main/resources/json/jwks.json` 中的 2048 位 RSA 私有 JWK，`kid` 为
`apollo-resource-20260815-01`。`bootstrap-local.yml` 默认以 `classpath:json/jwks.json` 加载，仍可用
`OAUTH_SERVER_JWK_SET_FILE` 覆盖为绝对文件路径。该方案不支持不重建应用的 classpath Key 轮换；需轮换时
使用外部文件覆盖，或更新资源后重新构建部署。

## 验证记录

所有 Java 命令均以 Java 8、离线 Maven 和 batch 模式执行。

| 验证 | 命令 | 结果 |
| --- | --- | --- |
| KT1 定向状态与轮换 | `mvn -o -B -pl iam-authorization-server -am -Dtest=ManagedSigningKeyProviderTest -Dsurefire.failIfNoSpecifiedTests=false test` | PASS：4 tests，0 failures，0 errors，0 skipped。覆盖重复 ACTIVE 拒绝、旧 Token 验签、新 `kid` 签发、退役 Key 回退、撤销 Key 不可恢复、文件刷新和监听通知。 |
| SparkIAM 受影响全量 reactor | `mvn -o -B -pl iam-authorization-server -am test` | PASS：`iam-core` 116 tests，0 failures，0 errors，0 skipped；`iam-authorization-server` 373 tests，0 failures，0 errors，0 skipped。 |

## 未包含范围与后续工作

- 未实现 KMS、Vault、HSM Provider，文件 Provider 不能作为生产私钥持久化控制面。
- 未实现 Apollo 的轮换命令、审批、权限、持久化审计、指标或多节点编排。
- 未实现通用安全 Outbox、生产数据库迁移或 ST2 HTTP 合同矩阵。
- 发布前仍需在真实多节点环境演练：新旧 Token 重叠验证、节点重启、外部 Provider 短暂不可用、错误激活回滚和已泄露 Key 撤销。

KT1 内核实现不改变 ST1 的外部发布证据状态，也不代表发布包 A 或发布包 B 已满足条件。
