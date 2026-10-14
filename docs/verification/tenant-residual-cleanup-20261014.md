# 租户删除边界收口与残余清理记录（2026-10-14）

## 结论

按业务决策收口租户删除边界：`sys_application_scope`、`sys_application_scope_data`、`sys_organization_region`
加入 `TenantScopedTableRegistry`；BinHub 三方登录快照链路（`sys_third_login_user` / `sys_third_login_user_binding`
及 Entity、Mapper、Repository、Service、HTTP/Dubbo 契约、SDK 客户端装配）、组织范围链路（`sys_organization_scope`
及 Controller/Service/Repository/契约）与旧迁移重试备份表 `sys_pfi_iso_ws7_retry_backup` 全部废弃，
新增 `v1/0006` 人工清理脚本并已在本地 `apollo_admin` 执行。

清理后按 `information_schema` 实际扫描全部 82 张仍含 `tenant_id` 的表：非 `master` 行均为 0。

## 代码变化

- 删除三方登录快照运行期链路与对外契约：authorization-server 的 `ThirdLogin*` Controller/Dubbo 适配、应用服务、
  Entity/Mapper/XML/Repository/DTO/VO/Convert，以及 integrations 中 `ThirdLogin*` API、HTTP 客户端、Dubbo 客户端、
  starter 装配和对应测试。
- `TenantScopedTableRegistry` 补入 3 张存量租户表；`TenantScopedTableRegistryArchitectureTest` 改为
  “全部活实体表必须被注册表覆盖”，允许注册表包含无 Entity 的存量表。
- `PhaseZeroArchitectureBaselineTest` 移除两张已废弃表的表名基线；`AdministrationApiRemoteBoundaryGuardTest`
  按删除后的实际引用数收敛基线（main 19 / test 21）。

## 本地库清理证据（apollo_admin）

| 项 | 清理前 | 清理后 |
| --- | ---: | ---: |
| `sys_third_login_user` / `sys_third_login_user_binding` / `sys_organization_scope` / `sys_pfi_iso_ws7_retry_backup` | 53 / 22 / 4 / 839 行 | 四表已 DROP（`v1/0006` 后验 0） |
| `sys_application_scope` 非 master 行 | 6 | 0 |
| `sys_application_scope_data` / `sys_organization_region` 非 master 行 | 0 / 0 | 0 / 0 |
| 孤儿租户 `330300`：`sys_enterprise_subject` / `sys_password_block` / `sys_protected_field_value` | 2 / 4 / 1 | 0 / 0 / 0 |
| 全库含 `tenant_id` 的表非 master 行 | 893 | **0（82 张表）** |

删除前备份（本地临时目录，未入仓库）：`/tmp/spark-iam-tenant-residual-20261014-114820/`
（三方登录与重试备份表的 `INSERT` 快照 914 条 + 孤儿行 TSV 7 条）与
`/tmp/spark-iam-key-domain-20261014-134909/sys_organization_scope.sql`（4 条）。

## 注意事项

- `master` 保护投影从 5 行变为 2 行是已确认的预期结果：用户随后删除了 `master` 租户中除 `user_type=master`
  用户（`1248084109452902400`，admin）外的其他用户数据；剩余 2 行投影均能匹配该存留用户。
- `sys_third_login_user_binding` 依赖 `sys_third_login_user` 作为锚点，两张表必须一起废弃；已同步删除。
- 本记录只证明本地库状态与代码静态/单元测试，不代表目标环境验收。

## master 用户清理后孤儿核查

按 `information_schema` 扫描全部含 `user_id` 列的表，`master` 租户中引用已删用户的孤儿行：

| 表 | 孤儿行 |
| --- | ---: |
| `sys_login_log` | 27 |
| `sys_user_consent` | 2 |
| `sys_user_verification_credential` | 1 |

其余含 `user_id` 的表（含保护投影、密码安全、Passkey、社交绑定等）均为 0；`sys_users` 中 master 租户仅剩
admin 一个有效用户。登录日志属审计流水，可按留存策略保留；`sys_user_consent` 与
`sys_user_verification_credential` 属于用户属主数据，建议随用户删除或单独授权后清理。
