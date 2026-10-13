-- ============================================================
-- 0029 附加验证"未绑定引导"配置（KingbaseES / PostgreSQL）
--
-- 与 0029-verification-policy-enrollment-guidance-mysql.sql 语义一致；差异在于
-- KingbaseES 支持 ADD COLUMN IF NOT EXISTS，无需动态 SQL。
--
-- 反向回滚：ALTER TABLE sys_application_verification_policy
--   DROP COLUMN enrollment_guidance_message, DROP COLUMN enrollment_guidance_url;
-- ============================================================

-- 0. 预检：策略表必须存在（未执行 0020 的环境不适用本脚本）。
SELECT 'PRECHECK_FAILED' AS anomaly,
       'sys_application_verification_policy is missing' AS target_object
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.tables
  WHERE table_schema = current_schema() AND table_name = 'sys_application_verification_policy'
);

-- 1. 幂等添加两列。
ALTER TABLE sys_application_verification_policy
  ADD COLUMN IF NOT EXISTS enrollment_guidance_message VARCHAR(512) NULL;
COMMENT ON COLUMN sys_application_verification_policy.enrollment_guidance_message
  IS '未绑定附加验证时的引导文案';

ALTER TABLE sys_application_verification_policy
  ADD COLUMN IF NOT EXISTS enrollment_guidance_url VARCHAR(512) NULL;
COMMENT ON COLUMN sys_application_verification_policy.enrollment_guidance_url
  IS '未绑定附加验证时的引导跳转目标';

-- 2. 后验：两列必须存在。
SELECT 'POSTCHECK_FAILED' AS anomaly,
       'enrollment guidance columns are missing' AS target_object
WHERE (
  SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = current_schema() AND table_name = 'sys_application_verification_policy'
    AND column_name IN ('enrollment_guidance_message', 'enrollment_guidance_url')
) < 2;

-- 3. 可审计验证：保留给发布单归档，不作为继续执行的条件。
SELECT column_name, data_type, is_nullable
FROM information_schema.columns
WHERE table_schema = current_schema() AND table_name = 'sys_application_verification_policy'
  AND column_name IN ('enrollment_guidance_message', 'enrollment_guidance_url');
