# 开发环境发版步骤与计划实现机制索引（2026-11-10）

## 1. 开发环境发版步骤

### 1.1 前置

| 项 | 内容 |
|---|---|
| 分支 | `feat-security-remediation`（spark-iam-server @ `ffa41a9`，spark-iam @ `d957a6fd`） |
| dev Nacos | `172.16.200.201:8848`，namespace `998b79c4-8597-47ac-851b-b459f2428ad6` |
| dev DB | `172.16.200.248:3306/apollo_dev_iam`（凭据见 `init/dev/spark-iam-server.yaml`） |
| 发版物料 | `init/apollo_dev_iam_upgrade.sql`、`init/dev/spark-user-iam.yaml`、`init/dev/spark-iam-server.yaml`（`init/` 未入库，手工持有） |

### 1.2 执行顺序

```bash
# 1) 备份 dev 库（必做）
mysqldump -h172.16.200.248 -uapollo-user -p apollo_dev_iam \
  sys_application_client_policy sys_oauth_scope sys_application_client_scope \
  sys_api_resource sys_application_resource_binding > /tmp/dev-before-20261110.sql

# 2) 执行增量订正（幂等，不清退历史）
mysql -h172.16.200.248 -uapollo-user -p apollo_dev_iam < init/apollo_dev_iam_upgrade.sql
#    注意：控制台 origin 默认 http://localhost:3000，dev 需替换为实际 origin（见脚本 @console_origin）

# 3) 发布 Nacos 配置（两个 dataId）
#    spark-user-iam.yaml     <- init/dev/spark-user-iam.yaml
#    spark-iam-server.yaml   <- init/dev/spark-iam-server.yaml

# 4) 构建（框架先 install，再宿主）
( cd spark-iam && mvn -B -ntp -DskipTests install )
( cd spark-iam-server && mvn -B -ntp -pl security-crypto,authorization-server,user-web-bff,integrations -am -DskipTests install )

# 5) 部署 dev 实例并重启

# 6) 验证（见 014 §7.9）
```

### 1.3 回滚

1. 代码回滚到上一个 dev 版本；
2. Nacos 恢复上一版两个 dataId；
3. SQL：`ALTER TABLE sys_application_client_policy DROP COLUMN logout_confirmation_policy`（仅在确认无消费方时）。

## 2. 分支与 master 差距（2026-11-10）

| 仓 | 领先 | 文件 | 行数 |
|---|---|---|---|
| spark-iam-server | 19 提交 | 292+ | +15413/-1018 |
| spark-iam | 1 提交 | 196 | +11882/-301 |

### 2.1 提交映射（server）

| 提交 | 内容 |
|---|---|
| `6ad2817` U1 | SDK 硬切 `/internal/api/v1` + SDK Bearer 边界 |
| `959e36a` U3 | 自服务迁 `/me` 双前缀 |
| `062452a` U4 | BFF `/bff/me` 自服务代理 |
| `339455c` U5 | BFF allowlist 收窄、删自服务旧别名 |
| `016d749` U6 | console 管理面授权（A-01） |
| `ea95b30` U7 | 数据源 SSRF、工单前置后置、内部 token 去默认、全局表守卫 |
| `7722b91` U8 | 功能级权限点、step-up 反向覆盖、Dubbo 准入 |
| `f043ff1` U9 | TOTP 重放守卫、日志脱敏、前端供应链、XFF |
| A-01 系列 | `841aa9b`/`c435df9`/`27b1497` 资源绑定与不变量 |
| `d1f93f1` | 可信退出意图、退出确认策略、H06 |
| `8b4cea6`/`ffa41a9` | 0011 验收清单核对与生产验证更新 |

## 3. 实现机制入口（阅读顺序）

### 3.1 计划文档

| 文档 | 主题 |
|---|---|
| `docs/implementation-plans/pending/0011-security-remediation-plan-20261105.md` | 安全整改 A-01..A-24 + 验收清单 |
| `docs/implementation-plans/pending/0012-path-migration-plan-20261105.md` | `/admin` `/me` `/internal/api/v1` `/bff` 路径改造 |
| `docs/implementation-plans/trusted-sso-logout-intent-plan-20261106.md` | 可信退出意图协议 |
| `spark-iam/docs/implementation-plans/012-storage-and-coordination-spi-implementation-plan-20261108.md` | 存储 SPI |
| `spark-iam/docs/implementation-plans/013-constant-contract-inventory-20261108.md` | 常量契约 |
| `spark-iam/docs/implementation-plans/013-framework-hardening-and-storage-extension-master-plan-20261108.md` | 框架硬化总计划 |
| `docs/implementation-plans/014-environment-initialization-and-blockers-20261109.md` | 环境/阻塞/发版/验证 |

### 3.2 关键代码入口（server）

| 主题 | 入口 |
|---|---|
| 管理面受众（A-01） | `org.apollo.oauth.administration.shared.infrastructure.security.IamAdminBearerInterceptor`、`bootstrap.config.AdminBoundaryProperties` |
| 租户头信任（A-03） | `administration.shared.infrastructure.security.TenantContextTrustInterceptor`、`RequestContextCurrentTenantProvider` |
| 功能级授权（A-06） | `administration.shared.infrastructure.security.AdminPermissionInterceptor` |
| 全局表守卫（A-11） | `administration.shared.infrastructure.security.GlobalTableWriteGuardInterceptor`、`GlobalTableRegistry` |
| Dubbo 准入（A-12） | `administration.*.interfaces.operations.*DubboImpl`（`AdministrationDubboConsumerGuard`） |
| TOTP 重放（A-13） | `iam.authorization.application.sensitive.TotpReplayGuard` |
| 退出意图签发 | `iam.authorization.application.service.TrustedLogoutIntentIssuer`、`interfaces.TrustedLogoutIntentController`、`bootstrap.config.TrustedLogoutIntentConfiguration/Properties` |
| 退出策略查询 | `iam.authorization.infrastructure.policy.LogoutConfirmationPolicyQuery` |
| BFF 退出签发 | `user-web-bff/.../security/BffTrustedLogoutIntentClient` |
| BFF 登录/管理代理 | `user-web-bff/.../BffAuthenticationApplicationService`、`AdminApiProxyApplicationService`、`RestTemplateBffAdminApiClient` |

### 3.3 关键代码入口（framework，spark-iam）

| 主题 | 入口 |
|---|---|
| 退出确认模型/存储 | `iam-web-core/.../logout/LogoutConfirmation`、`LogoutConfirmationStore`、`iam-redis/.../RedisLogoutConfirmationStore` |
| 意图消费者 | `iam-web-core/.../logout/TrustedLogoutIntentConsumer`、`TrustedLogoutIntentPolicyProvider` |
| BFF 认证流程 | `iam-bff-spring-web/.../BffServletAuthenticationFlow`、`BffAuthenticationRejection`、`BffPathPolicy`、`BffSignedOutUri` |
| 存储 SPI | `iam-core/.../storage/spi/*`（`IamStorageBackend`、`IamCompositeStorageBackend`、`IamMemoryDomainBackendFactory`） |

### 3.4 测试入口

| 主题 | 测试 |
|---|---|
| 管理面边界 | `IamAdminBearerInterceptorTest` |
| 退出确认版本 | `LogoutConfirmationTest`、`InMemoryLogoutConfirmationStoreTest`、`RedisLogoutConfirmationStoreTest` |
| 退出意图 | `TrustedLogoutIntentIssuerTest`、`TrustedLogoutIntentConfigurationTest`、`TrustedLogoutIntentPolicyProviderTest` |
| BFF 流程 | `BffServletAuthenticationFlowTest`、`BffTrustedLogoutIntentClientTest` |
| 架构门禁 | `RequestContextIsolationTest`、`DomainLayerDependencyArchitectureTest`、`TenantScopedTableRegistryArchitectureTest` |

## 4. 分析建议

1. 先读 0011/0012 计划 → 对照 §2.1 提交列表定位实现单元；
2. 每个安全项走“计划 → 提交 → 入口类 → 测试”四跳；
3. 退出意图/退出确认按 trusted-sso-logout-intent → 本节 §3.2/3.3 → 014 验证清单；
4. 框架硬化按 013 总计划 §12 完成度表 → 对应模块测试。
