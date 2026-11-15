package com.github.sparkzxl.oauth.administration.authentication.application.port;

/**
 * <p>
 * 应用归属租户查询端口。
 * </p>
 *
 * <p>OAuth 应用领域拥有应用归属数据；认证领域只读取完成跨域校验所需的租户 ID，不接触应用持久化模型。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-18
 * @see com.github.sparkzxl.oauth.administration.oauth.infrastructure.adapter.ApplicationTenantQueryAdapter
 */
public interface ApplicationTenantQueryPort {

    /**
     * 查询应用归属租户。
     *
     * @param appId 应用 ID
     * @return 归属租户 ID；应用不存在时返回 {@code null}
     */
    String findTenantId(String appId);
}
