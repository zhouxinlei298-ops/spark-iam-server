-- ============================================================
-- SparkIAM 组合式 Flow 默认数据补全（MySQL 5.7.8+）
--
-- 前置：0004-flow-management-mysql.sql，或已完成原 09、11、12、13
-- 号脚本并具备最终 flow_node_key / edge 表结构。
--
-- 本脚本只补数据，不 DROP、不覆盖已有定义、租户选择、客户端绑定或边。
-- 默认图的 SUCCESS / SKIPPED / ERROR 路由均显式落库；WAITING 由交互
-- session 暂停，不伪造为下一跳。content_hash 与 current_published 均按
-- 当前发布一致性模型写入；后续正常发布会由 FlowContentHashCalculator 重算。
--
-- 执行要求：先完成结构预检；任一预检结果非空时停止。脚本以单事务执行；
-- 任一后验结果非空时执行 ROLLBACK，不得 COMMIT。
-- ============================================================

-- 0.1 结构预检：发布一致性字段、唯一键与 outbox claimed_at 必须已经存在。
-- 任一结果非空表示目标库不是当前最终态 0004，应按 README 选择升级路径。
SELECT 'MISSING_COLUMN' AS anomaly,
       'sys_platform_flow_definition.current_published' AS target_object
FROM DUAL
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.columns
  WHERE table_schema = DATABASE()
    AND table_name = 'sys_platform_flow_definition'
    AND column_name = 'current_published'
);

SELECT 'MISSING_COLUMN' AS anomaly,
       'tenant_flow_definition.current_published' AS target_object
FROM DUAL
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.columns
  WHERE table_schema = DATABASE()
    AND table_name = 'tenant_flow_definition'
    AND column_name = 'current_published'
);

SELECT 'MISSING_COLUMN' AS anomaly,
       'sys_platform_flow_event_outbox.claimed_at' AS target_object
FROM DUAL
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.columns
  WHERE table_schema = DATABASE()
    AND table_name = 'sys_platform_flow_event_outbox'
    AND column_name = 'claimed_at'
);

SELECT 'MISSING_UNIQUE_INDEX' AS anomaly,
       'uk_platform_flow_current' AS target_object
FROM DUAL
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.statistics
  WHERE table_schema = DATABASE()
    AND table_name = 'sys_platform_flow_definition'
    AND index_name = 'uk_platform_flow_current'
    AND non_unique = 0
);

SELECT 'MISSING_UNIQUE_INDEX' AS anomaly,
       'uk_tenant_flow_current' AS target_object
FROM DUAL
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.statistics
  WHERE table_schema = DATABASE()
    AND table_name = 'tenant_flow_definition'
    AND index_name = 'uk_tenant_flow_current'
    AND non_unique = 0
);

-- 0.2 数据预检：current_published 只允许 NULL 或 1；0 不是合法历史值。
SELECT id, flow_key, current_published, 'INVALID_CURRENT_PUBLISHED' AS anomaly
FROM sys_platform_flow_definition
WHERE current_published IS NOT NULL
  AND current_published <> 1
UNION ALL
SELECT id, flow_key, current_published, 'INVALID_CURRENT_PUBLISHED' AS anomaly
FROM tenant_flow_definition
WHERE current_published IS NOT NULL
  AND current_published <> 1;

START TRANSACTION;

-- 1. 五类平台默认定义
INSERT IGNORE INTO sys_platform_flow_definition
  (id, flow_key, flow_type, version, status, enabled, display_name, description,
   content_hash, lock_version, created_by, created_at, published_by, published_at)
VALUES
  (101, 'browser-default', 'browser', 1, 'PUBLISHED', 1, '浏览器登录',
   '授权服务器默认浏览器登录流程', '8887918beed176577e794c007aaec6cbb8803828f298aa9507d34a56128facb6', 0, 0, NOW(), 0, NOW()),
  (102, 'direct-grant-default', 'direct-grant', 1, 'PUBLISHED', 1, '直接授权',
   '令牌端点直接授权流程', 'c7c2b2569965d450872f5c88e2125d4e67ba17b2cf13dce96ad1827c7c372ca2', 0, 0, NOW(), 0, NOW()),
  (103, 'social-login-default', 'social-login', 1, 'PUBLISHED', 1, '社交登录',
   '社交账号登录身份物化流程', 'e2a8adf0edbc1c050be702001af7eec64eddee523f8d691bb9f80f2296fb23f8', 0, 0, NOW(), 0, NOW()),
  (104, 'oauth2-client-login-default', 'oauth2-client-login', 1, 'PUBLISHED', 1, 'OAuth2 客户端登录',
   'OAuth2 客户端登录身份物化流程', '9be518244e06a2ace62ae0b4f4a6408abafb1a9d363b030afa8e24a1bf1ee71e', 0, 0, NOW(), 0, NOW()),
  (105, 'oidc-client-login-default', 'oidc-client-login', 1, 'PUBLISHED', 1, 'OIDC 客户端登录',
   'OIDC 客户端登录身份物化流程', '29542a2f06c39182f8ddf1236544938851ac7c46e9a04e97d2f9cb5a39b6db45', 0, 0, NOW(), 0, NOW());

-- 旧 09 种子可能已经创建了定义但没有摘要；只补 NULL，不覆盖已有版本。
UPDATE sys_platform_flow_definition SET content_hash = SHA2(CONCAT('spark-iam:', flow_key, ':v', version), 256)
WHERE content_hash IS NULL AND flow_key IN (
  'browser-default', 'direct-grant-default', 'social-login-default',
  'oauth2-client-login-default', 'oidc-client-login-default'
);

-- 旧版种子曾写入占位摘要；这里收敛为当前种子图的规范化摘要。
-- 已有环境若已发布新版本，不得把旧种子重新标记为当前版本。
UPDATE sys_platform_flow_definition
SET content_hash = CASE id
  WHEN 101 THEN '8887918beed176577e794c007aaec6cbb8803828f298aa9507d34a56128facb6'
  WHEN 102 THEN 'c7c2b2569965d450872f5c88e2125d4e67ba17b2cf13dce96ad1827c7c372ca2'
  WHEN 103 THEN 'e2a8adf0edbc1c050be702001af7eec64eddee523f8d691bb9f80f2296fb23f8'
  WHEN 104 THEN '9be518244e06a2ace62ae0b4f4a6408abafb1a9d363b030afa8e24a1bf1ee71e'
  WHEN 105 THEN '29542a2f06c39182f8ddf1236544938851ac7c46e9a04e97d2f9cb5a39b6db45'
  ELSE content_hash END
WHERE id IN (101, 102, 103, 104, 105)
  AND version = 1;

UPDATE sys_platform_flow_definition seed
LEFT JOIN (
  SELECT flow_type
  FROM sys_platform_flow_definition
  WHERE current_published = 1
  GROUP BY flow_type
) active ON active.flow_type = seed.flow_type
SET seed.current_published = 1
WHERE seed.id IN (101, 102, 103, 104, 105)
  AND seed.version = 1
  AND seed.status = 'PUBLISHED'
  AND seed.current_published IS NULL
  AND active.flow_type IS NULL;

-- 2. 平台默认 Execution：稳定键直接使用语义任务键，不再依赖行 ID。
INSERT IGNORE INTO sys_platform_flow_execution
  (id, flow_definition_id, task_id, flow_node_key, requirement, condition_evaluator_id, config, created_at)
VALUES
  (1001, 101, 'identity-verification', 'identity-verification', 'REQUIRED', NULL, NULL, NOW()),
  (1002, 101, 'verification', 'verification', 'CONDITIONAL', 'verification-required-condition', NULL, NOW()),
  (1003, 101, 'consent', 'consent', 'CONDITIONAL', 'consent-condition', NULL, NOW()),
  (1005, 102, 'verification', 'verification', 'REQUIRED', NULL, NULL, NOW()),
  (1006, 103, 'social-profile-load-normalize', 'social-profile-load-normalize', 'REQUIRED', NULL, NULL, NOW()),
  (1007, 103, 'social-account-persistence', 'social-account-persistence', 'REQUIRED', NULL, NULL, NOW()),
  (1016, 103, 'social-login-ticket-issue', 'social-login-ticket-issue', 'REQUIRED', NULL, NULL, NOW()),
  (1017, 104, 'oauth2-userinfo', 'oauth2-userinfo', 'REQUIRED', NULL, NULL, NOW()),
  (1018, 104, 'remote-profile-normalize', 'remote-profile-normalize', 'REQUIRED', NULL, NULL, NOW()),
  (1019, 104, 'local-principal-map', 'local-principal-map', 'REQUIRED', NULL, NULL, NOW()),
  (1020, 104, 'local-identity-required', 'local-identity-required', 'REQUIRED', NULL, NULL, NOW()),
  (1021, 104, 'client-login-policy', 'client-login-policy', 'REQUIRED', NULL, NULL, NOW()),
  (1022, 104, 'authorized-client-persist', 'authorized-client-persist', 'REQUIRED', NULL, NULL, NOW()),
  (1023, 105, 'oidc-userinfo', 'oidc-userinfo', 'REQUIRED', NULL, NULL, NOW()),
  (1024, 105, 'oidc-verified-claims', 'oidc-verified-claims', 'REQUIRED', NULL, NULL, NOW()),
  (1025, 105, 'oidc-principal-map', 'oidc-principal-map', 'REQUIRED', NULL, NULL, NOW()),
  (1026, 105, 'local-identity-required', 'local-identity-required', 'REQUIRED', NULL, NULL, NOW()),
  (1027, 105, 'oidc-login-policy', 'oidc-login-policy', 'REQUIRED', NULL, NULL, NOW()),
  (1028, 105, 'oidc-authorized-client-save', 'oidc-authorized-client-save', 'REQUIRED', NULL, NULL, NOW()),
  (1029, 105, 'oidc-session-or-ticket-issue', 'oidc-session-or-ticket-issue', 'REQUIRED', NULL, NULL, NOW());

-- 2.1 修正已由旧版默认数据写入的不完整 CONDITIONAL 节点；限定平台默认 ID，避免影响租户自定义 Flow。
UPDATE sys_platform_flow_execution
SET requirement = 'REQUIRED', condition_evaluator_id = NULL
WHERE (id = 1005 AND flow_definition_id = 102 AND task_id = 'verification'
       AND requirement = 'CONDITIONAL')
   OR (id IN (1006, 1016) AND flow_definition_id = 103
       AND requirement = 'CONDITIONAL' AND condition_evaluator_id IS NULL)
   OR (id IN (1017, 1018, 1021, 1022) AND flow_definition_id = 104
       AND requirement = 'CONDITIONAL' AND condition_evaluator_id IS NULL)
   OR (id IN (1023, 1027, 1028, 1029) AND flow_definition_id = 105
       AND requirement = 'CONDITIONAL' AND condition_evaluator_id IS NULL);

-- 3. 为平台默认图补全路由。
-- 成功边按默认种子节点 ID 连接下一节点，末节点 TERMINATE；错误边终止；
-- 每个任务契约均可能产出 SKIPPED，因此统一继续下一节点或终止。写入按 route 幂等。
UPDATE sys_platform_flow_edge edge
INNER JOIN sys_platform_flow_definition definition ON definition.id = edge.flow_definition_id
SET edge.route_directive = 'NEXT',
    edge.system_managed = 1,
    edge.action = CASE WHEN edge.target_flow_node_key IS NULL THEN 'TERMINATE' ELSE 'CONTINUE' END,
    edge.label = CASE WHEN edge.target_flow_node_key IS NULL THEN '任务跳过结束' ELSE '任务跳过继续' END,
    edge.sort_no = 30
WHERE definition.id BETWEEN 101 AND 105
  AND definition.version = 1
  AND edge.outcome = 'SKIPPED';

INSERT INTO sys_platform_flow_edge
  (id, flow_definition_id, source_flow_node_key, target_flow_node_key, route_directive, system_managed, outcome, action, label, sort_no, created_at)
SELECT source.id * 10 + 1, source.flow_definition_id, source.flow_node_key, next_step.flow_node_key, 'NEXT', 1,
       'SUCCESS', 'CONTINUE', '默认成功路径', 10, NOW()
FROM sys_platform_flow_execution source
JOIN sys_platform_flow_execution next_step
  ON next_step.flow_definition_id = source.flow_definition_id
 AND next_step.id = (SELECT MIN(candidate.id) FROM sys_platform_flow_execution candidate
                           WHERE candidate.flow_definition_id = source.flow_definition_id
                             AND candidate.id > source.id)
WHERE source.flow_definition_id BETWEEN 101 AND 105
  AND NOT EXISTS (SELECT 1 FROM sys_platform_flow_edge e
                  WHERE e.flow_definition_id = source.flow_definition_id
                    AND e.source_flow_node_key = source.flow_node_key AND e.outcome = 'SUCCESS');

INSERT INTO sys_platform_flow_edge
  (id, flow_definition_id, source_flow_node_key, target_flow_node_key, route_directive, system_managed, outcome, action, label, sort_no, created_at)
SELECT source.id * 10 + 1, source.flow_definition_id, source.flow_node_key, NULL, 'NEXT', 1,
       'SUCCESS', 'TERMINATE', '默认成功结束', 10, NOW()
FROM sys_platform_flow_execution source
WHERE source.flow_definition_id BETWEEN 101 AND 105
  AND NOT EXISTS (SELECT 1 FROM sys_platform_flow_execution next_step
                  WHERE next_step.flow_definition_id = source.flow_definition_id
                    AND next_step.id > source.id)
  AND NOT EXISTS (SELECT 1 FROM sys_platform_flow_edge e
                  WHERE e.flow_definition_id = source.flow_definition_id
                    AND e.source_flow_node_key = source.flow_node_key AND e.outcome = 'SUCCESS');

INSERT INTO sys_platform_flow_edge
  (id, flow_definition_id, source_flow_node_key, target_flow_node_key, route_directive, system_managed, outcome, action, label, sort_no, created_at)
SELECT source.id * 10 + 2, source.flow_definition_id, source.flow_node_key, NULL, 'TERMINATE', 1,
       'ERROR', 'TERMINATE', '任务错误结束', 20, NOW()
FROM sys_platform_flow_execution source
WHERE source.flow_definition_id BETWEEN 101 AND 105
  AND NOT EXISTS (SELECT 1 FROM sys_platform_flow_edge e
                  WHERE e.flow_definition_id = source.flow_definition_id
                    AND e.source_flow_node_key = source.flow_node_key AND e.outcome = 'ERROR');

INSERT INTO sys_platform_flow_edge
  (id, flow_definition_id, source_flow_node_key, target_flow_node_key, route_directive, system_managed, outcome, action, label, sort_no, created_at)
SELECT source.id * 10 + 3, source.flow_definition_id, source.flow_node_key, next_step.flow_node_key, 'NEXT', 1,
       'SKIPPED', 'CONTINUE', '任务跳过继续', 30, NOW()
FROM sys_platform_flow_execution source
JOIN sys_platform_flow_execution next_step
  ON next_step.flow_definition_id = source.flow_definition_id
 AND next_step.id = (SELECT MIN(candidate.id) FROM sys_platform_flow_execution candidate
                           WHERE candidate.flow_definition_id = source.flow_definition_id
                             AND candidate.id > source.id)
WHERE source.flow_definition_id BETWEEN 101 AND 105
  AND NOT EXISTS (SELECT 1 FROM sys_platform_flow_edge e
                  WHERE e.flow_definition_id = source.flow_definition_id
                    AND e.source_flow_node_key = source.flow_node_key AND e.outcome = 'SKIPPED');

INSERT INTO sys_platform_flow_edge
  (id, flow_definition_id, source_flow_node_key, target_flow_node_key, route_directive, system_managed, outcome, action, label, sort_no, created_at)
SELECT source.id * 10 + 3, source.flow_definition_id, source.flow_node_key, NULL, 'NEXT', 1,
       'SKIPPED', 'TERMINATE', '任务跳过结束', 30, NOW()
FROM sys_platform_flow_execution source
WHERE source.flow_definition_id BETWEEN 101 AND 105
  AND NOT EXISTS (SELECT 1 FROM sys_platform_flow_execution next_step
                  WHERE next_step.flow_definition_id = source.flow_definition_id
                    AND next_step.id > source.id)
  AND NOT EXISTS (SELECT 1 FROM sys_platform_flow_edge e
                  WHERE e.flow_definition_id = source.flow_definition_id
                    AND e.source_flow_node_key = source.flow_node_key AND e.outcome = 'SKIPPED');

-- 4. 已有租户自定义图补稳定键和直接租户归属；不自动重连，也不生成租户业务分支。
UPDATE tenant_flow_execution e
INNER JOIN tenant_flow_definition d ON d.id = e.flow_definition_id
SET e.tenant_id = d.tenant_id
WHERE e.tenant_id IS NULL;
UPDATE tenant_flow_edge e
INNER JOIN tenant_flow_definition d ON d.id = e.flow_definition_id
SET e.tenant_id = d.tenant_id
WHERE e.tenant_id IS NULL;
UPDATE tenant_flow_execution SET flow_node_key = CONCAT('legacy-', id)
WHERE flow_node_key IS NULL OR flow_node_key = '';

-- 已有租户 Flow 事件补直接租户归属；平台事件保持 NULL。
UPDATE sys_platform_flow_event_outbox
SET tenant_id = JSON_UNQUOTE(JSON_EXTRACT(payload, '$.tenantId'))
WHERE event_type IN ('TenantFlowPublishedEvent', 'TenantFlowSelectionChangedEvent')
  AND tenant_id IS NULL
  AND JSON_VALID(payload);
UPDATE sys_platform_flow_event_outbox
SET tenant_id = SUBSTRING_INDEX(aggregate_id, ':', 1)
WHERE event_type IN ('TenantFlowPublishedEvent', 'TenantFlowSelectionChangedEvent')
  AND tenant_id IS NULL
  AND aggregate_id LIKE '%:%';

-- 5. 为已存在租户/客户端补全继承选择。
SET @sel_seq = (SELECT COALESCE(MAX(id), 0) FROM tenant_flow_selection);
INSERT IGNORE INTO tenant_flow_selection (id, tenant_id, flow_type, selection_mode, lock_version, changed_by, changed_at)
SELECT @sel_seq := @sel_seq + 1, t.tenant_id, ft.flow_type, 'INHERIT_DEFAULT', 0, 0, NOW()
FROM (SELECT DISTINCT tenant_id FROM sys_application WHERE is_delete = 0) t
CROSS JOIN (SELECT 'browser' flow_type UNION ALL SELECT 'direct-grant'
            UNION ALL SELECT 'social-login' UNION ALL SELECT 'oauth2-client-login'
            UNION ALL SELECT 'oidc-client-login') ft
WHERE NOT EXISTS (SELECT 1 FROM tenant_flow_selection s
                  WHERE s.tenant_id = t.tenant_id AND s.flow_type = ft.flow_type);

SET @bind_seq = (SELECT COALESCE(MAX(id), 0) FROM sys_application_client_flow_binding);
INSERT IGNORE INTO sys_application_client_flow_binding
  (id, tenant_id, client_id, flow_type, selection_mode, lock_version, created_at, created_by, updated_at, updated_by)
SELECT @bind_seq := @bind_seq + 1, c.tenant_id, c.app_id, ft.flow_type,
       'INHERIT_TENANT', 0, NOW(), 0, NOW(), 0
FROM (SELECT DISTINCT tenant_id, app_id FROM sys_application_client WHERE is_delete = 0) c
CROSS JOIN (SELECT 'browser' flow_type UNION ALL SELECT 'direct-grant') ft
WHERE NOT EXISTS (SELECT 1 FROM sys_application_client_flow_binding b
                  WHERE b.tenant_id = c.tenant_id AND b.client_id = c.app_id
                    AND b.flow_type = ft.flow_type);

-- 6. 严格后验：任一结果非空时执行 ROLLBACK，不要继续执行后续脚本。
-- 五类平台种子的 ID、键、版本、发布状态与规范化摘要必须完全一致。
SELECT expected.id, expected.flow_key, actual.content_hash,
       CASE
         WHEN actual.id IS NULL THEN 'SEED_MISSING'
         WHEN actual.flow_key <> expected.flow_key THEN 'SEED_KEY_MISMATCH'
         WHEN actual.version <> 1 THEN 'SEED_VERSION_MISMATCH'
         WHEN actual.status <> 'PUBLISHED' THEN 'SEED_STATUS_MISMATCH'
         WHEN actual.enabled <> 1 THEN 'SEED_ENABLED_MISMATCH'
         ELSE 'SEED_HASH_MISMATCH'
       END AS anomaly
FROM (
  SELECT 101 AS id, 'browser-default' AS flow_key,
         '8887918beed176577e794c007aaec6cbb8803828f298aa9507d34a56128facb6' AS content_hash
  UNION ALL SELECT 102, 'direct-grant-default',
         'c7c2b2569965d450872f5c88e2125d4e67ba17b2cf13dce96ad1827c7c372ca2'
  UNION ALL SELECT 103, 'social-login-default',
         'e2a8adf0edbc1c050be702001af7eec64eddee523f8d691bb9f80f2296fb23f8'
  UNION ALL SELECT 104, 'oauth2-client-login-default',
         '9be518244e06a2ace62ae0b4f4a6408abafb1a9d363b030afa8e24a1bf1ee71e'
  UNION ALL SELECT 105, 'oidc-client-login-default',
         '29542a2f06c39182f8ddf1236544938851ac7c46e9a04e97d2f9cb5a39b6db45'
) expected
LEFT JOIN sys_platform_flow_definition actual ON actual.id = expected.id
WHERE actual.id IS NULL
   OR actual.flow_key <> expected.flow_key
   OR actual.version <> 1
   OR actual.status <> 'PUBLISHED'
   OR actual.enabled <> 1
   OR actual.content_hash <> expected.content_hash;

-- 最新默认图不应包含密码 FlowTask。
SELECT e.id, e.flow_definition_id, e.task_id, 'OBSOLETE_PASSWORD_TASK' AS anomaly
FROM sys_platform_flow_execution e
WHERE e.flow_definition_id = 102 AND e.task_id = 'password';

-- 五类默认 FlowType 必须且只能有一个当前发布版本；允许当前版本是后续版本。
SELECT expected.flow_type, COALESCE(current_count.current_count, 0) AS current_count
FROM (
  SELECT 'browser' AS flow_type
  UNION ALL SELECT 'direct-grant'
  UNION ALL SELECT 'social-login'
  UNION ALL SELECT 'oauth2-client-login'
  UNION ALL SELECT 'oidc-client-login'
) expected
LEFT JOIN (
  SELECT flow_type, COUNT(*) AS current_count
  FROM sys_platform_flow_definition
  WHERE current_published = 1
  GROUP BY flow_type
) current_count ON current_count.flow_type = expected.flow_type
WHERE COALESCE(current_count.current_count, 0) <> 1;

-- 当前发布标记只能指向已发布版本；非当前版本必须为 NULL。
SELECT 'platform' AS flow_scope, id, flow_type, status, enabled
FROM sys_platform_flow_definition
WHERE (current_published = 1 AND status <> 'PUBLISHED')
   OR (current_published IS NOT NULL AND current_published <> 1)
UNION ALL
SELECT 'tenant' AS flow_scope, id, flow_type, status, enabled
FROM tenant_flow_definition
WHERE (current_published = 1 AND status <> 'PUBLISHED')
   OR (current_published IS NOT NULL AND current_published <> 1);

-- 唯一索引之外的数据级复核；出现重复说明结构或数据被外部改动。
SELECT 'platform' AS flow_scope, flow_type, COUNT(*) AS current_count
FROM sys_platform_flow_definition
WHERE current_published = 1
GROUP BY flow_type
HAVING COUNT(*) > 1
UNION ALL
SELECT 'tenant' AS flow_scope, CONCAT(tenant_id, ':', flow_type) AS flow_type, COUNT(*) AS current_count
FROM tenant_flow_definition
WHERE current_published = 1
GROUP BY tenant_id, flow_type
HAVING COUNT(*) > 1;

COMMIT;

-- 7. 可审计验证：保留给发布单归档；不作为继续执行的条件。
SELECT flow_key, flow_type, version, status, enabled
FROM sys_platform_flow_definition ORDER BY flow_type;
SELECT flow_definition_id, COUNT(*) execution_count
FROM sys_platform_flow_execution GROUP BY flow_definition_id ORDER BY flow_definition_id;
SELECT flow_definition_id, COUNT(*) edge_count
FROM sys_platform_flow_edge GROUP BY flow_definition_id ORDER BY flow_definition_id;
