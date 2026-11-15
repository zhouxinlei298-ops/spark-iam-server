package com.github.sparkzxl.oauth.sharedkernel.oauth;

/**
 * 用于统一管理和生成缓存的key， 避免多个项目使用的key重复
 *
 * @author zhouxinlei
 * @since 2024-04-18 11:26:23
 */
public interface CacheKeyDefinition {

    /**
     * 授权中台统一缓存前缀，唯一来源为 {@link OauthConstant#AUTHORIZATION_CACHE_PREFIX}。
     */
    String AUTHORIZATION_CACHE_PREFIX = OauthConstant.AUTHORIZATION_CACHE_PREFIX;

    /**
     * 用户 前缀
     * 完整key: spark_authorization:user:{tenantId}:{USER_ID} -> obj
     */
    String USER = AUTHORIZATION_CACHE_PREFIX + "user";

    /**
     * 用户code 前缀
     * 完整key: spark_authorization:user_code:{tenantId}:{USER_CODE} -> obj
     */
    String USER_CODE = AUTHORIZATION_CACHE_PREFIX + "user_code";

    /**
     * 应用 appId 前缀。
     *
     * <p>v2 用于隔离实体包名调整前已写入 Redis 的 Java 类型化缓存；旧 key 不再反序列化，
     * 下一次读取会从数据库回填当前类型。完整key:
     * spark_authorization:application_app_id:v2:{APP_ID} -> obj。</p>
     */
    String APPLICATION_APP_ID = AUTHORIZATION_CACHE_PREFIX + "application_app_id:v2";

    /**
     * 应用访问授权 appId 前缀
     * 完整key: spark_authorization:application_scope_app_id:{TENANT_ID}:{APP_ID} -> obj
     */
    String APPLICATION_SCOPE_APP_ID = AUTHORIZATION_CACHE_PREFIX + "application_scope_app_id";

    /**
     * 应用多因素认证 appId + scene 前缀
     * 完整key: spark_authorization:application_mfa_app_scene:{APP_ID}:{SCENE} -> obj
     */
    String APPLICATION_MFA_APP_SCENE = AUTHORIZATION_CACHE_PREFIX + "application_mfa_app_scene";

    /**
     * 租户资料前缀
     * 完整key: spark_authorization:tenant_info:{TENANT_ID}:detail -> obj
     */
    String TENANT_INFO_DETAIL = AUTHORIZATION_CACHE_PREFIX + "tenant_info";

    /**
     * 租户当前启用登录策略前缀
     * 完整key: spark_authorization:tenant_login_policy:{TENANT_ID}:active -> obj
     */
    String TENANT_LOGIN_POLICY_ACTIVE = AUTHORIZATION_CACHE_PREFIX + "tenant_login_policy";

    /**
     * 全局 Scope 标志目录前缀（consent_required / display_on_consent / discovery_enabled）
     * 完整key: spark_authorization:oauth_scope_flag:{FLAG} -> obj
     */
    String OAUTH_SCOPE_FLAG = AUTHORIZATION_CACHE_PREFIX + "oauth_scope_flag";

    /**
     * Flow 图行（execution / edge / group）前缀
     * 完整key: spark_authorization:flow_graph_rows:{SOURCE}:{DEFINITION_ID}:{LOCK_VERSION} -> obj
     */
    String FLOW_GRAPH_ROWS = AUTHORIZATION_CACHE_PREFIX + "flow_graph_rows";

    /**
     * 协议客户端快照行缓存前缀。
     *
     * <p>key 为 {@code 前缀:appId}，只缓存 {@code sys_application_client} 与
     * {@code sys_application_client_policy} 两行普通实体；客户端密钥行不缓存，
     * 保证密钥轮换与过期永远即时生效。</p>
     */
    String APPLICATION_CLIENT_PROTOCOL = AUTHORIZATION_CACHE_PREFIX + "application_client_protocol";

    /**
     * 协议客户端策略行缓存前缀。
     */
    String APPLICATION_CLIENT_POLICY_PROTOCOL = AUTHORIZATION_CACHE_PREFIX + "application_client_policy_protocol";

    /**
     * 全局 Scope 目录缓存前缀。
     *
     * <p>同意页渲染、最小 ACR 查询与 scope 校验都读同一份全局目录，目录由管理端维护、变更极少；
     * 按整目录缓存一个 key，Scope 写路径立即失效。</p>
     */
    String OAUTH_SCOPE_DIRECTORY = AUTHORIZATION_CACHE_PREFIX + "oauth_scope_directory";

    /**
     * 租户认证页品牌配置行缓存前缀。
     *
     * <p>key 为 {@code 前缀:tenantId:detail}，与 {@code tenant_info} 同款：带租户段便于租户注销
     * 按 {@code 前缀:租户:*} 清理。</p>
     */
    String TENANT_AUTH_PAGE_PROFILE = AUTHORIZATION_CACHE_PREFIX + "tenant_auth_page_profile";

    /**
     * 角色 前缀
     * 完整key: spark_authorization:role:{tenantId}:{ROLE_ID} -> obj
     */
    String ROLE = AUTHORIZATION_CACHE_PREFIX + "role";

    /**
     * 组织 前缀
     * 完整key: spark_authorization:organization:{tenantId}:{ORGANIZATION_ID} -> obj
     */
    String ORGANIZATION = AUTHORIZATION_CACHE_PREFIX + "organization";

    /**
     * 岗位 前缀
     * 完整key: spark_authorization:station:{tenantId}:{STATION_ID} -> obj
     */
    String STATION = AUTHORIZATION_CACHE_PREFIX + "station";

    /**
     * 菜单 前缀
     * 完整key: spark_authorization:menu:{tenantId}:{MENU_ID} -> obj
     */
    String MENU = AUTHORIZATION_CACHE_PREFIX + "menu";

    /**
     * 字典项 前缀
     * 完整key: spark_authorization:dict:{tenantId}:{DICT_ID} -> obj
     */
    String DICT = AUTHORIZATION_CACHE_PREFIX + "dict";

    /**
     * 字典项类型 前缀
     * 完整key: spark_authorization:dict_data_type:{tenantId}:{DATA_TYPE} -> obj
     */
    String DICT_DATA_TYPE = AUTHORIZATION_CACHE_PREFIX + "dict_data_type";

    /**
     * 地区 前缀
     * 完整key: spark_authorization:area:{tenantId}:{AREA_ID} -> obj
     */
    String AREA = AUTHORIZATION_CACHE_PREFIX + "area";

    /**
     * 地区code 前缀
     * 完整key: spark_authorization:area_code:{tenantId}:{AREA_CODE} -> obj
     */
    String AREA_CODE = AUTHORIZATION_CACHE_PREFIX + "area_code";

    /**
     * 企业 前缀
     * 完整key: spark_authorization:enterprise:{tenantId}:{ENTERPRISE_ID} -> obj
     */
    String ENTERPRISE = AUTHORIZATION_CACHE_PREFIX + "enterprise";

    /**
     * 企业列表缓存
     * 完整key: spark_authorization:enterprise_list:{TENANT_ID} -> hash
     */
    String ENTERPRISE_LIST_CACHE_ALL = AUTHORIZATION_CACHE_PREFIX + "enterprise_list";

    /**
     * RBAC 数据缓存
     * 完整key: spark_authorization:user:rbac-data:{USER_ID}:{USER_TYPE} -> obj
     */
    String RBAC_DATA = AUTHORIZATION_CACHE_PREFIX + "user:rbac-data";

    /**
     * 分片上传进度缓存
     * 完整key: spark_authorization:file_chunk_upload_md5:{MD5} -> obj
     */
    String FILE_CHUNK_UPLOAD_MD5 = AUTHORIZATION_CACHE_PREFIX + "file_chunk_upload_md5";

    /**
     * 附件记录缓存
     * 完整key: spark_authorization:oss_upload_record:v2:{UPLOAD_RECORD_ID} -> obj
     */
    String OSS_UPLOAD_RECORD = AUTHORIZATION_CACHE_PREFIX + "oss_upload_record:v2";

    /**
     * 企业缓存任务幂等标记。
     */
    String ENTERPRISE_CACHE_FLAG = AUTHORIZATION_CACHE_PREFIX + "enterprise_cache_flag";

    /**
     * 租户PasskeyRP配置 前缀
     * 完整key: spark_authorization:tenant_passkey_rp_config:{TENANT_ID}:{CLIENT_ID} -> obj
     */
    String TENANT_PASSKEY_RP_CONFIG = AUTHORIZATION_CACHE_PREFIX + "tenant_passkey_rp_config";

    /**
     * 租户交互页前端绑定缓存：
     * {@code spark_authorization:tenant_interaction_frontend:{TENANT_ID}:{PAGE} -> obj}
     */
    String TENANT_INTERACTION_FRONTEND = AUTHORIZATION_CACHE_PREFIX + "tenant_interaction_frontend";

}
