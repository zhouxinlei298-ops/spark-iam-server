-- 0048 OSS上传表统一命名；只改名，不改字段/索引/位置数据。

-- 0046已合并范围/格式结构；已升级本地库禁止重放0046/0048；新环境按0046 -> 0047 -> 0048顺序，禁止重放0046。

-- 停止全部文件写入、上传及租户清理任务，排空请求，归档结构/数据备份。

-- SECTION 0：单独执行；任一异常非空即停止。

SELECT 'PRECHECK_FAILED' AS anomaly, 'sys_file_upload_session -> sys_oss_upload_session' AS target_object WHERE (SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=current_schema() AND table_name='sys_file_upload_session' AND table_type='BASE TABLE') <> 1 OR EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema=current_schema() AND table_name='sys_oss_upload_session');

SELECT COUNT(*) AS sys_file_upload_session_rows_before FROM sys_file_upload_session;

SELECT 'PRECHECK_FAILED' AS anomaly, 'sys_attachment_record -> sys_oss_upload_record' AS target_object WHERE (SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=current_schema() AND table_name='sys_attachment_record' AND table_type='BASE TABLE') <> 1 OR EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema=current_schema() AND table_name='sys_oss_upload_record');

SELECT COUNT(*) AS sys_attachment_record_rows_before FROM sys_attachment_record;

SELECT 'PRECHECK_FAILED' AS anomaly, '0046 attachment columns' AS target_object WHERE (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_attachment_record' AND column_name IN ('oss_config_id','oss_client_id','oss_purpose','oss_location_revision','oss_object_version_id','owner_subject_id','verified_sha256','oss_location_status')) <> 8;

-- SECTION 1：确认SECTION 0通过后执行；MySQL RENAME为单条原子DDL，不得按单表拆开。

BEGIN;

ALTER TABLE sys_file_upload_session RENAME TO sys_oss_upload_session;

ALTER TABLE sys_attachment_record RENAME TO sys_oss_upload_record;

COMMIT;

-- SECTION 2：异常应为空；比对前后行数一致，再部署新映射。

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_upload_session' AS target_object WHERE (SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=current_schema() AND table_name='sys_oss_upload_session' AND table_type='BASE TABLE') <> 1 OR EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema=current_schema() AND table_name='sys_file_upload_session');

SELECT COUNT(*) AS sys_oss_upload_session_rows_after FROM sys_oss_upload_session;

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_upload_record' AS target_object WHERE (SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=current_schema() AND table_name='sys_oss_upload_record' AND table_type='BASE TABLE') <> 1 OR EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema=current_schema() AND table_name='sys_attachment_record');

SELECT COUNT(*) AS sys_oss_upload_record_rows_after FROM sys_oss_upload_record;

-- 回退：停止新版本并排空请求，确认无旧名冲突，再反向改名及部署旧映射；数据字段不删除。

-- 不自动回退；先归档前后行数与异常，禁止新旧版本并行访问不同物理名称。

-- 回退语句（审核确认后单独执行）：
-- BEGIN;
-- ALTER TABLE sys_oss_upload_session RENAME TO sys_file_upload_session;
-- ALTER TABLE sys_oss_upload_record RENAME TO sys_attachment_record;
-- COMMIT;

-- 合并基线后验：以下仅核对新环境0046字段在改名后保留，本地已执行库只读核对。

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_upload_session format columns' AS target_object WHERE (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_upload_session' AND column_name IN ('upload_policy_revision','upload_policy_json','detected_media_type')) <> 3;

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_upload_record format columns' AS target_object WHERE (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_upload_record' AND column_name IN ('upload_policy_revision','detected_media_type')) <> 2;
