# SparkIAM-only 协议栈

> 说明：本文档写在服务独立拆分之前，正文中的 `scripts/sql/spark-iam-migration/**`（0019–0049 等旧编号）已随旧脚本集废弃；当前脚本口径为 `scripts/sql/v1/`（执行顺序见 `scripts/sql/v1/execution-manifest.json`），Kingbase 库由 MySQL 结构一次性重建，不再维护第二方言脚本。

状态：JAP OAuth/OIDC 协议栈已移除，服务只提供 SparkIAM。

`/oauth/authorize`、`/oauth/token`、`/.well-known/openid-configuration` 和
`/.well-known/jwks.json` 由 SparkIAM Servlet Filter 提供。旧 JAP Controller、
JAP 协议上下文、令牌服务和全局协议拦截器均不再装配，也没有旧路径转发或回退。
原 JAP/JustAuth 社交 provider 执行链也已下线；现存社交配置记录仅保留给后续
SparkIAM 社交认证适配使用，不会参与当前登录流程。

`bootstrap.yml` 与 `bootstrap-local.yml` 默认启用：

```yaml
spark-iam:
  enabled: true
```

## 客户端迁移路线图

`/oauth/token` 保持为唯一的外部协议入口；不能以 Dubbo 替换标准 OAuth 协议端点。标准
`password` grant 已移除。密码/CA 兼容仅可通过受控机密客户端的
`extension_password` 与 `ca` 扩展 grant 实现，生产验收与逐应用收敛见
[密码/CA 扩展授权生产验收计划](../implementation-plans/password-ca-extension-grant-production-validation.md)。

客户端注册数据迁移仅可执行统一的
`0002-spark-iam-integration-mysql.sql`（旧脚本集已废弃）（PostgreSQL/KingbaseES 使用
`0002-spark-iam-integration-kingbase.sql`（旧脚本集已废弃））：`master`
迁移为机密 BFF Client，其他应用迁移为 `server`，只有 `apollo-auth-server` 获得
`extension_password` 与 `ca` 扩展授权。不得恢复或执行已移除的历史客户端规范化脚本。

## 外部 interaction 页面

静态页面配置（`spark-iam.authorization-server.pages.*`）已移除。页面地址由宿主扩展点
`AuthorizationInteractionPageResolver`（Apollo 实现为 `TenantInteractionPageUrlResolver`）
按前端登记表与租户绑定解析；未承接或缺少可信 `client_id` 时返回 `null`，框架保留内置交互行为。

Renderer 仅向可信页面传递 `interaction_id`、`csrf_token` 及 MFA 展示参数。浏览器
不得提交 OAuth client、redirect URI、scope、state、subject 或 client secret；交互
Controller 仅接受保存的 interaction 所需的动作字段。

## 运行前验收

1. SparkIAM 登录、同意、拒绝、MFA、PKCE callback 与 `/admin/**` 用户 Bearer 回归通过。
2. 旧 `/oauth/login/*`、`/oauth/confirm/*`、`/oauth/callback/*`、`/oauth/pkce/*`、
   `/oauth/logout` 与 JAP token/revoke 路径均返回未映射响应。
3. issuer、受管 JWK 和 Redis authorization/interaction/MFA store 已配置并验收。

当前聚焦验证：

```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/zulu-8.jdk/Contents/Home \
  mvn -q test -pl authorization-server -am \
  -Dtest="SparkIamAuthorizationServerAssemblyTest,SpringWebConfigurationIntegrationTest,AuthorizationInteractionControllerTest,AdministrationCredentialVerificationAuthenticatorTest" \
  -Dsurefire.failIfNoSpecifiedTests=false -DforkCount=0
```
