# APP-PROFILE Step 1：数据基础与管理契约

状态：**Step 1 范围代码与本地单测完成**；MySQL 脚本已准备但未执行，未打包发布、未做目标环境验收。
范围：SP0-1 / SP0-2 / SP0-3。管理 HTTP CRUD、启动期全量绑定校验及 issuer/audience 策略接入由 SP0-4 / SP4-2（执行队列 Step 10）完成；本文件的 API 是契约草案，不是已可调用端点。

## 冻结输入与所有权

- 三种 profile：`apollo-projected`（默认投影+受信内省）、`standard-jwt-oidc`（显式本地验签+高敏内省）、`introspection-only`（仍为 JWT，授权必须内省）。缺失、非法和停用不得隐式回落。
- 2026-10-16 用户确认：resource URI 全局唯一，目录记录所属租户；平台资源共享；租户私有资源只允许所属租户应用绑定。
- profile 与资源目录/绑定由 Administration Application 唯一维护；client policy 不复制 profile 或资源列表。
- 本步不修改 `/authorize`、`/token`、JWKS、Discovery 和 introspection 的现有协议行为；只读新契约尚未接入 `RegisteredClientSnapshot`，不能把本步当作 audience 强制校验已经生效。

## 表与字段语义

| 表 | 唯一键 | 关键字段与规则 |
| --- | --- | --- |
| `sys_application_protocol_profile` | `app_id` | `tenant_id` 必须等于应用所属租户；`protocol_profile` 三选一；`enabled` 默认 1；`profile_version` 从 1 单调递增 |
| `sys_api_resource` | `resource_indicator` 全局唯一 | 规范化 ASCII 绝对 URI（512 字符上限）；`tenant_id` 为所有者；`resource_scope=TENANT` 默认私有，`PLATFORM` 共享；`display_name` 展示名、`resource_type` 显式业务类型；`enabled` 默认 1；`version` 从 1 起 |
| `sys_application_resource_binding` | `(app_id, resource_indicator)` | `tenant_id` 从应用派生；`audience=NULL` 时等于 resource URI，空串非法；`enabled=0` 不进入授权集合；`version` 从 1 起 |

三表均带主键及 `created_at/by`、`updated_at/by`。资源目录 `default_audience` 是管理界面的默认建议：只有管理操作显式选用并写入绑定后才生效。绑定没有覆盖值时，严格按总体方案使用 resource URI，不在运行期从目录隐式继承另一套 audience。

资源 URI 规范化：scheme/host 小写，移除 HTTP 80 / HTTPS 443 默认端口，规范化路径点段，Unicode 转 ASCII；其余 path/query 字节按 URI 保留，不做任意 URL 解码或路径大小写折叠。禁止相对 URI、fragment、user-info、前后空白；HTTP(S) 必须含合法 host。URI 是资源标识，不是服务端抓取地址；登记和查询均不触发网络请求。URI 建议长期稳定，已有目录项更名必须创建新项并显式迁移绑定。

## 实现入口与失败语义

- `ApplicationProtocolProfileQuery` 返回不可变快照；仓储通过 Spring 代理在 REPEATABLE_READ 只读事务中读取 profile 与绑定/目录左连接，不新增跨请求缓存；后续调用方若已有外层事务，必须保证隔离级别一致。数据库异常向上传播，禁止异常时回默认 profile。
- profile 缺失、停用、未知、版本非法或所属应用失效时返回空；活跃绑定命中孤儿/停用资源、跨租户私有资源、非规范 URI、非法版本时整份快照返回空，不静默丢弃坏的活跃绑定。
- 已停用的绑定不进入快照；一个应用可登记多个资源，每张 token 单资源的运行期约束由 Step 10 贯通。
- `ApplicationServiceImpl.save` 在原应用创建事务内调用 `createDefault`，只登记 `apollo-projected`；失败抛异常使原事务回滚，不继续初始化客户端。租户初始化也复用该创建流程。
- 应用删除同事务清理 profile 与绑定，不删除可共享资源目录；租户注销清单包含三表。
- 新快照本身不授予本地 JWT 验签资格；`standard-jwt-oidc` 的 issuer/resource/高敏 introspection 策略校验必须在管理写入和 Step 10 启动校验接好后，才允许显式启用。

## MySQL 准备与默认登记步骤

1. 备份应用和已有同名配置表，保留应用版本和脚本校验和。停止并发应用创建/配置写入；本轮没有执行该操作。
2. 按 manifest 执行 `0008-application-protocol-profile-mysql.sql`。先执行重复 appId、空标识、长度与租户预检；有结果立即停止。再建三表、验证列与唯一键，不自动修复现有不兼容表。
3. 执行 `0009-application-protocol-profile-seed-mysql.sql` 的预检，拒绝重复应用、非法 profile、孤儿或跨租户绑定；非空立即停止。
4. 执行 seed 事务，给存量有效且缺失配置的应用登记 `apollo-projected`、版本 1；已有显式 profile 不覆盖。后验必须没有缺失或租户不一致行。
5. 部署代码后创建新应用，检查 profile 与应用同事务登记；不通过客户端请求或前端常量决定 profile/resource/audience。

默认 SQL 的实质为：

```sql
INSERT INTO sys_application_protocol_profile
 (app_id,tenant_id,protocol_profile,enabled,profile_version,created_at,updated_at)
SELECT a.app_id,a.tenant_id,'apollo-projected',1,1,NOW(3),NOW(3)
FROM sys_application a WHERE a.is_delete=0 AND NOT EXISTS
 (SELECT 1 FROM sys_application_protocol_profile p WHERE p.app_id=a.app_id);
```

以上是说明片段；实际执行必须使用包含预检、审计字段和后验的 0009 脚本。没有自动资源 seed，不虚构 resource/audience；标准 profile 只能显式登记。

## 管理 API 契约草案（尚无 HTTP 实现）

路径位于现有 Bearer 管理边界，写操作必须有管理权限；租户/操作者从可信服务端上下文派生，不接受请求正文覆盖。沿用管理面响应模型，不返回 OAuth 协议错误包装。

| 方法与路径 | 入参/输出 | 约束 |
| --- | --- | --- |
| `GET /admin/application/protocol-profiles/{appId}` | profile、enabled、profileVersion、资源绑定列表 | 校验应用归属；不得查询其他租户私有应用 |
| `PUT /admin/application/protocol-profiles/{appId}` | `protocolProfile,enabled,expectedVersion` | CAS 更新，递增版本；标准 profile 必须通过 issuer/resource/高敏内省策略校验 |
| `GET /admin/application/api-resources` | 分页 `page,size,type,status`；返回显示名、URI、默认 audience、scope、状态、版本 | 返回本租户私有资源及平台共享资源；页大小设服务端上限 |
| `POST /admin/application/api-resources` | `resourceIndicator,displayName,resourceType,defaultAudience,resourceScope` | 规范化后全局判重；平台 scope 必须平台权限；所有者服务端派生，不允许抢注他方资源标识 |
| `PUT /admin/application/api-resources/{id}` | 展示信息、默认 audience、enabled、expectedVersion | URI/所有者/scope 不原地改写；停用影响下一次快照读取 |
| `GET /admin/application/resource-bindings/{appId}` | 绑定列表及每项 version | 应用归属先校验；返回绑定事实，不由前端拼 URI |
| `PUT /admin/application/resource-bindings/{appId}` | 显式差量列表，每项 resource URI、audience、enabled、expectedVersion；新增项版本 0 | 同事务先验证所有项，再全量提交；应用、目录和绑定版本冲突不部分成功；未登记或外租户私有 URI 拒绝 |

示例流程：目录查询 → 选取返回的 `resourceIndicator` → 绑定应用 → 读回确认 audience/version。自定义资源先 POST 目录再绑定，禁止直接将前端任意 URI 当作已登记资源。

```json
{
  "resourceIndicator": "https://api.example.com/orders",
  "displayName": "订单 API",
  "resourceType": "BUSINESS_API",
  "resourceScope": "TENANT"
}
```

绑定示例（audience 省略或 null，结果等于资源 URI）：

```json
{"changes":[{"resourceIndicator":"https://api.example.com/orders","audience":null,"enabled":true,"expectedVersion":0}]}
```

profile 修改示例：`{"protocolProfile":"apollo-projected","enabled":true,"expectedVersion":1}`。成功后版本 2，旧版本写入返回冲突；profile 不允许删除成“缺行默认”，停用使用 enabled=false。

具体管理错误码的注册与 HTTP 映射由 SP0-4 实现时落入现有 Administration 错误码体系；下表是 HTTP 语义契约，不引入未注册业务错误码。

| 场景 | 管理 API 草案行为 | 新只读查询行为 |
| --- | --- | --- |
| 非法 profile/URI/audience | 400，拒绝变更 | 非法登记返回空 |
| 未认证/无管理权限 | 沿用现有 Bearer 闸门与权限拒绝 | 不从请求主体读取配置 |
| 其他租户私有应用/资源 | 404 或管理面统一不可见语义，避免泄漏存在性 | 活跃非法绑定返回空 |
| URI 全局冲突 / CAS 旧版本 | 409；全局冲突不披露其他租户详情 | 不缓存陈旧配置 |
| 缺失 profile / 活跃绑定的目录停用或孤儿 | 拒绝启用或修改；先修登记 | 整份快照为空 |
| 数据库不可用 | 受控服务错误，不降级放行 | 异常传播 |

## 版本、失效、启动校验与回滚

本步新查询不缓存，管理数据库事务提交后下一次读取取新配置；不把 profile/resource 塞进既有 client policy 行缓存。Step 10 接入 RegisteredClientSnapshot 后，必须保证新配置读取仍不被旧行缓存掩盖，若新增缓存则需单独实现版本失效后才能开启。

启动期全量校验由 Step 10 接入：重复/孤儿/跨租户绑定、未知 profile、非规范 URI、非法版本以及 standard profile 缺 issuer/resource/高敏策略均失败关闭。当前不新增一个会默认全库扫描的启动 Bean，也不声称已有启动校验。

回滚先撤回本步应用版本（恢复不依赖新表的应用创建流程），再保留三表及数据作为可重试基线。不要把 enabled=false 当成恢复旧逻辑，它表示拒绝；也不要删除 profile 期望隐式默认。唯一索引要求 InnoDB 支持本脚本的完整键长度；实际 MySQL 版本、字符集与执行效果必须在获授权的迁移验收时核实，本轮不作数据库兼容性实测结论。MySQL DDL 不能事务回滚；如确需删表，必须另获授权、确认所有消费者撤回并备份后，按 binding → resource → profile 顺序处理。本步不提供自动 DROP 或执行清理。

## 证据边界

本地测试覆盖严格 profile 解析、URI 规则、快照不可变、跨租户/孤儿/停用失败、数据库故障不降级、默认登记失败阻断后续初始化，以及 manifest 完整性。Mockito 测试不是实际 MySQL 事务或 DDL 验收；目标库执行、管理 API HTTP 联调、issuer 接入及生产验收尚未完成。

## 2026-10-16 最终验证与交付清单

- JDK 8，在 spark-iam-server 根目录：`mvn -o test -pl authorization-server -am`。
- 最终日志：本机 `/private/tmp/spark-step1-server-final.log`；BUILD SUCCESS，退出码 0。
- authorization-server：1535 tests，0 failures，0 errors，5 skipped；本步新建四个测试类共 13 tests 全部通过。
- 首次红色基线为尚不存在的新契约编译失败；实现后定向验证通过。首轮全量验证发现新增三表未登记架构预期清单，精确补齐清单后最终全量通过，未删除或放宽断言。
- `git diff --check` 通过；manifest 的 9 个条目与 9 个 MySQL 文件一致。
- spark-iam 本步无源码改动；不重复运行已在 Step 0 通过的 Boot2/Boot3 框架基线。
- SQL 仅做文件/清单检查，未执行 MySQL DDL、seed 或真实事务测试；Maven test 不等于打包成功或发布完成。

### 文件清单（包含前序 Step 0 保留改动）

- `authorization-server/src/main/java/org/apollo/oauth/administration/application/application/service/ApplicationServiceImpl.java`
- `authorization-server/src/main/java/org/apollo/oauth/administration/platform/application/service/TenantScopedTableRegistry.java`
- `authorization-server/src/test/java/org/apollo/oauth/architecture/AuthenticationMapperTenantContractTest.java`
- `authorization-server/src/test/java/org/apollo/oauth/architecture/PhaseZeroArchitectureBaselineTest.java`
- `authorization-server/src/test/java/org/apollo/oauth/architecture/SparkIamMigrationExecutionManifestContractTest.java`
- `authorization-server/src/test/java/org/apollo/oauth/iam/interaction/infrastructure/SsoSessionEffectTest.java`
- `authorization-server/src/test/java/org/apollo/oauth/iam/interaction/interfaces/AuthorizationInteractionControllerContextBindingTest.java`
- `docs/implementation-plans/protocol-plane-token-binding-plan-20261015.md`
- `docs/implementation-plans/spark-iam-overall-implementation-plan-20261015.md`
- `scripts/sql/README.md`
- `scripts/sql/v1/execution-manifest.json`
- `authorization-server/src/main/java/org/apollo/oauth/administration/application/domain/repository/ApplicationProtocolProfileRepository.java`
- `authorization-server/src/main/java/org/apollo/oauth/administration/application/infrastructure/entity/ApiResource.java`
- `authorization-server/src/main/java/org/apollo/oauth/administration/application/infrastructure/entity/ApplicationProtocolProfile.java`
- `authorization-server/src/main/java/org/apollo/oauth/administration/application/infrastructure/entity/ApplicationResourceBinding.java`
- `authorization-server/src/main/java/org/apollo/oauth/administration/application/infrastructure/entity/ProtocolResourceBindingRow.java`
- `authorization-server/src/main/java/org/apollo/oauth/administration/application/infrastructure/mapper/ApiResourceMapper.java`
- `authorization-server/src/main/java/org/apollo/oauth/administration/application/infrastructure/mapper/ApplicationProtocolProfileMapper.java`
- `authorization-server/src/main/java/org/apollo/oauth/administration/application/infrastructure/mapper/ApplicationResourceBindingMapper.java`
- `authorization-server/src/main/java/org/apollo/oauth/administration/application/infrastructure/repository/ApplicationProtocolProfileRepositoryImpl.java`
- `authorization-server/src/main/java/org/apollo/oauth/administration/shared/contract/application/ApplicationProtocolProfileQuery.java`
- `authorization-server/src/main/java/org/apollo/oauth/administration/shared/contract/application/ApplicationProtocolProfileSnapshot.java`
- `authorization-server/src/main/java/org/apollo/oauth/administration/shared/contract/application/ApplicationProtocolProfileType.java`
- `authorization-server/src/main/java/org/apollo/oauth/administration/shared/contract/application/ApplicationResourceBindingSnapshot.java`
- `authorization-server/src/main/java/org/apollo/oauth/administration/shared/contract/application/ProtocolResourceUri.java`
- `authorization-server/src/test/java/org/apollo/oauth/administration/application/application/service/ApplicationProtocolProfileProvisioningTest.java`
- `authorization-server/src/test/java/org/apollo/oauth/administration/application/infrastructure/repository/ApplicationProtocolProfileRepositoryImplTest.java`
- `authorization-server/src/test/java/org/apollo/oauth/administration/shared/contract/application/ApplicationProtocolProfileSnapshotTest.java`
- `authorization-server/src/test/java/org/apollo/oauth/administration/shared/contract/application/ProtocolResourceUriTest.java`
- `docs/implementation-plans/application-protocol-profile-step1-20261016.md`
- `docs/implementation-plans/spark-iam-step0-baseline-20261016.md`
- `scripts/sql/v1/mysql/0008-application-protocol-profile-mysql.sql`
- `scripts/sql/v1/mysql/0009-application-protocol-profile-seed-mysql.sql`

## 2026-10-16 SQL 注释补充

0008 三张表均有表注释；已补齐 id、创建/更新审计字段注释，逐项核对 10 + 13 + 11 个字段全部有 COMMENT。仅修改建表脚本，未执行 SQL；已建表环境需要在获授权的后续迁移中单独同步注释。

## 2026-10-16 实体规范与主键策略修正

对照 ApplicationClientPolicy、ApplicationTokenPolicy 和 ApplicationClientFlowBinding，三个表实体统一使用 Serializable、serialVersionUID、链式访问器、ApiModel/ApiModelProperty、显式字段映射、租户 INSERT 填充及审计 INSERT/INSERT_UPDATE 填充。连接投影补齐字段说明和 Serializable，不声明 TableName/TableId。

用户确认默认使用 IdType.ASSIGN_ID（雪花算法）。三个表实体已统一；默认 profile 的手写 INSERT 显式接收 IdWorker 生成的主键，避免绕过实体注解。0008 不再声明 AUTO_INCREMENT；0009 存量一对一扩展行复用源应用已有的主键，并补齐与已有 profile 主键的碰撞预检。其他新增记录由应用侧分配雪花ID，不在SQL中模拟雪花算法。未执行数据库变更。

修正后验证：JDK 8 执行 `mvn -o test -pl authorization-server -am`，BUILD SUCCESS（2026-10-16 09:13）；包含默认 profile 显式雪花 ID 断言。日志 `/private/tmp/spark-entity-style-fix-final.log`。未执行 SQL、提交或发布。
