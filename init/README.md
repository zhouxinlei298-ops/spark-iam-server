# spark-iam-server 初始化基线（MySQL 5.7.26 兼容口径）

- 生成日期：2026-11-03
- 来源：dev 环境（`172.16.200.248:3306/apollo_dev_iam`，MySQL 5.7.26）完整库导出，共 **112 张表 / 10940 行**
- 基线状态：`master` 与 `platform-iam` 租户数据；**11 个用户**（含 3 个企业认证联调账号）；数据源配置表 0 行；`RETIRING` 永生客户端密钥 0 行

## 文件

| 文件 | 用途 |
| --- | --- |
| `spark-iam-server-baseline-full-mysql57.sql` | 整库重建脚本：结构 + 全量数据 + `find_in_set_multiple` 函数（每张表 `DROP TABLE IF EXISTS` 后重建） |
| `SHA256SUMS` | 上述 SQL 的 SHA-256 校验值 |

> 上一代基线（2026-10-14，110 表，来源本地 `apollo_admin`）已由本次基线取代；不再提供「仅结构」版本，结构核对请从本文件导出或对比 `information_schema`。

## 已内联的迁移

1. **`v2/mysql/0008-datasource-config-reshape`**：`sys_datasource_config` 直接以基线结构建表
   （`db_type` / `host` / `port` / `database_name`），不再包含 `url` / `driver_class_name`。
   dev 该表 0 行，无数据迁移。
2. **`v1/0012` 内省范围登记化**：`sys_application_protocol_profile` 已含
   `introspection_caller_trusted` / `introspection_exposable` 两列，登记值已就位
   （`apollo-iam-introspection` 为受信调用方；`AP20261021101`、`AP20261016101` 可被内省）。

## 企业认证联调账号（2026-11-03 并入）

与 `apollo-iam-server` 的业务库脚本（`apollo_dev_iam_business`）配套，用于登录后验证认证页提示矩阵：

| 账号 | 姓名 | 业务库中的企业认证状态 |
| --- | --- | --- |
| `15007135740` | 孔梦倩 | `AUTHENTICATING`（认证中） |
| `13708882792` | 骆欣燕 | `REJECTED`（认证未通过） |
| `13301762382` | 张厚生 | `REJECTED`（认证未通过） |

三个账号均为 `registrationType=1` 企业用户，各带 `idNumber` / `registrationType` 两条扩展属性；密码沿用其原值（脚本内为密文，不含明文）。发布前如不需要联调数据，可按上述账号删除。

另有 `18380104973`（能佳毅）为已认证联调账号（业务侧 `CERTIFIED` + 有效期）。

## MySQL 5.7 兼容性处理

- 表/列排序规则 `utf8mb4_0900_ai_ci` 统一替换为 `utf8mb4_general_ci`（`utf8mb4_bin` 保留）
- 已剥离全部 `DEFINER=...`（函数 `find_in_set_multiple` 保留，逻辑不变）
- 已确认无 `DEFAULT ENCRYPTION`、`INVISIBLE`、函数索引等 MySQL 8 专有语法
- 回放验证：在 MySQL 8.4.11 完成整库导入，112 表 + 1 函数 + 0008 新列 + 8 用户均符合预期；
  **MySQL 5.7.26 目标环境仍需人工按下方步骤执行并完成后验**

## 人工执行步骤（开发/测试环境）

```bash
# 1. 建库（整库重建：目标库中属于本基线的表会被 DROP 后重建）
mysql -h<host> -P<port> -u<user> -p --default-character-set=utf8mb4 \
      -e "CREATE DATABASE IF NOT EXISTS <目标库> DEFAULT CHARACTER SET utf8mb4"

# 2. 导入（脚本内不含 USE / CREATE DATABASE，必须显式 -D 指定目标库）
mysql -h<host> -P<port> -u<user> -p --default-character-set=utf8mb4 \
      -D <目标库> < spark-iam-server-baseline-full-mysql57.sql

# 3. 校验文件完整性
shasum -a 256 -c SHA256SUMS
```

**破坏性**：基线内每张表 `DROP TABLE IF EXISTS` 后重建，数据整体替换；目标库中不在本基线内的表不会被删除。

## 覆盖后校验（应全部符合）

```sql
-- 表数量：112
SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE();

-- 数据源配置：新列在、旧列无
SELECT column_name FROM information_schema.columns
 WHERE table_schema = DATABASE() AND table_name = 'sys_datasource_config'
   AND column_name IN ('db_type','host','port','database_name');
SELECT COUNT(*) FROM information_schema.columns
 WHERE table_schema = DATABASE() AND table_name = 'sys_datasource_config'
   AND column_name IN ('url','driver_class_name');   -- 期望 0

-- 0012：两列存在且登记正确
SELECT app_id, introspection_caller_trusted, introspection_exposable
  FROM sys_application_protocol_profile
 WHERE app_id IN ('apollo-iam-introspection','AP20261021101','AP20261016101');

-- 无 RETIRING 永生行
SELECT COUNT(*) FROM sys_application_client_secret
 WHERE status = 'RETIRING' AND expires_at IS NULL;   -- 期望 0
```

## 环境相关提示

- 本基线保留 dev 的应用地址（如 `spark-user-web.apollo-dev.svc.cluster.local`）。本地联调请使用
  `deploy-config/db/apollo_dev_iam.local.sql`（仅 3 处应用地址不同）。
- 本基线只覆盖 spark/用户库；apollo-iam-server 的企业认证业务表在
  `apollo_dev_iam_business`（另一份脚本管理），不在本文件内。
