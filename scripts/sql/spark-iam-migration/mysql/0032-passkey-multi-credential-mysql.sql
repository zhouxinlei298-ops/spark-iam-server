-- ============================================================
-- Passkey 凭据支持同主体多凭据（MySQL）
-- ============================================================
-- 目标：
--   1. 删除 sys_passkey_credential 上 (tenant_id, user_handle) 的唯一键
--      uk_passkey_tenant_user_handle。
--   2. 保留 credential_id 全局唯一键与 idx_passkey_tenant_rp_handle、
--      idx_passkey_tenant_user_status 普通索引，不删除任何数据。
--
-- 背景：
--   0020 建表时 user_handle 被当作「每条凭据一个句柄」，因此加了租户内唯一键。
--   现行实现已把 user_handle 收敛为 tenantId + userId 的稳定 SHA-256 摘要：
--   WebAuthn 语义里 user.id 标识用户，同一用户的多条 Passkey 必须共享同一句柄。
--   该唯一键会让第二条凭据在 finishRegistration 落库时触发重复键，
--   并把真实根因吞成 registration_invalid，同时在认证器侧留下未登记的孤儿凭据。
--
-- 前置条件（脚本无法校验，必须人工确认后放行）：
--   1. 应用已升级到「同主体多 Passkey」版本（findByUserHandle 已按多行读取）。
--   2. 已确认不需要回滚到旧的单凭据版本；旧版本在本脚本之后无法落第二条凭据。
--
-- 幂等性：
--   预检要求唯一键仍存在；已删除的环境会在预检报错并停止，不重复执行 DDL。
--
-- 反向回滚（执行前必须先确认每个 (tenant_id, user_handle) 只剩一行）：
--   ALTER TABLE sys_passkey_credential
--     ADD UNIQUE KEY uk_passkey_tenant_user_handle (tenant_id, user_handle);
-- ============================================================

-- 预检 1：目标唯一键缺失（未执行 0020、结构漂移或已删除），停止并人工确认。
SELECT 'PRECHECK_FAILED' AS anomaly,
       'sys_passkey_credential.uk_passkey_tenant_user_handle is missing' AS target_object
FROM DUAL
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.statistics
  WHERE table_schema = DATABASE()
    AND table_name = 'sys_passkey_credential'
    AND index_name = 'uk_passkey_tenant_user_handle'
    AND non_unique = 0
);

START TRANSACTION;

ALTER TABLE sys_passkey_credential
  DROP INDEX uk_passkey_tenant_user_handle;

-- 后验 1：唯一键必须已删除。
SELECT 'POSTCHECK_FAILED' AS anomaly,
       'sys_passkey_credential.uk_passkey_tenant_user_handle still exists' AS target_object
FROM DUAL
WHERE EXISTS (
  SELECT 1 FROM information_schema.statistics
  WHERE table_schema = DATABASE()
    AND table_name = 'sys_passkey_credential'
    AND index_name = 'uk_passkey_tenant_user_handle'
);

-- 后验 2：发现式登录按句柄定位主体依赖的普通索引必须保留。
SELECT 'POSTCHECK_FAILED' AS anomaly,
       'sys_passkey_credential.idx_passkey_tenant_rp_handle is missing' AS target_object
FROM DUAL
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.statistics
  WHERE table_schema = DATABASE()
    AND table_name = 'sys_passkey_credential'
    AND index_name = 'idx_passkey_tenant_rp_handle'
);

COMMIT;

-- 可审计验证：按主体统计凭据数；本脚本之后同一主体允许大于 1。
SELECT tenant_id, user_handle, COUNT(*) AS credential_count
FROM sys_passkey_credential
GROUP BY tenant_id, user_handle
ORDER BY credential_count DESC, tenant_id, user_handle;
