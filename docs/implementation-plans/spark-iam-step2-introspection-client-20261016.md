# Step 2：OAuth2 introspection client 交付记录

日期：2026-10-16。授权范围：补 Step 1 SQL 注释，然后继续 Step 2；不进入 Step 3。

## 1. 已完成

- Step 1 的 MySQL 0008 三张表保留表 COMMENT，补齐主键与审计字段注释，34 个字段全部有 COMMENT。
- `iam-oauth2-client` 新增 OAuth2IntrospectionClient、请求/响应模型和 RestOperations 实现。
- RFC 7662 POST 表单；可选 hint；复用共享 OAuth2ClientAuthenticator、OAuth2HttpErrorReader、已配置的传输入口。
- 严格校验 active 布尔值；active=true 校验标准字段类型，扩展声明递归复制为不可变集合；inactive 正常返回且丢弃附加声明。
- 4xx OAuth error 保持原生错误契约；其余 HTTP/网络/解析失败拒绝，不返回 inactive。无自动重试、缓存、降级认证或日志输出。
- 接入步骤、示例、错误矩阵和回滚见框架 `docs/07-introspection-client.md`。

## 2. 未完成

未进入 Step 3；未执行目标环境登记或联调；未执行 SQL；未 package/install/deploy、commit、push 或发布。
Step 1 管理 API/启动校验和运行期 resource/audience 贯通继续按原计划后续执行。

## 3. 风险

- 自定义 RestOperations 必须维持共享 HTTPS、禁止重定向、超时和响应上限；默认接入复用 oauth2TokenRestOperations。客户端不重新创建第二套 transport 配置。
- active=true 只代表内省结果，调用方仍需验证 issuer/aud/tenant/sub/scope；不得直接据此放行。
- 本地协议测试不证明真实网络、凭据登记或目标环境验收。
- 宿主出现本轮之外的 shared-kernel/.../QueryLimiter.java 变更及行尾空白，保留原样；未据此改动或重新判定宿主运行基线。

## 4. 下一步

等待用户“继续”后进入 Step 3（SP1-2 revocation client），先复核分支、HEAD、status/diff 和专项方案。

## 5. 实际检查结果

- spark-iam：feat-passkey，HEAD 51e0efb74264cfa7d3cef9819170d9402d530a55；开始 Step 2 时干净。
- spark-iam-server：master，HEAD 1ee607d04bdc24674426dd00dc552611088c2adf；保留 Step 0/1 和其他已有/并发改动。
- 两线 reactor 都实际包含 iam-oauth2-client，执行相同新增 11 项契约测试。
- 代码完成、单测通过、Maven test 生命周期成功；未执行独立 package，未进行目标环境执行、发布或真机验收。

## 6. 变更文件清单

spark-iam（相对仓库根）：

- README.md
- docs/07-introspection-client.md
- docs/implementation-plans/par-and-client-protocol-capability-plan-20261013.md
- iam-oauth2-client/src/main/java/com/github/sparkzxl/iam/oauth2/client/introspection/OAuth2IntrospectionClient.java
- iam-oauth2-client/src/main/java/com/github/sparkzxl/iam/oauth2/client/introspection/OAuth2IntrospectionRequest.java
- iam-oauth2-client/src/main/java/com/github/sparkzxl/iam/oauth2/client/introspection/OAuth2IntrospectionResponse.java
- iam-oauth2-client/src/main/java/com/github/sparkzxl/iam/oauth2/client/introspection/RestTemplateOAuth2IntrospectionClient.java
- iam-oauth2-client/src/main/java/com/github/sparkzxl/iam/oauth2/client/support/OAuth2ClientInfrastructureFactory.java
- iam-oauth2-client/src/test/java/com/github/sparkzxl/iam/oauth2/client/introspection/RestTemplateOAuth2IntrospectionClientTest.java

spark-iam-server：

- scripts/sql/v1/mysql/0008-application-protocol-profile-mysql.sql（只补注释与对应换行）
- docs/implementation-plans/application-protocol-profile-step1-20261016.md
- docs/implementation-plans/spark-iam-overall-implementation-plan-20261015.md
- docs/implementation-plans/spark-iam-step2-introspection-client-20261016.md（本文）

## 7. 验证命令与结果

在 spark-iam 根目录串行运行：

```bash
JAVA_HOME=$(/usr/libexec/java_home -v 1.8) mvn -o test -pl iam-core,iam-authorization-server,iam-client-configuration,iam-oauth2-client,iam-oidc-client,iam-spring-boot2-parent/iam-spring-web,iam-spring-boot2-parent/iam-spring-boot-autoconfigure -am
JAVA_HOME=$(/usr/libexec/java_home -v 21) mvn -o test -pl iam-core,iam-authorization-server,iam-spring-boot3-parent/iam-spring-web-jakarta,iam-spring-boot3-parent/iam-spring-boot3-autoconfigure -am
```

- Boot2：BUILD SUCCESS；逐测试类计数 1900，失败/错误/跳过均 0；42.713 秒。
- Boot3：BUILD SUCCESS；逐测试类计数 1973，失败/错误/跳过均 0；31.730 秒。
- 新增 11 项测试两线通过：post/basic/none、hint、有/无效响应、inactive、401、5xx、畸形错误、超时、重定向、共享 HTTP 策略。
- 首轮测试夹具遗漏现有注册模型必填 tokenEndpoint，修正夹具后通过；未放宽运行期校验。
- 日志：/private/tmp/spark-step2-boot2-final.log、/private/tmp/spark-step2-boot3.log。
- 静态 SQL 检查：三表注释齐全；字段数 10/13/11，均有 COMMENT。
- 框架 git diff --check 通过；宿主本轮指定文件 diff 检查通过。宿主全量检查仍报告无关 QueryLimiter.java 行尾空白。
- 宿主仅改 SQL 注释及文档，未重跑宿主 Java 测试；Step 1 的历史验证记录不视为本轮重新验证。

## 8. 未决事项及影响

本 Step 无需新增决策。客户端采用显式组合方式，不新增自动配置 bean 或默认远程调用。
专用 client 登记、trusted-callers、扩展字段与受信范围策略按 Step 9 执行，当前框架模型仅保留扩展字段，不引入宿主策略。
已有数据库若已建表，本次 CREATE IF NOT EXISTS 不会修改存量注释；须在获得数据库操作授权后另行安排注释同步迁移。
