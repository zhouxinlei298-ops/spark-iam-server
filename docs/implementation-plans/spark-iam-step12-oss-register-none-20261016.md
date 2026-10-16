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
   未配置 `register: none` 的服务行为不变，但覆盖发生在共用本地仓库；本轮已记录被覆盖 jar 的 sha256 供定位回滚
   （core `f5f62c4d…c3cd6`、starter `413c2053…2f804`）。团队/CI 场景若要走 Nexus，需在同一窗口协调。
2. **顺序风险**：旧 jar 没有 `NONE`，先改配置会让服务直接启动失败；已由指南首条前置条件与新增边界测试双重守住。
3. **构建竞态**：本轮第一次宿主 reactor 运行出现大面积 `NoClassDefFoundError`，复核确认是运行期间
   `authorization-server/target` 被并发清空（IDE 重建/并发构建），并非代码回归；原样重跑即全绿。
   后续在同一工作区跑 reactor 前应确认没有 IDE 构建或第二个 Maven 进程。
4. 文档已写明 `register: none` + `oss.enabled: false` 的组合语义；若宿主强行关闭 starter 又需要工厂，
   表现为启动期缺 bean 失败，属预期而非缺陷。

## 4. 下一步

1. 请确认是否授权：① 框架仓库提交（`sparkzxl-oss` 纯加法改动）；② deploy 到 hznexus；③ dev Nacos 配置迁移与重启验收。
   三项互相独立，可分开授权。
2. 授权后按指南 §3 执行 ⑤⑥ 步，并回填运行验收证据（health/beans/桶检查/附件链）。
3. WS8 收口后，双仓库总体方案只剩目标环境验收类未决项（SP4-3、SP4-6、多实例/Cluster、内省联调）。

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
