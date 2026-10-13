-- 0044 WebAuthn ceremony 契约收敛（MySQL 5.7+）
-- 执行前：停用 Passkey 注册/登录/第二因素入口，等待最长 challenge TTL（5分钟），
-- 归档 schema 与可恢复备份。预检非空时立即停止。与新应用同一维护窗口发布。
-- 不迁移短时 challenge；旧请求必须重新发起。此脚本删除历史 Flow 引用列，禁止自动回滚。

SELECT 'PRECHECK_FAILED' AS anomaly, 'sys_webauthn_challenge is missing' AS target_object
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.tables
 WHERE table_schema = DATABASE() AND table_name = 'sys_webauthn_challenge');

SELECT 'PRECHECK_FAILED' AS anomaly, id, status, expires_at
FROM sys_webauthn_challenge WHERE status IN ('PENDING', 'VERIFYING') AND expires_at > CURRENT_TIMESTAMP(3);

SET @ddl_ceremony_request_json := (
 SELECT IF(COUNT(*) = 0,
 'ALTER TABLE sys_webauthn_challenge ADD COLUMN request_json MEDIUMTEXT NULL', 'SELECT 1')
 FROM information_schema.columns WHERE table_schema = DATABASE()
 AND table_name = 'sys_webauthn_challenge' AND column_name = 'request_json');
PREPARE ceremony_request_json FROM @ddl_ceremony_request_json;
EXECUTE ceremony_request_json;
DEALLOCATE PREPARE ceremony_request_json;

SET @ddl_ceremony_policy_json := (
 SELECT IF(COUNT(*) = 0,
 'ALTER TABLE sys_webauthn_challenge ADD COLUMN policy_json MEDIUMTEXT NULL', 'SELECT 1')
 FROM information_schema.columns WHERE table_schema = DATABASE()
 AND table_name = 'sys_webauthn_challenge' AND column_name = 'policy_json');
PREPARE ceremony_policy_json FROM @ddl_ceremony_policy_json;
EXECUTE ceremony_policy_json;
DEALLOCATE PREPARE ceremony_policy_json;

SET @ddl_ceremony_drop_flow := (
 SELECT IF(COUNT(*) > 0,
 'ALTER TABLE sys_webauthn_challenge DROP COLUMN flow_session_reference', 'SELECT 1')
 FROM information_schema.columns WHERE table_schema = DATABASE()
 AND table_name = 'sys_webauthn_challenge' AND column_name = 'flow_session_reference');
PREPARE ceremony_drop_flow FROM @ddl_ceremony_drop_flow;
EXECUTE ceremony_drop_flow;
DEALLOCATE PREPARE ceremony_drop_flow;

SELECT 'POSTCHECK_FAILED' AS anomaly, 'ceremony snapshot columns are invalid' AS target_object
FROM DUAL WHERE (SELECT COUNT(*) FROM information_schema.columns
 WHERE table_schema = DATABASE() AND table_name = 'sys_webauthn_challenge'
 AND column_name IN ('request_json', 'policy_json') AND data_type = 'mediumtext' AND is_nullable = 'YES') <> 2
 OR EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE()
 AND table_name = 'sys_webauthn_challenge' AND column_name = 'flow_session_reference');
