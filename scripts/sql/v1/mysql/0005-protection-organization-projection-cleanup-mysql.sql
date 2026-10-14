-- v1/0005 MANUAL ONLY：组织动态属性保护投影清理脚本。
-- 表所有权：data-protection-adapter
-- 统一执行：spark-iam-server/scripts/sql/v1/mysql
-- 背景：组织相关数据保护已整体移除（2026-10-14）。ORGANIZATION 不再有保护目录、策略绑定和运行期
--       写入、遮蔽、精确查询、揭示消费者，sys_protected_field_value 中 owner_type = 'ORGANIZATION'
--       的投影行成为孤儿数据，本脚本按人工确认结果清理。
-- 执行前置（人工逐项确认，不作为自动门禁）：
--   1) 已确认 ORGANIZATION 保护目录、PolicyBinding 与运行期代码均已删除，且没有活动保护任务；
--   2) 非 master 租户组织数据按既定决策清空，或已确认保留不影响本次清理；
--   3) 已核对 sys_organization_attribute.field_value 中不存在 'adp:v1:' 信封；若存在，必须先完成明文
--      回写，或留存密文与 provider/keyVersion 证据后再删除投影（投影行携带 provider/keyVersion 版本元数据）。
-- 人工取证（变更前手工执行并留存结果，不作为门禁）：
--   SELECT tenant_id, COUNT(*) FROM sys_protected_field_value WHERE owner_type = 'ORGANIZATION' GROUP BY tenant_id;
--   SELECT COUNT(*) FROM sys_organization_attribute WHERE field_value LIKE 'adp:v1:%';
-- 执行范围：只删除 sys_protected_field_value 中 owner_type = 'ORGANIZATION' 的投影行；不触碰业务表、
--           sys_protected_field_reveal_audit 审计、sys_protected_field_mode_state 与批量任务表。

-- SECTION 1 预检：投影表必须存在，否则说明目标库未在 v1 基线，立即停止。
SELECT 'PRECHECK_FAILED' AS anomaly, 'sys_protected_field_value is missing' AS reason
FROM (SELECT 1) AS probe
WHERE NOT EXISTS (
    SELECT 1 FROM information_schema.tables
    WHERE table_schema = DATABASE() AND table_name = 'sys_protected_field_value'
);

-- SECTION 1 变更：删除组织动态属性投影。
DELETE FROM sys_protected_field_value WHERE owner_type = 'ORGANIZATION';

-- SECTION 2 后验：组织投影必须清零。
SELECT 'POSTCHECK_FAILED' AS anomaly, CAST(COUNT(*) AS CHAR) AS reason
FROM sys_protected_field_value
WHERE owner_type = 'ORGANIZATION'
HAVING COUNT(*) <> 0;
