-- ============================================================
-- 0030 WebAuthn挑战记录 表注释统一（MySQL 5.7.8+）
--
-- 背景：0020 以 CREATE TABLE IF NOT EXISTS 建立 sys_webauthn_challenge，表注释为
-- 'WebAuthn Challenge'；0020 的脚本文本后来统一为 'WebAuthn挑战记录'，但已执行过 0020
-- 的环境不会因为脚本文本变化而改写既有表注释，于是同一逻辑表在"新环境"与"存量环境"上
-- 注释不一致（存量环境仍为英文）。
--
-- 语义：本脚本只改表注释，不改任何列、索引、约束与数据；可在线执行。
-- 重复执行安全：注释改写是幂等操作，重复执行结果一致。
-- 反向回滚：ALTER TABLE sys_webauthn_challenge COMMENT = 'WebAuthn Challenge';
-- ============================================================

-- 0. 预检：表必须存在（未执行 0020 的环境不适用本脚本）。
SELECT 'PRECHECK_FAILED' AS anomaly,
       'sys_webauthn_challenge is missing' AS target_object
FROM DUAL
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.tables
  WHERE table_schema = DATABASE() AND table_name = 'sys_webauthn_challenge'
);

-- 1. 统一表注释（已一致时重复执行同样安全）。
ALTER TABLE sys_webauthn_challenge COMMENT = 'WebAuthn挑战记录';

-- 2. 后验：表注释必须为目标值。
SELECT 'POSTCHECK_FAILED' AS anomaly,
       'sys_webauthn_challenge comment mismatch' AS target_object
FROM DUAL
WHERE (
  SELECT COUNT(*) FROM information_schema.tables
  WHERE table_schema = DATABASE()
    AND table_name = 'sys_webauthn_challenge'
    AND table_comment = 'WebAuthn挑战记录'
) = 0;

-- 3. 可审计验证：保留给发布单归档，不作为继续执行的条件。
SELECT table_name, table_comment
FROM information_schema.tables
WHERE table_schema = DATABASE() AND table_name = 'sys_webauthn_challenge';
