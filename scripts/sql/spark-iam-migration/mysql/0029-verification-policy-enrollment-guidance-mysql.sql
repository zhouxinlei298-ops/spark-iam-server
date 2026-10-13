-- ============================================================
-- 0029 附加验证"未绑定引导"配置（MySQL 5.7.8+）
--
-- 背景（决策 D5）：策略要求附加验证、但当前主体没有可用凭据时，必须在登录内给出引导，
-- 且文案与跳转目标应可配置，而不是前端硬编码。引导归属"应用附加验证策略"，
-- 与触发条件同源配置。
--
-- 语义：
--   * enrollment_guidance_message：未绑定时的提示文案；为空时前端使用内置默认文案。
--   * enrollment_guidance_url：引导跳转目标（相对路径或 HTTPS 绝对地址）；为空时前端回退到
--     「安全设置」默认入口。
-- 两列可空；既有策略行保持 NULL，行为与迁移前一致（仅文案来源不同）。
--
-- 重复执行安全：两列已存在时不再执行 ALTER（脚本以预检 + 后验保证）。
-- 反向回滚：ALTER TABLE sys_application_verification_policy
--   DROP COLUMN enrollment_guidance_message, DROP COLUMN enrollment_guidance_url;
-- ============================================================

-- 0. 预检：策略表必须存在（未执行 0020 的环境不适用本脚本）。
SELECT 'PRECHECK_FAILED' AS anomaly,
       'sys_application_verification_policy is missing' AS target_object
FROM DUAL
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.tables
  WHERE table_schema = DATABASE() AND table_name = 'sys_application_verification_policy'
);

-- 1. 逐列添加（MySQL 5.7 无 ADD COLUMN IF NOT EXISTS，用存在性判断包住）。
SET @ddl_message := (
  SELECT IF(COUNT(*) = 0,
    'ALTER TABLE sys_application_verification_policy ADD COLUMN enrollment_guidance_message VARCHAR(512) NULL COMMENT ''未绑定附加验证时的引导文案''',
    'SELECT 1')
  FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'sys_application_verification_policy'
    AND column_name = 'enrollment_guidance_message'
);
PREPARE add_message FROM @ddl_message;
EXECUTE add_message;
DEALLOCATE PREPARE add_message;

SET @ddl_url := (
  SELECT IF(COUNT(*) = 0,
    'ALTER TABLE sys_application_verification_policy ADD COLUMN enrollment_guidance_url VARCHAR(512) NULL COMMENT ''未绑定附加验证时的引导跳转目标''',
    'SELECT 1')
  FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'sys_application_verification_policy'
    AND column_name = 'enrollment_guidance_url'
);
PREPARE add_url FROM @ddl_url;
EXECUTE add_url;
DEALLOCATE PREPARE add_url;

-- 2. 后验：两列必须存在。
SELECT 'POSTCHECK_FAILED' AS anomaly,
       'enrollment guidance columns are missing' AS target_object
FROM DUAL
WHERE (
  SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'sys_application_verification_policy'
    AND column_name IN ('enrollment_guidance_message', 'enrollment_guidance_url')
) < 2;

-- 3. 可审计验证：保留给发布单归档，不作为继续执行的条件。
SELECT column_name, column_type, is_nullable, column_comment
FROM information_schema.columns
WHERE table_schema = DATABASE() AND table_name = 'sys_application_verification_policy'
  AND column_name IN ('enrollment_guidance_message', 'enrollment_guidance_url');
