-- ============================================================
-- 0028 验证策略 target_acr 历史别名清理（KingbaseES / PostgreSQL）
--
-- 与 0028-verification-policy-legacy-target-acr-cleanup-mysql.sql 语义完全一致；
-- 差异仅在于预检/后验的 SELECT 不需要 FROM DUAL。
--
-- 反向回滚：UPDATE sys_application_verification_policy
--   SET target_acr = 'urn:spark-iam:acr:pwd-otp'
--   WHERE target_acr = 'urn:spark-iam:acr:mfa' AND app_id IN (…受影响应用…);
--
-- 脚本以单事务执行；任一预检或后验非空时 ROLLBACK，不得 COMMIT。
-- ============================================================

-- 0. 预检：策略表必须存在（未执行 0020 的环境不适用本脚本）。
SELECT 'PRECHECK_FAILED' AS anomaly,
       'sys_application_verification_policy is missing' AS target_object
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.tables
  WHERE table_schema = current_schema() AND table_name = 'sys_application_verification_policy'
);

START TRANSACTION;

-- 1. 历史别名 → 已登记等级。
UPDATE sys_application_verification_policy
SET target_acr = 'urn:spark-iam:acr:mfa',
    updated_at = NOW()
WHERE target_acr = 'urn:spark-iam:acr:pwd-otp';

-- 2. 后验：别名必须清零。
SELECT 'POSTCHECK_FAILED' AS anomaly,
       'legacy target_acr alias still present' AS target_object
FROM sys_application_verification_policy
WHERE target_acr = 'urn:spark-iam:acr:pwd-otp';

COMMIT;

-- 3. 可审计验证：保留给发布单归档，不作为继续执行的条件。
SELECT target_acr, enabled, COUNT(*) AS rows_cnt
FROM sys_application_verification_policy
WHERE target_acr IS NOT NULL
GROUP BY target_acr, enabled
ORDER BY target_acr, enabled;
