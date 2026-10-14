# 租户初始化与删除演练（2026-10-08）

## 结论

在本地前端 `http://localhost:3000` 和已启动的 local 后端完成 `tenant-temp` 创建、工作租户切换、应用配置读取和删除。删除后扫描数据库全部 86 张含 `tenant_id` 的表，`tenant-temp` 记录总数为 0；按租户 ID、创建的两个应用 ID 和管理员用户 ID 扫描 Redis，关联缓存键为 0。

本次使用“不启用 OSS”。验证结果不包含 OSS 授权、上传、对象清理、管理员实际登录或 OAuth/OIDC 协议认证验收。演练应用使用 `.example.com` 占位地址，仅验证初始化落库和配置展示，没有验证这些地址的连通性。

## 创建结果

创建前上述 86 张表中 `tenant-temp` 记录总数为 0。创建后新增 95 条租户记录：

| 表 | 记录数 |
| --- | ---: |
| tenant_info | 1 |
| sys_users | 1 |
| sys_user_role_relation | 1 |
| sys_roles | 5 |
| sys_role_group | 8 |
| sys_organization_group | 7 |
| sys_station_group | 7 |
| sys_application | 2 |
| sys_application_client | 2 |
| sys_application_client_flow_binding | 2 |
| sys_application_client_scope | 8 |
| sys_application_mfa | 8 |
| sys_template | 2 |
| sys_template_field | 33 |
| tenant_flow_selection | 5 |
| tenant_login_policy | 1 |
| tenant_passkey_config | 1 |
| sys_protected_field_value | 1 |

管理员关联 `admin_role`。模板字段分别为 `organization` 32 个、`user` 1 个。PC/WAP 应用地址与向导输入一致。切换到 `tenant-temp` 后，首页显示用户 1 人、应用 2 个、角色 5 个，应用列表与 PC 应用详情可正常读取。

## 删除与残留核验

- 从管理员租户通过删除确认框删除 `tenant-temp`，页面提示“删除成功”，按演练租户名称查询得到 0 条。
- 后端日志记录：`tenant data deleted: tenantId=tenant-temp, tables=80, rows=95`。
- 删除后对全部 86 张含 `tenant_id` 的表执行参数化计数，所有计数均为 0，`tenant_info` 中也不存在该租户。
- 应用配置读取后产生 1 个关联 Redis 缓存键；删除后按租户 ID、应用 ID、用户 ID 扫描，匹配键由 1 降至 0。未读取或记录缓存值。
- 从创建提交前至删除结束的后端日志中，新增 ERROR 与异常均为 0。

## 演练发现与代码修复

初始化预览显示 4 个角色，但实际初始化为 5 个。原因是预览只计算模板中的管理员角色与 3 个业务角色，没有包含登录策略初始化补建的 `public_registration_user`。

`TenantBootstrapPlanService` 的预览计数现包含该默认角色，并新增预览角色数为 5 的回归断言。本轮代码未重启加载进当前后端进程；该预览修复通过编译和单测，尚未在重启后的浏览器中验证。

验证命令（Java 8）：

```sh
mvn -pl authorization-server -am test \
  -Dtest=TenantBootstrapPlanServiceTest,TenantBootstrapPlanLoaderTest,TenantBootstrapPlanApplierTest,TenantScopedTableRegistryArchitectureTest \
  -Dsurefire.failIfNoSpecifiedTests=false
```

结果：8 个测试通过，0 失败、0 错误、0 跳过；`git diff --check` 通过。

## 存量租户清理的边界

数据库曾有 6 张含 `tenant_id` 的表未进入当前删除注册表。2026-10-14 收口：`sys_application_scope`、
`sys_application_scope_data`、`sys_organization_region` 已加入删除注册表；`sys_third_login_user`
（连同 `sys_third_login_user_binding`）与 `sys_pfi_iso_ws7_retry_backup` 已按废弃链路删除运行期代码并执行
`v1/0006` 人工清理脚本；`sys_protected_field_value_ws7_pre_n1_backup` 此前已不存在。

本次演练在创建前、创建后和删除后都检查了这 6 张表，均没有 `tenant-temp` 数据。该结果证明本次演练租户无残留，不能证明已有历史数据的租户注销会覆盖这些表。历史/兼容表与备份表的清理归属需要单独确认，未在本次修改中扩展删除范围。

整体健康端点受 OSS 运行配置影响显示 `OUT_OF_SERVICE`，其中数据库与 Redis 为 `UP`；本次未启用 OSS 的租户创建和删除正常完成。
