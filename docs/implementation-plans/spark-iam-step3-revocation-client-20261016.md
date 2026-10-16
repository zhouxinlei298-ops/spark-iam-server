# Step 3：OAuth2 revocation client 交付记录

日期：2026-10-16。范围仅 SP1-2；不进入 R-07 状态机实现。

## 1. 已完成

框架 iam-oauth2-client 新增 OAuth2RevocationClient、OAuth2RevocationRequest、OAuth2RevocationResponse、RestTemplateOAuth2RevocationClient；基础设施工厂增加创建入口。
复用 OAuth2ClientAuthenticator、OAuth2HttpErrorReader 和调用方的共享受控 RestOperations，不依赖宿主或授权服务器类型。

- RFC 7009 POST 表单，token 必填，hint 可选；未知 hint 原样传递。
- 仅 HTTP 200 返回无状态成功应答；成功响应体用 Void 忽略，不依赖 JSON。
- 未知、重复撤销的令牌由服务端返回同样 200；客户端不能推断此前有效性。
- 4xx 原生 OAuth 错误保持原生字段，非协议 HTTP/网络失败抛出 oauth2_revocation_request_failed。
- 无自动重试、缓存、本地令牌存储修改、日志或认证降级；不保留原始 HTTP 异常 cause。
- 使用步骤、示例、默认传输约束、失败矩阵和回滚见框架 docs/08-revocation-client.md。

## 2. 未完成

未执行独立 package/install/deploy、commit、push、数据库迁移、Nacos 修改、目标环境登记/验收或真实令牌撤销。Step 4 未开始。

## 3. 风险

HTTP 200 表示端点按 RFC 7009 应答，不能证明令牌此前存在或跨资源服务器即时失效。超时可能发生在服务端已处理后，不能报告确定撤销成功。自定义 RestOperations 必须保留共享 HTTPS、禁止重定向、超时、响应上限，不能使用不受控传输。

## 4. 下一步

等待用户“继续”后进入 Step 4（SP2-0）：按冻结 §10.1 落地 R-07 状态机和接口契约；本步不提前实现。

## 5. 实际检查结果

spark-iam：feat-passkey，HEAD 51e0efb74264cfa7d3cef9819170d9402d530a55；保留 Step 2 未提交文件。
spark-iam-server：master，HEAD 1ee607d04bdc24674426dd00dc552611088c2adf；保留 Step 0/1/2、实体修正及其他并发工作区改动，包括 UserServiceImpl、其测试与 QueryLimiter；本步只回填计划/交付文档。

## 6. 本步变更文件清单

spark-iam（相对仓库根）：

- iam-oauth2-client/src/main/java/com/github/sparkzxl/iam/oauth2/client/revocation/OAuth2RevocationClient.java
- iam-oauth2-client/src/main/java/com/github/sparkzxl/iam/oauth2/client/revocation/OAuth2RevocationRequest.java
- iam-oauth2-client/src/main/java/com/github/sparkzxl/iam/oauth2/client/revocation/OAuth2RevocationResponse.java
- iam-oauth2-client/src/main/java/com/github/sparkzxl/iam/oauth2/client/revocation/RestTemplateOAuth2RevocationClient.java
- iam-oauth2-client/src/main/java/com/github/sparkzxl/iam/oauth2/client/support/OAuth2ClientInfrastructureFactory.java
- iam-oauth2-client/src/test/java/com/github/sparkzxl/iam/oauth2/client/revocation/RestTemplateOAuth2RevocationClientTest.java
- docs/08-revocation-client.md
- README.md
- docs/implementation-plans/par-and-client-protocol-capability-plan-20261013.md

spark-iam-server：

- docs/implementation-plans/spark-iam-overall-implementation-plan-20261015.md
- docs/implementation-plans/spark-iam-step3-revocation-client-20261016.md（本文）

## 7. 验证命令与结果

在 spark-iam 根目录使用对应 JDK 串行运行：

```bash
JAVA_HOME=$(/usr/libexec/java_home -v 1.8) mvn -o test -pl iam-core,iam-authorization-server,iam-client-configuration,iam-oauth2-client,iam-oidc-client,iam-spring-boot2-parent/iam-spring-web,iam-spring-boot2-parent/iam-spring-boot-autoconfigure -am
JAVA_HOME=$(/usr/libexec/java_home -v 21) mvn -o test -pl iam-core,iam-authorization-server,iam-spring-boot3-parent/iam-spring-web-jakarta,iam-spring-boot3-parent/iam-spring-boot3-autoconfigure -am
```

最终结果（逐测试类汇总）：

- Boot2/JDK8：BUILD SUCCESS，1912 项，失败/错误/跳过均 0，43.657 秒。
- Boot3/JDK21：BUILD SUCCESS，1985 项，失败/错误/跳过均 0，31.520 秒。
- 两线均执行相同新增 12 项撤销测试，全部通过；reactor 均实际包含 iam-oauth2-client。
- 日志：/private/tmp/spark-step3-boot2-final.log、/private/tmp/spark-step3-boot3.log。
- 代码完成、单测通过、Maven test 生命周期成功；未执行独立 package 或发布。

首轮实现方法名未对齐接口，编译失败后修正为 revoke；未放宽校验或测试。
新增 12 项测试覆盖认证矩阵、hint、未知/重复撤销、成功响应体忽略、原生错误、非 200、超时、构造校验和共享 HTTP 策略。
新增源文件与文档空白检查通过；框架 git diff --check 通过。
本步宿主无运行时代码变更，不重复执行宿主 Java 测试；历史宿主测试结果不作为本步新证据。

## 8. 未决事项及影响

本步无新增决策阻塞。专用 client 登记、受信 introspection 策略和真实环境操作仍按后续 Step 和授权执行。
代码/本地测试不代表发布或真实服务器撤销验收。
