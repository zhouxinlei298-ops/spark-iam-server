-- ============================================================
-- 0023 WebAuthn挑战记录 用途注释补充 VERIFICATION（MySQL 5.7.8+）
--
-- 背景：B2.1 把 WebAuthn 接入为主体检证后的第二因素，challenge 记录新增
-- purpose=VERIFICATION。列本身是 VARCHAR(32)，无需变更类型；但 0020 建立的列注释
-- 只写了 REGISTRATION/AUTHENTICATION，会让运维误判该值非法。
--
-- 本脚本只更新列注释，不改数据、不改类型、不加约束。
-- 反向回滚：把注释改回 '用途：REGISTRATION/AUTHENTICATION'。
-- ============================================================

-- 0. 预检：表与列必须存在；否则停止。
SELECT 'PRECHECK_FAILED' AS anomaly,
       'sys_webauthn_challenge.purpose is missing' AS target_object
FROM DUAL
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.columns
  WHERE table_schema = DATABASE()
    AND table_name = 'sys_webauthn_challenge'
    AND column_name = 'purpose'
);

START TRANSACTION;

ALTER TABLE sys_webauthn_challenge
  MODIFY COLUMN purpose VARCHAR(32) NOT NULL
  COMMENT '用途：REGISTRATION/AUTHENTICATION/VERIFICATION';

-- 1. 后验：注释必须已包含 VERIFICATION。
SELECT 'POSTCHECK_FAILED' AS anomaly,
       'sys_webauthn_challenge.purpose comment is not updated' AS target_object
FROM DUAL
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.columns
  WHERE table_schema = DATABASE()
    AND table_name = 'sys_webauthn_challenge'
    AND column_name = 'purpose'
    AND column_comment LIKE '%VERIFICATION%'
);

COMMIT;

-- 2. 可审计验证：确认现存 challenge 记录中没有超出注释范围的 purpose 值。
SELECT purpose, COUNT(*) AS challenge_count
FROM sys_webauthn_challenge
GROUP BY purpose
ORDER BY purpose;
