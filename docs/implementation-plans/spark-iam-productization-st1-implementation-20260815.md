# SparkIAM 产品化 ST1 最小闭环实施记录

## 文档信息

| 项目 | 内容 |
| --- | --- |
| 状态 | Code complete in worktree；发布包 A 条件未满足 |
| 实施时间 | 2026-08-15 |
| 记录范围 | 用户明确授权先行实现的 ST1 SecurityDomainRef、最小 ProtocolPolicy SPI 与 Apollo 四链路灰度接入；不包含 Key 生命周期、通用安全 Outbox 或生产数据库迁移 |
| 代码基线 | SparkIAM `087fe316f74c33a0da7f9f69a9af4bd458ceaf03`；Apollo `e62415dc55d814b4674d0c1c62b29aa2dc1723be`；Apollo Web `894f067ebc7d976d77cbc951f5b641c35f347f32`。三者均为独立 Git 仓库；本记录不创建顶层提交 |
| 关联计划 | [SparkIAM 产品化扩展与治理实施计划](spark-iam-productization-roadmap.md)、[ST0 基线报告](spark-iam-productization-st0-baseline.md)、[ST1 门禁复查记录](spark-iam-productization-st1-gate-check-20260815.md) |

## 开工决策与边界

2026-08-15，用户在 ST1 外部门禁未闭环时明确指示“门禁不用管，功能先实现”。本次按该指示继续实现，但不改变门禁事实，也不把实现结果解释为架构、安全或发布审批已通过。

| 项目 | 状态 | 说明 |
| --- | --- | --- |
| ADR-01、ADR-02、ADR-04 | FAIL | 仍为 Proposed，缺少架构、产品、安全、运维/SRE、DBA 的正式签署或替代决策记录。 |
| SparkIAM candidate 发布 | PARTIAL / BLOCKED | 本地 candidate 校验通过，但仍未上传不可变 candidate/release 仓库；本地 SNAPSHOT 仅用于开发和测试。 |
| 真实性能基线 | FAIL | 未取得 authorize、token authorization-code、refresh、Flow Resume 的真实 p50/p95/p99、RPS、错误分类、CPU/GC、MySQL/Redis 测量报告。 |
| CI | NOT A BLOCKER | 按既定决策不作为 ST0/ST1 放行门禁，本次未接入。 |

剩余限制：本次代码只能作为待评审工作区实现使用；发布前仍须补齐 ADR 决策、不可变 artifact 证据和真实性能基线。责任人、范围和剩余限制须在正式放行记录中再次确认。

## 实现范围

### SparkIAM 通用契约

| 能力 | 代码证据 | 行为 |
| --- | --- | --- |
| 只读安全域引用 | [SecurityDomainRef](../../../spark-iam/iam-core/src/main/java/com/github/sparkzxl/iam/core/context/SecurityDomainRef.java) | Java 8 不可变、可序列化、opaque 值对象；空白值拒绝。 |
| 旧上下文兼容 | [OauthContext](../../../spark-iam/iam-core/src/main/java/com/github/sparkzxl/iam/core/context/OauthContext.java) | 保留全部旧构造入口和 `attributes` 读取；新增可选 `securityDomain` 与 `withSecurityDomain()`。 |
| 最小策略 SPI | [ProtocolPolicy](../../../spark-iam/iam-authorization-server/src/main/java/com/github/sparkzxl/iam/server/policy/ProtocolPolicy.java)、[ProtocolPolicyRequest](../../../spark-iam/iam-authorization-server/src/main/java/com/github/sparkzxl/iam/server/policy/ProtocolPolicyRequest.java)、[ProtocolPolicyDecision](../../../spark-iam/iam-authorization-server/src/main/java/com/github/sparkzxl/iam/server/policy/ProtocolPolicyDecision.java) | 显式事件、只读请求、稳定拒绝信息；不引入 Apollo 领域对象或运行时依赖。 |
| 有序策略链 | [DefaultProtocolPolicyChain](../../../spark-iam/iam-authorization-server/src/main/java/com/github/sparkzxl/iam/server/policy/DefaultProtocolPolicyChain.java) | order/id 确定排序；重复 ID 启动失败；策略异常转 `policy_unavailable` 拒绝。 |

SparkIAM 继续保持 Java 8、Spring Boot 2.7.18 和 `javax.servlet` 兼容；`iam-core` 未依赖 Apollo 表、Nacos、MyBatis、Dubbo 或产品控制面对象。

### Apollo 灰度接入

| 范围 | 代码证据 | 结果 |
| --- | --- | --- |
| 策略配置与执行入口 | [ApolloProtocolPolicyProperties](../../authorization-server/src/main/java/org/apollo/oauth/iam/protocol/infrastructure/policy/ApolloProtocolPolicyProperties.java)、[ApolloProtocolPolicyService](../../authorization-server/src/main/java/org/apollo/oauth/iam/protocol/infrastructure/policy/ApolloProtocolPolicyService.java)、[ApolloProtocolPolicyConfiguration](../../authorization-server/src/main/java/org/apollo/oauth/iam/protocol/infrastructure/config/ApolloProtocolPolicyConfiguration.java) | `spark-iam.protocol-policy.*` 默认全部关闭且 allowlist 为空；缺失策略链构造失败；影子模式仅记录差异。 |
| authorize | [ApolloAuthorizeOauthContextResolver](../../authorization-server/src/main/java/org/apollo/oauth/iam/protocol/infrastructure/security/ApolloAuthorizeOauthContextResolver.java) | allowlist 客户端双写类型化安全域和 legacy `tenantId`。 |
| token | [AuthenticatedClientOauthContextResolver](../../authorization-server/src/main/java/org/apollo/oauth/iam/context/AuthenticatedClientOauthContextResolver.java)、[ApolloRegisteredClientRepository](../../authorization-server/src/main/java/org/apollo/oauth/iam/protocol/infrastructure/repository/ApolloRegisteredClientRepository.java) | 已认证客户端上下文双写；客户端准入策略拒绝时返回空注册客户端。 |
| SSO | [ApolloSsoTenantIsolationFilter](../../authorization-server/src/main/java/org/apollo/oauth/iam/protocol/infrastructure/security/ApolloSsoTenantIsolationFilter.java)、[ApolloSecurityDomainConsistencyPolicy](../../authorization-server/src/main/java/org/apollo/oauth/iam/protocol/infrastructure/policy/ApolloSecurityDomainConsistencyPolicy.java) | 域读取开启但类型化域缺失时撤销身份；session/client 域不一致 fail closed。 |
| Flow Resume | [InteractionOauthContextResolver](../../authorization-server/src/main/java/org/apollo/oauth/iam/context/InteractionOauthContextResolver.java)、[ApolloRequestContextBinder](../../authorization-server/src/main/java/org/apollo/oauth/iam/authentication/infrastructure/flow/ApolloRequestContextBinder.java)、[ApolloFlowResumePolicyGuard](../../authorization-server/src/main/java/org/apollo/oauth/iam/protocol/infrastructure/policy/ApolloFlowResumePolicyGuard.java) | interaction 与 Flow fallback 双写；扩展 Grant Resume 入口执行策略；跨域拒绝向上抛出。 |
| 上下文冲突防线 | [ApolloOauthContextBinder](../../authorization-server/src/main/java/org/apollo/oauth/iam/context/ApolloOauthContextBinder.java) | 类型化安全域与 legacy `tenantId` 冲突时拒绝绑定，不静默选择其一。 |
| 首批客户端策略 | [ApolloPublicClientPkcePolicy](../../authorization-server/src/main/java/org/apollo/oauth/iam/protocol/infrastructure/policy/ApolloPublicClientPkcePolicy.java)、[ApolloPrivateKeyJwtPolicy](../../authorization-server/src/main/java/org/apollo/oauth/iam/protocol/infrastructure/policy/ApolloPrivateKeyJwtPolicy.java)、[ApolloExtensionGrantAdmissionPolicy](../../authorization-server/src/main/java/org/apollo/oauth/iam/protocol/infrastructure/policy/ApolloExtensionGrantAdmissionPolicy.java) | 公共客户端要求 authorization code + PKCE S256 + 无 secret；`private_key_jwt` 要求 JWKS 或 HTTPS JWKS URI；扩展 Grant 要求受信机密客户端且在显式准入集合内。 |

策略路径遵循拒绝优先；策略开启后策略异常、域缺失或域冲突均 fail closed。allowlist 外客户端不进入新读取或裁决路径，保持 legacy 行为。

## 兼容与回滚

1. legacy `OauthContext.attributes` 构造与读取保留，Apollo 旧路径在一个发布周期内不删除。
2. `spark-iam.protocol-policy.enabled=false`、`security-domain-read-enabled=false` 且 allowlist 为空时，策略服务和客户端准入不改变 ST0 行为。
3. 回滚时只需关闭 `spark-iam.protocol-policy.enabled` 与 `security-domain-read-enabled`，恢复旧 `tenantId`/`tenant_id` 权威链；无需生产数据库迁移。
4. `shadow-enabled=true` 只记录策略差异并继续放行，不参与裁决；禁止将影子模式当成强制策略验证通过。
5. 本次不实现 Key 生命周期、通用安全 Outbox、生产数据库迁移、Keycloak 运行时，也不下沉 Apollo 租户、组织、用户或业务 Grant。

新 SparkIAM 与旧 Apollo 兼容性已用 Apollo `e62415dc5` 的临时干净 Git 工作树验证。该工作树编译旧 Apollo 源码并解析当前 SparkIAM 本地 0.1.0-SNAPSHOT 构件，`SparkIamAuthorizationServerAssemblyTest` 通过。该构件是开发工作区构建产物，不是 candidate/release 发布证据。

## 验证记录

所有 Java 命令均使用 Zulu 8 和 headless 模式执行。

| 验证 | 命令或位置 | 结果 |
| --- | --- | --- |
| SparkIAM SPI 与旧上下文 | `mvn -o -B -pl iam-core,iam-authorization-server -am -Dtest='OauthContextTest,SecurityDomainRefTest,DefaultProtocolPolicyChainTest' -Dsurefire.failIfNoSpecifiedTests=false test` | PASS：22 tests，0 failures，0 errors，0 skipped。 |
| Apollo ST1 目标套件 | `mvn -o -B -pl authorization-server -am -Dtest='ApolloProtocolPolicyServiceTest,ApolloOauthContextBinderTest,ApolloAuthorizeOauthContextResolverTest,ApolloAuthenticatedClientTenantContextExecutorTest,ApolloRequestContextBinderTest,ApolloSsoTenantIsolationFilterTest' -Dsurefire.failIfNoSpecifiedTests=false test` | PASS：37 tests，0 failures，0 errors，0 skipped。 |
| Apollo 受影响扩展套件 | 前套件追加 `ApolloRegisteredClientRepositoryTest`、`AuthorizationInteractionContextFilterTest`、`ExtensionAuthorizationPasswordGrantHandlerTest`、`SparkIamAuthorizationServerAssemblyTest` | PASS：69 tests，0 failures，0 errors，0 skipped。 |
| 测试装配修复 | `mvn -o -B -pl authorization-server -am -Dtest='ApolloSsoTenantIsolationConfigurationTest,SparkIamExtensionGrantConfigurationTest,AuthorizationInteractionContextFilterTest' -Dsurefire.failIfNoSpecifiedTests=false test` | PASS：6 tests，0 failures，0 errors，0 skipped。 |
| Apollo 受影响全量 reactor | `mvn -o -B -pl authorization-server -am test` | PASS：authorization-server 526 tests，0 failures，0 errors，4 skipped；user-web-bff 58 tests，0 failures，0 errors，0 skipped。 |
| 新 SparkIAM + 旧 Apollo | Apollo `e62415dc5` 临时干净工作树执行 `mvn -o -B -pl authorization-server -am -Dtest='SparkIamAuthorizationServerAssemblyTest' -Dsurefire.failIfNoSpecifiedTests=false test` | PASS：8 tests，0 failures，0 errors，0 skipped。 |
| SparkIAM 本地 candidate 构件完整性 | `/Users/zhouxinlei/IdeaProjects/apollo-user-project/spark-iam/target/spark-iam-candidate-130e2861acf7a6f39587b83585379495735c745e`；脚本使用 Java 8、离线 Maven 和 `-Dtest=!DefaultJustAuthOperationsHttpTest -Dsurefire.failIfNoSpecifiedTests=false` | PASS：25 components，23 JARs；manifest Git SHA 与 `130e2861` 一致；`SHA256SUMS` 102 项全部 `OK`。WireMock `DefaultJustAuthOperationsHttpTest` 因当前沙箱禁止绑定临时端口被排除，限制详见 candidate `BUILD-LIMITATIONS.md`。该包仍是 `LOCAL_CANDIDATE_ONLY`，不是发布证据。 |
| Apollo 消费 candidate 覆盖验证 | `mvn -o -B -Dmaven.repo.local=/tmp/apollo-st1-m2-docs -pl authorization-server -am -Dtest='SparkIamAuthorizationServerAssemblyTest,ApolloProtocolPolicyServiceTest,ApolloAuthorizeOauthContextResolverTest,ApolloRequestContextBinderTest' -Dsurefire.failIfNoSpecifiedTests=false test` | PASS：26 tests，0 failures，0 errors，0 skipped；隔离 Maven 目录中的 `iam-core` JAR SHA 与 candidate 相同。该目录以本机依赖缓存硬链接为外部依赖基础，并覆盖 candidate 构件，不等同于不可变仓库或全新外部依赖环境。 |

验证过程中出现过两次真实失败并已修复后复跑：第一次 Apollo 全量 reactor 中两个隔离 Spring Context 缺少新策略 bean，共 2 failures；随后目标命令曾因新增测试少 `OauthContext` import 在编译阶段失败。最终上述命令全部通过，未虚构测试结果。

### 覆盖矩阵

| 要求 | 测试证据 |
| --- | --- |
| SparkIAM 新 SPI 与旧上下文兼容 | [OauthContextTest](../../../spark-iam/iam-core/src/test/java/com/github/sparkzxl/iam/core/context/OauthContextTest.java)、[SecurityDomainRefTest](../../../spark-iam/iam-core/src/test/java/com/github/sparkzxl/iam/core/context/SecurityDomainRefTest.java)、[DefaultProtocolPolicyChainTest](../../../spark-iam/iam-authorization-server/src/test/java/com/github/sparkzxl/iam/server/policy/DefaultProtocolPolicyChainTest.java) |
| authorize/token/SSO/Flow Resume | [ApolloAuthorizeOauthContextResolverTest](../../authorization-server/src/test/java/org/apollo/oauth/iam/protocol/infrastructure/security/ApolloAuthorizeOauthContextResolverTest.java)、[ApolloAuthenticatedClientTenantContextExecutorTest](../../authorization-server/src/test/java/org/apollo/oauth/iam/protocol/infrastructure/security/ApolloAuthenticatedClientTenantContextExecutorTest.java)、[ApolloSsoTenantIsolationFilterTest](../../authorization-server/src/test/java/org/apollo/oauth/iam/protocol/infrastructure/security/ApolloSsoTenantIsolationFilterTest.java)、[AuthorizationInteractionContextFilterTest](../../authorization-server/src/test/java/org/apollo/oauth/iam/interaction/infrastructure/AuthorizationInteractionContextFilterTest.java)、[ApolloRequestContextBinderTest](../../authorization-server/src/test/java/org/apollo/oauth/iam/authentication/infrastructure/flow/ApolloRequestContextBinderTest.java) |
| 新 SparkIAM + 旧 Apollo | Apollo `e62415dc5` 工作树中的 `SparkIamAuthorizationServerAssemblyTest`，结果见上表 |
| PKCE S256 正负例 | [ApolloProtocolPolicyServiceTest](../../authorization-server/src/test/java/org/apollo/oauth/iam/protocol/infrastructure/policy/ApolloProtocolPolicyServiceTest.java) |
| private_key_jwt 正负例 | 同上 |
| 扩展 Grant 准入正负例 | 同上 |
| 跨租户拒绝与上下文清理 | [ApolloOauthContextBinderTest](../../authorization-server/src/test/java/org/apollo/oauth/iam/context/ApolloOauthContextBinderTest.java)、[ApolloSsoTenantIsolationFilterTest](../../authorization-server/src/test/java/org/apollo/oauth/iam/protocol/infrastructure/security/ApolloSsoTenantIsolationFilterTest.java)、[ApolloRequestContextBinderTest](../../authorization-server/src/test/java/org/apollo/oauth/iam/authentication/infrastructure/flow/ApolloRequestContextBinderTest.java) |
| 开关关闭行为回退 | [ApolloProtocolPolicyServiceTest](../../authorization-server/src/test/java/org/apollo/oauth/iam/protocol/infrastructure/policy/ApolloProtocolPolicyServiceTest.java)、[ApolloRegisteredClientRepositoryTest](../../authorization-server/src/test/java/org/apollo/oauth/iam/protocol/infrastructure/repository/ApolloRegisteredClientRepositoryTest.java) |
| 影子模式差异记录 | [ApolloProtocolPolicyServiceTest](../../authorization-server/src/test/java/org/apollo/oauth/iam/protocol/infrastructure/policy/ApolloProtocolPolicyServiceTest.java) |

## 变更清单

### SparkIAM

- 修改 [OauthContext](../../../spark-iam/iam-core/src/main/java/com/github/sparkzxl/iam/core/context/OauthContext.java)、[OauthContextTest](../../../spark-iam/iam-core/src/test/java/com/github/sparkzxl/iam/core/context/OauthContextTest.java)。
- 新增 [SecurityDomainRef](../../../spark-iam/iam-core/src/main/java/com/github/sparkzxl/iam/core/context/SecurityDomainRef.java)、[SecurityDomainRefTest](../../../spark-iam/iam-core/src/test/java/com/github/sparkzxl/iam/core/context/SecurityDomainRefTest.java)。
- 新增 `iam-authorization-server/src/main/java/com/github/sparkzxl/iam/server/policy/` 下 6 个 SPI/执行链类型及 [DefaultProtocolPolicyChainTest](../../../spark-iam/iam-authorization-server/src/test/java/com/github/sparkzxl/iam/server/policy/DefaultProtocolPolicyChainTest.java)。

### Apollo User Center

- 新增 `authorization-server/src/main/java/org/apollo/oauth/iam/protocol/infrastructure/policy/` 下策略服务、决策结果、配置和 4 个策略/防线类。
- 新增 [ApolloProtocolPolicyConfiguration](../../authorization-server/src/main/java/org/apollo/oauth/iam/protocol/infrastructure/config/ApolloProtocolPolicyConfiguration.java)。
- 更新 authorize、token、SSO、interaction/Flow Resume 上下文 resolver/binder/filter/repository/grant 配置与处理器。
- 更新对应 12 个单元、上下文和装配测试类。
- 新增本实施记录并登记到 [README](README.md)。

### Apollo Web

- 无代码变更，仓库保持 `894f067ebc7d976d77cbc951f5b641c35f347f32`。

## 仓库状态与发布结论

- SparkIAM：HEAD `087fe316f74c33a0da7f9f69a9af4bd458ceaf03`，ST1 变更未提交。
- Apollo User Center：HEAD `e62415dc55d814b4674d0c1c62b29aa2dc1723be`，ST1 变更未提交；工作区仍有社交登录联邦、SQL、IDE 等用户/并行修改，未回滚、覆盖或纳入本次范围。
- Apollo Web：无变更。

结论：ST1 最小闭环已在代码和测试层面完成，默认关闭、allowlist、影子模式、fail-closed 和旧上下文兼容均已落地；但发布包 A 条件**未满足**。阻塞项仍为 ADR 正式签署或替代决策、SparkIAM candidate 发布到可追溯不可变仓库、真实性能基线报告。

| 阻塞项 | 负责人角色 | 退出条件 |
| --- | --- | --- |
| ADR 决策 | 架构 owner、产品 owner、安全 owner、运维/SRE owner、DBA | ADR-01/02/04 Accepted 或记录替代决策，含时间、决策人、范围和剩余限制。 |
| Candidate 发布 | SparkIAM release owner、构建/运维 owner | 上传 candidate 到不可变仓库，记录 URL、manifest/checksum、上传与审批证据；Apollo 用干净 Maven 本地库解析验证。 |
| 性能基线 | SRE、DBA、性能 owner | 输出四条链路真实 p50/p95/p99、RPS、错误分类、CPU/GC、MySQL/Redis 次数与延迟报告及原始工件。 |
