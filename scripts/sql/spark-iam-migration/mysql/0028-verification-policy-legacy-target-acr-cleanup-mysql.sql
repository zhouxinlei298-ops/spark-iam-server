-- ============================================================
-- 0028 验证策略 target_acr 历史别名清理（MySQL 5.7.8+）
--
-- 背景：0020 的映射 SQL 把 sys_application_verification_policy.target_acr 无条件写成历史别名
--   urn:spark-iam:acr:pwd-otp
-- 该别名不是已登记等级：§9.16 起代码删除了该常量，AcrLevel/ON_HIGH_ACR 只接受已登记 URN，
-- 因此这些行的 ON_HIGH_ACR 永不触发。别名在语义上等价于"密码 + OTP"，迁移为已登记等级
--   urn:spark-iam:acr:mfa
--
-- 范围：只更新 target_acr 等于该别名的行；不改变 enabled / trigger_mode / allowed_methods
-- 等任何其它列，也不触碰客户端策略与 Flow 定义（客户端策略读取不经过缓存）。
--
-- 反向回滚：UPDATE sys_application_verification_policy
--   SET target_acr = 'urn:spark-iam:acr:pwd-otp'
--   WHERE target_acr = 'urn:spark-iam:acr:mfa' AND app_id IN (…受影响应用…);
-- 回滚会重新引入"永不触发"的休眠状态，仅在需要严格还原 0020 语义时执行。
--
-- 脚本以单事务执行；任一预检或后验非空时 ROLLBACK，不得 COMMIT。
-- ============================================================

-- 0. 预检：策略表必须存在（未执行 0020 的环境不适用本脚本）。
SELECT 'PRECHECK_FAILED' AS anomaly,
       'sys_application_verification_policy is missing' AS target_object
FROM DUAL
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.tables
  WHERE table_schema = DATABASE() AND table_name = 'sys_application_verification_policy'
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
