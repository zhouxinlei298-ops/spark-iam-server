package org.apollo.oauth.administration.shared.application.port;

/**
 * <p>
 * 当前请求租户读取端口
 * </p>
 * <p>
 * 请求上下文（ThreadLocal、Servlet 绑定）属于宿主 infrastructure 细节，应用层与接口层只能通过本端口读取
 * 当前租户。语义与 {@code iam} 的 {@code CurrentTenantProvider} 一致：无租户上下文时返回原值（可能为空或
 * null），是否需要租户由调用方决定；要求租户必须存在时使用
 * {@link AuthenticatedUserContext#requiredTenantId()} 的 fail-closed 语义。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-23 00:00:00
 */
public interface CurrentTenantProvider {

    /**
     * 读取当前请求租户标识。
     *
     * @return 当前租户标识；无租户上下文时为空或 null
     */
    String currentTenantId();
}
