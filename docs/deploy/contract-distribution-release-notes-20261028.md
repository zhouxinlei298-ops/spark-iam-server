# 资源契约分发（049）发布注意事项（2026-10-28）

> 变更范围：`spark-iam`（a00294f8…7c7907a7）、`spark-iam-server`（bbb7aa4…42f075b）、
> `spark-user-web`（3b3fc91…a1d66a3）。专项方案见
> [049 计划](../implementation-plans/049-resource-contract-distribution-plan-20261028.md)，
> 能力与配置详见 `spark-iam/docs/27-resource-contract-client.md`。

## 0. 兼容性结论（先读）

- **零配置基线承诺成立**：部署后**不配置任何新项**时，授权码 / 刷新 / client_credentials /
  扩展 grant / 前端页面行为与发版前完全一致。契约端点、SDK、装饰器全部默认关闭或不生效。
- **无数据库变更**：无 DDL / 迁移脚本；复用 034 已建表（`sys_api_resource` 等），
  本次仅查询投影增列 `display_name`（既有列）。无新增 Redis 结构。
- **前后端发版顺序无强依赖**：后端先发、前端未发时多出的 `audiencePolicy` 字段前端不消费；
  前端先发、后端未发时展示兜底文案且预警不误触发。建议同批发版。

## 1. 构建顺序（关键，违反必失败）

`spark-iam-server` 代码引用了框架新增类（契约包、`ResourceContractClientRegistry`、
装饰器等），**必须先构建/部署 spark-iam 快照**：

1. `spark-iam`：`mvn install`（或 deploy 到私服），至少覆盖
   `iam-oauth2-client` 与 `iam-spring-boot2-parent/iam-spring-boot-autoconfigure`；
2. `spark-iam-server`：`mvn -pl authorization-server -am clean package`；
3. `spark-user-web`：独立构建，无顺序依赖。

构建环境：zulu-8（`JAVA_HOME=/Library/Java/JavaVirtualMachines/zulu-8.jdk/Contents/Home`）；
前端 `pnpm`。

## 2. 部署配置

| 配置 | 位置 | 必要性 | 缺失后果 |
| --- | --- | --- | --- |
| `spark-iam.authorization-server.endpoints.additional[0]=/oauth/registered-resources` | Nacos 应用配置 | **生产必须**（本地已随 bootstrap.yml 交付） | 契约端点对所有请求 fail-closed 401；**不影响存量功能** |
| `spark-iam.oauth2.resource-contract.*` | 消费方应用配置（Nacos） | 可选（默认关闭） | 不配置 = 契约模式关闭 = 零行为变化 |
| `contracts[n].auth-transport=post` | 消费方 | 视部署基线 | 部署 `client-authentication-methods` 禁用 basic 时必须配 post，否则拉取 401 |

## 3. 发布后验证

存量回归（零配置基线）：

1. BFF 登录（授权码）→ 会话建立 → 会话刷新正常；
2. `/oauth/token`、`/oauth/introspect` 正常；前端「协议与资源受众」页签正常展示
   （`audiencePolicy` 显示 pass-through 或原值兜底，红色预警不误触发）；
3. `GET /oauth/registered-resources` 未配置 additional 时应 401（fail-closed 生效）。

功能验证（按需开启后）：参见 049 计划 9.1 与
`ResourceContractDistributionE2ETest` / `BffContractModeE2ETest`（门禁
`APOLLO_IAM_CONTRACT_E2E=true`，需本地 Nacos/MySQL/Redis 与
`APOLLO_SECURITY_KEY_DIR`；**两个 E2E 类需分两次 surefire 调用运行**——
sparkzxl-log-starter 的 hutool 调度器为 JVM 级单例）。

## 4. 开启功能（运营动作，非发布动作）

按 049 计划 §9.3 检查表顺序执行：**① 目录登记资源 + 为应用绑定 → ② 消费方开启
契约模式（请求开始携带 resource）→ ③ 观察 invalid_target 归零 → ④ （可选）切换
required-resource 策略**。联调验证用 client_credentials 探针（已绑定 → 200 且
`aud` 正确；未绑定 → `invalid_target` + allowed 集合）。

## 5. 撤回 / 回滚

- **服务端**：还原部署包即可。无数据库变更，无需数据回滚；Nacos 的 additional
  配置可保留（端点仍 fail-closed，无副作用）。
- **消费方**：关闭 `resource-contract.enabled` 并重启即回滚。
- **顺序警示（强制）**：撤回绑定或停用资源前，必须**先关闭消费方契约模式**——
  否则装饰器按已持有契约注入 resource，绑定撤回后资源准入拒绝且契约端点 fail-closed，
  消费方会话刷新将失败。

## 6. 已知限制与遗留

- 授权 URL / PAR 的 resource 自动注入未实现（token 交换已全覆盖；显式声明走
  `OAuth2LoginRequest.additionalParameters`）；
- 同 JVM 先后启动两个完整应用 context 会因 sparkzxl-log-starter 的 hutool 调度器
  单例失败（测试基建限制，两个 E2E 类分两次调用运行）；
- 增量 3（下游 aud 校验）已废弃（apollo-auth 不再支持该服务）；
- `spark-user-web` 工作区存在一处与本专项无关的 `CreateApplication.vue` 缩进格式
  变更（未提交），发布不含该文件。
