package org.apollo.oauth.iam.authentication.application.port;

/**
 * <p>
 * 当前管理请求的租户上下文。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-16
 */
public interface CurrentTenantProvider {

    /**
     * 读取当前请求绑定的租户 ID。
     *
     * @return 租户 ID
     */
    String currentTenantId();
}
