-- ============================================================
-- sys_platform_flow 系列表：最干净配置 + 纯净 DML
-- 仅保留 5 个平台默认 Flow 的 v1 已发布版本，不含草稿/退役/审计/Outbox/组残留。
-- browser 流程已对齐当前任务描述符：
--   authentication → identity-status-validation → verification → assurance-assessment → consent
--   （新增 identity-status-validation、assurance-assessment；移除已退出默认链的 identity-verification）
-- interaction 任务（authentication/verification/consent）ERROR 路由为 PROTOCOL_FAILURE，
--   且不再携带不支持的 SKIPPED 结果边。
-- ============================================================

DELETE FROM `sys_platform_flow_resolution_audit`;
DELETE FROM `sys_platform_flow_event_outbox`;
DELETE FROM `sys_platform_flow_group`;
DELETE FROM `sys_platform_flow_edge`;
DELETE FROM `sys_platform_flow_execution`;
DELETE FROM `sys_platform_flow_definition`;

INSERT INTO `sys_platform_flow_definition`
(`id`,`flow_key`,`flow_type`,`version`,`status`,`enabled`,`current_published`,`display_name`,`description`,`content_hash`,`lock_version`,`created_by`,`created_at`,`published_by`,`published_at`) VALUES
(101,'browser-default','browser',1,'PUBLISHED',1,1,'浏览器登录','授权服务器默认浏览器登录流程','20b351ed53d71bc42e66a8718e7d67b16095e05a72aeaa57504cb720d6480883',0,0,'2026-09-07 08:47:51',0,'2026-09-07 08:47:51'),
(102,'direct-grant-default','direct-grant',1,'PUBLISHED',1,1,'直接授权','令牌端点直接授权流程','f8365913f4cf6df71299df202632d82619d017407b33d0b430e9de13acae19b9',0,0,'2026-09-07 08:47:51',0,'2026-09-07 08:47:51'),
(103,'social-login-default','social-login',1,'PUBLISHED',1,1,'社交登录','社交账号登录身份物化流程','7d3a0ebbd0764310e7df7549e469b3b5ca4a8f2d79dd8f56556698e307331125',0,0,'2026-09-07 08:47:51',0,'2026-09-07 08:47:51'),
(104,'oauth2-client-login-default','oauth2-client-login',1,'PUBLISHED',1,1,'OAuth2 客户端登录','OAuth2 客户端登录身份物化流程','e80edb6fe27ee74dc977791c2a43fae5b267a6e8c8d71aeec1cf3080a37db8f4',0,0,'2026-09-07 08:47:51',0,'2026-09-07 08:47:51'),
(105,'oidc-client-login-default','oidc-client-login',1,'PUBLISHED',1,1,'OIDC 客户端登录','OIDC 客户端登录身份物化流程','33c5d0fec684a01a4a5954fdc54e7b78e3b5f1ea3ea80c2af4f8a0efc52ee538',0,0,'2026-09-07 08:47:51',0,'2026-09-07 08:47:51');

INSERT INTO `sys_platform_flow_execution`
(`id`,`flow_definition_id`,`task_id`,`flow_node_key`,`requirement`,`condition_evaluator_id`,`config`,`created_at`) VALUES
(1000,101,'authentication','authentication','REQUIRED',NULL,NULL,'2026-09-07 08:47:51'),
(1001,101,'identity-status-validation','identity-status-validation','REQUIRED',NULL,NULL,'2026-09-07 08:47:51'),
(1002,101,'verification','verification','REQUIRED',NULL,NULL,'2026-09-07 08:47:51'),
(1003,101,'assurance-assessment','assurance-assessment','REQUIRED',NULL,NULL,'2026-09-07 08:47:51'),
(1004,101,'consent','consent','CONDITIONAL','consent-condition',NULL,'2026-09-07 08:47:51'),
(1005,102,'verification','verification','REQUIRED',NULL,NULL,'2026-09-07 08:47:51'),
(1006,103,'social-profile-load-normalize','social-profile-load-normalize','REQUIRED',NULL,NULL,'2026-09-07 08:47:51'),
(1007,103,'social-account-persistence','social-account-persistence','REQUIRED',NULL,NULL,'2026-09-07 08:47:51'),
(1008,103,'social-login-ticket-issue','social-login-ticket-issue','REQUIRED',NULL,NULL,'2026-09-07 08:47:51'),
(1009,104,'oauth2-userinfo','oauth2-userinfo','REQUIRED',NULL,NULL,'2026-09-07 08:47:51'),
(1010,104,'remote-profile-normalize','remote-profile-normalize','REQUIRED',NULL,NULL,'2026-09-07 08:47:51'),
(1011,104,'local-principal-map','local-principal-map','REQUIRED',NULL,NULL,'2026-09-07 08:47:51'),
(1012,104,'local-identity-required','local-identity-required','REQUIRED',NULL,NULL,'2026-09-07 08:47:51'),
(1013,104,'client-login-policy','client-login-policy','REQUIRED',NULL,NULL,'2026-09-07 08:47:51'),
(1014,104,'authorized-client-persist','authorized-client-persist','REQUIRED',NULL,NULL,'2026-09-07 08:47:51'),
(1015,105,'oidc-userinfo','oidc-userinfo','REQUIRED',NULL,NULL,'2026-09-07 08:47:51'),
(1016,105,'oidc-verified-claims','oidc-verified-claims','REQUIRED',NULL,NULL,'2026-09-07 08:47:51'),
(1017,105,'oidc-principal-map','oidc-principal-map','REQUIRED',NULL,NULL,'2026-09-07 08:47:51'),
(1018,105,'local-identity-required','local-identity-required','REQUIRED',NULL,NULL,'2026-09-07 08:47:51'),
(1019,105,'oidc-login-policy','oidc-login-policy','REQUIRED',NULL,NULL,'2026-09-07 08:47:51'),
(1020,105,'oidc-authorized-client-save','oidc-authorized-client-save','REQUIRED',NULL,NULL,'2026-09-07 08:47:51'),
(1021,105,'oidc-session-or-ticket-issue','oidc-session-or-ticket-issue','REQUIRED',NULL,NULL,'2026-09-07 08:47:51');

INSERT INTO `sys_platform_flow_edge`
(`id`,`flow_definition_id`,`source_flow_node_key`,`target_flow_node_key`,`route_directive`,`system_managed`,`outcome`,`label`,`sort_no`,`created_at`) VALUES
(20001,101,'authentication','identity-status-validation','NEXT',1,'SUCCESS','默认成功路径',10,'2026-09-07 08:47:51'),
(20002,101,'authentication',NULL,'PROTOCOL_FAILURE',1,'ERROR','协议失败结束',20,'2026-09-07 08:47:51'),
(20003,101,'identity-status-validation','verification','NEXT',1,'SUCCESS','默认成功路径',10,'2026-09-07 08:47:51'),
(20004,101,'identity-status-validation',NULL,'TERMINATE',1,'ERROR','任务错误结束',20,'2026-09-07 08:47:51'),
(20005,101,'identity-status-validation','verification','NEXT',1,'SKIPPED','任务跳过继续',30,'2026-09-07 08:47:51'),
(20006,101,'verification','assurance-assessment','NEXT',1,'SUCCESS','默认成功路径',10,'2026-09-07 08:47:51'),
(20007,101,'verification',NULL,'PROTOCOL_FAILURE',1,'ERROR','协议失败结束',20,'2026-09-07 08:47:51'),
(20008,101,'verification','assurance-assessment','NEXT',1,'SKIPPED','任务跳过继续',30,'2026-09-07 08:47:51'),
(20009,101,'assurance-assessment','consent','NEXT',1,'SUCCESS','默认成功路径',10,'2026-09-07 08:47:51'),
(20010,101,'assurance-assessment',NULL,'TERMINATE',1,'ERROR','任务错误结束',20,'2026-09-07 08:47:51'),
(20011,101,'assurance-assessment','consent','NEXT',1,'SKIPPED','任务跳过继续',30,'2026-09-07 08:47:51'),
(20012,101,'consent',NULL,'NEXT',1,'SUCCESS','默认成功结束',10,'2026-09-07 08:47:51'),
(20013,101,'consent',NULL,'PROTOCOL_FAILURE',1,'ERROR','协议失败结束',20,'2026-09-07 08:47:51'),
(20014,101,'consent',NULL,'NEXT',1,'SKIPPED','任务跳过结束',30,'2026-09-07 08:47:51'),
(20015,102,'verification',NULL,'NEXT',1,'SUCCESS','默认成功结束',10,'2026-09-07 08:47:51'),
(20016,102,'verification',NULL,'PROTOCOL_FAILURE',1,'ERROR','协议失败结束',20,'2026-09-07 08:47:51'),
(20017,102,'verification',NULL,'NEXT',1,'SKIPPED','任务跳过结束',30,'2026-09-07 08:47:51'),
(20018,103,'social-profile-load-normalize','social-account-persistence','NEXT',1,'SUCCESS','默认成功路径',10,'2026-09-07 08:47:51'),
(20019,103,'social-profile-load-normalize',NULL,'TERMINATE',1,'ERROR','任务错误结束',20,'2026-09-07 08:47:51'),
(20020,103,'social-profile-load-normalize','social-account-persistence','NEXT',1,'SKIPPED','任务跳过继续',30,'2026-09-07 08:47:51'),
(20021,103,'social-account-persistence','social-login-ticket-issue','NEXT',1,'SUCCESS','默认成功路径',10,'2026-09-07 08:47:51'),
(20022,103,'social-account-persistence',NULL,'TERMINATE',1,'ERROR','任务错误结束',20,'2026-09-07 08:47:51'),
(20023,103,'social-account-persistence','social-login-ticket-issue','NEXT',1,'SKIPPED','任务跳过继续',30,'2026-09-07 08:47:51'),
(20024,103,'social-login-ticket-issue',NULL,'NEXT',1,'SUCCESS','默认成功结束',10,'2026-09-07 08:47:51'),
(20025,103,'social-login-ticket-issue',NULL,'TERMINATE',1,'ERROR','任务错误结束',20,'2026-09-07 08:47:51'),
(20026,103,'social-login-ticket-issue',NULL,'NEXT',1,'SKIPPED','任务跳过结束',30,'2026-09-07 08:47:51'),
(20027,104,'oauth2-userinfo','remote-profile-normalize','NEXT',1,'SUCCESS','默认成功路径',10,'2026-09-07 08:47:51'),
(20028,104,'oauth2-userinfo',NULL,'TERMINATE',1,'ERROR','任务错误结束',20,'2026-09-07 08:47:51'),
(20029,104,'oauth2-userinfo','remote-profile-normalize','NEXT',1,'SKIPPED','任务跳过继续',30,'2026-09-07 08:47:51'),
(20030,104,'remote-profile-normalize','local-principal-map','NEXT',1,'SUCCESS','默认成功路径',10,'2026-09-07 08:47:51'),
(20031,104,'remote-profile-normalize',NULL,'TERMINATE',1,'ERROR','任务错误结束',20,'2026-09-07 08:47:51'),
(20032,104,'remote-profile-normalize','local-principal-map','NEXT',1,'SKIPPED','任务跳过继续',30,'2026-09-07 08:47:51'),
(20033,104,'local-principal-map','local-identity-required','NEXT',1,'SUCCESS','默认成功路径',10,'2026-09-07 08:47:51'),
(20034,104,'local-principal-map',NULL,'TERMINATE',1,'ERROR','任务错误结束',20,'2026-09-07 08:47:51'),
(20035,104,'local-principal-map','local-identity-required','NEXT',1,'SKIPPED','任务跳过继续',30,'2026-09-07 08:47:51'),
(20036,104,'local-identity-required','client-login-policy','NEXT',1,'SUCCESS','默认成功路径',10,'2026-09-07 08:47:51'),
(20037,104,'local-identity-required',NULL,'TERMINATE',1,'ERROR','任务错误结束',20,'2026-09-07 08:47:51'),
(20038,104,'local-identity-required','client-login-policy','NEXT',1,'SKIPPED','任务跳过继续',30,'2026-09-07 08:47:51'),
(20039,104,'client-login-policy','authorized-client-persist','NEXT',1,'SUCCESS','默认成功路径',10,'2026-09-07 08:47:51'),
(20040,104,'client-login-policy',NULL,'TERMINATE',1,'ERROR','任务错误结束',20,'2026-09-07 08:47:51'),
(20041,104,'client-login-policy','authorized-client-persist','NEXT',1,'SKIPPED','任务跳过继续',30,'2026-09-07 08:47:51'),
(20042,104,'authorized-client-persist',NULL,'NEXT',1,'SUCCESS','默认成功结束',10,'2026-09-07 08:47:51'),
(20043,104,'authorized-client-persist',NULL,'TERMINATE',1,'ERROR','任务错误结束',20,'2026-09-07 08:47:51'),
(20044,104,'authorized-client-persist',NULL,'NEXT',1,'SKIPPED','任务跳过结束',30,'2026-09-07 08:47:51'),
(20045,105,'oidc-userinfo','oidc-verified-claims','NEXT',1,'SUCCESS','默认成功路径',10,'2026-09-07 08:47:51'),
(20046,105,'oidc-userinfo',NULL,'TERMINATE',1,'ERROR','任务错误结束',20,'2026-09-07 08:47:51'),
(20047,105,'oidc-userinfo','oidc-verified-claims','NEXT',1,'SKIPPED','任务跳过继续',30,'2026-09-07 08:47:51'),
(20048,105,'oidc-verified-claims','oidc-principal-map','NEXT',1,'SUCCESS','默认成功路径',10,'2026-09-07 08:47:51'),
(20049,105,'oidc-verified-claims',NULL,'TERMINATE',1,'ERROR','任务错误结束',20,'2026-09-07 08:47:51'),
(20050,105,'oidc-verified-claims','oidc-principal-map','NEXT',1,'SKIPPED','任务跳过继续',30,'2026-09-07 08:47:51'),
(20051,105,'oidc-principal-map','local-identity-required','NEXT',1,'SUCCESS','默认成功路径',10,'2026-09-07 08:47:51'),
(20052,105,'oidc-principal-map',NULL,'TERMINATE',1,'ERROR','任务错误结束',20,'2026-09-07 08:47:51'),
(20053,105,'oidc-principal-map','local-identity-required','NEXT',1,'SKIPPED','任务跳过继续',30,'2026-09-07 08:47:51'),
(20054,105,'local-identity-required','oidc-login-policy','NEXT',1,'SUCCESS','默认成功路径',10,'2026-09-07 08:47:51'),
(20055,105,'local-identity-required',NULL,'TERMINATE',1,'ERROR','任务错误结束',20,'2026-09-07 08:47:51'),
(20056,105,'local-identity-required','oidc-login-policy','NEXT',1,'SKIPPED','任务跳过继续',30,'2026-09-07 08:47:51'),
(20057,105,'oidc-login-policy','oidc-authorized-client-save','NEXT',1,'SUCCESS','默认成功路径',10,'2026-09-07 08:47:51'),
(20058,105,'oidc-login-policy',NULL,'TERMINATE',1,'ERROR','任务错误结束',20,'2026-09-07 08:47:51'),
(20059,105,'oidc-login-policy','oidc-authorized-client-save','NEXT',1,'SKIPPED','任务跳过继续',30,'2026-09-07 08:47:51'),
(20060,105,'oidc-authorized-client-save','oidc-session-or-ticket-issue','NEXT',1,'SUCCESS','默认成功路径',10,'2026-09-07 08:47:51'),
(20061,105,'oidc-authorized-client-save',NULL,'TERMINATE',1,'ERROR','任务错误结束',20,'2026-09-07 08:47:51'),
(20062,105,'oidc-authorized-client-save','oidc-session-or-ticket-issue','NEXT',1,'SKIPPED','任务跳过继续',30,'2026-09-07 08:47:51'),
(20063,105,'oidc-session-or-ticket-issue',NULL,'NEXT',1,'SUCCESS','默认成功结束',10,'2026-09-07 08:47:51'),
(20064,105,'oidc-session-or-ticket-issue',NULL,'TERMINATE',1,'ERROR','任务错误结束',20,'2026-09-07 08:47:51'),
(20065,105,'oidc-session-or-ticket-issue',NULL,'NEXT',1,'SKIPPED','任务跳过结束',30,'2026-09-07 08:47:51');
