-- ============================================================
-- 0027 平台默认 BROWSER Flow 增加 authentication 节点（MySQL 5.7.8+）
--
-- 背景：§9.19 真机验证确认，宿主在交互之外完成密码认证后，执行链只拿到身份 claims，
-- 拿不到该认证的因子证据，附加验证后 ACR 只能停在 urn:spark-iam:acr:pwd。
-- 认证必须由执行链承载才能把证据并入同一条执行链。
--
-- 本脚本把 authentication 放到浏览器官网默认图首位（id=1000，保证 ORDER BY id ASC
-- 与 FlowDefaultGroupSeedTest 的规范化顺序一致）：
--   authentication → identity-verification → verification（secondary-verification 组）
--   → consent
-- 并在 101 上收敛 content_hash。引擎行为：宿主已在交互之外完成认证时，
-- AuthenticationTask 依据宿主写入的 host_authentication_method 继承该认证的可信因子证据，
-- 不再重复要求登录；无该声明时仍按原语义发起认证挑战。
--
-- 只改平台默认定义 101 的 version = 1 行，不触碰租户自定义 Flow、租户选择或客户端绑定；
-- 与 FlowDefaultGroupSeedTest 的规范化摘要保持一致。脚本以单事务执行；任一预检或后验
-- 非空时 ROLLBACK，不得 COMMIT。
--
-- 反向回滚：删除 authentication 执行行与它的 3 条边，并把 101 的 content_hash 改回
--   8eca5ea2cdb22adb08b04b6453ad38e42d9ac72451ebcc1235ade2acc33f507d。
--
-- 执行后必须在目标 Redis 容器或受控维护作业中失效解析缓存：
--   使用 SCAN 清理 spark-iam:flow:*（version/pointer/neg），复核剩余为 0。
--   连接与认证配置通过容器 Secret/环境变量注入；不要使用 KEYS 或删除认证会话键。
-- 原因：FlowResolutionCache 的版本缓存键为 source:flowKey:version（不含摘要，TTL 30 分钟），
-- 指针缓存 TTL 30 秒；同 version 下改写定义后若不清理，运行中的实例会继续读到旧定义，表现为
-- flow_definition_hash_mismatch 或语义漂移。
-- ============================================================

-- 0. 预检：101 必须已由 0025 收敛为组级条件版本；authentication 行不得已存在。
SELECT 'PRECHECK_FAILED' AS anomaly,
       'browser definition 101 does not carry the 0025 group seed hash' AS target_object
FROM DUAL
WHERE NOT EXISTS (
  SELECT 1 FROM sys_platform_flow_definition
  WHERE id = 101 AND version = 1
    AND content_hash = '8eca5ea2cdb22adb08b04b6453ad38e42d9ac72451ebcc1235ade2acc33f507d'
);

SELECT 'PRECHECK_FAILED' AS anomaly,
       'browser default flow already declares an authentication execution' AS target_object
FROM DUAL
WHERE EXISTS (
  SELECT 1 FROM sys_platform_flow_execution
  WHERE flow_definition_id = 101 AND task_id = 'authentication'
);

START TRANSACTION;

-- 1. 认证节点置首：id=1000 使 ORDER BY id ASC 的顺序为
--    authentication → identity-verification → verification → consent。
INSERT IGNORE INTO sys_platform_flow_execution
  (id, flow_definition_id, task_id, flow_node_key, requirement, condition_evaluator_id,
   config, created_at)
VALUES
  (1000, 101, 'authentication', 'authentication', 'REQUIRED', NULL, NULL, NOW());

-- 2. 边：成功进入身份校验；失败终止；跳过继续（与既有节点同构，见 10011/10012/10013）。
INSERT IGNORE INTO sys_platform_flow_edge
  (id, flow_definition_id, source_flow_node_key, target_flow_node_key, route_directive,
   system_managed, outcome, action, label, sort_no, created_at)
VALUES
  (10001, 101, 'authentication', 'identity-verification', 'NEXT', 1, 'SUCCESS',
   'CONTINUE', '默认成功路径', 10, NOW()),
  (10002, 101, 'authentication', NULL, 'TERMINATE', 1, 'ERROR',
   'TERMINATE', '任务错误结束', 20, NOW()),
  (10003, 101, 'authentication', 'identity-verification', 'NEXT', 1, 'SKIPPED',
   'CONTINUE', '任务跳过继续', 30, NOW());

-- 3. 定义摘要：与含 authentication 节点/边的规范化摘要一致（FlowDefaultGroupSeedTest）。
UPDATE sys_platform_flow_definition
SET content_hash = 'f1f3bf9ccf67180667ecb1c466a9d336eee501557a74a7a59883c31e16064aec'
WHERE id = 101 AND version = 1;

-- 4. 后验：目标状态必须成立。
SELECT 'POSTCHECK_FAILED' AS anomaly,
       'authentication execution 1000 is missing or misplaced' AS target_object
FROM DUAL
WHERE NOT EXISTS (
  SELECT 1 FROM sys_platform_flow_execution
  WHERE id = 1000 AND flow_definition_id = 101
    AND task_id = 'authentication' AND flow_node_key = 'authentication'
    AND requirement = 'REQUIRED' AND condition_evaluator_id IS NULL
);

SELECT 'POSTCHECK_FAILED' AS anomaly, 'authentication edges incomplete' AS target_object
FROM DUAL
WHERE (SELECT COUNT(*) FROM sys_platform_flow_edge
       WHERE flow_definition_id = 101 AND source_flow_node_key = 'authentication') < 3;

SELECT 'POSTCHECK_FAILED' AS anomaly, 'browser definition content hash not aligned' AS target_object
FROM sys_platform_flow_definition
WHERE id = 101 AND version = 1
  AND content_hash <> 'f1f3bf9ccf67180667ecb1c466a9d336eee501557a74a7a59883c31e16064aec';

COMMIT;

-- 5. 可审计验证：保留给发布单归档，不作为继续执行的条件。
SELECT e.id, e.task_id, e.requirement, e.condition_evaluator_id
FROM sys_platform_flow_execution e
WHERE e.flow_definition_id = 101 ORDER BY e.id;

SELECT g.group_key, g.group_type, g.requirement, g.condition_evaluator_id, g.member_flow_node_keys
FROM sys_platform_flow_group g WHERE g.flow_definition_id = 101 ORDER BY g.sort_no;
