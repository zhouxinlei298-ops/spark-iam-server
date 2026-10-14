# 组织数据保护移除与投影清理记录（2026-10-14）

## 结论

组织相关数据保护已按业务决策整体移除：`protection/dynamic-protected-attributes.json`、全部 `organization`
PolicyBinding、动态属性目录与组织属性受保护读写/遮蔽/精确查询/揭示代码、以及对应测试均已删除，组织属性回落
普通 EAV 读写。随后在本地联调库 `apollo_admin`（`127.0.0.1:3306`，容器 `mysql_web`）执行人工清理步骤
`scripts/sql/v1/mysql/0005-protection-organization-projection-cleanup-mysql.sql`，删除
`sys_protected_field_value` 中 `owner_type = 'ORGANIZATION'` 的 123 行投影。

本次只在本地联调库执行；生产或其它环境的组织投影仍需按同一 MANUAL 脚本单独确认后执行，未在此记录范围内。

## 清理前取证

| 项 | 值 |
| --- | ---: |
| `sys_protected_field_value` 中 `ORGANIZATION` 投影行 | 123（10 个非 master 租户：210500、320999、330108、330304、330324、330382、330700、331002、420923、652701） |
| 其中 `tenant_id = 'master'` 的行 | 0 |
| 投影行总数（全部 owner type） | 839 |
| `sys_organization_attribute` 中 `field_value LIKE 'adp:v1:%'` 的行 | 123 |
| 找不到对应密文业务行的 `ORGANIZATION` 投影 | 0（123 行全部能按 `owner_id + 物理字段编码` 匹配到密文业务行） |
| `sys_protected_field_reveal_audit` 中 `ORGANIZATION` 行 | 6（审计记录，本次不删除） |

## 执行与后验

| 项 | 清理前 | 清理后 |
| --- | ---: | ---: |
| `sys_protected_field_value` 中 `ORGANIZATION` 行 | 123 | 0 |
| `sys_protected_field_value` 总行数 | 839 | 716 |
| `USER` / `ENTERPRISE` / `ENTERPRISE_AUTH` / `ENTERPRISE_SUBJECT` 行 | 387 / 195 / 70 / 64 | 387 / 195 / 70 / 64（未变） |
| `sys_organization_attribute` 行 | 5751 | 5751（未变） |
| `sys_protected_field_reveal_audit` 中 `ORGANIZATION` 行 | 6 | 6（未变） |

执行方式：`docker exec -i -e MYSQL_PWD mysql_web mysql -h127.0.0.1 -u<user> apollo_admin < scripts/sql/v1/mysql/0005-protection-organization-projection-cleanup-mysql.sql`
（凭据取自 Nacos `spark-iam-server.yaml`，未落盘、未输出）。脚本内置预检非空即停止、后验要求 `ORGANIZATION` 行数为 0，
本次两次门禁均为空（通过）。

删除前备份（保留在本地临时目录，未入库仓库）：

- `/tmp/spark-iam-org-projection-cleanup-20261014-093358/projections-organization.sql`：123 条 `INSERT` 形式投影快照（含 `owner_id`、`field_code`、`masked_value`、`eq_idx`、`provider_id`、`provider_version`、`key_version`、`index_key_version`、`profile_version`）；
- `/tmp/spark-iam-org-projection-cleanup-20261014-093358/organization-attribute-envelopes.tsv`：123 条密文业务行（组织 ID、物理字段编码、`adp:v1:` 信封）。

## 残余与未验证项

- `sys_organization_attribute` 仍有 123 行 `adp:v1:` 密文（全部属于非 master 租户）。按“后续只保留 master 租户”的
  决策，这些行将随后续非 master 租户数据清空一并处理；在此之前它们在页面上会按普通属性原样显示信封值，不再有
  解密的运行期路径。如需先解密回写，必须使用删除前备份中保留的 `provider/keyVersion` 元数据配合数据保护服务执行。
- `sys_protected_field_reveal_audit` 的 6 条 `ORGANIZATION` 揭示审计按审计留存策略保留，未删除。
- 本次未做真实服务启动验收（应用启动依赖 Nacos 与数据库）；组织属性读写与揭示路径的验证来自单元测试与本次库内数据核对。
- Kingbase 方言脚本已按业务口径整体废弃：后续 Kingbase 库由 MySQL 结构一次性重建，`scripts/sql/v1/` 只保留
  MySQL 一种方言（`execution-manifest.json` 与契约测试同步收敛，并断言 `kingbase/` 目录不再出现）。
