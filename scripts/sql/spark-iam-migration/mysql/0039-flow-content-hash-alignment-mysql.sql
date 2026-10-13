-- ============================================================
-- 0039 Flow 平台定义 content_hash 对齐（MySQL 5.7.8+）
--
-- 背景：0036 删除结果边镜像列 action 后，摘要算法不再包含该分量
--   （FlowContentHashCalculator 的口径见其类注释）。库中 content_hash 仍是 0005/0021/0025/0027
--   写入的旧算法值，运行期门禁 flowConfigurationValidator 在 Bean 创建阶段解析默认 Flow，
--   stored != calculated 即以
--     IllegalStateException: Invalid default Flow resolution for type 'browser': flow_definition_hash_mismatch
--   终止启动（开发环境 2026-09-23 实际发生）。
--
-- 本脚本是**默认执行路径**：用纯 SQL 把平台默认 Flow 的 content_hash 收敛到当前算法值，
-- 与 FlowContentHashRecalculationService 的一次性重算等价，不依赖 java 工具与停服工具进程。
--
-- 执行位置：0036 之后、启动新版本之前（0038 之后执行亦可）；执行后仍须按 0036 门禁清理
--   Flow 解析缓存：*spark-iam:flow:*（pointer TTL 30s，version TTL 30min）。
--
-- 适用条件（任一不满足脚本会硬中止且不写入）：
--   1. 仅平台默认定义（flow_key 为下面 tmp_flow_hash_expect 中列出的 5 个），且其
--      flow_type / display_name / description 与图结构指纹与常量表完全一致；
--   2. 目标库不存在任何 status IN ('PUBLISHED','RETIRED') 的租户自定义定义
--      （tenant_flow_definition）；
--   3. 目标库不存在常量表之外的已发布/已退役平台定义。
--
-- 回退到离线工具的场合（`--apollo.flow.content-hash.tool=report|apply`）：
--   * 存在租户自定义 Flow（摘要依赖租户各自的图，静态常量无法枚举）；
--   * 平台默认 Flow 的图结构或元数据被改过（脚本会中止并打印差异项）；
--   * 再次发生算法演进（届时须按新算法重新生成常量，本脚本常量随之作废）。
--
-- 常量的来源与验证：
--   * 算法口径取自 authorization-server 的 FlowContentHashCalculator（本脚本内联同一口径的
--     结构指纹表达式，仅用于一致性守卫，不自行发明摘要算法）；
--   * 目标摘要值由离线工具在开发库实测产出，且开发库以该值启动成功；
--   * 结构指纹在开发库与「0019→0038 一次性回归」演练库上逐项一致（两库同图同值）；
--   * 演练库 dev/test 由漂移态执行本脚本后全部 ALIGNED，重复执行命中 0 行；删边与插入租户
--     自定义定义两类负例均在预检阶段中止且未写入。
--
-- 幂等：重复执行时 UPDATE 命中 0 行；后验始终要求 stored = 目标值。
-- 回退：见文件末尾"回退"段（写回 legacy_hash 列的值）。
-- ============================================================

SET SESSION group_concat_max_len = 1048576;

-- 0. 预检：相关表必须存在。
SELECT 'PRECHECK_FAILED' AS anomaly,
       CONCAT('missing table: ', expected.table_name) AS target_object
FROM (
  SELECT 'sys_platform_flow_definition' AS table_name
  UNION ALL SELECT 'sys_platform_flow_execution'
  UNION ALL SELECT 'sys_platform_flow_edge'
  UNION ALL SELECT 'sys_platform_flow_group'
  UNION ALL SELECT 'tenant_flow_definition'
) expected
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.tables
  WHERE table_schema = DATABASE() AND table_name = expected.table_name
);

-- 1. 期望常量表（算法输入口径 = flowType / displayName / description + 执行行 + 结果边 + 组）
DROP TEMPORARY TABLE IF EXISTS tmp_flow_hash_expect;
CREATE TEMPORARY TABLE tmp_flow_hash_expect (
  flow_key     VARCHAR(64)  NOT NULL,
  version      INT          NOT NULL,
  flow_type    VARCHAR(32)  NOT NULL,
  display_name VARCHAR(128) NOT NULL,
  description  VARCHAR(255) NOT NULL,
  exec_fp      CHAR(64)     NOT NULL,
  edge_fp      CHAR(64)     NOT NULL,
  group_fp     CHAR(64)     NOT NULL COMMENT '- 表示无组',
  legacy_hash  CHAR(64)     NOT NULL COMMENT '历史算法值（含 action）',
  target_hash  CHAR(64)     NOT NULL COMMENT '当前算法值',
  PRIMARY KEY (flow_key, version)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT INTO tmp_flow_hash_expect VALUES
  ('browser-default', 1, 'browser', '浏览器登录', '授权服务器默认浏览器登录流程',
   'e0cdc1f583f40af43d5644d0a0aa6925f44befe9d12917a0db02a120bb44a070',
   '75ed7a5b46827c89d78faa94a150aa295f49f627fa8c6a613fc668ce2ee54818',
   '4136a5fa6a4234d023d3cbf6254f6f933a05eb9e1c8b1afbd9fa6efa3dc50e00',
   'f1f3bf9ccf67180667ecb1c466a9d336eee501557a74a7a59883c31e16064aec',
   '8ca025fcccaf2c9ffd98ca6fbccda78417f22f061d69bdf33253bb6a5c61c4fd'),
  ('direct-grant-default', 1, 'direct-grant', '直接授权', '令牌端点直接授权流程',
   '0f4766e83d4e310bd841f6e339dd298d83b3612a6ec5b847709a7c8020a093c0',
   '02c221b5cbe4157b794cdab3dc9b286766c612d978b71d4a158979d44a5eb5b7',
   '-',
   'c7c2b2569965d450872f5c88e2125d4e67ba17b2cf13dce96ad1827c7c372ca2',
   '28df33ffd0c4dd2fc917a125151d0f71e14a177048417bc1b29f8b14474f9b38'),
  ('social-login-default', 1, 'social-login', '社交登录', '社交账号登录身份物化流程',
   'f0b5756424a999f9655e9d234508b3eac27c64da6390716ac7dee63ea1c5e774',
   '03c74fbcd0838cd1762e46052a1c02a7b6d819671d600bfed6961070b74bc338',
   '-',
   'e2a8adf0edbc1c050be702001af7eec64eddee523f8d691bb9f80f2296fb23f8',
   '7d3a0ebbd0764310e7df7549e469b3b5ca4a8f2d79dd8f56556698e307331125'),
  ('oauth2-client-login-default', 1, 'oauth2-client-login', 'OAuth2 客户端登录', 'OAuth2 客户端登录身份物化流程',
   'ffa3d6ca30da9ebf8d92cbdf897c33fc03375e940fb89670b065573df68d8ee1',
   '6f2a0f9b65b3ab0ad4421b3952e3e93b85f5a5d6bd3e01264735865d2bb60e07',
   '-',
   '9be518244e06a2ace62ae0b4f4a6408abafb1a9d363b030afa8e24a1bf1ee71e',
   'e80edb6fe27ee74dc977791c2a43fae5b267a6e8c8d71aeec1cf3080a37db8f4'),
  ('oidc-client-login-default', 1, 'oidc-client-login', 'OIDC 客户端登录', 'OIDC 客户端登录身份物化流程',
   '4f60e041fc1cdc6ef789df4329e38407c0ca4c51e72ad22b91b738eed4ba2dff',
   '3a537ff2c45ecb726682b9df32bc986913d90a28ca1430f0d6398fe89dd1505a',
   '-',
   '29542a2f06c39182f8ddf1236544938851ac7c46e9a04e97d2f9cb5a39b6db45',
   '33c5d0fec684a01a4a5954fdc54e7b78e3b5f1ea3ea80c2af4f8a0efc52ee538');

-- 2. 收集预检异常（任一非空即中止，绝不写入）
DROP TEMPORARY TABLE IF EXISTS tmp_flow_hash_anomaly;
CREATE TEMPORARY TABLE tmp_flow_hash_anomaly (
  check_name VARCHAR(64)  NOT NULL,
  detail     VARCHAR(512) NOT NULL
) ENGINE=InnoDB;

-- 2.1 存在租户自定义（已发布/已退役）定义：必须改用离线工具
INSERT INTO tmp_flow_hash_anomaly
SELECT 'TENANT_CUSTOM_PRESENT', CONCAT('published/retired tenant definition count=', CAST(COUNT(*) AS CHAR))
FROM tenant_flow_definition
WHERE status IN ('PUBLISHED', 'RETIRED')
HAVING COUNT(*) > 0;

-- 2.2 存在常量表之外的已发布/已退役平台定义
INSERT INTO tmp_flow_hash_anomaly
SELECT 'UNEXPECTED_PLATFORM_DEFINITION',
       CONCAT('flow_key=', d.flow_key, ' version=', d.version, ' status=', d.status)
FROM sys_platform_flow_definition d
LEFT JOIN tmp_flow_hash_expect x ON x.flow_key = d.flow_key AND x.version = d.version
WHERE d.status IN ('PUBLISHED', 'RETIRED') AND x.flow_key IS NULL;

-- 2.3 常量表中的定义在目标库缺失或状态不支持
INSERT INTO tmp_flow_hash_anomaly
SELECT 'MISSING_PLATFORM_DEFINITION', CONCAT('flow_key=', x.flow_key, ' version=', x.version)
FROM tmp_flow_hash_expect x
LEFT JOIN sys_platform_flow_definition d
  ON d.flow_key = x.flow_key AND d.version = x.version AND d.status IN ('PUBLISHED', 'RETIRED')
WHERE d.id IS NULL;

-- 2.4 元数据（flow_type / display_name / description）与常量表不符
INSERT INTO tmp_flow_hash_anomaly
SELECT 'METADATA_DRIFTED', CONCAT('flow_key=', d.flow_key,
       ' flow_type=', IFNULL(d.flow_type,''),
       ' display_name=', IFNULL(d.display_name,''),
       ' description=', IFNULL(d.description,''))
FROM sys_platform_flow_definition d
JOIN tmp_flow_hash_expect x ON x.flow_key = d.flow_key AND x.version = d.version
WHERE d.status IN ('PUBLISHED', 'RETIRED')
  AND (IFNULL(d.flow_type,'') <> x.flow_type
       OR IFNULL(d.display_name,'') <> x.display_name
       OR IFNULL(d.description,'') <> x.description);

-- 2.5 图结构指纹与常量表不符（口径与 FlowContentHashCalculator 一致）
INSERT INTO tmp_flow_hash_anomaly
SELECT 'GRAPH_FINGERPRINT_DRIFTED',
       CONCAT('flow_key=', d.flow_key,
              ' exec_fp=', IFNULL(execs.fp,'NULL'),
              ' edge_fp=', IFNULL(edges.fp,'NULL'),
              ' group_fp=', IFNULL(groups.fp,'NULL'))
FROM sys_platform_flow_definition d
JOIN tmp_flow_hash_expect x ON x.flow_key = d.flow_key AND x.version = d.version
LEFT JOIN (
  SELECT e.flow_definition_id,
         SHA2(GROUP_CONCAT(CONCAT('|task=', IFNULL(e.task_id,''), ',req=', IFNULL(e.requirement,''),
                                  ',cond=', IFNULL(e.condition_evaluator_id,''), ',cfg=', IFNULL(e.config,''))
                           ORDER BY e.id ASC SEPARATOR ''), 256) AS fp
  FROM sys_platform_flow_execution e GROUP BY e.flow_definition_id
) execs ON execs.flow_definition_id = d.id
LEFT JOIN (
  SELECT ed.flow_definition_id,
         SHA2(GROUP_CONCAT(CONCAT('|edge.source=', IFNULL(ed.source_flow_node_key,''),
                                  ',target=', IFNULL(ed.target_flow_node_key,''),
                                  ',directive=', IFNULL(ed.route_directive,''),
                                  ',outcome=', IFNULL(ed.outcome,''),
                                  ',label=', IFNULL(ed.label,''),
                                  ',sort=', IFNULL(ed.sort_no,0))
                           ORDER BY CONCAT(IFNULL(ed.source_flow_node_key,''), '|', IFNULL(ed.outcome,''), '|',
                                           LPAD(IFNULL(ed.sort_no,0), 10, '0'), '|',
                                           IFNULL(ed.target_flow_node_key,''), '|', IFNULL(ed.label,''), '|', ed.id)
                           SEPARATOR ''), 256) AS fp
  FROM sys_platform_flow_edge ed GROUP BY ed.flow_definition_id
) edges ON edges.flow_definition_id = d.id
LEFT JOIN (
  SELECT g.flow_definition_id,
         SHA2(GROUP_CONCAT(CONCAT('|group.key=', IFNULL(g.group_key,''), ',type=', IFNULL(g.group_type,''),
                                  ',req=', IFNULL(g.requirement,''), ',cond=', IFNULL(g.condition_evaluator_id,''),
                                  ',parent=', IFNULL(g.parent_group_key,''), ',members=', IFNULL(g.member_flow_node_keys,''))
                           ORDER BY g.group_key SEPARATOR ''), 256) AS fp
  FROM sys_platform_flow_group g GROUP BY g.flow_definition_id
) groups ON groups.flow_definition_id = d.id
WHERE d.status IN ('PUBLISHED', 'RETIRED')
  AND (IFNULL(execs.fp, '-') <> x.exec_fp
       OR IFNULL(edges.fp, '-') <> x.edge_fp
       OR IFNULL(groups.fp, '-') <> x.group_fp);

-- 2.6 stored 既不是历史算法值也不是当前算法值：人工确认后再执行
INSERT INTO tmp_flow_hash_anomaly
SELECT 'UNEXPECTED_STORED_HASH',
       CONCAT('flow_key=', d.flow_key, ' stored=', IFNULL(d.content_hash,'NULL'))
FROM sys_platform_flow_definition d
JOIN tmp_flow_hash_expect x ON x.flow_key = d.flow_key AND x.version = d.version
WHERE d.status IN ('PUBLISHED', 'RETIRED')
  AND IFNULL(d.content_hash, '') NOT IN (x.legacy_hash, x.target_hash);

-- 2.7 打印异常并在非空时硬中止（引用不存在的表触发 ERROR，mysql 客户端默认中止脚本）
SELECT check_name, detail FROM tmp_flow_hash_anomaly ORDER BY check_name, detail;

SET @flow_hash_anomaly_count := (SELECT COUNT(*) FROM tmp_flow_hash_anomaly);
SET @flow_hash_guard := IF(@flow_hash_anomaly_count = 0,
  'SELECT ''PRECHECK_OK: proceeding to update content_hash'' AS result',
  'SELECT * FROM flow_hash_alignment_precheck_failed_abort_nothing_was_written');
PREPARE flow_hash_guard_stmt FROM @flow_hash_guard;
EXECUTE flow_hash_guard_stmt;
DEALLOCATE PREPARE flow_hash_guard_stmt;

-- 3. 对齐 content_hash（幂等：已等于目标值时命中 0 行）
START TRANSACTION;

UPDATE sys_platform_flow_definition d
JOIN tmp_flow_hash_expect x ON x.flow_key = d.flow_key AND x.version = d.version
SET d.content_hash = x.target_hash
WHERE d.status IN ('PUBLISHED', 'RETIRED')
  AND d.content_hash <> x.target_hash;

COMMIT;

-- 4. 后验：5 个定义必须全部等于目标值；任何一行返回都表示未收敛
SELECT 'POSTCHECK_FAILED' AS anomaly,
       CONCAT('flow_key=', d.flow_key, ' stored=', IFNULL(d.content_hash,'NULL')) AS target_object
FROM sys_platform_flow_definition d
JOIN tmp_flow_hash_expect x ON x.flow_key = d.flow_key AND x.version = d.version
WHERE d.status IN ('PUBLISHED', 'RETIRED')
  AND IFNULL(d.content_hash, '') <> x.target_hash;

-- 5. 可审计输出：保留给发布单归档
SELECT d.id, d.flow_key, d.version, d.status, x.legacy_hash, x.target_hash, d.content_hash,
       IF(d.content_hash = x.target_hash, 'ALIGNED', 'NOT_ALIGNED') AS result
FROM sys_platform_flow_definition d
JOIN tmp_flow_hash_expect x ON x.flow_key = d.flow_key AND x.version = d.version
ORDER BY d.id;

DROP TEMPORARY TABLE IF EXISTS tmp_flow_hash_expect;
DROP TEMPORARY TABLE IF EXISTS tmp_flow_hash_anomaly;

-- ============================================================
-- 回退（仅在需要把环境还原到"重算前"状态时执行；还原后应用会因摘要不匹配无法启动）
--
-- UPDATE sys_platform_flow_definition SET content_hash =
--   CASE flow_key
--     WHEN 'browser-default'              THEN 'f1f3bf9ccf67180667ecb1c466a9d336eee501557a74a7a59883c31e16064aec'
--     WHEN 'direct-grant-default'         THEN 'c7c2b2569965d450872f5c88e2125d4e67ba17b2cf13dce96ad1827c7c372ca2'
--     WHEN 'social-login-default'         THEN 'e2a8adf0edbc1c050be702001af7eec64eddee523f8d691bb9f80f2296fb23f8'
--     WHEN 'oauth2-client-login-default'  THEN '9be518244e06a2ace62ae0b4f4a6408abafb1a9d363b030afa8e24a1bf1ee71e'
--     WHEN 'oidc-client-login-default'    THEN '29542a2f06c39182f8ddf1236544938851ac7c46e9a04e97d2f9cb5a39b6db45'
--   END
-- WHERE version = 1
--   AND flow_key IN ('browser-default','direct-grant-default','social-login-default',
--                    'oauth2-client-login-default','oidc-client-login-default');
-- ============================================================
