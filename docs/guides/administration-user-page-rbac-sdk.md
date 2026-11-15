# 用户分页 RBAC 查询与返回 SDK 指南

- 状态：**Active（2026-10-22）**
- 适用接口：`UserAdministrationOperations#pageUsers(UserPageQuery)`
- 适用模块：`administration-api`、`administration-client-dubbo`、`administration-client-http`、`administration-spring-boot-starter`
- 运行时前提：[Administration SDK 运行时契约](../deploy/administration-sdk-runtime-contract.md)

## 1. 适用范围

本指南说明业务应用如何通过 Administration SDK 分页查询用户，并按需携带 RBAC 结构化条件、
返回用户自身的 RBAC 权限快照。

需要区分两个独立概念：

| 开关                | 作用                               | 是否可选                 |
| ----------------- | -------------------------------- | -------------------- |
| `rbacDataQuery`   | 按组织、企业、角色、岗位等 RBAC 关系过滤用户        | 可选                   |
| `rbacDataEnabled` | 是否在每条用户结果中注入该用户自身的 `rbacData` 快照 | 可选，缺省或 `false` 表示不注入 |

两者互不依赖：

- 只传 `rbacDataQuery`：只过滤，不返回 RBAC 快照。
- 只传 `rbacDataEnabled=true`：不按 RBAC 条件过滤，但返回当前页用户各自的 RBAC 快照。
- 两者都传：先按 RBAC 条件过滤，再返回命中用户的 RBAC 快照。
- 两者都不传：普通用户分页。

## 2. 接入准备

业务应用引入 Administration starter，并通过 Spring 注入 `UserAdministrationOperations`：

```xml
<dependency>
    <groupId>org.apollo</groupId>
    <artifactId>administration-spring-boot-starter</artifactId>
    <version>1.0.0-SNAPSHOT</version>
</dependency>
```

```java
import org.apollo.integration.admin.api.principal.user.UserAdministrationOperations;
import org.springframework.beans.factory.annotation.Autowired;

@Autowired
private UserAdministrationOperations userAdministrationOperations;
```

Dubbo 或 HTTP 的选择由 starter 配置决定：

```yaml
spark:
  iam-server:
    administration:
      transport: dubbo
```

使用 HTTP 时额外配置：

```yaml
spark:
  iam-server:
    administration:
      transport: http
      http-base-url: http://127.0.0.1:8701
```

HTTP 传输的契约路径是 `/internal/api/v1/**`（2026-11-05 自 `/admin/api/v1/**` 硬切，无旧路径别名），
由 SDK Bearer 边界保护：调用方用户 Bearer 必须命中 sdk resource 并携带所需 scope
（查询 `iam.admin.read`、写入 `iam.admin.write`），租户只取身份租户；前提与配置键见
[Administration SDK 运行时契约 §3.1](../deploy/administration-sdk-runtime-contract.md)。

传输、调用上下文、错误码和 Dubbo 运行时前提见
[Administration SDK 运行时契约](../deploy/administration-sdk-runtime-contract.md)。

### 2.1 租户上下文

`UserPageQuery` 不接收 `tenantId`。服务端从可信调用上下文读取当前租户；租户缺失或为空时请求失败关闭。

业务应用必须在发起调用前建立自己的租户上下文，不得把 `tenantId` 放入 `UserPageQuery`，也不得使用固定 mock 租户。

## 3. 调用入口

```java
PageResult<UserResult> pageUsers(UserPageQuery query);
```

分页参数：

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `current` | `long` | 是 | 当前页，从 `1` 开始 |
| `size` | `long` | 是 | 每页数量 |

用户基础条件与 RBAC 条件可以组合使用。本文重点说明以下字段：

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `rbacDataQuery` | `RBACDataQuery` | RBAC 过滤条件 |
| `rbacDataEnabled` | `Boolean` | 是否返回 RBAC 快照 |

## 4. RBAC 查询模型

### 4.1 通用规则

- `rbacModel` 只允许 `RBAC0`、`RBAC1`、`RBAC2`，大小写敏感。
- `rbacModel` 决定唯一激活的查询分支：`rbac0`、`rbac1`、`rbac2` 只能有一个分支包含实际条件。
- 传入 `rbacDataQuery` 时，查询结果只包含用户自身 `rbacModel` 与请求 `rbacModel` 相同的用户。
- 空对象 `{}`、空列表或只包含空组合的分支不视为实际条件；推荐直接省略未使用的分支。
- 角色、岗位 ID 列表最多 `50` 项。
- 组织和企业名称最多 `50` 个字符，不能包含 `%`、`_` 或反斜杠。

### 4.2 RBAC0

```java
RBACDataQuery.builder()
        .rbacModel("RBAC0")
        .rbac0(RBAC0Query.builder()
                .organization(OrganizationQuery.builder()
                        .organizationId(10L)
                        .organizationName("研发")
                        .build())
                .enterprise(EnterpriseQuery.builder()
                        .socialCreditCode("91310000XXXXXXXXXX")
                        .enterpriseName("示例企业")
                        .build())
                .roleIdList(Collections.singletonList(100L))
                .stationIdList(Collections.singletonList(200L))
                .build())
        .build();
```

RBAC0 条件规则：

| 条件 | 规则 |
| --- | --- |
| 组织 | `organizationId`、`organizationName` 均非必填；只传一个也可以；同时传时要求命中同一个组织 |
| 企业 | `socialCreditCode`、`enterpriseName` 均非必填；只传一个也可以；同时传时要求命中同一条企业关系 |
| 角色 | 全局角色关系，按角色 ID 集合过滤 |
| 岗位 | 全局岗位关系，按岗位 ID 集合过滤 |
| 组合 | 组织、企业、角色、岗位之间按 AND 组合；至少提供一个实际筛选字段 |

只有组织 ID、没有企业条件也是合法请求：

```java
RBACDataQuery.builder()
        .rbacModel("RBAC0")
        .rbac0(RBAC0Query.builder()
                .organization(OrganizationQuery.builder()
                        .organizationId(10L)
                        .build())
                .build())
        .build();
```

### 4.3 RBAC1

RBAC1 使用 `organizationList` 表示多个“组织 + 角色”组合：

```java
RBACDataQuery.builder()
        .rbacModel("RBAC1")
        .rbac1(RBAC1Query.builder()
                .organizationList(Arrays.asList(
                        OrganizationRoleQuery.builder()
                                .organization(OrganizationQuery.builder()
                                        .organizationId(10L)
                                        .build())
                                .roleIdList(Collections.singletonList(100L))
                                .build(),
                        OrganizationRoleQuery.builder()
                                .organization(OrganizationQuery.builder()
                                        .organizationName("财务")
                                        .build())
                                .roleIdList(Collections.singletonList(200L))
                                .build()))
                .organizationMatchMode(MatchMode.ANY)
                .build())
        .build();
```

`organizationMatchMode`：

| 值 | 语义 |
| --- | --- |
| `ANY` | 命中任意一个组织角色组合即可，默认值 |
| `ALL` | 必须命中列表中的每一个组织角色组合 |

每个组织角色组合至少需要组织条件或角色 ID 列表中的一项。

### 4.4 RBAC2

RBAC2 使用 `dataList` 表示多个“组织 + 角色 + 岗位”组合：

```java
RBACDataQuery.builder()
        .rbacModel("RBAC2")
        .rbac2(RBAC2Query.builder()
                .dataList(Collections.singletonList(
                        OrganizationRoleStationQuery.builder()
                                .organization(OrganizationQuery.builder()
                                        .organizationId(10L)
                                        .build())
                                .roleIdList(Collections.singletonList(100L))
                                .stationIdList(Collections.singletonList(200L))
                                .build()))
                .organizationMatchMode(MatchMode.ANY)
                .build())
        .build();
```

RBAC2 约束：

- 有组织时，角色和岗位必须落在同一组织。
- 未提供组织时，不能同时传角色和岗位；可以只传角色，或只传岗位。
- `organizationMatchMode` 语义与 RBAC1 相同。

## 5. 请求示例

### 5.1 按组织过滤并返回 RBAC 快照

```java
UserPageQuery query = UserPageQuery.builder()
        .current(1)
        .size(20)
        .rbacDataQuery(RBACDataQuery.builder()
                .rbacModel("RBAC0")
                .rbac0(RBAC0Query.builder()
                        .organization(OrganizationQuery.builder()
                                .organizationId(10L)
                                .build())
                        .build())
                .build())
        .rbacDataEnabled(Boolean.TRUE)
        .build();

PageResult<UserResult> page = userAdministrationOperations.pageUsers(query);
```

### 5.2 只过滤，不返回 RBAC 快照

```java
UserPageQuery query = UserPageQuery.builder()
        .current(1)
        .size(20)
        .rbacDataQuery(RBACDataQuery.builder()
                .rbacModel("RBAC1")
                .rbac1(RBAC1Query.builder()
                        .organizationList(Collections.singletonList(
                                OrganizationRoleQuery.builder()
                                        .organization(OrganizationQuery.builder()
                                                .organizationId(10L)
                                                .build())
                                        .roleIdList(Collections.singletonList(100L))
                                        .build()))
                        .organizationMatchMode(MatchMode.ANY)
                        .build())
                .build())
        .rbacDataEnabled(Boolean.FALSE)
        .build();
```

此时每条 `UserResult.rbacData` 都为 `null`。

### 5.3 不按 RBAC 过滤，但返回当前页用户快照

```java
UserPageQuery query = UserPageQuery.builder()
        .current(1)
        .size(20)
        .rbacDataQuery(null)
        .rbacDataEnabled(Boolean.TRUE)
        .build();
```

此时用户来自普通用户分页；每条记录按该用户自身 `rbacModel` 返回对应分支。

## 6. 返回契约

### 6.1 分页结构

```java
public final class PageResult<T> {
    private List<T> records;
    private long total;
    private long current;
    private long size;
}
```

### 6.2 用户结果

`UserResult` 中的 RBAC 相关字段：

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `rbacModel` | `String` | 用户自身权限模型 |
| `rbacModelName` | `String` | 用户自身权限模型名称 |
| `rbacData` | `RBACRef` | RBAC 快照；仅在 `rbacDataEnabled=true` 且用户有快照时非空 |
| `organizationCount` | `Long` | 分页展示用组织数量 |

`email`、`phoneNumber` 等用户字段仍遵守现有保护字段读取规则，普通分页读取返回掩码值。

### 6.3 RBAC 快照结构

```text
RBACRef
├── rbacModel
├── rbacModelName
├── rbac0
│   ├── organization
│   ├── enterprise
│   ├── roleList
│   └── stationList
├── rbac1
│   ├── organizationList[]
│   │   ├── id
│   │   ├── type
│   │   ├── typeName
│   │   ├── name
│   │   └── roleList
│   ├── roleList
│   └── stationList
└── rbac2
    ├── data
    └── dataList[]
        ├── organization
        ├── roleList
        └── stationList
```

每个用户只会按自身 `rbacModel` 填充一个分支，其余两个分支为 `null`。

注意：当前 `pageUsers` 的 RBAC1 返回会填充 `rbac1.organizationList` 和 `rbac1.roleList`；
`rbac1.stationList` 是兼容字段，当前不填充，调用方不应依赖。

### 6.4 返回示例

```json
{
  "records": [
    {
      "id": 1001,
      "userCode": "U1001",
      "userType": "master",
      "rbacModel": "RBAC1",
      "rbacModelName": "角色分层模型(用户-组织-角色-权限模型)",
      "organizationCount": 2,
      "rbacData": {
        "rbacModel": "RBAC1",
        "rbacModelName": "角色分层模型(用户-组织-角色-权限模型)",
        "rbac0": null,
        "rbac1": {
          "organizationList": [
            {
              "id": "10",
              "type": "department",
              "typeName": "部门",
              "name": "研发中心",
              "roleList": [
                {
                  "id": 100,
                  "code": "developer",
                  "name": "开发人员",
                  "status": true
                }
              ]
            }
          ],
          "roleList": [
            {
              "id": 100,
              "code": "developer",
              "name": "开发人员",
              "status": true
            }
          ],
          "stationList": null
        },
        "rbac2": null
      }
    }
  ],
  "total": 1,
  "current": 1,
  "size": 20
}
```

## 7. 校验与失败语义

服务端在进入数据库前完成校验，以下请求会被拒绝：

| 场景 | 失败原因 |
| --- | --- |
| `rbacModel` 不是 `RBAC0/RBAC1/RBAC2` | 权限模型不支持 |
| 同时存在多个实际激活分支 | 查询条件同时包含多个 RBAC 分支 |
| `rbacModel` 对应分支没有实际条件 | 对应 RBAC 分支查询条件为空 |
| RBAC2 没有组织，同时传角色和岗位 | 无法保证角色和岗位属于同一组织 |
| 任一 ID 列表超过 50 项 | 查询列表超过上限 |
| 名称超过 50 字符或包含 `%`、`_`、反斜杠 | 模糊查询不满足安全边界 |
| 调用上下文没有当前租户 | 租户不能为空 |

## 8. 调用边界

- RBAC 查询条件只表达“查哪些用户”，不证明调用者有权查看这些用户。
- 业务应用必须在自己的入口完成身份、租户和业务权限校验。
- 不得把查询条件作为数据权限授权机制，也不得把服务端返回的 RBAC 快照当作调用者权限快照。
- `rbacDataEnabled=true` 会返回用户完整 RBAC 关系，应按敏感数据控制响应访问范围。

## 9. 完整 Java 调用示例

```java
import java.util.Collections;
import org.apollo.integration.admin.api.principal.user.UserAdministrationOperations;
import org.apollo.integration.admin.api.principal.user.query.OrganizationQuery;
import org.apollo.integration.admin.api.principal.user.query.RBAC0Query;
import org.apollo.integration.admin.api.principal.user.query.RBACDataQuery;
import org.apollo.integration.admin.api.principal.user.query.UserPageQuery;
import org.apollo.integration.admin.api.principal.user.result.UserResult;
import org.apollo.integration.admin.api.shared.paging.PageResult;

public class UserPageRbacExample {

    private final UserAdministrationOperations operations;

    public UserPageRbacExample(UserAdministrationOperations operations) {
        this.operations = operations;
    }

    public PageResult<UserResult> queryDevelopmentUsers() {
        UserPageQuery query = UserPageQuery.builder()
                .current(1)
                .size(20)
                .rbacDataQuery(RBACDataQuery.builder()
                        .rbacModel("RBAC0")
                        .rbac0(RBAC0Query.builder()
                                .organization(OrganizationQuery.builder()
                                        .organizationId(10L)
                                        .build())
                                .roleIdList(Collections.singletonList(100L))
                                .build())
                        .build())
                .rbacDataEnabled(Boolean.TRUE)
                .build();
        return operations.pageUsers(query);
    }
}
```

## 10. 相关源码

- [`UserAdministrationOperations`](../../integrations/administration-api/src/main/java/com/github/sparkzxl/integration/admin/api/principal/user/UserAdministrationOperations.java)
- [`UserPageQuery`](../../integrations/administration-api/src/main/java/com/github/sparkzxl/integration/admin/api/principal/user/query/UserPageQuery.java)
- [`RBACDataQuery`](../../integrations/administration-api/src/main/java/com/github/sparkzxl/integration/admin/api/principal/user/query/RBACDataQuery.java)
- [`UserResult`](../../integrations/administration-api/src/main/java/com/github/sparkzxl/integration/admin/api/principal/user/result/UserResult.java)
- [`RBACRef`](../../integrations/administration-api/src/main/java/com/github/sparkzxl/integration/admin/api/principal/access/ref/RBACRef.java)

