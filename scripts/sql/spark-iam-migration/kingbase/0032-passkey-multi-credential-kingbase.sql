-- ============================================================
-- Passkey 凭据支持同主体多凭据（KingbaseES / PostgreSQL）
--
-- 与 0032-passkey-multi-credential-mysql.sql 语义一致：删除
-- (tenant_id, user_handle) 唯一约束，保留 credential_id 唯一性与
-- (tenant_id, rp_id, user_handle) 普通索引，不删除任何数据。
--
-- 背景：0020 建表时 user_handle 被当作「每条凭据一个句柄」；现行实现已把它
-- 收敛为 tenantId + userId 的稳定摘要。WebAuthn 语义里 user.id 标识用户，
-- 同一用户的多条 Passkey 必须共享同一句柄，该唯一约束会阻断第二条凭据落库。
--
-- 前置条件：应用已升级到「同主体多 Passkey」版本（findByUserHandle 已按多行读取）。
-- 幂等性：预检要求唯一约束仍存在；已删除的环境会在预检报错并停止。
-- 反向回滚（先确认每个 (tenant_id, user_handle) 只剩一行）：
--   ALTER TABLE sys_passkey_credential
--     ADD CONSTRAINT uk_passkey_tenant_user_handle UNIQUE (tenant_id, user_handle);
-- ============================================================

-- 预检 1：目标唯一约束缺失（未执行 0020、结构漂移或已删除），停止并人工确认。
SELECT 'PRECHECK_FAILED' AS anomaly,
       'sys_passkey_credential uk_passkey_tenant_user_handle constraint is missing' AS target_object
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.table_constraints
  WHERE table_schema = current_schema()
    AND table_name = 'sys_passkey_credential'
    AND constraint_name = 'uk_passkey_tenant_user_handle'
    AND constraint_type = 'UNIQUE'
);

START TRANSACTION;

ALTER TABLE sys_passkey_credential
  DROP CONSTRAINT uk_passkey_tenant_user_handle;

-- 后验 1：唯一约束必须已删除。
SELECT 'POSTCHECK_FAILED' AS anomaly,
       'sys_passkey_credential uk_passkey_tenant_user_handle constraint still exists' AS target_object
WHERE EXISTS (
  SELECT 1 FROM information_schema.table_constraints
  WHERE table_schema = current_schema()
    AND table_name = 'sys_passkey_credential'
    AND constraint_name = 'uk_passkey_tenant_user_handle'
);

-- 后验 2：发现式登录按句柄定位主体依赖的普通索引必须保留。
SELECT 'POSTCHECK_FAILED' AS anomaly,
       'sys_passkey_credential idx_passkey_tenant_rp_handle index is missing' AS target_object
WHERE NOT EXISTS (
  SELECT 1 FROM pg_indexes
  WHERE schemaname = current_schema()
    AND tablename = 'sys_passkey_credential'
    AND indexname = 'idx_passkey_tenant_rp_handle'
);

COMMIT;

-- 可审计验证：按主体统计凭据数；本脚本之后同一主体允许大于 1。
SELECT tenant_id, user_handle, COUNT(*) AS credential_count
FROM sys_passkey_credential
GROUP BY tenant_id, user_handle
ORDER BY credential_count DESC, tenant_id, user_handle;
