-- 0044 WebAuthn ceremony 契约收敛（KingbaseES / PostgreSQL）
-- 停用所有 WebAuthn 入口，等待最长 TTL（5分钟），归档 schema 与可恢复备份。
-- 预检非空立即停止；与新应用同一维护窗口发布。旧挑战重新发起，不猜测请求/策略快照。
-- 删除历史 Flow 引用列，禁止自动回滚。
SELECT 'PRECHECK_FAILED' AS anomaly, 'sys_webauthn_challenge is missing' AS target_object
WHERE NOT EXISTS (SELECT 1 FROM information_schema.tables
 WHERE table_schema = current_schema() AND table_name = 'sys_webauthn_challenge');

SELECT 'PRECHECK_FAILED' AS anomaly, id, status, expires_at FROM sys_webauthn_challenge
WHERE status IN ('PENDING', 'VERIFYING') AND expires_at > CURRENT_TIMESTAMP;

ALTER TABLE sys_webauthn_challenge ADD COLUMN IF NOT EXISTS request_json TEXT NULL;
ALTER TABLE sys_webauthn_challenge ADD COLUMN IF NOT EXISTS policy_json TEXT NULL;
ALTER TABLE sys_webauthn_challenge DROP COLUMN IF EXISTS flow_session_reference;
COMMENT ON COLUMN sys_webauthn_challenge.request_json IS '服务端发起请求快照；历史挑战为空且不可恢复';
COMMENT ON COLUMN sys_webauthn_challenge.policy_json IS '服务端有效策略快照；历史挑战为空且不可恢复';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'ceremony snapshot columns are invalid' AS target_object
WHERE (SELECT COUNT(*) FROM information_schema.columns
 WHERE table_schema = current_schema() AND table_name = 'sys_webauthn_challenge'
 AND column_name IN ('request_json', 'policy_json') AND data_type = 'text' AND is_nullable = 'YES') <> 2
 OR EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = current_schema()
 AND table_name = 'sys_webauthn_challenge' AND column_name = 'flow_session_reference');
