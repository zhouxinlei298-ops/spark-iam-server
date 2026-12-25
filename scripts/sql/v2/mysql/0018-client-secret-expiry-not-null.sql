-- ============================================================================
-- 0018 客户端密钥 expires_at 列级 NOT NULL 约束（MySQL）
--
-- 背景：0014 到期治理将 expires_at 改为必填（应用层 DTO @NotNull + 服务端 validateExpiry
-- 防御校验），0017 已将存量 ACTIVE/RETIRING 行回填完毕。本脚本完成最后一层：
--   1. 回填残留的 REVOKED 行 expires_at（已吊销行不参与认证，回填为统一到期时刻
--      2027-04-29 15:09:41，与 0017 口径一致，仅作管理字段补齐）；
--   2. 将 expires_at 列改为 NOT NULL——数据库层强制必填，任何绕过应用层的写入也会被拒绝。
--
-- 前提：执行前全表 expires_at 不得有 NULL（SECTION 1 回填后满足）；若仍有 NULL 行，
-- ALTER 会失败（fail-safe），先按 SECTION 0 明细补齐后再执行。
--
-- 应用兼容性：MyBatis-Plus 部分更新（如吊销仅更新 status）默认忽略 null 字段，
-- 不触碰 expires_at 列；管理端签发路径必填校验已上线——均与 NOT NULL 兼容。
--
-- 特性：幂等（NOT NULL 重复执行无害）、可审计（回填明细留档）、不删除任何数据。
-- 回滚：ALTER TABLE sys_application_client_secret MODIFY COLUMN expires_at datetime
--       DEFAULT NULL COMMENT '到期时间'（恢复可空，数据不受影响）。
-- 环境：本地/开发库可直接执行；生产执行另行按发布单审批，本文件不代表已执行。
-- 执行：mysql -h<host> -u<user> -p <db> < 0018-client-secret-expiry-not-null.sql
-- ============================================================================

-- ---------------------------------------------------------------------------
-- SECTION 0 前置留档（只读）：残留 NULL 行明细（含 REVOKED）
-- ---------------------------------------------------------------------------
SELECT COUNT(*) AS null_rows FROM sys_application_client_secret WHERE expires_at IS NULL;
SELECT id, app_id, secret_hint, status, issued_at FROM sys_application_client_secret
WHERE expires_at IS NULL ORDER BY app_id, id;

-- ---------------------------------------------------------------------------
-- SECTION 1 回填残留 NULL 行（含 REVOKED）：统一到期时刻 2027-04-29 15:09:41
-- （与 0017 口径一致；已吊销行回填仅为补齐管理字段）
-- ---------------------------------------------------------------------------
UPDATE sys_application_client_secret
SET expires_at = '2027-04-29 15:09:41',
    updated_at = NOW()
WHERE expires_at IS NULL;

-- ---------------------------------------------------------------------------
-- SECTION 2 列级约束：expires_at 改为 NOT NULL（保留列注释）
-- ---------------------------------------------------------------------------
ALTER TABLE sys_application_client_secret
    MODIFY COLUMN expires_at datetime NOT NULL COMMENT '到期时间';

-- ---------------------------------------------------------------------------
-- SECTION 3 后置核对（只读）：全表无 NULL、列为 NOT NULL
-- ---------------------------------------------------------------------------
SELECT COUNT(*) AS remaining_null FROM sys_application_client_secret WHERE expires_at IS NULL;
SELECT COLUMN_NAME, IS_NULLABLE, COLUMN_TYPE, COLUMN_COMMENT FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_application_client_secret'
  AND COLUMN_NAME = 'expires_at';
