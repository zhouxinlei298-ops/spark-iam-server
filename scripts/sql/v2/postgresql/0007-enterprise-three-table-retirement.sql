-- v2/0007 MANUAL ONLY：企业三张表退役（sys_enterprise_auth / sys_enterprise_qualification / sys_enterprise_subject）。
-- 表所有权：spark-iam-server authorization-server（principal 域）
-- 统一执行：spark-iam-server/scripts/sql/v2/postgresql
-- 背景：2026-10-26 最终口径——企业仅保留 sys_enterprise（企业管理）与 sys_enterprise_ca（CA 认证链路）；
--       三张表的 SDK 契约面、HTTP 管理面与实体/仓储已从代码删除（EnterpriseSurfaceRetiredBoundaryTest 锁定），
--       本脚本清理两个已退役主体类型的保护投影孤儿数据，并删除三张表。
-- 执行前置（人工逐项确认，不作为自动门禁）：
--   1) 已部署不含三张表管理面的应用版本，且没有进行中的保护批量任务；
--   2) 已按变更流程完成三张表数据备份（本脚本为不可逆 DROP）；
--   3) sys_user_role_relation 中 relation_type='enterprise' 的历史绑定按 031 §4 另立决定处理，本脚本不触碰。
-- 人工取证（变更前手工执行并留存结果，不作为门禁）：
--   SELECT owner_type, COUNT(*) FROM sys_protected_field_value
--     WHERE owner_type IN ('ENTERPRISE_AUTH','ENTERPRISE_SUBJECT') GROUP BY owner_type;
-- 执行范围：只删除 sys_protected_field_value 中 owner_type 为 ENTERPRISE_AUTH / ENTERPRISE_SUBJECT 的投影行，
--           并 DROP 三张企业表；不触碰 sys_enterprise、sys_enterprise_ca、揭示审计与模式状态表。

-- SECTION 1 预检：投影表必须存在，否则说明目标库未在保护基线内，立即停止。
SELECT 'PRECHECK_FAILED' AS anomaly, 'sys_protected_field_value is missing' AS reason
FROM (SELECT 1) AS probe
WHERE NOT EXISTS (
    SELECT 1 FROM information_schema.tables
    WHERE table_schema = current_database() AND table_name = 'sys_protected_field_value'
);

-- SECTION 1 变更：删除已退役主体的保护投影，随后删除三张表。
DELETE FROM sys_protected_field_value WHERE owner_type IN ('ENTERPRISE_AUTH', 'ENTERPRISE_SUBJECT');
DROP TABLE IF EXISTS sys_enterprise_auth;
DROP TABLE IF EXISTS sys_enterprise_qualification;
DROP TABLE IF EXISTS sys_enterprise_subject;

-- SECTION 2 后验：投影必须清零，三张表必须不存在。
SELECT 'POSTCHECK_FAILED' AS anomaly, CAST(COUNT(*) AS CHAR) AS reason
FROM sys_protected_field_value
WHERE owner_type IN ('ENTERPRISE_AUTH', 'ENTERPRISE_SUBJECT')
HAVING COUNT(*) <> 0;
SELECT 'POSTCHECK_FAILED' AS anomaly, 'retired enterprise tables still exist' AS reason
FROM (SELECT 1) AS probe
WHERE EXISTS (
    SELECT 1 FROM information_schema.tables
    WHERE table_schema = current_database()
      AND table_name IN ('sys_enterprise_auth', 'sys_enterprise_qualification', 'sys_enterprise_subject')
);
