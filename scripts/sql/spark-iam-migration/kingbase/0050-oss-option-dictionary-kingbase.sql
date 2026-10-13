-- 0050 初始化OSS供应商类型和消费服务展示字典；先预检保留ID，异常非空停止。
-- 前置0048；首次初始化，不覆盖已有分类、字典名称或启停选择。
-- 消费服务仍受部署端allowed-service-codes约束；字典只提供统一展示目录。
-- SECTION 0 预检：类别编码及保留ID不得已存在。
SELECT 'PRECHECK_FAILED' AS anomaly, id FROM sys_dict_category WHERE code IN ('oss_client_type','oss_service_code') OR id IN (2061006000000000200,2061006000000000300);
SELECT 'PRECHECK_FAILED' AS anomaly, id FROM sys_dict WHERE data_type IN ('oss_client_type','oss_service_code') OR id BETWEEN 2061006000000000201 AND 2061006000000000203 OR id BETWEEN 2061006000000000301 AND 2061006000000000303;
-- 基线字段存在性门禁；类型、默认值及既有索引还须对照真实schema。
SELECT 'PRECHECK_FAILED' AS anomaly, 'sys_dict baseline mismatch' AS reason WHERE (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_dict' AND column_name IN ('id','parent_id','data_type','data_code','data_name','data_value','remark','sort','status','is_delete','created_at','created_by')) <> 12;
SELECT 'PRECHECK_FAILED' AS anomaly, 'sys_dict_category baseline mismatch' AS reason WHERE (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_dict_category' AND column_name IN ('id','type','code','name','describe_','status','is_delete','created_at','created_by')) <> 9;
-- SECTION 1 字典初始化；UTC时间与OSS迁移保持一致。
INSERT INTO sys_dict_category (id,type,code,name,describe_,status,is_delete,created_at,created_by)
VALUES (2061006000000000200,'system','oss_client_type','OSS供应商类型','内置供应商类型编码；展示名称可按权限调整',1,0,(CURRENT_TIMESTAMP AT TIME ZONE 'UTC'),0);
INSERT INTO sys_dict (id,parent_id,data_type,data_code,data_name,data_value,remark,sort,status,is_delete,created_at,created_by) VALUES
(2061006000000000201,NULL,'oss_client_type','minio','MinIO','minio','系统内置编码；保存时必须启用',1,1,0,(CURRENT_TIMESTAMP AT TIME ZONE 'UTC'),0),
(2061006000000000202,NULL,'oss_client_type','aliyun','阿里云 OSS','aliyun','系统内置编码；保存时必须启用',2,1,0,(CURRENT_TIMESTAMP AT TIME ZONE 'UTC'),0),
(2061006000000000203,NULL,'oss_client_type','rustfs','RustFS','rustfs','系统内置编码；保存时必须启用',3,1,0,(CURRENT_TIMESTAMP AT TIME ZONE 'UTC'),0);
INSERT INTO sys_dict_category (id,type,code,name,describe_,status,is_delete,created_at,created_by)
VALUES (2061006000000000300,'system','oss_service_code','OSS消费服务','统一服务目录；分发仍按当前部署允许范围收敛',1,0,(CURRENT_TIMESTAMP AT TIME ZONE 'UTC'),0);
INSERT INTO sys_dict (id,parent_id,data_type,data_code,data_name,data_value,remark,sort,status,is_delete,created_at,created_by) VALUES
(2061006000000000301,NULL,'oss_service_code','apollo-user-center','用户中心','apollo-user-center','系统内置编码；分发仍按当前部署允许范围收敛',1,1,0,(CURRENT_TIMESTAMP AT TIME ZONE 'UTC'),0),
(2061006000000000302,NULL,'oss_service_code','apollo-file','文件服务','apollo-file','系统内置编码；分发仍按当前部署允许范围收敛',2,1,0,(CURRENT_TIMESTAMP AT TIME ZONE 'UTC'),0),
(2061006000000000303,NULL,'oss_service_code','apollo-dataflow','数据流服务','apollo-dataflow','系统内置编码；分发仍按当前部署允许范围收敛',3,1,0,(CURRENT_TIMESTAMP AT TIME ZONE 'UTC'),0);
-- SECTION 2 后验：异常必须为空；展示名称及排序可按权限调整。
SELECT 'POSTCHECK_FAILED' AS anomaly, 'OSS option categories invalid' AS reason WHERE (SELECT COUNT(*) FROM sys_dict_category WHERE code IN ('oss_client_type','oss_service_code') AND type='system' AND is_delete=0)<>2;
SELECT 'POSTCHECK_FAILED' AS anomaly, id FROM sys_dict WHERE data_type IN ('oss_client_type','oss_service_code') AND (data_code<>data_value OR is_delete<>0);
SELECT 'POSTCHECK_FAILED' AS anomaly, 'OSS option codes missing' AS reason WHERE (SELECT COUNT(DISTINCT data_code) FROM sys_dict WHERE data_type='oss_client_type' AND data_code IN ('minio','aliyun','rustfs') AND data_code=data_value AND is_delete=0)<>3 OR (SELECT COUNT(DISTINCT data_code) FROM sys_dict WHERE data_type='oss_service_code' AND data_code IN ('apollo-user-center','apollo-file','apollo-dataflow') AND data_code=data_value AND is_delete=0)<>3;
