-- 0045：统一所有租户的全部应用图标（包含逻辑删除记录）。
-- 前置：0044 已完成或按执行台账明确跳过；执行前备份原 icon 值。
UPDATE sys_application
SET icon = 'https://sparkzxl.oss-cn-hangzhou.aliyuncs.com/base/application-icon.png';

-- 后验：必须返回空结果。
SELECT id, icon
FROM sys_application
WHERE icon IS NULL
   OR icon <> 'https://sparkzxl.oss-cn-hangzhou.aliyuncs.com/base/application-icon.png';
