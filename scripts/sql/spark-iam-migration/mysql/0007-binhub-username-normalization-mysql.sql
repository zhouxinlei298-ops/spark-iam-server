-- BinHub 历史 username 归一化（MySQL 5.7.8+）
--
-- 目标：
-- 1. 以 sys_third_login_user_binding 的 callbackId + userId 结构化绑定关系为权威关系；
--    该表由 Section 0014 in 0006-iam-binhub-baseline 从 user_data 回填并通过后验。
-- 2. 将每个可唯一定位的本地用户 username 更新为一个 callbackId + uuid。
-- 3. 同一本地用户可以有多个 callback 入口；所有结构化 binding 均保留，
--    username 使用字典序最小的候选 callbackId + uuid 作为 canonical 值。
-- 4. user_ids 只是汇总字段，可能包含多个用户，禁止直接用它做一对一回填；
--    本脚本按结构化 binding 去重并回写该汇总字段。
--
-- 执行窗口：
-- 1. 已发布 apollo-auth-server 的 callbackId + uuid 匹配实现。
-- 2. 已完成 03 社交登录迁移和 11 数据保护迁移；sys_users.version 已存在。
-- 3. 在 0008-social-login-legacy-mysql.sql 之前执行。
-- 4. 在 Section 0014 in 0006-iam-binhub-baseline 之后执行，且其全部后验返回 0 行。
-- 5. 停止 BinHub 登录流量并完成外部数据库备份后执行。
--
-- 预检要求：以下每个 SELECT 必须返回 0 行；任一非空都停止执行，先人工处理数据。

-- 1. 活跃三方记录的 uuid 为空。
SELECT id, 'EMPTY_UUID' AS anomaly
FROM sys_third_login_user
WHERE platform IN ('binComSz', 'binGovHs', 'binGovSz')
  AND COALESCE(is_delete, 0) = 0
  AND (uuid IS NULL OR TRIM(uuid) = '');

-- 2. 活跃三方记录的 platform + uuid 重复。
SELECT platform, TRIM(uuid) AS uuid, COUNT(*) AS duplicate_count
FROM sys_third_login_user
WHERE platform IN ('binComSz', 'binGovHs', 'binGovSz')
  AND COALESCE(is_delete, 0) = 0
  AND uuid IS NOT NULL
  AND TRIM(uuid) <> ''
GROUP BY platform, TRIM(uuid)
HAVING COUNT(*) > 1;

-- 3. user_data 为空或不是合法 JSON。
SELECT id, 'INVALID_USER_DATA_JSON' AS anomaly
FROM sys_third_login_user
WHERE platform IN ('binComSz', 'binGovHs', 'binGovSz')
  AND COALESCE(is_delete, 0) = 0
  AND (
        user_data IS NULL
        OR TRIM(user_data) = ''
        OR JSON_VALID(user_data) = 0
      );

-- 4. user_data 不是非空 JSON 数组；空数组无法推导 callback/user 权威关系。
SELECT id, 'INVALID_USER_DATA_STRUCTURE' AS anomaly
FROM sys_third_login_user
WHERE platform IN ('binComSz', 'binGovHs', 'binGovSz')
  AND COALESCE(is_delete, 0) = 0
  AND user_data IS NOT NULL
  AND TRIM(user_data) <> ''
  AND JSON_VALID(user_data) = 1
  AND (
        JSON_TYPE(user_data) <> 'ARRAY'
        OR JSON_LENGTH(user_data) = 0
      );

DROP TEMPORARY TABLE IF EXISTS tmp_binhub_username_binding;
CREATE TEMPORARY TABLE tmp_binhub_username_binding (
    third_login_user_id BIGINT NOT NULL,
    platform VARCHAR(64) NOT NULL,
    uuid VARCHAR(255) NOT NULL,
    callback_id VARCHAR(255) NOT NULL,
    user_id BIGINT NOT NULL,
    old_username TEXT NULL,
    new_username TEXT NOT NULL,
    PRIMARY KEY (third_login_user_id, callback_id, user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT INTO tmp_binhub_username_binding
    (third_login_user_id, platform, uuid, callback_id, user_id, old_username, new_username)
SELECT DISTINCT
       t.id,
       t.platform,
       TRIM(t.uuid),
       b.callback_id,
       b.user_id,
       u.username,
       CONCAT(b.callback_id, ':', TRIM(t.uuid))
FROM sys_third_login_user t
JOIN sys_third_login_user_binding b
  ON b.third_login_user_id = t.id
JOIN sys_users u
  ON u.id = b.user_id
WHERE t.platform IN ('binComSz', 'binGovHs', 'binGovSz')
  AND COALESCE(t.is_delete, 0) = 0
  AND COALESCE(u.is_delete, 0) = 0
  AND t.uuid IS NOT NULL
  AND TRIM(t.uuid) <> '';

-- 5. 活跃三方记录缺少结构化 callback 绑定。
SELECT t.id, NULL AS callback_id, NULL AS user_id,
       'THIRD_LOGIN_BINDING_MISSING' AS anomaly
FROM sys_third_login_user t
LEFT JOIN sys_third_login_user_binding b
  ON b.third_login_user_id = t.id
WHERE t.platform IN ('binComSz', 'binGovHs', 'binGovSz')
  AND COALESCE(t.is_delete, 0) = 0
  AND b.id IS NULL;

-- 6. callback 绑定指向不存在或已删除的本地用户。
SELECT b.third_login_user_id, b.callback_id, b.user_id,
       'BOUND_USER_NOT_FOUND' AS anomaly
FROM sys_third_login_user_binding b
JOIN sys_third_login_user t
  ON t.id = b.third_login_user_id
 AND COALESCE(t.is_delete, 0) = 0
LEFT JOIN sys_users u
  ON u.id = b.user_id
 AND COALESCE(u.is_delete, 0) = 0
WHERE u.id IS NULL;

-- 7. 同一个三方记录的同一 callback 绑定多个本地用户；必须先人工拆分或合并。
SELECT third_login_user_id, platform, uuid, callback_id,
       COUNT(DISTINCT user_id) AS user_count
FROM tmp_binhub_username_binding
GROUP BY third_login_user_id, platform, uuid, callback_id
HAVING COUNT(DISTINCT user_id) > 1;

-- 8. callbackId 被多个三方身份记录复用；username 规则省略 platform，callback 必须全局稳定。
SELECT callback_id,
       COUNT(DISTINCT third_login_user_id) AS third_login_user_count
FROM tmp_binhub_username_binding
GROUP BY callback_id
HAVING COUNT(DISTINCT third_login_user_id) > 1;

-- 9. 候选 canonical username 超过 128 字符；先修正 callbackId 或 uuid 数据，不得截断。
SELECT user_id, callback_id, new_username,
       CHAR_LENGTH(new_username) AS username_length
FROM tmp_binhub_username_binding
WHERE CHAR_LENGTH(new_username) > 128;

-- 10. 既有用户 username 超过 128 字符；否则收窄列宽会先失败。
SELECT id, username, CHAR_LENGTH(username) AS username_length
FROM sys_users
WHERE CHAR_LENGTH(username) > 128;

-- 11. 既有 MFA username 超过 128 字符；否则收窄列宽会先失败。
SELECT id, tenant_id, username, CHAR_LENGTH(username) AS username_length
FROM sys_user_mfa
WHERE CHAR_LENGTH(username) > 128;

-- BinHub canonical username 的持久化上限为 128 字符。
-- sys_user_mfa 同步使用 username，也必须保持相同列宽；不得截断 canonical username。
ALTER TABLE sys_users
  MODIFY COLUMN username VARCHAR(128) NOT NULL COMMENT '账号';
ALTER TABLE sys_user_mfa
  MODIFY COLUMN username VARCHAR(128) NOT NULL COMMENT '账号';

DROP TEMPORARY TABLE IF EXISTS tmp_binhub_username_target;
CREATE TEMPORARY TABLE tmp_binhub_username_target (
    user_id BIGINT NOT NULL PRIMARY KEY,
    old_username TEXT NULL,
    new_username TEXT NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 一个本地用户只有一个 username；多个 callback 入口共享 canonical username。
INSERT INTO tmp_binhub_username_target (user_id, old_username, new_username)
SELECT user_id,
       MIN(old_username) AS old_username,
       MIN(new_username) AS new_username
FROM tmp_binhub_username_binding
GROUP BY user_id;

-- 12. canonical 新 username 在目标用户之间重复。
SELECT new_username,
       COUNT(DISTINCT user_id) AS user_count
FROM tmp_binhub_username_target
GROUP BY new_username
HAVING COUNT(DISTINCT user_id) > 1;

-- 13. canonical 新 username 已被非本次目标用户占用；username 查找是全局语义。
SELECT t.user_id, t.old_username, t.new_username, other.id AS occupied_by
FROM tmp_binhub_username_target t
JOIN sys_users other
  ON other.username = t.new_username
 AND other.id <> t.user_id
 AND COALESCE(other.is_delete, 0) = 0;

-- 14. canonical 新 username 超过 sys_users.username 当前列长度。
SELECT t.user_id, t.new_username,
       c.character_maximum_length AS max_username_length
FROM tmp_binhub_username_target t
CROSS JOIN (
    SELECT character_maximum_length
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'sys_users'
      AND column_name = 'username'
) c
WHERE CHAR_LENGTH(t.new_username) > c.character_maximum_length;

-- 15. 旧 username 被其他用户占用；避免 MFA 按 username 迁移时挂到错误用户。
SELECT t.user_id, t.old_username, other.id AS occupied_by
FROM tmp_binhub_username_target t
JOIN sys_users other
  ON other.username = t.old_username
 AND other.id <> t.user_id
 AND COALESCE(other.is_delete, 0) = 0
WHERE t.old_username IS NOT NULL
  AND t.old_username <> '';

DROP TEMPORARY TABLE IF EXISTS tmp_binhub_user_ids;
-- user_data 兼容展开最多 1000 个元素，避免汇总列表被默认 GROUP_CONCAT 长度截断。
SET SESSION group_concat_max_len = 4194304;
CREATE TEMPORARY TABLE tmp_binhub_user_ids (
    third_login_user_id BIGINT NOT NULL PRIMARY KEY,
    normalized_user_ids TEXT NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT INTO tmp_binhub_user_ids
    (third_login_user_id, normalized_user_ids)
SELECT b.third_login_user_id,
       GROUP_CONCAT(DISTINCT b.user_id ORDER BY b.user_id SEPARATOR ',')
FROM sys_third_login_user_binding b
JOIN sys_third_login_user t
  ON t.id = b.third_login_user_id
WHERE t.platform IN ('binComSz', 'binGovHs', 'binGovSz')
  AND COALESCE(t.is_delete, 0) = 0
GROUP BY b.third_login_user_id;

-- 16. 去重后的 user_ids 超过当前列长度。
SELECT n.third_login_user_id, n.normalized_user_ids,
       c.character_maximum_length AS max_user_ids_length
FROM tmp_binhub_user_ids n
CROSS JOIN (
    SELECT character_maximum_length
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'sys_third_login_user'
      AND column_name = 'user_ids'
) c
WHERE CHAR_LENGTH(n.normalized_user_ids) > c.character_maximum_length;

START TRANSACTION;

UPDATE sys_users u
JOIN tmp_binhub_username_target t
  ON t.user_id = u.id
SET u.username = t.new_username,
    u.version = COALESCE(u.version, 0) + 1,
    u.updated_by = 0,
    u.updated_at = CURRENT_TIMESTAMP
WHERE u.username <> t.new_username;

-- sys_user_mfa 使用 tenant + username 关联；仅迁移目标用户自己的 MFA，
-- 避免同名软删除历史用户的凭据被误迁移。
UPDATE sys_user_mfa m
JOIN tmp_binhub_username_target t
  ON m.username = t.old_username
JOIN sys_users u
  ON u.id = t.user_id
SET m.username = t.new_username,
    m.updated_at = CURRENT_TIMESTAMP
WHERE t.old_username IS NOT NULL
  AND t.old_username <> ''
  AND m.tenant_id = u.tenant_id;

-- user_ids 是遗留汇总字段；以结构化 binding 为准去重，不承载匹配语义。
UPDATE sys_third_login_user t
JOIN tmp_binhub_user_ids n
  ON n.third_login_user_id = t.id
SET t.user_ids = n.normalized_user_ids,
    t.updated_at = CURRENT_TIMESTAMP,
    t.updated_by = 0
WHERE NOT (t.user_ids <=> n.normalized_user_ids);

-- 后验：任一查询返回非空都执行 ROLLBACK，不要 COMMIT。
SELECT t.user_id, t.new_username, u.username AS actual_username
FROM tmp_binhub_username_target t
JOIN sys_users u ON u.id = t.user_id
WHERE u.username <> t.new_username;

SELECT t.user_id, t.old_username, t.new_username
FROM tmp_binhub_username_target t
JOIN sys_users u ON u.id = t.user_id
JOIN sys_user_mfa m
  ON m.tenant_id = u.tenant_id
 AND m.username = t.old_username
WHERE t.old_username IS NOT NULL
  AND t.old_username <> ''
  AND t.old_username <> t.new_username;

SELECT t.id, t.user_ids, n.normalized_user_ids
FROM sys_third_login_user t
JOIN tmp_binhub_user_ids n
  ON n.third_login_user_id = t.id
WHERE NOT (t.user_ids <=> n.normalized_user_ids);

COMMIT;

DROP TEMPORARY TABLE IF EXISTS tmp_binhub_user_ids;
DROP TEMPORARY TABLE IF EXISTS tmp_binhub_username_target;
DROP TEMPORARY TABLE IF EXISTS tmp_binhub_username_binding;
