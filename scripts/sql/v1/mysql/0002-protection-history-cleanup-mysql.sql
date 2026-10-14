-- v1/0002 MANUAL ONLY：历史迁移辅助表人工清理脚本。
-- 执行前置：仅当目标库仍残留旧仓库的历史迁移辅助表时执行；新建的 spark-iam-server 库上全部为 DROP IF EXISTS 空操作。
-- 该脚本只做结构清理，不依赖其他服务，不迁移、不备份、不双读。

-- SECTION 1 结构变更。
DROP TABLE IF EXISTS sys_protected_field_manual_correction;
DROP TABLE IF EXISTS sys_protected_field_migration_lock;
DROP TABLE IF EXISTS sys_protected_field_migration_isolation;
DROP TABLE IF EXISTS sys_protected_field_migration_failure;
DROP TABLE IF EXISTS sys_protected_field_migration_task_checkpoint;
DROP TABLE IF EXISTS sys_protected_field_migration_checkpoint;

-- SECTION 2 后验：历史迁移辅助表必须全部不存在。
SELECT 'POSTCHECK_FAILED' AS anomaly, table_name AS reason
FROM information_schema.tables
WHERE table_schema = DATABASE()
  AND table_name IN (
      'sys_protected_field_migration_checkpoint', 'sys_protected_field_migration_task_checkpoint',
      'sys_protected_field_migration_failure', 'sys_protected_field_migration_isolation',
      'sys_protected_field_migration_lock', 'sys_protected_field_manual_correction'
  )
GROUP BY table_name
HAVING COUNT(*) <> 0;
