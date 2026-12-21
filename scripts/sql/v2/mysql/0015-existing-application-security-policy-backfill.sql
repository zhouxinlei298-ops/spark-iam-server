-- ============================================================================
-- 0015 存量应用安全策略回填：platform-iam 存量应用补默认防护策略（MySQL）
--
-- 背景：问题 #18 —— 4 个 platform-iam 存量应用（省统一登录-H5 AP20261016102、
-- 三方测试2 AP20261023101、测试应用 AP20261107101、Apollo IAM 专用内省
-- apollo-iam-introspection）缺 sys_application_security_policy 行；这些应用
-- 的密码登录按 fail-closed 会因缺策略失败。新建路径已由应用创建默认值修复，
-- 本脚本只回填存量数据。
--
-- 回填值与 ApplicationServiceImpl.defaultSecurityPolicy 一致的默认防护策略：
--   客户端认证最大失败次数=5、资源拥有者凭据最大失败次数=5、
--   锁定时长=900 秒、失败统计窗口=900 秒；ip_allowlist/ip_blocklist 留空（NULL），
--   不抄任何环境界面里维护的测试 CIDR。
--
-- 特性：幂等（不存在才插入；app_id 唯一索引兜底）、可审计（前后各留计数与行明细）、
--       不修改既有行、不删除任何数据。
-- 环境：本地/开发库可直接执行；生产执行另行按发布单审批，本文件不代表已执行。
-- 执行：mysql -h<host> -u<user> -p <db> < 0015-existing-application-security-policy-backfill.sql
-- ============================================================================

-- ---------------------------------------------------------------------------
-- SECTION 0 前置检查（只读留档）：platform-iam 应用与策略对照
-- ---------------------------------------------------------------------------
SELECT a.app_id, a.app_name, a.tenant_id, p.id AS policy_id
FROM sys_application a
LEFT JOIN sys_application_security_policy p
       ON p.app_id = a.app_id AND p.tenant_id = a.tenant_id
WHERE a.tenant_id = 'platform-iam' AND a.is_delete = 0
ORDER BY a.app_id;

-- ---------------------------------------------------------------------------
-- SECTION 1 幂等回填：不存在才插入（固定回填 ID 段 20261217xx，便于审计与撤销）
-- ---------------------------------------------------------------------------

-- 省统一登录-H5
INSERT INTO sys_application_security_policy
    (id, tenant_id, app_id, client_auth_max_attempts, credential_auth_max_attempts,
     attempt_window_seconds, lock_duration_seconds, ip_allowlist, ip_blocklist,
     created_at, created_by)
SELECT 2026121701, 'platform-iam', 'AP20261016102', 5, 5, 900, 900, NULL, NULL, NOW(), 0
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_application_security_policy
                  WHERE tenant_id = 'platform-iam' AND app_id = 'AP20261016102');

-- 三方测试2
INSERT INTO sys_application_security_policy
    (id, tenant_id, app_id, client_auth_max_attempts, credential_auth_max_attempts,
     attempt_window_seconds, lock_duration_seconds, ip_allowlist, ip_blocklist,
     created_at, created_by)
SELECT 2026121702, 'platform-iam', 'AP20261023101', 5, 5, 900, 900, NULL, NULL, NOW(), 0
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_application_security_policy
                  WHERE tenant_id = 'platform-iam' AND app_id = 'AP20261023101');

-- 测试应用
INSERT INTO sys_application_security_policy
    (id, tenant_id, app_id, client_auth_max_attempts, credential_auth_max_attempts,
     attempt_window_seconds, lock_duration_seconds, ip_allowlist, ip_blocklist,
     created_at, created_by)
SELECT 2026121703, 'platform-iam', 'AP20261107101', 5, 5, 900, 900, NULL, NULL, NOW(), 0
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_application_security_policy
                  WHERE tenant_id = 'platform-iam' AND app_id = 'AP20261107101');

-- Apollo IAM 专用内省
INSERT INTO sys_application_security_policy
    (id, tenant_id, app_id, client_auth_max_attempts, credential_auth_max_attempts,
     attempt_window_seconds, lock_duration_seconds, ip_allowlist, ip_blocklist,
     created_at, created_by)
SELECT 2026121704, 'platform-iam', 'apollo-iam-introspection', 5, 5, 900, 900, NULL, NULL, NOW(), 0
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_application_security_policy
                  WHERE tenant_id = 'platform-iam' AND app_id = 'apollo-iam-introspection');

-- ---------------------------------------------------------------------------
-- SECTION 2 执行后核验：4 个应用各恰好 1 行，字段值与默认一致，IP 名单为空
-- ---------------------------------------------------------------------------
SELECT id, tenant_id, app_id, client_auth_max_attempts, credential_auth_max_attempts,
       attempt_window_seconds, lock_duration_seconds, ip_allowlist, ip_blocklist
FROM sys_application_security_policy
WHERE tenant_id = 'platform-iam'
  AND app_id IN ('AP20261016102', 'AP20261023101', 'AP20261107101', 'apollo-iam-introspection')
ORDER BY app_id;

SELECT COUNT(*) AS platform_iam_policy_rows FROM sys_application_security_policy
WHERE tenant_id = 'platform-iam';
