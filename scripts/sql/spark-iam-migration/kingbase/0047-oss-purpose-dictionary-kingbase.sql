-- 0047 内置OSS用途展示字典；先预检并归档，异常非空停止。
-- 前置0046；首次初始化，不覆盖已有分类、字典名称或启停选择。
-- 固定保留ID先检查冲突；不做归档业务、不授予桶公开访问。
-- SECTION 0 预检：类别编码及保留ID不得已存在；存在时先人工审查，不能重放。
SELECT 'PRECHECK_FAILED' AS anomaly, id FROM sys_dict_category WHERE code='oss_purpose' OR id=2061006000000000100;
SELECT 'PRECHECK_FAILED' AS anomaly, id FROM sys_dict WHERE data_type='oss_purpose' OR id IN (2061006000000000101,2061006000000000102,2061006000000000103,2061006000000000104);
-- 基线字段存在性门禁；类型、默认值及既有索引还须对照已导出的真实schema。
SELECT 'PRECHECK_FAILED' AS anomaly, 'sys_dict baseline mismatch' AS reason WHERE (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_dict' AND column_name IN ('id','parent_id','data_type','data_code','data_value','data_name','status','is_delete','created_at','created_by','remark','sort')) <> 12;
SELECT 'PRECHECK_FAILED' AS anomaly, 'sys_dict_category baseline mismatch' AS reason WHERE (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_dict_category' AND column_name IN ('id','type','code','name','describe_','status','is_delete','created_at','created_by')) <> 9;

-- SECTION 1 字典初始化；UTC无时区时间与0046保持一致。
INSERT INTO sys_dict_category (id,type,code,name,describe_,status,is_delete,created_at,created_by)
VALUES (2061006000000000100,'system','oss_purpose','文件存储用途','内置用途编码不可改写或删除；禁用仅限制新建新绑定',1,0,(CURRENT_TIMESTAMP AT TIME ZONE 'UTC'),0);
INSERT INTO sys_dict (id,parent_id,data_type,data_code,data_name,data_value,remark,sort,status,is_delete,created_at,created_by) VALUES (2061006000000000101,NULL,'oss_purpose','AUDIT_ARCHIVE','审计归档','AUDIT_ARCHIVE','系统内置编码；PUBLIC_ASSET不自动公开桶；禁用不破坏历史读取',1,1,0,(CURRENT_TIMESTAMP AT TIME ZONE 'UTC'),0);
INSERT INTO sys_dict (id,parent_id,data_type,data_code,data_name,data_value,remark,sort,status,is_delete,created_at,created_by) VALUES (2061006000000000102,NULL,'oss_purpose','AUDIT_QUERY_RESULT','历史审计查询结果','AUDIT_QUERY_RESULT','系统内置编码；PUBLIC_ASSET不自动公开桶；禁用不破坏历史读取',2,1,0,(CURRENT_TIMESTAMP AT TIME ZONE 'UTC'),0);
INSERT INTO sys_dict (id,parent_id,data_type,data_code,data_name,data_value,remark,sort,status,is_delete,created_at,created_by) VALUES (2061006000000000103,NULL,'oss_purpose','BUSINESS_ATTACHMENT','业务附件','BUSINESS_ATTACHMENT','系统内置编码；PUBLIC_ASSET不自动公开桶；禁用不破坏历史读取',3,1,0,(CURRENT_TIMESTAMP AT TIME ZONE 'UTC'),0);
INSERT INTO sys_dict (id,parent_id,data_type,data_code,data_name,data_value,remark,sort,status,is_delete,created_at,created_by) VALUES (2061006000000000104,NULL,'oss_purpose','PUBLIC_ASSET','公共资源','PUBLIC_ASSET','系统内置编码；PUBLIC_ASSET不自动公开桶；禁用不破坏历史读取',4,1,0,(CURRENT_TIMESTAMP AT TIME ZONE 'UTC'),0);
-- SECTION 2 后验：以下异常必须为空；展示名称及排序可按权限调整。
SELECT 'POSTCHECK_FAILED' AS anomaly, 'oss_purpose category invalid' AS reason WHERE (SELECT COUNT(*) FROM sys_dict_category WHERE code='oss_purpose' AND type='system' AND is_delete=0)<>1;
SELECT 'POSTCHECK_FAILED' AS anomaly, id FROM sys_dict WHERE data_type='oss_purpose' AND (data_code NOT IN ('AUDIT_ARCHIVE','AUDIT_QUERY_RESULT','BUSINESS_ATTACHMENT','PUBLIC_ASSET') OR data_value<>data_code OR is_delete<>0);
SELECT 'POSTCHECK_FAILED' AS anomaly, 'oss_purpose codes missing' AS reason WHERE (SELECT COUNT(DISTINCT data_code) FROM sys_dict WHERE data_type='oss_purpose' AND data_code IN ('AUDIT_ARCHIVE','AUDIT_QUERY_RESULT','BUSINESS_ATTACHMENT','PUBLIC_ASSET') AND data_value=data_code AND is_delete=0)<>4;
