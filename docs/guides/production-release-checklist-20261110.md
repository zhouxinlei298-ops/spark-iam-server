# 生产发版检查清单（2026-11-10 基于 dev 发版经验）

> 用途：SparkIAM 安全加固专项生产发版。内容来自 dev 发版全过程踩坑总结，逐项核对后再执行。
> 关联：`dev-release-runbook-20261110.md`（步骤）、`implementation-plans/014-*.md`（环境）、`iam-deploy/spark-iam-server/dev/apollo_dev_iam_upgrade.sql`、`iam-deploy/spark-iam-server/dev/sdk-resource-binding.sql`（SQL 物料，不入库）。

## 1. token 生成与一致（生产必须重新生成，禁止复用 dev）

| 配置 | 要求 |
| --- | --- |
| `spark-iam.interaction-completion.service-token` = apollo `ENTERPRISE_CERTIFICATION_GATE_SERVICE_TOKEN` | 同值，≥32 字节 |
| `spark-iam.sensitive-operation.context-invalidation.service-token`（BFF 直接读取同键，不再单独配置） | 同值，≥32 字节 |

生成：`python3 -c "import base64,secrets;print(base64.urlsafe_b64encode(secrets.token_bytes(32)).rstrip(b'=').decode())"`

> 2026-11-10 起退出改为标准 OIDC（`id_token_hint` + `sid` 绑定），**不需要** `spark-iam.logout-intent.service-token`
> 与 `spark-iam.bff.logout-intent-service-token`；Nacos 残留键可清理，不配也不影响启动。

## 2. 数据库（生产执行前先备份五表）

> **生产是 Kingbase（PostgreSQL 兼容），不是 MySQL**——不能直接执行 dev 的 MySQL 脚本，使用生产专用脚本。

| 脚本 | 关键点 |
| --- | --- |
| `iam-deploy/spark-iam-server/prod/apollo_prod_iam_upgrade.sql` | Kingbase/PG 版一次性脚本；已在临时 PG 导入生产全量验证（幂等两次、无 ERROR）；包含策略列/行、scope、console URN 资源、redirect 修正、SDK 资源/绑定 |
| 生产前端地址 | redirect 修正目标为 **`https://oauth.zjnjzx.com`**（交互前端 `apollo-iam-web` 的 origin），不是 admin 的 `oauth-admin.zjnjzx.com` |
| SDK 消费方 | 默认 `apollo-platform-client`、`AP20261016101`；有其他调用方补 INSERT |
| 表结构差异（踩坑） | 生产 `sys_oauth_scope` 用 `scope_name/scope_type`（无 `display_name/enabled`）、`sys_application_client_scope.auto_approve` 是 `smallint`、`sys_application_client_scope.id` 是 identity（不显式插 id） |
| 绑定租户 | `tenant_id` 必须等于应用租户（勿写死 master） |

校验 SQL：
```sql
SELECT app_id, logout_confirmation_policy FROM sys_application_client_policy;
SELECT resource_indicator, resource_type FROM sys_api_resource;
SELECT app_id, tenant_id, resource_indicator FROM sys_application_resource_binding;
```

## 3. Nacos 配置（spark-iam-server）

| 项 | 要求 |
| --- | --- |
| `spark-iam.admin-boundary.console-resource` / `spark-iam.bff.console-resource` | **`urn:apollo:iam:console`**（两处逐字节一致，与 SQL 资源/master 绑定一致） |
| `spark-iam.interaction-completion` | enabled=true + token + ttl 300 |
| `spark-iam.sensitive-operation.context-invalidation` | enabled=true + token |
| `spark-iam.bff.sensitive-operation-invalidation` | enabled=true + uri=`${spark.iam.deployment.internal-base-uri}/internal/sensitive-operation/context-invalidations` + 同 token |
| `spark-iam.sdk` | enabled=true、enforce-resource=true、resource=`urn:apollo:iam:sdk`（或观察期 false） |
| `spark-iam.authorization-server.endpoints` | 保留 `error: /auth/error` + `additional: [/oauth/registered-resources]`（同一 `endpoints:` 键下，勿写两个 `endpoints:`） |
| `spark.iam.introspection.scope` | 统一只放 `spark-user-iam.yaml`（4 项），`spark-iam-server.yaml` 不重复 |
| `spark.iam.administration.dubbo-consumer-allowlist` | enabled + allowed-consumers（按生产消费方） |
| Cookie 名 | 生产用 `_PROD` 命名，`cookie-secure: true`（HTTPS） |
| `spark.iam.interaction-frontends` | **origin 无尾斜杠**（`isSafeOrigin` 要求 path 为空；带 `/` 启动失败）；生产 `apollo-iam-web` origin = `https://oauth.zjnjzx.com` |
| `browser-origin` / `issuer` | 生产域名，issuer=`${browser-origin}/api` |

## 4. Nacos 配置（apollo-iam-server）

| 项 | 要求 |
| --- | --- |
| `apollo-iam-server-runtime.yaml` | `spark.iam-server.administration.transport: dubbo` |
| **YAML 合法** | 顶层键不可重复（dev 踩坑：`apollo:` 两次 → 整份配置不加载） |
| `apollo.iam-server.enterprise-certification-gate` | enabled=true + service-token=AS interaction-completion token；**必须先开 AS 侧再开本门** |
| `extension-configs` 键名 | `dataId`（SCA 2021.1 的 `Config` 字段是 `dataId`） |
| bootstrap.yml | 不要加 `spark.iam-server.administration` 兜底（配置归 Nacos runtime） |

## 5. 代码侧（已合入分支，发版需确认版本一致）

| 项 | 内容 |
| --- | --- |
| apollo `*AdministrationOperations` 注入 | 全部 `@DubboReference` 字段注入（不能构造器注入——Dubbo 代理不是 Spring bean） |
| 框架构建 | 双 JDK 混合：toolchains（Boot2→JDK8、Boot3→JDK17），Maven 进程用 JDK21 |
| 构建命令 | `cd spark-iam && mvn -DskipTests install`；`cd spark-iam-server && mvn -pl security-crypto,authorization-server,user-web-bff,integrations -am -DskipTests install` |
| 框架测试适配（已修） | `LogoutConfirmationStore` 新签名（claim 6 参 / complete 5 参）需同步 Boot2/Boot3 的 `IamAuthorizationServerWebAutoConfigurationTest`；`RedisOperationConfirmationEvidenceStoreTest` 泛型需显式 `DefaultRedisScript<String>` |

## 6. 发布顺序

```text
1. 备份：五表 + Nacos 配置 + 当前制品
2. SQL：upgrade（改 @console_origin 后执行）→ sdk-resource-binding
3. Nacos：spark-user-iam.yaml → spark-iam-server.yaml → apollo-iam-server-runtime.yaml（先 AS 后 apollo 门）
4. 构建并部署：spark-iam-server → apollo-iam-server
5. 验证：014 §7.9 + 下节清单
```

## 7. 验证清单

| # | 项 | 期望 |
| --- | --- | --- |
| 1 | health | 200，无 ERROR 启动日志 |
| 2 | 策略 | 无 `TRUSTED_INTENT_ALLOWED` 残留；列默认 `CONFIRMATION_NOT_REQUIRED`；master=`CONFIRMATION_REQUIRED`（2026-11-11 裁决），三方默认 `CONFIRMATION_NOT_REQUIRED` |
| 3 | 管理写接口 | 200（不再 403） |
| 4 | 退出 | master 确认页（hint 有效仍需确认）→ 确认后 302 回调；`CONFIRMATION_NOT_REQUIRED` 的 client 带 hint 免确认；无 hint 直连 `/oauth/logout` 返回 `invalid_request` |
| 5 | SDK 面 | 绑定 client 令牌可访问；未绑定 client 拒绝 |
| 6 | 内省 | 协议档案开关生效 |
| 7 | 日志 | 无 `MISSING_BEARER`/`POLICY_DISABLED`/`invalid_target`/`DuplicateKeyException` |

## 8. 回滚

| 项 | 方式 |
| --- | --- |
| 制品 | 回退 spark-iam-server / apollo-iam-server 上一版本 |
| SQL | 策略列/行可保留（不影响旧版本）；资源/绑定可 DELETE |
| Nacos | 发布历史回滚 |
