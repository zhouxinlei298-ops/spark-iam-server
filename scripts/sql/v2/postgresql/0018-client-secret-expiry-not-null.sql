-- ============================================================================
-- 0018 客户端密钥 expires_at 列级 NOT NULL 约束（PostgreSQL）
--
-- 与 0018-client-secret-expiry-not-null.sql（MySQL）同语义：
--   1. 回填残留 NULL 行（含 REVOKED）为统一到期时刻 2027-04-29 15:09:41；
--   2. expires_at 列改为 NOT NULL（数据库层强制必填）。
-- 前提：执行前全表无 NULL（SECTION 1 回填后满足），否则 SET NOT NULL 失败（fail-safe）。
-- 应用兼容性：MyBatis-Plus 部分更新默认忽略 null 字段；管理端签发必填校验已上线。
-- 幂等可重跑。回滚：ALTER COLUMN DROP NOT NULL。生产执行另行按发布单审批。
-- 金仓执行需 URL 带 currentSchema=public,sys_catalog。
-- ============================================================================

SELECT id, app_id, status, issued_at FROM sys_application_client_secret WHERE expires_at IS NULL;

UPDATE sys_application_client_secret
SET expires_at = TIMESTAMP '2027-04-29 15:09:41',
    updated_at = NOW()
WHERE expires_at IS NULL;

ALTER TABLE sys_application_client_secret
    ALTER COLUMN expires_at SET NOT NULL;
