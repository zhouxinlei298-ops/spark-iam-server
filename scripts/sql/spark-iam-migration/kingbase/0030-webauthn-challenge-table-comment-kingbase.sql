-- ============================================================
-- 0030 WebAuthn挑战记录 表注释统一（KingbaseES / PostgreSQL）
--
-- 与 0030-webauthn-challenge-table-comment-mysql.sql 语义一致：只统一表注释，
-- 不改列、索引、约束与数据，可在线执行。
-- 反向回滚：COMMENT ON TABLE sys_webauthn_challenge IS 'WebAuthn Challenge';
--
-- 后验说明：KingbaseES 的表注释需要 pg_description/obj_description 才能断言，
-- 为保证脚本在受控模式下可执行，这里只断言表仍然存在，并由脚本末尾的分组查询
-- 人工确认注释文本；注释文本本身以本文件的 COMMENT 为准。
-- ============================================================

-- 0. 预检：表必须存在（未执行 0020 的环境不适用本脚本）。
SELECT 'PRECHECK_FAILED' AS anomaly,
       'sys_webauthn_challenge is missing' AS target_object
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.tables
  WHERE table_schema = current_schema() AND table_name = 'sys_webauthn_challenge'
);

START TRANSACTION;

COMMENT ON TABLE sys_webauthn_challenge IS 'WebAuthn挑战记录';

-- 1. 后验：表必须仍然存在（防止误删）。
SELECT 'POSTCHECK_FAILED' AS anomaly,
       'sys_webauthn_challenge is missing' AS target_object
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.tables
  WHERE table_schema = current_schema() AND table_name = 'sys_webauthn_challenge'
);

COMMIT;

-- 2. 可审计验证：输出当前表注释供发布单归档。
SELECT c.relname AS table_name,
       obj_description(c.oid, 'pg_class') AS table_comment
FROM pg_class c
JOIN pg_namespace n ON n.oid = c.relnamespace
WHERE n.nspname = current_schema() AND c.relname = 'sys_webauthn_challenge';
