-- 存量 Password Grant（extension_password）客户端盘点（只读；不写入任何数据）
--
-- 来源：0008-F-1 / 0009 任务书 T1.3（2026-12-13）。新建 SERVER 应用默认授予自本次起不再写入
-- extension_password（见 ApplicationProvisioningPolicy.SERVER_GRANT_TYPES）；本脚本用于产出
-- 「存量 Password Grant 白名单」裁决清单（018 计划同节登记）：清单交用户裁决保留/清理，
-- **禁止直接修改存量数据**。
--
-- 前置：只读查询，可在业务时段执行；结果含 secret_hint，不回显 secret_hash 或明文。
-- 方言：PostgreSQL / KingbaseES（金仓执行需 URL 带 currentSchema=public,sys_catalog）。
-- MySQL 版见 ../mysql/0014-password-grant-inventory.sql。
-- 白名单口径（AGENTS.md）：隔离、可审计、可关闭——客户端白名单 + 最小 Scope + 限流 + 退出计划。

-- ===== SECTION 1 核心清单：grant_types 含 extension_password 的客户端 =====
-- 每行即一个候选白名单条目：确认用途后按 018 计划登记「保留（补最小 Scope/限流）」或「清理（退出计划）」。
SELECT c.tenant_id,
       c.app_id,
       a.app_name,
       a.app_type,
       a.status                                                        AS app_status,
       c.protocol,
       c.grant_types,
       c.available,
       c.is_delete                                                     AS client_deleted,
       cp.token_endpoint_auth_method,
       (SELECT string_agg(s.scope_code, ' ' ORDER BY s.scope_code)
          FROM sys_application_client_scope s
         WHERE s.app_id = c.app_id)                                    AS registered_scopes,
       (SELECT MAX(cs.expires_at)
          FROM sys_application_client_secret cs
         WHERE cs.app_id = c.app_id AND cs.status = 'ACTIVE')          AS latest_active_secret_expires_at
  FROM sys_application_client c
  JOIN sys_application a ON a.app_id = c.app_id
  LEFT JOIN sys_application_client_policy cp ON cp.app_id = c.app_id
 WHERE (' ' || c.grant_types || ' ') LIKE '% extension_password %'
 ORDER BY c.tenant_id, c.app_id;

-- ===== SECTION 2 最小 Scope 核对输入：候选客户端的 scope 明细 =====
-- 白名单要求最小 Scope：对照 SECTION 1 每个候选的实际使用面，收窄到必需集合。
SELECT s.tenant_id, s.app_id, s.scope_code, s.auto_approve
  FROM sys_application_client_scope s
 WHERE EXISTS (SELECT 1 FROM sys_application_client c
                WHERE c.app_id = s.app_id
                  AND (' ' || c.grant_types || ' ') LIKE '% extension_password %')
 ORDER BY s.app_id, s.scope_code;

-- ===== SECTION 3 不变量检查（期望全部 0 行）=====
-- 3a 公共客户端持有 extension_password：Password Grant 只允许机密客户端，出现即异常
SELECT 'ANOMALY_PUBLIC_CLIENT_WITH_PASSWORD_GRANT' AS anomaly, c.app_id, c.tenant_id, a.app_type
  FROM sys_application_client c
  JOIN sys_application a ON a.app_id = c.app_id
 WHERE (' ' || c.grant_types || ' ') LIKE '% extension_password %'
   AND LOWER(a.app_type) <> 'server';

-- 3b 逻辑删除或不可用客户端仍持有 extension_password：候选清理项
SELECT 'ANOMALY_DEAD_CLIENT_WITH_PASSWORD_GRANT' AS anomaly, c.app_id, c.tenant_id,
       c.available, c.is_delete
  FROM sys_application_client c
 WHERE (' ' || c.grant_types || ' ') LIKE '% extension_password %'
   AND (c.is_delete = 1 OR c.available = 0);

-- 3c 无任何可用密钥的 server 客户端持有 extension_password：无认证能力的僵尸授权面
SELECT 'ANOMALY_CLIENT_WITHOUT_ACTIVE_SECRET' AS anomaly, c.app_id, c.tenant_id
  FROM sys_application_client c
 WHERE (' ' || c.grant_types || ' ') LIKE '% extension_password %'
   AND NOT EXISTS (SELECT 1 FROM sys_application_client_secret cs
                    WHERE cs.app_id = c.app_id AND cs.status = 'ACTIVE');
