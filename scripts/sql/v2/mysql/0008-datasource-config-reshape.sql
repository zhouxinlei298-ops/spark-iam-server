-- 051 发布前置：数据源配置结构对齐代码映射（旧 url/driver_class_name → 基线离散列）。
-- 背景：历史库的 sys_datasource_config 只有 url + driver_class_name（均 NOT NULL），而当前
--       DatasourceConfig 实体/基线按 db_type/host/port/database_name 映射且不写 url：
--       SELECT 会 Unknown column，INSERT 会因旧 NOT NULL 列无默认值失败（数据源管理、工单执行为此 500）。
-- 前置：核对目标库、备份；确认新列尚不存在、旧列结构与行数（行数 >0 时不得直接执行本脚本，见文末）。
-- 幂等：只执行一次；重复执行会因列已存在报错（有意保护）。
-- 方言：MySQL 5.7+/8.x。

-- SECTION 1 预检（应返回 0 行）
SELECT 'PRECHECK_FAILED_COLUMNS_EXIST' anomaly, column_name
FROM information_schema.columns
WHERE table_schema = DATABASE() AND table_name = 'sys_datasource_config'
  AND column_name IN ('db_type', 'host', 'port', 'database_name');

-- SECTION 1b 数据量（只读）：本步骤假定 0 行；>0 必须先人工回填（见文末）
SELECT 'PRECHECK_DATASOURCE_ROWS' info, COUNT(*) row_count FROM sys_datasource_config;

-- SECTION 2 增量：新增基线列
ALTER TABLE sys_datasource_config
  ADD COLUMN db_type varchar(32) NOT NULL COMMENT '数据库类型' AFTER `name`,
  ADD COLUMN host varchar(255) DEFAULT NULL COMMENT '主机' AFTER `db_type`,
  ADD COLUMN port int DEFAULT NULL COMMENT '端口' AFTER `host`,
  ADD COLUMN database_name varchar(128) NOT NULL COMMENT '库名' AFTER `port`;

-- SECTION 2b 删除旧列：代码不再写入，保留会因 NOT NULL 导致 INSERT 失败
-- （仅在 SECTION 1b row_count = 0 时直接执行；有数据先回填再删）
ALTER TABLE sys_datasource_config
  DROP COLUMN `url`,
  DROP COLUMN `driver_class_name`;

-- SECTION 3 后验（应返回 0 行）：按 data_type + 字符长度校验，不用 column_type（MySQL 8 不显示 int 宽度）
SELECT 'POSTCHECK_FAILED_COLUMN' anomaly, expected.column_name
FROM (SELECT 'db_type' column_name, 'varchar' data_type, 32 max_len, 'NO' nullable
      UNION ALL SELECT 'host', 'varchar', 255, 'YES'
      UNION ALL SELECT 'port', 'int', NULL, 'YES'
      UNION ALL SELECT 'database_name', 'varchar', 128, 'NO') expected
LEFT JOIN information_schema.columns c
  ON c.table_schema = DATABASE() AND c.table_name = 'sys_datasource_config'
 AND c.column_name = expected.column_name
WHERE c.column_name IS NULL OR c.data_type <> expected.data_type
   OR c.is_nullable <> expected.nullable
   OR (expected.max_len IS NOT NULL AND c.character_maximum_length <> expected.max_len)
   OR c.column_comment = '';

-- SECTION 4 后验：旧列必须已删除（应返回 0 行）
SELECT 'POSTCHECK_FAILED_LEGACY_COLUMN' anomaly, column_name
FROM information_schema.columns
WHERE table_schema = DATABASE() AND table_name = 'sys_datasource_config'
  AND column_name IN ('url', 'driver_class_name');

-- ===== row_count > 0 时的处理流程（不要直接跑 SECTION 2b）=====
-- 1) 备份：CREATE TABLE sys_datasource_config_bak_<日期> AS SELECT * FROM sys_datasource_config;
-- 2) 把 SECTION 2 的两列 NOT NULL 改为 NULL 后执行；
-- 3) 人工从旧 url 解析 host/port/database_name（不同驱动格式不同，禁止猜测），无法解析的行由业务方重录；
-- 4) MODIFY 为 NOT NULL 后执行 SECTION 2b。
