# 工程与运行基线

本文记录 `apollo-user-center` 可长期复用的工程事实：技术栈、构建与运行方式、配置来源、进程入口、资源处理约定
以及既有代码组织模式。强制规则与安全边界不在这里重复，统一以 [`AGENTS.md`](../../AGENTS.md) 为准；两者冲突时以
`AGENTS.md` 为准。

## 技术栈

| 组件 | 说明 |
| --- | --- |
| Spring Boot 2.7.9 | 应用框架 |
| Dubbo 3.x | 服务间 RPC 通信框架 |
| Nacos | 服务发现与配置管理 |
| SparkIAM | 认证与授权基座（OAuth 2.0/OIDC、Token、SSO、MFA、社交登录与 Flow 编排）；`spark-iam.*` 属性与协议常量的唯一所有者 |
| sparkzxl-framework | 团队底层工程基座（Web、MyBatis-Plus、多租户、缓存等 starter）；本地源码位于 `/Users/zhouxinlei/IdeaProjects/sparkzxl-framework` |
| MyBatis Plus | ORM 和数据库访问 |
| Sentinel | 流量控制和熔断降级 |
| Redis | 缓存和分布式会话存储 |
| MapStruct | Bean 映射（与 Lombok 集成） |
| Undertow | 默认 Web 服务器（localization profile 使用 TongWeb） |
| 数据库 | MySQL / KingbaseES |

语言与编译基线为 Java 8。验证时显式使用 JDK 8，例如
`export JAVA_HOME=$(/usr/libexec/java_home -v 1.8)`，避免默认 JDK 触发 Lombok 与 JDK 模块相关的编译失败。

## 构建与运行

```bash
# 构建整个项目
mvn clean install

# 构建 authorization-server 及其反应堆依赖
mvn -pl authorization-server -am clean package

# 跳过测试构建
mvn clean install -DskipTests

# 运行主应用
cd authorization-server && mvn spring-boot:run

# localization profile（使用 TongWeb 替代 Undertow）
cd authorization-server && mvn clean package -Plocalization
```

各模块私服依赖统一由 Maven settings.xml 收口提供（mirror `*,!central` + altDeploymentRepository），pom 不再声明仓库地址；构建前确认网络与凭证可用；只有确实缺失访问条件时才判定为
阻塞，并说明阻塞点。

## 环境 Profile

- `dev` - 开发环境
- `test` - 测试环境
- `local` - 本地环境
- `localization` - 使用 TongWeb 服务器的生产环境

## 配置来源

1. `bootstrap.yml` - 带有 Nacos 集成的基础配置
2. `bootstrap-{profile}.yml` - 环境特定覆盖配置
3. Nacos 共享配置：`redis.yaml`、`resilience4j.yaml`、`common-alarm.yaml`、`api-docking-sdk.yaml`、
   `sentinel-degrade-rule.yaml`
4. Seata 已移除；兼容键 `seata.enabled` 默认 `false`，仅保留部署物料兼容性。

## Dubbo 配置

- 协议：`dubbo`（端口从 20880 开始自增）
- 注册中心：Nacos（命名空间由 `${nacos.namespace}` 配置）
- 元数据中心：Nacos（命名空间 `apollo-dubbo-${spring.profiles.active}`）
- 服务扫描：`org.apollo.oauth.interfaces.dubbo`
- 基于 `spring.profiles.active` 的 Tag 环境隔离

## 进程入口与组件扫描

- 启动类：`org.apollo.oauth.bootstrap.IamServerApplication`
- 默认端口：`8701`
- 组件扫描：`org.apollo.oauth`
- Retrofit 扫描：`org.apollo.open.docking.client`、`org.apollo.oauth.administration.shared.infrastructure.client`

## 资源处理约定

- 项目使用 `@` 作为 Maven 资源分隔符（而非 `${}`），在 `maven-resources-plugin` 中配置。
- 以下文件扩展名被排除在资源过滤之外：`pem`、`pfx`、`p12`、`key`、`jks`、`db`、`txt`。
- MapStruct 和 Lombok 需要在 `maven-compiler-plugin` 中配置注解处理器；添加带 Mapper 的实体时，确保编译器插件
  配置了这两个处理器。

## 代码生成器

`code-generator/` 模块使用 MyBatis Plus 生成器和 FreeMarker 模板生成实体、Mapper 与 Service 样板代码。

## 代码组织模式

### 仓储模式

- 仓储接口位于 `domain/repository/`
- 实现位于 `infrastructure/repository/`，使用 MyBatis Plus
- 通过 `sparkzxl-cache-starter` 实现缓存抽象

### 事件驱动

- 事件监听器位于 `application/event/`（如 `LoginListener`、`EnterpriseCacheListener`）
- 使用 Spring 事件机制处理横切关注点

### SDK 集成

外部应用通过以下方式集成：

1. **Administration Client**：依赖 `administration-client-dubbo` 或 `administration-client-http`，只使用
   `integrations/administration-api` 的稳定契约。

### Dubbo 服务暴露

Dubbo 适配位于 `authorization-server` 的接口层；对外调用方必须通过
`integrations/administration-client-dubbo` 和 `integrations/administration-api` 的稳定契约访问，禁止重新引入已删除的
`user-dubbo-client`。

## 多租户实现机制

租户隔离由以下部分共同实现：

- 数据库实体中的 `TenantId`
- `RequestLocalContextHolder.getTenantId()` 获取租户上下文
- Header 传递 `BaseContextConstants.TENANT_ID`

MyBatis-Plus 租户拦截器（`sparkzxl-mybatis-starter` 的 `GlobalLineHandlerInterceptor`，`enable-tenant: true`）
会隐式从 `RequestLocalContextHolder.getTenantId()` 的 `ThreadLocal` 读取租户并追加 `tenant_id` 条件。
OAuth/OIDC 协议端点通常没有 Apollo 请求租户上下文，因此不能依赖该隐式条件完成按全局 `app_id` 查找注册客户端
之类的查询。隐式条件的豁免分两级，强制写法见 [`AGENTS.md`](../../AGENTS.md) 的「多租户与隐式租户条件」：

- **表级豁免（默认）**：登记在 `authorization-server/src/main/resources/config/bootstrap-mybatis.yaml` 的
  `mybatis-plus.data.ignore-table`，拦截器按表名跳过拼接，覆盖启动期无请求上下文的读写
  （如 `tenant_info`、`sys_iam_sign_key`、`sys_social_provider`）。带管理入口的全局表按 A-11 同步登记
  `GlobalTableRegistry` 与 `GlobalTableRegistryArchitectureTest`，写操作由
  `GlobalTableWriteGuardInterceptor` 限制为平台管理员。
- **方法级豁免（例外）**：特定 Mapper 方法声明 `@InterceptorIgnore(tenantLine = "true")`，仅用于表带
  `tenant_id` 而查询必须跳过隐式条件的场景，登记评审并保留显式 `tenant_id` 谓词。

## 关联

- 强制规则与边界：[`AGENTS.md`](../../AGENTS.md)
- OAuth Server DDD 架构基线：[architecture-baseline.md](oauth-server-ddd/architecture-baseline.md)
- 知识库索引：[README.md](README.md)
