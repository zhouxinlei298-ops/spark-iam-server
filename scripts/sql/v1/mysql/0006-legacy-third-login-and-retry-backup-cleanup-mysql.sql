-- v1/0006 MANUAL ONLY：废弃三方登录快照、组织范围与旧迁移重试备份表清理脚本。
-- 统一执行：spark-iam-server/scripts/sql/v1/mysql
-- 背景：spark-iam-server 作为独立新服务，不再承载 BinHub 三方登录注册快照与组织范围绑定；
--       sys_pfi_iso_ws7_retry_backup 仅服务旧库迁移适配，运行期无代码消费者。
-- 执行前置（人工逐项确认，不作为自动门禁）：
--   1) 代码中 sys_third_login_user / sys_third_login_user_binding / sys_organization_scope /
--      sys_pfi_iso_ws7_retry_backup 已无 Entity、Mapper、Repository、Controller 或 XML 消费者；
--   2) 已按需备份四张表数据（本脚本只 DROP，不迁移、不双读）；
--   3) 目标库确认不再需要 BinHub 三方登录快照、组织范围绑定与 ISO 重试备份历史。

-- SECTION 1 结构变更。
DROP TABLE IF EXISTS sys_third_login_user_binding;
DROP TABLE IF EXISTS sys_third_login_user;
DROP TABLE IF EXISTS sys_organization_scope;
DROP TABLE IF EXISTS sys_pfi_iso_ws7_retry_backup;

-- SECTION 2 后验：四张废弃表必须全部不存在。
SELECT 'POSTCHECK_FAILED' AS anomaly, table_name AS reason
FROM information_schema.tables
WHERE table_schema = DATABASE()
  AND table_name IN ('sys_third_login_user', 'sys_third_login_user_binding', 'sys_organization_scope',
      'sys_pfi_iso_ws7_retry_backup')
GROUP BY table_name
HAVING COUNT(*) <> 0;
