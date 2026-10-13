-- ============================================================
-- 0038 删除 sys_application_endpoint（MySQL）
-- ============================================================
-- 目标：
--   删除「应用端点」派生副本表。issuer 与协议端点已改为由 ApplicationProvisioningPolicy
--   从 SparkIAM web settings 派生、租户认证页面由 tenantPageUrl() 派生，后端不再读写该表；
--   副本只会随部署配置漂移，因此一次删除、不保留回滚资产。
-- ============================================================

DROP TABLE IF EXISTS sys_application_endpoint;
