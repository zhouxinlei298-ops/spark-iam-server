package org.apollo.oauth.sharedkernel.security;

/**
 * <p>
 * 个人自服务路由始终使用认证主体租户，不能委托工作租户。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-06 14:14:08
 */
public final class SelfServiceTenantPolicy {

    private SelfServiceTenantPolicy() {
    }

    /**
     * uses身份租户。
     *
     * @param path path参数
     * @return 是否成功
     */
    public static boolean usesIdentityTenant(String path) {
        return within(path, "/admin/personal");
    }

    private static boolean within(String path, String base) {
        return path != null && (path.equals(base) || path.startsWith(base + "/"));
    }
}
