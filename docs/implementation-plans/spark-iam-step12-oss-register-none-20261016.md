# Step 12：`oss.register: none`（WS8 方案 A，2026-10-16）

范围：总体方案 §3 WS8（SP8-1～SP8-4）与 §10.8 已定稿的方案 A，并补齐 WS9 的 SP9-5 交付物。
本轮触及两个仓库：`sparkzxl-framework/sparkzxl-oss`（框架侧，纯加法，**未 commit、未 deploy**）与
`spark-iam-server`（消费侧文档 + 一个边界测试）。

## 1. 已完成

### 1.1 前置核查

- 相邻框架仓库 `/Users/zhouxinlei/IdeaProjects/sparkzxl-framework` 在工作区内且可读；`sparkzxl-oss` 五个模块齐全。
- 框架仓库当前 HEAD `609ca898`，工作区已有他人改动 `sparkzxl-mybatis-starter/.../BlockAttackSelectInnerInterceptor.java`（已暂存+已修改）与未跟踪 `.idea/`：**本轮完全未触碰**。
- 复核 §9.1 的关键结论：`OssAutoConfiguration` 构造器只需「`register` 非空」与「yaml 模式 `configs` 非空」两条校验，
  `NONE` 天然通过，因此无需改动构造器；`AbstractOssConfigProvider.loadConfigurationList()` 只做列表校验，空列表合法。

### 1.2 SP8-1 框架侧（方案 A，纯加法）

| 文件 | 改动 |
| --- | --- |
| `RegisterMode.java` | 新增 `NONE`（含语义与「不回落任何静态来源」的说明） |
| `RejectingOssConfigProvider.java`（新） | `load()` 抛 `IllegalStateException(REJECTION_MESSAGE)`；`list()` 返回空列表 |
| `OssAutoConfiguration.java` | 新增 `@ConditionalOnProperty(oss.register=none)` 的 `OssConfigProvider` Bean；其余分支与校验未动 |
| `RejectingOssConfigProviderTest.java`（新，core） | 4 项：拒绝信息稳定、`null` clientId 同样拒绝、列表为空、拒绝信息不含目标/凭据/`=` |
| `OssAutoConfigurationRegisterModeTest.java`（新，starter） | 5 项装配矩阵：`none` 装配成功且工厂照旧、缺 `register` 仍 fail-fast、yaml 空 `configs` 仍 fail-fast、`jdbc` 不变、`none`+`enabled=false` 不装配 starter |
| `sparkzxl-oss-starter/pom.xml` | 仅新增测试依赖 `junit` 4.13.2、`spring-boot-test`、`assertj-core`（版本由 spring-boot-dependencies 2.7.18 管理） |

安全与兼容：拒绝型 provider 不读环境变量/Nacos/文件、不回退默认客户端；不新增凭据落日志/响应路径；
`register` 缺失与 yaml 空 `configs` 的错误信息保持原文；版本仍为 `2.0.1-SNAPSHOT`（§9.4 结论）。

### 1.3 SP8-2 消费侧

- 配置迁移（`spark-iam-server.yaml`：`oss.register: none`、删除 `configs` 与占位凭据）**未执行**——该节点在 dev Nacos，
  属环境操作；已在指南中给出精确 diff、备份要求（md5 / Last-Modified）与失败矩阵。
- 依赖升级验证已执行：框架 `mvn -o install -f sparkzxl-oss/pom.xml -DskipTests` 后，宿主
  `mvn -o test -pl authorization-server,user-web-bff -am` 全绿（`authorization-server` 1594 项、`user-web-bff` 168 项，0 失败 0 错误）。
- 新增宿主边界测试 `authorization-server/src/test/java/org/apollo/oauth/architecture/OssRegisterNoneContractTest.java`：
  ① 断言框架快照确实提供 `RegisterMode.NONE` 与 `RejectingOssConfigProvider`（守住“先升 jar 再改配置”的顺序硬约束）；
  ② 扫描 `org.apollo.oauth`，断言没有任何 `@Bean` 方法返回 `OssExecutorFactoryContext`（守住“宿主不另建第二套 factory”，
  即方案 B 不得悄悄回流）。

### 1.4 SP9-5 文档与图示

- 指南 [docs/guides/oss-register-none.md](../guides/oss-register-none.md)：前置条件、框架改动清单、六步执行顺序、
  配置 diff、运行验收、错误矩阵、回滚（含 SNAPSHOT 就地覆盖的定位方式与 jar 摘要）、验证命令、未完成项。
- 机制图 `docs/diagrams/oss-register-none-startup-order.drawio`（+ PNG/SVG）：框架改动→测试→本地 install→
  依赖验证→Nacos 迁移→启动验收的顺序，含“顺序颠倒”“静态加载拒绝”两个失败出口与回滚路径。
- 索引回写：`docs/guides/README.md`（SP9-5 状态改为已完成本地、门禁第 2 条覆盖 SP9-1～SP9-5）、
  `docs/diagrams/README.md`（登记新图）、总体方案（WS8 状态段、SP8-1～SP8-4 行、§11 第 10/11 项状态）。

## 2. 未完成

1. **框架仓库未 commit、未 deploy**：改动已落地工作区；提交与 deploy 到 hznexus 属外部动作，需单独授权。
2. **dev Nacos 配置迁移未执行**（SP8-3 前半）：未授权环境操作，本轮只交付精确 diff 与备份要求。
3. **真实运行验收未做**（SP8-3 后半）：`/actuator/health`、`/actuator/beans`、桶检查状态机、附件链回归需在授权环境重启后确认。
4. **方案 B 未实现也不启用**：SP8-4 保持不启用；A 已本地落地，无需过渡形态。

## 3. 风险

1. **SNAPSHOT 就地覆盖**：三个消费方（`spark-iam-server`、`apollo-user-center`、`apollo-iam-server`）共用 `2.0.1-SNAPSHOT`。
   未配置 `register: none` 的服务行为不变，但覆盖发生在共用本地仓库；本轮已记录安装后新 jar 的 sha256 供版本定位；未保存覆盖前旧 jar，摘要不能作为旧版恢复备份
   （core `f5f62c4d…c3cd6`、starter `413c2053…2f804`）。团队/CI 场景若要走 Nexus，需在同一窗口协调。
2. **顺序风险**：旧 jar 没有 `NONE`，先改配置会让服务直接启动失败；已由指南首条前置条件与新增边界测试双重守住。
3. **构建竞态**：本轮第一次宿主 reactor 运行出现大面积 `NoClassDefFoundError`，失败后检查发现 `authorization-server/target` 产物缺失；原样重跑全绿。
   IDE 重建或并发构建只是可能原因，未取得进程证据，不能据此确定归因。
   后续在同一工作区跑 reactor 前应确认没有 IDE 构建或第二个 Maven 进程。
4. 文档已写明 `register: none` + `oss.enabled: false` 的组合语义；若宿主强行关闭 starter 又需要工厂，
   表现为启动期缺 bean 失败，属预期而非缺陷。

## 4. 下一步

1. 请确认是否授权：① 框架仓库提交（`sparkzxl-oss` 纯加法改动）；② deploy 到 hznexus；③ dev Nacos 配置迁移与重启验收。
   三项互相独立，可分开授权。
2. 授权后按指南 §3 执行 ⑤⑥ 步，并回填运行验收证据（health/beans/桶检查/附件链）。
3. WS8 收口后，仍须逐项核对总体方案，包括 profile 写 API、standard profile 全库启动校验及 WS5/6/7 待办；不得将剩余工作统称为环境验收。

## 5. 实际检查结果

- 框架：`mvn -o test -f sparkzxl-oss/pom.xml` → BUILD SUCCESS，core 32 / minio 4 / rustfs 5 / starter 5 全绿（日志 `/private/tmp/spark-step12-fw-oss.log`）。
  说明：先前用 `-pl sparkzxl-oss -am` 只构建了空聚合 POM（2 个模块），改用 `-f sparkzxl-oss/pom.xml` 才展开五个子模块。
- 本地安装：`mvn -o install -f sparkzxl-oss/pom.xml -DskipTests` → BUILD SUCCESS；
  `unzip -l` 确认 `sparkzxl-oss-core-2.0.1-SNAPSHOT.jar`（17:17）含 `RejectingOssConfigProvider.class` 与更新后的 `RegisterMode.class`。
- 宿主：`mvn -o test -pl authorization-server,user-web-bff -am` → BUILD SUCCESS（`authorization-server` 1594 项，5 skipped；
  `user-web-bff` 168 项，2 skipped；日志 `/private/tmp/spark-step12-host2.log`）。
- 边界测试：`-Dtest=OssRegisterNoneContractTest` → 2 项通过（日志 `/private/tmp/spark-step12-ossguard.log`）。
- 图：`oss-register-none-startup-order.drawio` 校验 0 warning，PNG 目检四项通过，连接线无交叉（跨行连线使用显式 `mxPoint` 走廊）。
- 未做的动作也记录在案：未 commit 框架仓库、未 deploy、未改 Nacos、未重启任何服务、未执行数据库迁移。

## 6. 变更文件清单

框架仓库 `sparkzxl-framework`（**未提交**）：

- 改：`sparkzxl-oss/sparkzxl-oss-core/src/main/java/com/github/sparkzxl/oss/enums/RegisterMode.java`
- 改：`sparkzxl-oss/sparkzxl-oss-starter/src/main/java/com/github/sparkzxl/oss/config/OssAutoConfiguration.java`
- 改：`sparkzxl-oss/sparkzxl-oss-starter/pom.xml`（仅测试依赖）
- 新：`sparkzxl-oss/sparkzxl-oss-core/src/main/java/com/github/sparkzxl/oss/provider/RejectingOssConfigProvider.java`
- 新：`sparkzxl-oss/sparkzxl-oss-core/src/test/java/com/github/sparkzxl/oss/provider/RejectingOssConfigProviderTest.java`
- 新：`sparkzxl-oss/sparkzxl-oss-starter/src/test/java/com/github/sparkzxl/oss/config/OssAutoConfigurationRegisterModeTest.java`

宿主仓库 `spark-iam-server`：

- 新：`authorization-server/src/test/java/org/apollo/oauth/architecture/OssRegisterNoneContractTest.java`
- 新：`docs/guides/oss-register-none.md`
- 新：`docs/diagrams/oss-register-none-startup-order.drawio` / `.png` / `.svg`
- 新：`docs/implementation-plans/spark-iam-step12-oss-register-none-20261016.md`（本文件）
- 改：`docs/guides/README.md`、`docs/diagrams/README.md`、`docs/implementation-plans/spark-iam-overall-implementation-plan-20261015.md`

## 7. 验证命令与结果

```sh
cd <sparkzxl-framework>
JAVA_HOME=$(/usr/libexec/java_home -v 1.8) mvn -o test -f sparkzxl-oss/pom.xml          # SUCCESS：46 项
JAVA_HOME=$(/usr/libexec/java_home -v 1.8) mvn -o install -f sparkzxl-oss/pom.xml -DskipTests  # SUCCESS

cd <spark-iam-server>
JAVA_HOME=$(/usr/libexec/java_home -v 1.8) mvn -o test -pl authorization-server,user-web-bff -am   # SUCCESS
JAVA_HOME=$(/usr/libexec/java_home -v 1.8) mvn -o test -pl authorization-server -am -Dtest=OssRegisterNoneContractTest  # 2 项通过

python3 <skills>/anthropic-diagram/scripts/validate_drawio.py docs/diagrams/oss-register-none-startup-order.drawio  # 0 warning
```

## 8. 未决事项及影响

1. 框架提交与发布未授权 → 现在只有本机能消费新能力；团队环境仍无法构建 `register: none` 的配置（会启动失败）。
2. dev Nacos 未清理 → 占位凭据仍留在配置中心，目标（Nacos 无静态存储/凭据）未达成；但托管运行路径不受影响。
3. 运行验收未做 → “配置改为 none 后服务真的起得来、桶检查与附件链正常”尚无环境证据，不得对外声明完成发布。
4. 方案 B 的边界靠测试守护而非审计 → 若后续有人为临时排障而关闭 starter 自建工厂，`OssRegisterNoneContractTest`
   会在 CI 中失败，需按新决策显式调整测试并留下记录，而不是静默通过。

## 9. 2026-10-17 本地连接 dev 配置启动验证

授权范围：本机加载 dev YAML 并验证；不 deploy、不修改远程 Nacos、不提交框架仓库。

### 9.1 实际结果与证据边界

- JDK 8：`mvn -o package -pl authorization-server -am -DskipTests` 成功；此命令不代表本轮重新运行单测。
  日志 `/private/tmp/spark-step12-local-package.log`。
- 原始产物连接 dev Nacos 后成功启动，但远程 `oss.register=yaml` 优先于命令行 `none`，
  实际仍为 `YamlOssConfigProvider`，不能作为 none 验收证据。
- 只读下载 dev 的六份 shared YAML 与 `spark-iam-server.yaml`，合并为权限 0600 的临时副本；
  将副本 OSS 段替换为 `enabled: true / register: none`，完全移除 configs；远程配置未作显式修改。
- Spring Cloud 3.1.8 的 bootstrap marker 使 `spring.cloud.bootstrap.enabled=false` 无法禁用 bootstrap。
  为隔离远程属性覆盖，从临时启动副本中仅移除 `spring-cloud-starter-bootstrap-3.1.8.jar`，
  显式加载原有 bootstrap/dev/mybatis/knife4j 配置，保留 NacosConfigManager 与 dev 依赖。
  仓库 POM 与原始构建产物未改；**此副本仅用于本地隔离验证，不是可发布构件**。
- 最终日志 `/private/tmp/spark-step12-local-dev-startup10.log`：`Started IamServerApplication`；无启动失败。
  `/actuator/beans` 确认 `RejectingOssConfigProvider`、`OssExecutorFactoryContext`、`OssPublishedRuntime`；
  无 `YamlOssConfigProvider`、无桶检查 worker。
- `/actuator/env/oss.register` 仅有命令行和本地副本的 none；`oss.configs` 不存在。
- `/actuator/health`：HTTP 503 / OUT_OF_SERVICE；db、redis、nacosConfig、nacosDiscovery 为 UP，
  `apolloOssRuntimeHealth` 为 OUT_OF_SERVICE。日志明确首次 OSS 发布文档缺失；未伪造快照或放宽健康校验。
- 未执行桶检查、上传、下载或签名地址回归；无有效快照时文件能力不可用。
- 验证 JVM PID 52548 已发送 TERM 停止；此前本轮创建的残留 JVM 也已定向停止。
  含 dev 配置的临时 YAML 已删除；启动日志设为 0600，不在报告输出原始配置或敏感日志。

### 9.2 本地覆盖参数及发布影响

| 参数 | 本轮值 | 用途与发布注意事项 |
| --- | --- | --- |
| `oss.enabled` / `oss.register` | true / none | 必须先安装包含 NONE 的框架 JAR；正式配置需删除整个 configs |
| `apollo.oss.runtime.enabled` | true | 保持快照边界；缺少有效发布时健康失败 |
| `apollo.oss.runtime.environment` | dev | dev 原配置缺失，显式补齐；必须与真实快照环境一致 |
| `apollo.oss.publication.enabled` | false | 本轮不发布 OSS 配置；正式发布者按部署职责设置 |
| `apollo.oss.bucket-check.enabled` | false | 本轮不执行桶检查；完整运行验收仍待进行 |
| `protection.key-material-bootstrap.enabled` | false | 最终隔离验证禁用密钥物料初始化；依赖已有合法物料 |
| `spring.cloud.nacos.discovery.register-enabled` | false | 本轮避免注册本地实例 |
| `dubbo.registry.register` | false | 本轮避免注册本地 Dubbo 实例 |
| `logging.file.path` | 本机临时目录 | dev 的 `/data/work/logs` 不适用于当前本机 |
| `APOLLO_SECURITY_KEY_DIR` | 仓库既有 security 目录 | 只引用现有挂载，不输出或生成密钥 |

结论：**本地 none 装配验证通过；正式原始产物的配置迁移验收和 OSS 健康验收未通过/未完成。**
下一次须先准备合法的 dev OSS 发布快照并明确发布操作授权，再用原始产物完成配置迁移、health UP、桶检查和附件链验收。
本轮不 deploy，也不将临时去 marker 的副本交付发布。总体部署参数与影响清单继续维护在
`spark-iam-release-readiness-20261016.md`；现有其它工作区改动保留，未并入本轮修改。

## 10. 2026-10-17 dev Nacos 授权迁移与原始构件验证

用户明确授权修改 dev Nacos 的 `spark-iam-server.yaml`。本轮仅修改
`172.16.200.201:8848` / namespace `998b79c4-8597-47ac-851b-b459f2428ad6` /
`DEFAULT_GROUP` / `spark-iam-server.yaml`：

- `oss.enabled: true`；`oss.register: yaml → none`；删除整个 `oss.configs`。
- 新增 `apollo.oss.runtime.environment: dev`；未在远程打开 runtime 或发布开关。
- 解析前后 YAML 对象对比确认其它配置值未变；保留正文其余部分与注释。
- 备份目录 `/private/tmp/spark-step12-nacos-backup-20261017-083338`，目录 0700、配置文件 0600。
  含 before.yaml / after.yaml / metadata.json，不提交仓库，不输出正文。
- 修改前 MD5：`78c2d143bd9d4f34035cd6761aba8ef8`；Last-Modified：2026-10-15 07:58:59 GMT。
- 写入前重新读取确认未并发修改，并携带 casMd5；返回 true，回读内容逐字节一致。
- 修改后 MD5：`42b3325285b7e61a8f8b6b3899c04f3b`；Last-Modified：2026-10-17 00:33:48 GMT。

用未去除 bootstrap marker 的原始 `authorization-server/target/spark-iam-server.jar` 本机启动：
JDK 8、dev profile；本地显式启用 runtime，关闭 publication/bucket-check/key-material-bootstrap/
discovery 注册/Dubbo 注册，引用现有 security 目录。未传 `oss.register` 或 runtime environment 覆盖值。

- `Started IamServerApplication`，无启动失败。
- `/actuator/env/oss.register`：值 none，来源 `bootstrapProperties-spark-iam-server.yaml,DEFAULT_GROUP`。
- `/actuator/env/apollo.oss.runtime.environment`：值 dev，来源同上；`oss.configs` 不存在。
- beans：`RejectingOssConfigProvider`、原有 `OssExecutorFactoryContext`、`OssPublishedRuntime` 均存在。
- health：HTTP 503 / OUT_OF_SERVICE；db、redis、nacosConfig、nacosDiscovery 均 UP。
  OSS 首次发布文档仍缺失，`apolloOssRuntimeHealth` 为 OUT_OF_SERVICE；没有放宽校验。
- 日志 `/private/tmp/spark-step12-dev-nacos-original.log`（0600）；验证进程 PID 52759 已发送 TERM 停止。

因此 §9 中“原始构件 none 配置源装配尚未验证”已由本节补齐；**完整 OSS 运行验收仍未通过**。
未发布构件、未提交、未执行数据库迁移、未上传/下载、未触发桶检查。

回滚：仅在需要撤回此次配置迁移时，将受保护备份 before.yaml 恢复到相同 namespace/group/DataId，
恢复前核对当前 MD5，避免覆盖后续变更；恢复后回读并重启受影响实例。
若框架 JAR 也需回退，必须先恢复 yaml 配置再回退 JAR；备份包含敏感配置，禁止放入版本库。
后续需要有效 dev OSS 发布快照及桶检查/附件链验收，另行确认环境写入范围。
