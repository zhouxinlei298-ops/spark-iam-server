-- ============================================================
-- 0038 删除 sys_application_endpoint（KingbaseES / PostgreSQL）
--
-- 与 0038-drop-application-endpoint-mysql.sql 语义一致。
--
-- 目标：
--   删除「应用端点」派生副本表。issuer 与协议端点已改为由 ApplicationProvisioningPolicy
--   从 SparkIAM web settings 派生、租户认证页面由 tenantPageUrl() 派生，后端不再读写该表。
-- ============================================================

DROP TABLE IF EXISTS sys_application_endpoint;
