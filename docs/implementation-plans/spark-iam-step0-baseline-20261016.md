# SparkIAM Step 0 基线核对（2026-10-16）

状态：**Step 0 已通过；2026-10-16 用户确认资源 URI 全局唯一后进入 Step 1**。仅本地检查；未提交、发布、执行 SQL、修改 Nacos 或操作外部环境。

## 仓库基线

| 仓库 | 分支 | HEAD | 检查前状态 |
| --- | --- | --- | --- |
| spark-iam | feat-passkey | 51e0efb74264cfa7d3cef9819170d9402d530a55 | 干净 |
| spark-iam-server | master | 1ee607d04bdc24674426dd00dc552611088c2adf | 干净 |

已读取总体方案、协议面专项方案、PAR 宿主专项方案和双仓库 AGENTS；加载 java-development-guide。
核对了 ApplicationServiceImpl、ApplicationMapper、ApplicationClientPolicy 的实体/Mapper/仓储、
RegisteredClientSnapshotQuery、ClientProtocolSnapshotCache、迁移 manifest 与对应契约测试。
目前 APP-PROFILE/resource 三表尚无实现；Application 管理子域为实施落点。
MySQL 脚本当前执行序号到 0007；新增脚本必须同时登记 manifest 并更新契约测试。

## 冻结口径的文档修正

- 总体方案 WS2.BFF：recovery_token 仅作为 PAR 扩展参数，在 PAR 阶段绑定并消费；浏览器仅带 client_id + request_uri。
- 协议面专项：统一 introspection-only 名称，保留 JWT token 格式，本期不实现 opaque 第二格式。
- 未改变 R-07、profile 或其他冻结决策。

## 测试基线

在对应仓库根目录执行以下命令（JAVA_HOME 分别选择本机 JDK 8、21、8）：

```bash
# spark-iam / JDK 8
mvn -o test -pl iam-core,iam-authorization-server,iam-client-configuration,iam-oauth2-client,iam-oidc-client,iam-spring-boot2-parent/iam-spring-web,iam-spring-boot2-parent/iam-spring-boot-autoconfigure -am
# spark-iam / JDK 21；必须与 Boot2 串行运行，避免共享 target 冲突
mvn -o test -pl iam-core,iam-authorization-server,iam-spring-boot3-parent/iam-spring-web-jakarta,iam-spring-boot3-parent/iam-spring-boot3-autoconfigure -am
# spark-iam-server / JDK 8
mvn -o test -pl authorization-server -am
```

| 检查 | 结果 |
| --- | --- |
| spark-iam Boot2 | BUILD SUCCESS，退出码 0 |
| spark-iam Boot3 串行重跑 | BUILD SUCCESS，退出码 0 |
| spark-iam-server 初次基线 | BUILD FAILURE，退出码 1；authorization-server 1522 项，3 failures、2 errors、5 skipped |
| spark-iam-server 修复后复跑 | BUILD SUCCESS，退出码 0；authorization-server 1522 项，0 failures、0 errors、5 skipped |
| git diff --check | 通过 |

初次误将框架双线并发运行，Boot3 在 iam-core 遇到 Surefire booter JAR 不可访问；该次结果无效，
以上采用 Boot2 完成后的 Boot3 串行重跑结果。未调整测试或实现绕过失败。

## 初次测试阻塞及本轮关闭结果

1. AuthenticationMapperTenantContractTest.everyKnownAccessPathIsRegisteredWithABindingEntryPoint：
   /admin/personal/passkeys/** 与 /admin/personal/verification-credentials/** 的绑定入口说明为空。
2. SsoSessionEffectTest：applyCreateCreatesSessionAndWritesCookie、applyCreateUsesServerValidatedRememberMeLifetime
   出现 PotentialStubbingProblem；生产代码调用 SsoSessionService.create 的新重载，测试仍 stub 旧重载。
   applyCreateRevokesOnCookieWriteFailure 的 revoke 验证也未满足。
3. AuthorizationInteractionControllerContextBindingTest.resumeCreatesSsoSessionOnlyAfterTheInteractionCompletes：
   测试验证三参数 applyCreate，实际调用四参数重载。

以上为初次检查时的既有失败。用户回复“继续”后核实并关闭：

- SpringWebConfiguration 把 IamAdminBearerInterceptor 注册到全部 /admin/**，拦截器校验 Bearer 后经 OauthContextManager 绑定可信上下文、完成请求后关闭 scope；补齐两条路径的既有绑定说明。
- SsoSessionEffect 已使用携带因子证据的 SsoSessionService.create(identity, factorEvidence, lifetime)；把对应三个测试的旧重载 stub 对齐新重载，保留 Cookie 写失败 revoke 补偿断言。
- 控制器仅在交互完成时调用四参数 applyCreate；测试改为验证空证据集合和空生命周期，保留完成后建会话断言。
- 没有修改运行时、放宽认证或上下文校验。原标准 Maven 命令全量复跑成功。

## Step 1 数据契约澄清记录

总体方案 §10.2 定义“平台/租户可维护的资源目录”，但未明确 URI 的唯一性和跨租户可见范围。
两种方案会产生不同唯一键和目录/绑定校验，不能在本轮擅自选择：

1. resource URI 全局唯一，目录记录所属租户，平台资源可供租户绑定；
2. resource URI 按租户唯一，允许不同租户登记相同 URI。

用户已确认方案 1，并确认平台资源可共享、租户私有资源限所属租户绑定。此项已关闭。
不变的冻结边界仍是服务端资源目录 + 应用绑定、前端不写死、运行期按可信快照校验。

## 后续实际执行清单（未执行）

测试基线已通过、上述数据契约已明确，按用户队列逐步执行：

1. APP-PROFILE：先补数据契约/失败路径测试；MySQL 三表与默认 seed、实体/仓储/可信只读契约；新增应用默认登记；管理 API 契约、版本失效、预检及回滚说明。仅准备脚本，不执行迁移。
2. introspection client：复用客户端认证和 transport policy，补 RFC 7662 契约及失败测试。
3. revocation client：RFC 7009，包含未知 token 的成功语义。
4. R-07 状态机与接口：PAR 阶段消费 recovery_token，冻结预算和失败矩阵。
5. request_uri 存储：TTL、一次性消费、并发和跨 client 拒绝。
6. PAR 端点：认证、Discovery、错误契约与正负向矩阵。
7. authorize 消费 request_uri：interaction/Consent/MFA/Recovery 回归。
8. BFF PAR：client_secret_post、生产 Redis 启动约束、双线和恢复链测试。
9. 受信 introspection client：登记说明、Nacos 配置指南和字段消费契约；不改目标配置。
10. 协议面与 audience：部署能力配置、启动校验、数据库绑定到快照、JWKS/Discovery 和 introspection 策略。
11. WS9：补齐已交付能力的步骤、示例、错误、回滚和可编辑 drawio。
12. OSS none：先确认外部仓库访问与发布授权；未授权不跨仓库、不 deploy、不改环境。

每步结束后停止。步骤 1 的建表/seed/API 契约尚未产出；以上清单不构成实现完成证据。
