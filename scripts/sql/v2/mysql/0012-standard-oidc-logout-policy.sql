-- ============================================================================
-- 0012 标准 OIDC RP-Initiated Logout：退出确认策略取值迁移与默认值收敛（MySQL）
--
-- 背景：退出确认策略收敛为标准 OIDC 两值模型
--   CONFIRMATION_REQUIRED     必须进入 Provider 确认页
--   CONFIRMATION_NOT_REQUIRED 免确认，但必须由合法且与当前 SSO 会话绑定的 id_token_hint 证明
-- 旧值 TRUSTED_INTENT_ALLOWED（自定义可信退出意图/票据机制）已删除，本脚本把它迁移为新值。
--
-- 特性：幂等、可重复执行、不删除任何业务数据。
-- 环境：本地/开发库可直接执行；生产执行另行按发布单审批，本文件不代表已执行。
-- 执行：mysql -h<host> -u<user> -p <db> < 0012-standard-oidc-logout-policy.sql
-- ============================================================================

-- ---------------------------------------------------------------------------
-- SECTION 1 预检：列存在性与当前取值分布（只读）
-- ---------------------------------------------------------------------------
SELECT COUNT(*) AS policy_column_exists FROM information_schema.columns
WHERE table_schema = DATABASE()
  AND table_name = 'sys_application_client_policy'
  AND column_name = 'logout_confirmation_policy';

SELECT logout_confirmation_policy, COUNT(*) AS rows_count
FROM sys_application_client_policy
GROUP BY logout_confirmation_policy
ORDER BY logout_confirmation_policy;

-- ---------------------------------------------------------------------------
-- SECTION 2 幂等补列（历史库缺列时按最终定义创建；已存在则跳过）
-- ---------------------------------------------------------------------------
SET @has_policy_column = (
    SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'sys_application_client_policy'
      AND column_name = 'logout_confirmation_policy'
);
SET @add_policy_column = IF(@has_policy_column = 0,
    'ALTER TABLE sys_application_client_policy ADD COLUMN logout_confirmation_policy varchar(32) NOT NULL DEFAULT ''CONFIRMATION_NOT_REQUIRED'' COMMENT ''退出确认策略：CONFIRMATION_REQUIRED（必须确认）/CONFIRMATION_NOT_REQUIRED（免确认，需 id_token_hint 绑定当前 SSO 会话）''',
    'SELECT ''logout_confirmation_policy already exists'' AS notice');
PREPARE policy_column_ddl FROM @add_policy_column;
EXECUTE policy_column_ddl;
DEALLOCATE PREPARE policy_column_ddl;

-- ---------------------------------------------------------------------------
-- SECTION 3 旧值迁移：TRUSTED_INTENT_ALLOWED -> CONFIRMATION_NOT_REQUIRED
-- ---------------------------------------------------------------------------
UPDATE sys_application_client_policy
   SET logout_confirmation_policy = 'CONFIRMATION_NOT_REQUIRED'
 WHERE logout_confirmation_policy = 'TRUSTED_INTENT_ALLOWED';

-- ---------------------------------------------------------------------------
-- SECTION 4 列定义收敛：默认值与注释（MODIFY 幂等）
-- varchar(32) 足以保存 CONFIRMATION_NOT_REQUIRED（26 字符），无需扩展长度。
-- ---------------------------------------------------------------------------
ALTER TABLE sys_application_client_policy
    MODIFY COLUMN logout_confirmation_policy varchar(32) NOT NULL
    DEFAULT 'CONFIRMATION_NOT_REQUIRED'
    COMMENT '退出确认策略：CONFIRMATION_REQUIRED（必须确认）/CONFIRMATION_NOT_REQUIRED（免确认，需 id_token_hint 绑定当前 SSO 会话）';

-- ---------------------------------------------------------------------------
-- SECTION 5 产品裁决（2026-11-10）：第一方管理端 master 使用免确认
--
-- 免确认仍然必须由 BFF 服务端会话保存的 id_token_hint 证明：Provider 校验签名、iss、
-- aud/azp、sub 与 sid 与当前浏览器 SSO 会话一致后才撤销该固定会话，因此不等同于放开
-- 任意退出请求。若需回退到确认页：把本行改回 CONFIRMATION_REQUIRED 即可（见回滚）。
-- ---------------------------------------------------------------------------
UPDATE sys_application_client_policy
   SET logout_confirmation_policy = 'CONFIRMATION_NOT_REQUIRED'
 WHERE app_id = 'master';

-- ---------------------------------------------------------------------------
-- SECTION 6 后验：不得残留旧值；列默认值与注释必须为目标定义
-- ---------------------------------------------------------------------------
SELECT 'POSTCHECK_FAILED' AS anomaly, 'legacy logout policy value remains' AS reason
FROM DUAL
WHERE EXISTS (SELECT 1 FROM sys_application_client_policy
              WHERE logout_confirmation_policy = 'TRUSTED_INTENT_ALLOWED');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'logout policy default is not CONFIRMATION_NOT_REQUIRED' AS reason
FROM DUAL
WHERE (SELECT column_default FROM information_schema.columns
       WHERE table_schema = DATABASE()
         AND table_name = 'sys_application_client_policy'
         AND column_name = 'logout_confirmation_policy') <> 'CONFIRMATION_NOT_REQUIRED';

SELECT app_id, tenant_id, logout_confirmation_policy
FROM sys_application_client_policy
ORDER BY app_id;

-- 回滚（仅在需要恢复确认页时执行；新值语义不会被旧代码识别，回滚必须与代码回滚同批）：
--   UPDATE sys_application_client_policy SET logout_confirmation_policy = 'CONFIRMATION_REQUIRED'
--    WHERE app_id = 'master';
--   UPDATE sys_application_client_policy SET logout_confirmation_policy = 'CONFIRMATION_REQUIRED'
--    WHERE logout_confirmation_policy = 'CONFIRMATION_NOT_REQUIRED';
