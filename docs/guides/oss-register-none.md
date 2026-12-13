# 托管部署零静态配置（`oss.register: none`，SP9-5）

回答一个问题：**托管部署下怎么把 Nacos 里的 `oss.configs` 与占位凭据彻底删掉**，同时不新增任何绕过发布快照的路径。

机制图：[oss-register-none-startup-order.drawio](../diagrams/process/oss/oss-register-none-startup/oss-register-none-startup-order.svg)
（`../diagrams/oss-register-none-startup-order.png` 可直接预览）。
方案细节与逐条证据见 [../implementation-plans/035-oss-register-none-managed-only-handoff-20261015.md](../implementation-plans/035-oss-register-none-managed-only-handoff-20261015.md)（方案 A 定稿）。

## 1. 前置条件

1. 框架仓库 `sparkzxl-framework/sparkzxl-oss` 在本工作区可访问，且本轮改动（纯加法）已评审通过。
2. 接受「Nacos 中不再出现任何 OSS 存储位置或凭据字段」，配置完全由宿主发布快照驱动。
3. 目标环境允许改 Nacos 且已授权；改动前备份并记录 md5 与 Last-Modified。生产 namespace 不属本步骤范围。
4. **顺序不可颠倒**：先有含 `RegisterMode.NONE` 的框架 jar，再改消费方配置。旧 jar 没有该枚举值，
   先改配置会因枚举绑定直接启动失败（见 §5）。

## 2. 框架侧改动（`sparkzxl-oss`，纯加法）

| 文件 | 改动 |
| --- | --- |
| `sparkzxl-oss-core/.../enums/RegisterMode.java` | 新增枚举值 `NONE`（不注册任何静态配置） |
| `sparkzxl-oss-core/.../provider/RejectingOssConfigProvider.java` | 新增拒绝型 provider：`load()` 抛 `IllegalStateException`，`list()` 返回空列表；不读环境变量/Nacos/文件 |
| `sparkzxl-oss-starter/.../config/OssAutoConfiguration.java` | 新增 `@ConditionalOnProperty(oss.register=none)` 的 provider Bean，与 yaml/jdbc/file 分支并列 |
| `sparkzxl-oss-core/src/test/.../RejectingOssConfigProviderTest.java` | 新增：拒绝信息稳定、空列表、拒绝信息不泄漏目标与凭据 |
| `sparkzxl-oss-starter/src/test/.../OssAutoConfigurationRegisterModeTest.java` | 新增装配矩阵：`none` 装配成功、缺 `register` 仍 fail-fast、yaml 空 `configs` 仍 fail-fast、`jdbc` 不变、`none` + `enabled=false` 不装配 |
| `sparkzxl-oss-starter/pom.xml` | 仅新增测试依赖：`junit` 4.13.2、`spring-boot-test`、`assertj-core`（版本由 BOM 管理） |

**不升版本号**：框架与消费方统一保持 `2.0.1-SNAPSHOT`。改动是纯加法，升版需要 `versions:set` 触及整仓并同步三个消费方，收益为零。

### 关键语义

- 拒绝只发生在**显式建立操作域**时（`provider.load(clientId)` 的唯一生产调用点是 `OssExecutorFactoryContext.open()`）；
  `loadConfigurationList()` 当前没有生产调用点。因此开机与不跑 OSS 操作的流量不受影响。
- 既不放松 `register` 缺失与 yaml 空 `configs` 的既有 fail-fast，也不新增任何旁路。
- `register: none` + `oss.enabled: false` 不需要额外校验：starter 关闭即无 factory bean，宿主若仍需要该工厂会在启动期缺 bean 失败。

## 3. 执行步骤

```sh
# ① 框架测试（JDK 8）：core / minio / rustfs / starter
cd <sparkzxl-framework>
JAVA_HOME=$(/usr/libexec/java_home -v 1.8) mvn -o test -f sparkzxl-oss/pom.xml

# ② 仅本地安装（不 deploy）；共用本地仓库
JAVA_HOME=$(/usr/libexec/java_home -v 1.8) mvn -o install -f sparkzxl-oss/pom.xml -DskipTests

# ③ 核对装进去的 jar 真的含新能力（SNAPSHOT 漂移防护）
unzip -l <local-repo>/com/github/sparkzxl/sparkzxl-oss-core/2.0.1-SNAPSHOT/sparkzxl-oss-core-2.0.1-SNAPSHOT.jar | grep -E 'RejectingOssConfigProvider|RegisterMode'

# ④ 消费方验证（无需改代码）
cd <spark-iam-server>
JAVA_HOME=$(/usr/libexec/java_home -v 1.8) mvn -o test -pl authorization-server,user-web-bff -am

# ⑤ Nacos 配置迁移（需授权环境；改动前备份 md5 / Last-Modified）
#    spark-iam-server 的 oss 节点改为：enabled: true、register: none，并删除 configs 与占位凭据

# ⑥ 重启并验收（见 §4）；⑦ deploy 到 hznexus 属独立授权动作，未授权不执行
```

消费方配置迁移的实质（`spark-iam-server.yaml`）：

```yaml
oss:
  enabled: true          # 保持开启，starter 才装配 provider 与工厂
  register: none         # 新增；替代 yaml/jdbc/file
# configs: ... 整段删除；不得保留任何 endpoint / accessKey / secretKey 字段或占位值
```

**宿主代码零改动**：`ApolloOssRuntimeConfiguration` 继续注入框架装配的 `OssExecutorFactoryContext`，
并通过 `requireConfigurationSnapshot()` 建立发布快照——这是唯一的配置入口，不存在第二套装配。

## 4. 预期结果与运行验收

| 项 | 期望 |
| --- | --- |
| 启动 | 正常启动；日志不出现 `store cannot be empty.`（说明 `register` 已生效） |
| `/actuator/health` | 核心依赖正常时 `UP`；OSS 运行时健康指示在快照有效期内为 `UP`，等待首份发布或快照过期时为 `UNKNOWN`，不把核心服务聚合为 `OUT_OF_SERVICE` |
| `/actuator/beans` | 存在框架装配的 `ossExecutorFactoryContext`、`ossTemplate`；开启 bucket-check 时存在 `ossBucketCheckWorker` |
| 桶检查 | `PENDING → RUNNING → SUCCEEDED / FAILED` |
| 附件链路 | 取址/下载回归通过（`spark.iam.oss.runtime.enabled=true` 时） |
| 运行期关闭 | `spark.iam.oss.runtime.enabled=false` 时仍 fail-closed（返回“受控OSS运行配置尚未启用”） |
| Nacos | `oss` 节点不存在存储位置与凭据字段 |

## 5. 错误矩阵

| 触发条件 | 对外表现 | 处置 |
| --- | --- | --- |
| 先改配置、后升 jar（顺序颠倒） | 启动失败：旧 `RegisterMode` 无 `NONE`，枚举绑定失败 | 先装 jar 再改配置；已改配置时先回退配置 |
| 静态加载入口被调用（未建立快照就 open 操作域） | `IllegalStateException: OSS configuration must be provided by the host publication` | 属预期；先通过发布快照建立配置 |
| `oss.register` 缺失 | 启动失败：`store cannot be empty.`（不放松） | 显式写出 `register` |
| `register: yaml` 但 `configs` 为空 | 启动失败：`In yaml mode, configList cannot be empty.`（不放松） | 补齐 `configs` 或改用 `none` |
| `register: none` + `oss.enabled: false` | starter 不装配；宿主需要工厂时启动期缺 bean 失败 | 需要托管运行时时保持 `enabled: true` |
| Nacos 仍保留占位凭据 | 功能可用但未达成目标 | 删除 `configs` 整段（含占位值） |
| 快照无效/过期 | 健康指示 `UNKNOWN`，核心服务保持可用；操作域拒绝建立 | 修复发布快照，不改静态配置 |

## 6. 回滚

1. **配置回滚**：把 `spark-iam-server.yaml` 的 `register` 改回原值（`yaml`）并恢复静态 `configs`，
   使用第 ⑤ 步备份的内容；重启验证 `health UP` 与附件链。
2. **框架 jar 回滚**：本项目刻意不升版本，`2.0.1-SNAPSHOT` 会被就地覆盖——回滚需要重新安装上一版 jar 或改为发布新版本号。
   因此**覆盖前必须记录被替换 jar 的 sha256**（本次已记录，见 §7），并用 `mvn -o install` 重装旧包，不要依赖 SNAPSHOT 的历史副本。
3. **方案 B 不得长期共存**：`oss.enabled: false` + 宿主自建 factory 只允许在方案 A 无法发布时临时过渡，A 落地后必须回退 B，
   不保留两条装配路径（宿主侧边界由 `OssRegisterNoneContractTest` 守住）。
4. 回滚不恢复任何静态凭据到日志、响应或新配置；历史凭据轮换按独立安全流程处理。

## 7. 验证命令与结果（2026-10-16，本地）

```sh
# 框架：sparkzxl-oss 五模块全绿（core 32 / minio 4 / rustfs 5 / starter 5）
mvn -o test -f sparkzxl-oss/pom.xml

# 本地安装（不 deploy）
mvn -o install -f sparkzxl-oss/pom.xml -DskipTests
# 覆盖后本地仓库 jar 摘要（用于回滚定位）
#   sparkzxl-oss-core-2.0.1-SNAPSHOT.jar    sha256 f5f62c4d95dd4e94c8fb8a088720f3516b2fdf653283859af14d518059dc3cd6
#   sparkzxl-oss-starter-2.0.1-SNAPSHOT.jar sha256 413c20539a9f95360b6eb93a4cb013f2539a3337a6fb9dfcd3e0d81563f2f804

# 消费方：宿主 reactor 全绿 + 新增边界测试
mvn -o test -pl authorization-server,user-web-bff -am
mvn -o test -pl authorization-server -am -Dtest=OssRegisterNoneContractTest
```

新增宿主边界测试 `authorization-server/src/test/java/com/github/sparkzxl/oauth/architecture/OssRegisterNoneContractTest.java`：

- 断言框架快照确实提供 `RegisterMode.NONE` 与 `RejectingOssConfigProvider`（防止“先改配置后升 jar”的顺序错误）；
- 断言宿主 `org.apollo.oauth` 下没有任何 `@Bean` 方法返回 `OssExecutorFactoryContext`（防止悄悄复制方案 B）。

## 8. 未完成与目标环境验收

1. **框架仓库提交与发布未做**：改动已落地在 `sparkzxl-framework` 工作区但未 commit、未 deploy 到 hznexus（需单独授权）。
2. **dev Nacos 清理未执行**：属环境操作，未授权不执行；本文件给出精确 diff 与备份要求。
3. **真实运行验收未做**：health、beans、桶检查状态机、附件链回归需要在授权环境重启后确认；
   本地证据（编译、单测、文档）不等于环境验收。
4. 三个消费方（`spark-iam-server`、`apollo-user-center`、`apollo-iam-server`）共用同一 SNAPSHOT：
   只有显式配置 `register: none` 的服务走新分支，未配置者行为不变；但 SNAPSHOT 就地覆盖要求发布窗口内协调。
