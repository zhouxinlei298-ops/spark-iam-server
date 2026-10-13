-- ============================================================
-- 0023 WebAuthn挑战记录 用途注释补充 VERIFICATION（KingbaseES / PostgreSQL）
--
-- 与 0023-webauthn-verification-purpose-mysql.sql 语义一致：只更新列注释。
-- 反向回滚：COMMENT ON COLUMN sys_webauthn_challenge.purpose
--           IS '用途：REGISTRATION/AUTHENTICATION';
--
-- 后验说明：KingbaseES 的列注释需要 pg_description/col_description 才能断言，
-- 为保证脚本在受控模式下可执行，这里只断言列仍然存在，并由脚本末尾的分组查询
-- 人工确认 purpose 取值分布；注释文本本身以本文件的 ALTER 为准。
-- ============================================================

-- 0. 预检：列必须存在；否则停止。
SELECT 'PRECHECK_FAILED' AS anomaly,
       'sys_webauthn_challenge.purpose is missing' AS target_object
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.columns
  WHERE table_schema = current_schema()
    AND table_name = 'sys_webauthn_challenge'
    AND column_name = 'purpose'
);

START TRANSACTION;

COMMENT ON COLUMN sys_webauthn_challenge.purpose
  IS '用途：REGISTRATION/AUTHENTICATION/VERIFICATION';

-- 1. 后验：列必须仍然存在（防止误删）。
SELECT 'POSTCHECK_FAILED' AS anomaly,
       'sys_webauthn_challenge.purpose is missing' AS target_object
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.columns
  WHERE table_schema = current_schema()
    AND table_name = 'sys_webauthn_challenge'
    AND column_name = 'purpose'
);

COMMIT;

-- 2. 可审计验证：确认现存 challenge 记录中没有超出注释范围的 purpose 值。
SELECT purpose, COUNT(*) AS challenge_count
FROM sys_webauthn_challenge
GROUP BY purpose
ORDER BY purpose;
