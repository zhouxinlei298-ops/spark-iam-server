# spark-iam-server 初始化基线（MySQL 5.7.26）

- 生成日期：2026-10-14
- 来源：本地 `apollo_admin`（MySQL 8.4.11）纯净基线导出，已按 MySQL 5.7 兼容口径处理
- 基线状态：仅 `master` 租户；1 个 `admin` 用户；保护投影 0；`adp:v1:` 密文 0；
  `sys_third_login_user`、`sys_third_login_user_binding`、`sys_organization_scope`、`sys_pfi_iso_ws7_retry_backup` 已不存在

## 文件

| 文件 | 用途 |
| --- | --- |
| `spark-iam-server-baseline-full-mysql57.sql` | 结构 + 数据 + `find_in_set_multiple` 函数；整库重建 110 张表（含 `DROP TABLE IF EXISTS`） |
| `spark-iam-server-baseline-schema-mysql57.sql` | 仅结构，无数据，用于空库建表或核对 |
| `SHA256SUMS` | 两个 SQL 的 SHA-256 校验值 |

## 与 MySQL 8.4 源库的兼容性处理

- 表/列排序规则由 `utf8mb4_0900_ai_ci` 统一替换为 MySQL 5.7 可用的 `utf8mb4_general_ci`
- 已剥离全部 `DEFINER=...`
- 已扫描确认无 `DEFAULT ENCRYPTION`、`INVISIBLE`、`NOT ENFORCED`、函数索引等 MySQL 8 专有语法
- 已验证内容：无 `adp:v1:` 密文、无非 master 租户数据（`330300` 仅出现在 `sys_area` 行政区划编码）

注意：该脚本在 MySQL 8.4.11 完成过同版本导入回放（替换排序规则前）；排序规则替换后的脚本
未能在本机 MySQL 5.7 容器完成回放（官方 5.7 镜像在当前 arm 机器无法运行），需由人工在目标
MySQL 5.7.26 环境执行并按下文后验。

## 人工执行步骤（开发/测试环境）

```bash
# 1. 建库（整库重建；目标库会 DROP + CREATE 全部 110 张表）
mysql -h<host> -P<port> -u<user> -p -e "CREATE DATABASE IF NOT EXISTS <db> CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci"

# 2. 导入完整基线
mysql -h<host> -P<port> -u<user> -p <db> < init/spark-iam-server-baseline-full-mysql57.sql

# 3. 校验文件完整性
shasum -a 256 -c init/SHA256SUMS
```

## 导入后必须执行的后验 SQL

```sql
SELECT COUNT(*) AS tables_should_be_110
FROM information_schema.tables
WHERE table_schema = DATABASE() AND table_type = 'BASE TABLE';

SELECT COUNT(*) AS tenants_should_be_1 FROM tenant_info;
SELECT COUNT(*) AS users_should_be_1 FROM sys_users;
SELECT COUNT(*) AS projections_should_be_0 FROM sys_protected_field_value;
SELECT COUNT(*) AS legacy_tables_should_be_0
FROM information_schema.tables
WHERE table_schema = DATABASE()
  AND table_name IN ('sys_third_login_user', 'sys_third_login_user_binding',
                     'sys_organization_scope', 'sys_pfi_iso_ws7_retry_backup');
```

## 安全注意

`spark-iam-server-baseline-full-mysql57.sql` 包含 master 基线敏感数据（admin 口令散列、
master 客户端 secret、密封后的凭据等）。该文件按业务要求已放在仓库目录中，提交与传输必须
遵循仓库安全策略；禁止将其放入前端包、日志或公开渠道。
