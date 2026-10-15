# sparkzxl-oss 托管部署零静态配置（register: none）交接稿

> **本轮边界**：只交付方案、落点、约束与验证清单，**未修改任何运行时代码**，也未触碰框架仓库。

> **状态**：待确认。方案 A 为目标形态，方案 B 为不改框架的过渡手段；二者互斥，需先选定。

- 日期：2026-10-15
- 目标仓库：`../../../../sparkzxl-framework/sparkzxl-oss`（相邻独立 Git 仓库，需单独提交、升版与发布）
- 需求方：`spark-iam-server`（`authorization-server`，依赖 `sparkzxl-oss-starter` + minio / rustfs executor starter）
- 触发背景：2026-10-15 dev Nacos 中 `spark-iam-server.yaml` 的 `oss:` 节点只能保留为「引导占位」（真实凭据与存储位置已置换为占位值），属缓解而非根治

## 1. 现状与证据

托管模式下静态条目不可达，但**无法移除**，四条约束逐条可查：

| 约束 | 证据 |
| --- | --- |
| 删掉整个 `oss:` 节点会启动失败 | `OssAutoConfiguration` 条件为 `@ConditionalOnProperty(name = "oss.enabled", havingValue = "true", matchIfMissing = true)`，节点缺失时条件仍成立；构造器要求 `register` 非空（否则 `store cannot be empty.`），yaml 模式还要求 `configs` 非空（否则 `In yaml mode, configList cannot be empty.`） |
| 改 `oss.enabled: false` 也不可行 | 整个 starter autoconfig 关闭后不再有 `OssExecutorFactoryContext` / `OssClientFactory` bean；`ApolloOssRuntimeConfiguration`（受 `apollo.oss.runtime.enabled` 控制）注入该 factory，启用托管运行时即启动失败 |
| 托管模式下静态条目实际不被使用 | `OssPublishedRuntime` 构造时调用 `factory.requireConfigurationSnapshot()`；`OssExecutorFactoryContext.open()` 在 `snapshotRequired && configurationsSnapshot == null` 时直接抛错，非快照分支才走 `provider.load(clientId)` |
| 占位值必须保持非空 | `YamlOssConfigProvider` 构造器要求 `clientType` 非空；`AbstractOssConfigProvider.validateConfiguration` 要求 `clientId / clientType / endpoint / accessKey / secretKey` 非空。清空字段会在这些路径上抛异常，因此脱敏采用「非空占位串」而非空值 |

源码入口：

- [OssAutoConfiguration](../../../../sparkzxl-framework/sparkzxl-oss/sparkzxl-oss-starter/src/main/java/com/github/sparkzxl/oss/config/OssAutoConfiguration.java)
- [OssExecutorFactoryContext](../../../../sparkzxl-framework/sparkzxl-oss/sparkzxl-oss-core/src/main/java/com/github/sparkzxl/oss/executor/OssExecutorFactoryContext.java)
- [YamlOssConfigProvider](../../../../sparkzxl-framework/sparkzxl-oss/sparkzxl-oss-core/src/main/java/com/github/sparkzxl/oss/provider/YamlOssConfigProvider.java)
- [ApolloOssRuntimeConfiguration](../../authorization-server/src/main/java/org/apollo/oauth/administration/platform/infrastructure/oss/config/ApolloOssRuntimeConfiguration.java)

## 2. 目标（可验收）

1. 配置完全由宿主发布快照驱动时，`oss.configs` 可以**完全不存在**，Nacos 中不再出现任何存储位置或凭据字段。
2. 既有 yaml / jdbc / file 三种注册模式的行为与错误信息保持不变，不放松既有 fail-fast。
3. 不新增任何绕过 `requireConfigurationSnapshot()` 的路径。

## 3. 方案

### 3.1 方案 A（推荐，框架侧）

新增 `RegisterMode.NONE`，配置写法 `oss.register: none`。

- 落点：
  - `sparkzxl-oss-core/.../enums/RegisterMode.java`：新增枚举值 `NONE`
  - `sparkzxl-oss-core/.../provider/RejectingOssConfigProvider.java`：新增拒绝型 provider
  - `sparkzxl-oss-starter/.../config/OssAutoConfiguration.java`：构造器校验放宽为「`NONE` 时不要求 `configs` 非空，`register` 仍必须显式」；新增该 provider 的 `@Bean`（与既有 yaml/jdbc/file 分支并列）
  - 测试：该 starter 目前没有测试目录，需新增自动装配测试
- 语义：`NONE` 模式下 `load()` 直接抛 `IllegalStateException`（例如「OSS configuration must be provided by the host publication」），`loadConfigurationList()` 返回空列表；不读取环境变量、Nacos 或文件，不回退任何默认客户端。
- 消费方改动：**仅配置**（改为 `oss.register: none` 并删除 `configs`），`spark-iam-server` 代码零改动。
- 代价：一次框架版本发布 + 消费方依赖升版，属外部操作，需单独授权。

### 3.2 方案 B（备选，仅消费方侧）

不改框架，由 `spark-iam-server` 自建 factory：

- 置 `oss.enabled: false` 关闭 `OssAutoConfiguration`；minio / rustfs 的 creator 不受影响（`OssMinioAutoConfig`、`OssRustfsAutoConfig` 无 `@Conditional`），仍可注入。
- 在 `ApolloOssRuntimeConfiguration`（已受 `apollo.oss.runtime.enabled` 控制）内声明 `@Bean OssExecutorFactoryContext`：provider 用拒绝型实现，clients 用 `new OssClientFactory(List<OssClientCreator>)`；依赖 `@ConditionalOnMissingBean(OssExecutorFactoryContext.class)` 让位。
- 优点：不依赖框架发版，立即可做。
- 缺点：在应用内复制一段框架装配逻辑；同时关闭 `OssAspectAutoConfiguration`（已核对：本应用未使用 `@Oss` 注解，当前无影响）。
- 与方案 A 互斥（B 需 `oss.enabled: false`，A 需 `oss.enabled: true` + `register: none`）。若先做 B，A 落地后应回退 B，避免长期保留两条装配路径。

推荐：A 为主并排期；若必须先清掉 Nacos 占位条目，再按 B 过渡。

## 4. 接口与兼容性约束

- 不修改 `Configuration`、`OssExecutorFactoryContext`、`OssClientFactory`、`OssTemplate` 的既有签名与语义。
- 枚举新增值不改变既有配置的绑定结果；`register: none` 走 Spring relaxed binding。
- `register: none` 与 `oss.enabled: false` 组合没有意义，建议 `none` 时对 `enabled=false` 做 fail-fast 提示，而不是静默降级。

## 5. 安全约束（必须保持）

- 拒绝型 provider 只做拒绝，不做任何外部读取，不回退默认客户端；不得为通过测试而放行。
- 不新增把凭据写入配置、日志或响应的路径；`Configuration.toString()` 继续只输出 clientId 与 revision。
- 宿主仍必须通过 `requireConfigurationSnapshot()` 建立快照后才能开启操作域。

## 6. 验证要求

框架侧（静态 + 单测）：

- `oss.register: none`：上下文正常装配，`load()` 拒绝，`loadConfigurationList()` 为空。
- `oss.register` 缺失：仍抛 `store cannot be empty.`（不得放松）。
- yaml 模式 `configs` 为空：仍抛 `In yaml mode, configList cannot be empty.`。
- jdbc / file 模式回归不变；`sparkzxl-oss-core`、`sparkzxl-oss-starter` 测试全绿。

消费方侧（`spark-iam-server`）：

- 依赖升版后 `mvn -pl authorization-server -am test` 全绿，至少覆盖 `OssSdkBoundaryTest`、`OssSnapshotRuntimeTest`。
- 真实启动（IDEA `IamServerApplication-local`，或 dev）后 `/actuator/health` 为 `UP`，`/actuator/beans` 存在 `ossBucketCheckWorker`（若同时开启 bucket-check）。
- 桶检查 `PENDING → RUNNING → SUCCEEDED/FAILED`；附件取址/下载链路回归；`apollo.oss.runtime` 关闭时仍 fail-closed（返回「受控OSS运行配置尚未启用」）。
- 证据分级：构建、单测、文档均不等于真实环境验收。

## 7. 外部操作约束

- Nacos 变更只在不被禁止且已授权的环境执行，逐次备份并记录 md5 与 Last-Modified；生产 namespace 不属本任务动作范围。
- 框架版本发布、消费方依赖升级、构件/镜像发布均需单独授权，不因本稿存在而默认放行。

## 8. 未决项（需确认）

1. ~~采用方案 A、方案 B，还是「A 排期 + B 过渡」~~ → **已定：采用方案 A**（2026-10-15），详见 §9。
2. 是否接受「Nacos 中不再有 `oss.configs`」作为交付判据，还是要求消费方同时保留一份显式占位（当前 dev 状态）。
3. `register: none` 的启动期提示方式（日志 / 健康指示）是否需要额外实现。

## 9. 方案 A 详细设计（2026-10-15 定稿，待授权执行）

### 9.1 生产代码改动（3 个文件，均为加法）

**① `sparkzxl-oss-core/.../enums/RegisterMode.java`**：新增枚举值

```java
public enum RegisterMode {
    JDBC,
    FILE,
    YAML,
    /**
     * 不注册任何静态配置；配置完全由宿主在运行时提供（例如发布快照）。
     */
    NONE
}
```

**② 新文件 `sparkzxl-oss-core/.../provider/RejectingOssConfigProvider.java`**（与既有 yaml/jdbc/file provider 同包）

```java
public class RejectingOssConfigProvider extends AbstractOssConfigProvider {

    /** 拒绝信息；不包含目标、凭据或内部地址。 */
    public static final String REJECTION_MESSAGE = "OSS configuration must be provided by the host publication";

    @Override
    public Configuration load(String clientId) {
        throw new IllegalStateException(REJECTION_MESSAGE);
    }

    @Override
    protected List<Configuration> list() {
        return Collections.emptyList();
    }
}
```

**③ `sparkzxl-oss-starter/.../config/OssAutoConfiguration.java`**：新增一个 provider 分支

```java
    @Bean
    @ConditionalOnMissingBean(RejectingOssConfigProvider.class)
    @ConditionalOnProperty(name = "oss.register", havingValue = "none")
    public OssConfigProvider rejectingOssConfigProvider() {
        return new RejectingOssConfigProvider();
    }
```

**关键发现：构造器无需改动**。现有校验仅为「`register` 不得为空」与「yaml 模式 `configs` 不得为空」，`NONE` 天然通过；`@ConditionalOnProperty` 比较的是 Environment 里的原始字符串，`oss.register: none` 与枚举绑定（relaxed binding）都能命中。

### 9.2 运行时语义

| 场景 | 行为 |
| --- | --- |
| `oss.register: none` + `oss.enabled` 缺省/true | 装配拒绝型 provider；`configs` 可缺省或为空；`OssExecutorFactoryContext`、`OssTemplate`、`FileUploadContext` 照旧装配 |
| `oss.register` 缺失 | 仍抛 `store cannot be empty.`（不放松） |
| `register: yaml` + 空 `configs` | 仍抛 `In yaml mode, configList cannot be empty.`（不放松） |
| `register: jdbc` / `file` | 完全不变 |
| `register: none` + `oss.enabled: false` | starter 整体不装配，无 factory bean；宿主若需要工厂会在启动期缺 bean 失败，因此不需要额外校验（文档说明即可） |

拒绝只发生在**显式建立操作域**时：`provider.load(clientId)` 的唯一生产调用点是 `OssExecutorFactoryContext.open()`；`loadConfigurationList()` 目前没有生产调用点（仅接口与抽象实现）。因此开机与运行中不起 OSS 操作的服务不受影响。

### 9.3 测试设计

- `sparkzxl-oss-core`（已有 JUnit 4.13.2）：新增 `RejectingOssConfigProviderTest`
  - `load(anyClientId)` 抛 `IllegalStateException` 且 message 等于常量（不泄漏目标信息）；
  - `loadConfigurationList()` 返回空列表且不抛异常。
- `sparkzxl-oss-starter`（当前无测试目录）：新增 `OssAutoConfigurationRegisterModeTest`，用 `ApplicationContextRunner` + `AutoConfigurations.of(OssAutoConfiguration.class)` 覆盖矩阵：
  - `oss.register=none`：上下文启动成功，`OssConfigProvider` 是 `RejectingOssConfigProvider`，`load()` 拒绝；
  - `oss.register` 缺失 / `yaml` 且无 `configs`：启动失败且失败原因分别为两条既有信息；
  - `oss.register=jdbc`：provider 为 `JdbcOssConfigProvider`。
  - 需在该模块 pom 增加 test 依赖：`junit:junit:4.13.2`（与 core 一致）与 `org.springframework.boot:spring-boot-test`（版本由 `sparkzxl-dependencies` 2.0.1-SNAPSHOT 导入的 `spring-boot-dependencies` 2.7.18 管理）。
  - 已知风险：`OssAutoConfiguration` 里 `@Import(OssExceptionHandler.class)`（`@RestControllerAdvice`）在裸 runner 中实例化通常可行，但若失败，退化为「直接构造 `OssAutoConfiguration` 断言校验矩阵」并把装配证据交给消费方启动验证。

### 9.4 版本与依赖策略（回答"依赖升版"）

- **不升版本号**：框架与三个消费方统一保持 `2.0.1-SNAPSHOT`。理由：框架父 POM 同时是 `sparkzxl-dependencies` BOM 的载体，升版需要用 `versions:set` 触及整仓所有模块并同步三个消费方的 `sparkzxl-dependencies.version`，而本次改动是纯加法，收益为零。
- 交付路径（本地/联调）：在框架仓库 `mvn -pl sparkzxl-oss -am install -DskipTests` → 装入 `/Users/zhouxinlei/Documents/maven/repository`（已确认三个消费方共用该本地仓库）→ 消费方重建即可。
- 交付路径（团队/CI）：`mvn -pl sparkzxl-oss -am deploy` 到 hznexus snapshots（`t.cngongbao.com:10003`）。**属外部操作，需单独授权。**
- SNAPSHOT 漂移防护：消费方构建用 `-U`；验证时核对本地仓库 jar 时间戳与 `unzip -l` 是否含 `RejectingOssConfigProvider.class`。
- 影响面：`spark-iam-server/authorization-server`、`apollo-user-center/oauth-server`、`apollo-iam-server/iam-business` 共用同一 snapshot；只有显式配置 `oss.register: none` 的服务才走新分支，未配置者行为不变。

### 9.5 消费方落地与执行顺序（顺序不可颠倒）

1. 框架改动 + `mvn -pl sparkzxl-oss -am test`（框架单测）。
2. `mvn -pl sparkzxl-oss -am install`（仅本地仓库，不 deploy）。
3. 消费方 `mvn -pl authorization-server -am test -U`。
4. dev Nacos `spark-iam-server.yaml`：`oss.register: none`，删除 `configs` 与占位凭据（保留 `enabled: true`）。
5. 重启 `spark-iam-server`：`/actuator/health` UP、`/actuator/beans` 有 `ossBucketCheckWorker`（bucket-check 已开）、桶检查 `PENDING → RUNNING → SUCCEEDED/FAILED`、附件链路（runtime 打开时）取址/下载回归。
6. （可选，需单独授权）deploy 到 hznexus；两个仓库分别提交。

> **硬约束**：jar 未升级前不得先把配置改成 `register: none`——旧版 `RegisterMode` 没有 `NONE`，绑定会直接导致启动失败。
