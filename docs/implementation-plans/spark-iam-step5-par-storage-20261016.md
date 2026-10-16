# Step 5：PAR request_uri 存储交付（2026-10-16）

## 1. 已完成

SP2-1 本地代码和测试完成。新增 Web 无关 Store、不可变授权快照、可信恢复绑定、内存测试实现及 Redis Lua 适配。支持一次性消费、错误 caller 不烧毁合法引用、恢复预算与新引用同槽原子提交。预算不因引用过期、未访问或响应丢失返还。

用户确认配置默认 60 秒、10～300 秒，键 spark-iam.authorization-server.par.request-uri-ttl-seconds；Boot2/Boot3 绑定及启动验证路径覆盖非法整数/范围。配置不会自动启用能力。接入步骤、示例、错误及回滚见 [存储指南](../../../spark-iam/docs/09-par-request-uri-storage.md)。

## 2. 未完成

HTTP PAR、Discovery、authorize 消费、旧 Recovery 桥接及 BFF 接入分属 Step 6～8，未提前实施。未执行真实 Cluster/Sentinel 故障切换、目标环境操作、制品打包或发布。

## 3. 风险

后续桥接必须只登记已验证且原预算未用的恢复源，并继承原 lineage、截止时间及预算，不能从浏览器 token 现场新建恢复链。Lua 保证命令隔离，不提供任意错误的事务回滚；Redis 故障切换耐久性需要部署策略与目标验收。内存实现不得作为生产降级。

## 4. 下一步

停止于 Step 5。用户回复“继续”后进入 Step 6，实现 POST /oauth/par、认证、Discovery 与 HTTP 错误契约。

## 5. 实际检查结果

spark-iam：feat-passkey，HEAD 51e0efb74264cfa7d3cef9819170d9402d530a55。
spark-iam-server：master，交付前 HEAD 81d9be4051b50b87095a095cbe0512cc00e59215；期间检测到并发工作推进 HEAD，已有用户/应用/架构测试等改动均保留。

真实 Redis 7.2.7 在 /private/tmp 临时源码构建，仅测试启动独立回环进程，持久化关闭，两个连接工厂模拟多实例。12 项集成测试覆盖 32 并发、绑定、过期、重放、重签竞态、键类型故障、响应丢失和载荷边界；Lettuce 槽算法验证同槽。没有操作外部 Redis。

## 6. 变更文件清单

spark-iam 本步文件：

- `README.md`
- `docs/09-par-request-uri-storage.md`
- `iam-authorization-server/src/main/java/com/github/sparkzxl/iam/server/configuration/AuthorizationServerSettings.java`
- `iam-authorization-server/src/main/java/com/github/sparkzxl/iam/server/configuration/AuthorizationServerSettingsValidator.java`
- `iam-authorization-server/src/main/java/com/github/sparkzxl/iam/server/par/InMemoryPushedAuthorizationRequestStore.java`
- `iam-authorization-server/src/main/java/com/github/sparkzxl/iam/server/par/IssuedPushedAuthorization.java`
- `iam-authorization-server/src/main/java/com/github/sparkzxl/iam/server/par/ParStoreSupport.java`
- `iam-authorization-server/src/main/java/com/github/sparkzxl/iam/server/par/PushedAuthorizationRequest.java`
- `iam-authorization-server/src/main/java/com/github/sparkzxl/iam/server/par/PushedAuthorizationRequestStore.java`
- `iam-authorization-server/src/main/java/com/github/sparkzxl/iam/server/par/RecoveryParBinding.java`
- `iam-authorization-server/src/test/java/com/github/sparkzxl/iam/server/par/InMemoryPushedAuthorizationRequestStoreTest.java`
- `iam-redis/src/main/java/com/github/sparkzxl/iam/redis/par/RedisPushedAuthorizationRequestStore.java`
- `iam-redis/src/main/resources/com/github/sparkzxl/iam/redis/par/bind-recovery.lua`
- `iam-redis/src/main/resources/com/github/sparkzxl/iam/redis/par/consume.lua`
- `iam-redis/src/main/resources/com/github/sparkzxl/iam/redis/par/issue.lua`
- `iam-redis/src/main/resources/com/github/sparkzxl/iam/redis/par/register-recovery.lua`
- `iam-redis/src/test/java/com/github/sparkzxl/iam/redis/par/RedisPushedAuthorizationRequestStoreIntegrationTest.java`
- `iam-spring-boot2-parent/iam-spring-boot-autoconfigure/src/test/java/com/github/sparkzxl/iam/spring/boot/autoconfigure/server/ParPropertiesBindingTest.java`
- `iam-spring-boot3-parent/iam-spring-boot3-autoconfigure/src/test/java/com/github/sparkzxl/iam/spring/boot3/autoconfigure/server/ParPropertiesBindingTest.java`
- `iam-web-core/src/main/java/com/github/sparkzxl/iam/spring/web/server/configuration/AuthorizationServerConfigurationSettings.java`

spark-iam-server 仅文档：

- `docs/implementation-plans/spark-iam-step5-par-storage-20261016.md`
- `docs/implementation-plans/spark-iam-overall-implementation-plan-20261015.md`
- `docs/implementation-plans/iam-admission-par-host-plan-20261013.md`
- `docs/implementation-plans/par-recovery-r07-contract-step4-20261016.md`

## 7. 验证命令与结果

工作目录 spark-iam，串行执行，全部离线。Boot2 在指定 reactor 加入本步修改的 iam-redis：

```sh
JAVA_HOME=$(/usr/libexec/java_home -v 1.8) mvn -o test -pl iam-core,iam-authorization-server,iam-client-configuration,iam-oauth2-client,iam-oidc-client,iam-redis,iam-spring-boot2-parent/iam-spring-web,iam-spring-boot2-parent/iam-spring-boot-autoconfigure -am -Dspark.test.redis-server=/private/tmp/redis-7.2.7/src/redis-server
JAVA_HOME=$(/usr/libexec/java_home -v 21) mvn -o test -pl iam-core,iam-authorization-server,iam-spring-boot3-parent/iam-spring-web-jakarta,iam-spring-boot3-parent/iam-spring-boot3-autoconfigure -am -Dspark.test.redis-server=/private/tmp/redis-7.2.7/src/redis-server
```

Boot2：BUILD SUCCESS，1999 项，失败/错误/跳过均为 0，40.135 秒；日志 /private/tmp/spark-step5-boot2.log。
Boot3：BUILD SUCCESS，2004 项，失败/错误/跳过均为 0，34.177 秒；日志 /private/tmp/spark-step5-boot3.log。
两线均实际运行 Redis 12 项、配置绑定 2 项测试；公共内存 Store 5 项。配置测试验证 Binder 和启动所用 Validator，未启动完整宿主。

实际 Redis 测试发现并修复 fluent 快照序列化及 Lua nil 在 MULTI 结果中的映射问题，未放宽校验。宿主本步仅改文档，未重跑其 Java reactor。mvn test 成功不代表 package、发布或目标环境验收。

## 8. 未决事项及影响

TTL 与拓扑已由用户确认，无本步阻塞。par_storage_unavailable 的 HTTP 状态/响应映射由 Step 6 完成；非强制 PAR 客户端旧恢复链退役范围在 Step 7 接线前明确。真实拓扑故障切换证据仍待部署验收，不将同槽静态证据等同于 Cluster 运行验收。未 commit、push、install、发布、改 Nacos 或执行迁移。
