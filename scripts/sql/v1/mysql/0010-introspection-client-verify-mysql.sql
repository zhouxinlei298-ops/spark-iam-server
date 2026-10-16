-- 受信内省专用客户端的登记校验（只读；不写入任何数据）
--
-- 用途：内省专用客户端通过管理面登记（应用类型 server + client_credentials + client_secret_post）后，
-- 运维用本脚本核对登记结果是否满足受信内省的前提。密钥由管理面签发并只返回一次，
-- 因此本脚本**不插入任何行、不接触 secret_hash**，只回显 secret_hint 供比对。
--
-- 参数：把 @app_id 替换为登记时使用的固定语义名（例如 apollo-iam-server-introspect）。

SET @app_id = 'apollo-iam-server-introspect';

-- 1. 应用行：类型必须为 server，状态可用，且未逻辑删除
SELECT app_id,
       app_name,
       app_type,
       status,
       is_delete,
       tenant_id
  FROM sys_application
 WHERE app_id = @app_id;

-- 2. 协议客户端：protocol 为 oidc/oauth；grant_types 只需包含 client_credentials；
--    授权码相关字段应为空（无 redirect_uri / response_types / PKCE 需求）
SELECT app_id,
       protocol,
       grant_types,
       redirect_uri,
       response_types,
       enable_pkce,
       available,
       is_delete,
       tenant_id
  FROM sys_application_client
 WHERE app_id = @app_id;

-- 3. 客户端策略：认证方式必须为 client_secret_post；subject_type 留空（pairwise 需要 sector_identifier_uri）
SELECT app_id,
       token_endpoint_auth_method,
       subject_type,
       sector_identifier_uri,
       tenant_id
  FROM sys_application_client_policy
 WHERE app_id = @app_id;

-- 4. 客户端密钥：必须存在可用且未过期的密钥；这里只回显 hint，不回显 hash 或明文
SELECT app_id,
       secret_hint,
       status,
       issued_at,
       expires_at
  FROM sys_application_client_secret
 WHERE app_id = @app_id
 ORDER BY issued_at DESC;

-- 5. 租户一致性：内省专用客户端的租户必须与待自省令牌所属客户端同租户，
--    否则范围策略按「跨租户」拒绝（除非显式配置 client-allow-list 收紧/放行集合）。
SELECT i.app_id         AS introspection_client,
       i.tenant_id      AS introspection_tenant,
       t.app_id         AS token_client,
       t.tenant_id      AS token_tenant,
       (i.tenant_id IS NOT NULL AND i.tenant_id = t.tenant_id) AS same_tenant
  FROM sys_application i
  JOIN sys_application t ON t.app_id <> i.app_id
 WHERE i.app_id = @app_id
 ORDER BY same_tenant DESC, t.app_id;

-- 6. 准入绑定核查：内省专用客户端不得进入任何第三方应用的准入绑定，
--    否则它签发的 token 可能被当成业务调用方通过准入。
--    期望结果为 0 行。
SELECT b.*
  FROM sys_application_resource_binding b
 WHERE b.app_id = @app_id;
