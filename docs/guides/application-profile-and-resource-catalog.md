# 应用协议 profile 与资源目录（SP9-1）

回答一个问题：**某个应用能拿到的 token 受众（`aud`）由谁说了算**。答案只有一处：服务端的登记数据。
浏览器参数、前端常量、管理界面的本地状态都不参与判定。

机制图：[application-profile-resource-audience.drawio](../diagrams/process/application-management/application-profile-audience/application-profile-resource-audience.svg)
（`../diagrams/application-profile-resource-audience.png` 可直接预览）。

## 1. 前置条件

1. 已在维护窗口执行 `scripts/sql/v1/mysql/0008-application-protocol-profile-mysql.sql`（建三表）与
   `0009-application-protocol-profile-seed-mysql.sql`（存量有效应用补 `apollo-projected`）。两者都是 `REQUIRED`，
   执行清单见 `scripts/sql/v1/execution-manifest.json`。
2. 管理面可用，调用方持有管理权限的 Bearer；租户与操作者由服务端上下文派生。
3. 已确认本租户需要哪些资源 URI（资源 URI 是稳定标识，不是抓取地址；登记和查询都不发网络请求）。

## 2. 事实来源（三张表）

| 表 | 唯一键 | 关键字段与规则 |
| --- | --- | --- |
| `sys_application_protocol_profile` | `app_id` | `tenant_id` 必须等于应用所属租户；`protocol_profile` ∈ {`apollo-projected`,`standard-jwt-oidc`,`introspection-only`}；`enabled` 默认 1；`profile_version` 从 1 单调递增 |
| `sys_api_resource` | `resource_indicator` 全局唯一 | 规范化 ASCII 绝对 URI（≤512 字符）；`tenant_id` 是所有者；`resource_scope=TENANT` 默认私有、`PLATFORM` 共享；`display_name`、`resource_type`；`enabled` 默认 1；`version` 从 1 起 |
| `sys_application_resource_binding` | `(app_id, resource_indicator)` | `tenant_id` 从应用派生；`audience` 为空时等于 resource URI，空串非法；`enabled=0` 不进入授权集合；`version` 从 1 起 |

平台共享资源（`resource_scope=PLATFORM`）可以被任意租户应用绑定，但平台行的新增、改名与停用**只能由 `master` 租户管理员**执行；
其它租户的管理界面应隐藏这些操作。租户私有资源只允许所属租户的应用绑定。

## 3. 管理 API 契约

统一前缀 `/admin/application/resource-catalog`，走宿主既有 `/admin/**` 安全边界，响应由 `@ResponseResult` 包装。
所有写操作都带 `@OptLogRecord` 操作日志（资源目录两类、资源绑定两类），不新增审计事件。

| 方法 | 路径 | 入参 | 语义 |
| --- | --- | --- | --- |
| GET | `/profile/{appId}` | 路径参数 | 返回 profile（`appId`/`tenantId`/`protocolProfile`/`profileVersion`）与有效绑定列表（`resourceIndicator`/`audience`/`version`）；未登记、停用或配置非法时 `data` 为 `null` |
| POST | `/page` | query：`current`、`size`，可选 `resourceScope`、`enabled`、`keyword` | 资源目录分页 |
| POST | `/list` | query：可选 `resourceScope` | 启用资源下拉列表 |
| POST | `/resource/save` | body：`resourceIndicator`、`displayName`、`resourceType`、`resourceScope`、`defaultAudience`、`enabled`、`expectedVersion` | 登记或更新目录行，返回规范化后的 URI |
| POST | `/resource/status` | body：`resourceIndicator`、`enabled`、`expectedVersion` | 启用/停用；停用前检查是否仍有启用绑定 |
| POST | `/binding/save` | body：`appId`、`resourceIndicator`、`audience`、`enabled`、`expectedVersion` | 登记或更新应用绑定 |
| POST | `/binding/remove` | body：`appId`、`resourceIndicator` | 删除绑定 |

## 4. 使用步骤

1. **登记资源**：`POST /resource/save`，`resourceScope=TENANT`（自有）或 `PLATFORM`（仅 `master`）。
   返回值是规范化后的 `resourceIndicator`，后续所有绑定都必须用这个值，不能改用前端输入的原始串。
2. **绑定资源**：`POST /binding/save`。`audience` 留空即等于 resource URI；只有确实需要对外暴露不同受众时才写入，
   且不要指望运行期从目录的 `default_audience` 隐式继承。
3. **读回确认**：`GET /profile/{appId}` 必须能看到该绑定；返回空说明 profile 或绑定不合法，先修登记，不要先开策略。
4. **开受众策略**：确认目标应用都已绑好后，再配置 `spark.iam.protocol-plane.*`（见
   [protocol-plane-and-audience.md](protocol-plane-and-audience.md)）。策略一开，未绑定 `resource` 的换令牌请求会立刻失败。
5. **前端**：只用 `GET /profile/{appId}` 与 `/list` 渲染可选资源，不维护 resource 常量，也不猜 `aud`。

示例（登记资源）：

```json
{"resourceIndicator":"https://api.example.com/orders","displayName":"订单 API",
 "resourceType":"BUSINESS_API","resourceScope":"TENANT","enabled":true,"expectedVersion":null}
```

示例（绑定，`audience` 省略即等于资源 URI）：

```json
{"appId":"AP20261014103","resourceIndicator":"https://api.example.com/orders",
 "audience":null,"enabled":true,"expectedVersion":null}
```

`expectedVersion` 为空表示不做版本校验（首次登记可用）；从 `GET /profile/{appId}` 或 `/page` 拿到版本后再传值，
可用它避免并发覆盖。

## 5. 预期结果

- 运行期快照 `RegisteredClientSnapshot.resourceIndicators` 取该应用的启用绑定集合；**没有 profile 行时视为空集合**，
  存量应用不会被拒绝。
- `/oauth/authorize` 请求带 `resource` 时，值必须落在绑定集合内，否则 `invalid_target`。
- `/oauth/token` 签发期由部署级受众策略决定 `aud`：`required-resource` 下缺 `resource` 即失败，`default-client` 下回退 `client_id`。

## 6. 错误矩阵

| 触发条件 | 对外表现 | 处置 |
| --- | --- | --- |
| 未认证或无管理权限 | 沿用现有 Bearer 闸门拒绝 | 检查调用方权限与租户 |
| 非法 profile / 非法 URI / 空串 audience | 400，拒绝变更；只读查询返回 `null` | 按规范化规则修正入参 |
| 资源 URI 与已有目录项冲突（含他租户） | 409，不披露他租户详情 | 复用已登记 URI 或换标识 |
| `expectedVersion` 与实际版本不符 | 409（CAS 冲突） | 重新读回版本再提交 |
| 非 `master` 租户新增/修改/停用 `PLATFORM` 行 | 拒绝 | 由 `master` 管理员执行 |
| 停用资源但仍有启用绑定 | 拒绝，只回报受影响绑定数量（不给应用清单，避免跨租户泄露） | 先解除绑定再停用 |
| 绑定未登记或他租户私有资源 | 拒绝 | 先登记资源或改绑自有资源 |
| 活跃绑定命中停用/孤儿资源、跨租户私有资源、非规范 URI | 整份快照为空（不静默丢弃坏绑定） | 修登记；期间该应用拿不到资源 |
| 数据库异常 | 向上传播，不回落默认 profile | 修数据库，不做降级放行 |
| `resource` 不在绑定集合 / `required-resource` 下缺 `resource` | `invalid_target`（400），发生在 `/oauth/authorize` 或 `/oauth/token` | 先绑定，再开策略 |

## 7. 未完成与缺口（必须在发布前知晓）

1. **profile 没有写接口**：本轮只实现资源目录与绑定的写 API；`protocol_profile` 的修改（例如从 `apollo-projected`
   显式改成 `standard-jwt-oidc`）目前只能由 `ApplicationServiceImpl.createDefault` 在应用创建时写入默认值，
   或由运维按授权流程改库。需要管理界面改 profile 时，必须先补 SP0-4 的 profile 写接口与它的校验（issuer/resource/高敏内省策略）。
2. **启动期全量绑定校验未全部落地**：当前只在运行期按需 fail-closed 解析；`standard-jwt-oidc` 的启用前提
   （issuer、resource、高敏内省策略）未做启动期全库扫描校验。
3. **目标库实测未做**：`0008`/`0009` 的 MySQL 版本、字符集、唯一索引键长效果尚未在目标库验证。

## 8. 回滚

- 先停用受影响应用的绑定或整体回滚到旧的受众策略（`audience-policy=default-client`），再评估是否需要停用资源。
- **不删除**共享资源目录与绑定数据；`enabled=false` 表示拒绝，不是“恢复旧逻辑”。
- 表结构本身是可重试基线：应用版本回滚后三表可以保留。MySQL DDL 不可事务回滚，确需删表必须另获授权，
  按 binding → resource → profile 顺序，并先确认所有消费者已撤回、已备份。

## 9. 验证命令

```sh
# 宿主 reactor（含资源目录、快照、受众策略相关测试）
JAVA_HOME=$(/usr/libexec/java_home -v 1.8) mvn -o test -pl authorization-server,user-web-bff -am

# 只跑本能力的针对性测试
JAVA_HOME=$(/usr/libexec/java_home -v 1.8) mvn -o test -pl authorization-server -am \
  -Dtest='ApplicationResourceCatalogControllerOptLogTest,ApplicationResourceCatalogServiceImplTest,ApplicationProtocolProfileRepositoryImplTest,ApolloAudiencePolicyConfigurationTest,PhaseZeroArchitectureBaselineTest'
```

`ApplicationResourceCatalogControllerOptLogTest` 断言“写操作必须有 `@OptLogRecord`、读操作必须没有”，
改动控制器时它是第一道防线。
