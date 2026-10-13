-- 社交登录旧链路清理（KingbaseES）
--
-- 前置条件：
-- 1. 标准社交登录 Provider 配置完成验收，异常清单清零或已获审批。
-- 2. BinHub 仅保留 apollo-auth 侧调用契约，且新调用链路验收通过。
-- 3. sys_social_identity_source、sys_social_sso_endpoint、sys_social_sso_config、
--    sys_social_login_callback 均已完成备份/归档审批，访问日志确认无运行时流量。
--    sys_third_login_user 与 sys_third_login_user_binding 仍是 BinHub 运行时数据，本脚本不得删除。
-- 4. apollo-auth-server 的 Nacos callback 配置已完成导入和登录/登出验收。
-- 5. 0007-binhub-username-normalization-kingbase.sql 已完成预检、更新、后验并提交。
-- 6. 本脚本不做数据迁移；执行后仅可通过备份回滚。

DROP TABLE IF EXISTS sys_social_identity_source;
DROP TABLE IF EXISTS sys_social_sso_endpoint;
DROP TABLE IF EXISTS sys_social_sso_config;
DROP TABLE IF EXISTS sys_social_login_callback;
