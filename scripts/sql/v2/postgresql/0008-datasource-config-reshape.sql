-- 051 发布前置：数据源配置结构对齐代码映射（PostgreSQL / KingbaseES 兼容路线）。
-- 与 MySQL 版本同口径：新增 db_type/host/port/database_name，删除旧 url/driver_class_name
-- （旧列 NOT NULL 且代码不再写入，保留会使 INSERT 失败）。
-- 前置：核对目标库、备份；确认新列尚不存在、行数为 0（>0 见文末）。
-- 幂等：只执行一次；重复执行会因列已存在报错（有意保护）。

-- SECTION 1 预检（应返回 0 行）
SELECT 'PRECHECK_FAILED_COLUMNS_EXIST' AS anomaly, column_name
FROM information_schema.columns
WHERE table_schema = current_schema() AND table_name = 'sys_datasource_config'
  AND column_name IN ('db_type', 'host', 'port', 'database_name');

-- SECTION 1b 数据量（只读）
SELECT 'PRECHECK_DATASOURCE_ROWS' AS info, COUNT(*) AS row_count FROM sys_datasource_config;

-- SECTION 2 增量
ALTER TABLE sys_datasource_config
  ADD COLUMN db_type varchar(32) NOT NULL,
  ADD COLUMN host varchar(255),
  ADD COLUMN port integer,
  ADD COLUMN database_name varchar(128) NOT NULL;

COMMENT ON COLUMN sys_datasource_config.db_type IS '数据库类型';
COMMENT ON COLUMN sys_datasource_config.host IS '主机';
COMMENT ON COLUMN sys_datasource_config.port IS '端口';
COMMENT ON COLUMN sys_datasource_config.database_name IS '库名';

-- SECTION 2b 删除旧列（仅在 SECTION 1b row_count = 0 时执行）
ALTER TABLE sys_datasource_config
  DROP COLUMN url,
  DROP COLUMN driver_class_name;

-- SECTION 3 后验（应返回 0 行）
SELECT 'POSTCHECK_FAILED_COLUMN' AS anomaly, expected.column_name
FROM (SELECT 'db_type' AS column_name, 'character varying' AS data_type, 32 AS max_len, 'NO' AS nullable
      UNION ALL SELECT 'host', 'character varying', 255, 'YES'
      UNION ALL SELECT 'port', 'integer', NULL, 'YES'
      UNION ALL SELECT 'database_name', 'character varying', 128, 'NO') expected
LEFT JOIN information_schema.columns c
  ON c.table_schema = current_schema() AND c.table_name = 'sys_datasource_config'
 AND c.column_name = expected.column_name
WHERE c.column_name IS NULL OR c.data_type <> expected.data_type
   OR c.is_nullable <> expected.nullable
   OR (expected.max_len IS NOT NULL AND c.character_maximum_length <> expected.max_len);

-- SECTION 4 后验：旧列必须已删除（应返回 0 行）
SELECT 'POSTCHECK_FAILED_LEGACY_COLUMN' AS anomaly, column_name
FROM information_schema.columns
WHERE table_schema = current_schema() AND table_name = 'sys_datasource_config'
  AND column_name IN ('url', 'driver_class_name');

-- ===== row_count > 0：先备份（CREATE TABLE ... AS SELECT），加列时去掉 NOT NULL，人工从 url 回填后收严再删旧列 =====
