package com.github.sparkzxl.oauth.sharedkernel.security;

/**
 * <p>
 * 个人自服务路由始终使用认证主体租户，不能委托工作租户。
 * </p>
 *
 * <p>2026-11-05（U3/A-24）自服务迁往 {@code /me}；U5/A-25 已删除
 * {@code /admin/personal} 过渡别名，本策略只认 {@code /me}。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-06 14:14:08
 */
public final class SelfServiceTenantPolicy {

    /**
     * 自服务目标前缀（A-24 迁移后唯一基路径）。
     */
    private static final String SELF_SERVICE_BASE = "/me";

    private SelfServiceTenantPolicy() {
    }

    /**
     * uses身份租户。
     *
     * @param path path参数
     * @return 是否成功
     */
    public static boolean usesIdentityTenant(String path) {
        return within(path, SELF_SERVICE_BASE);
    }

    private static boolean within(String path, String base) {
        return path != null && (path.equals(base) || path.startsWith(base + "/"));
    }
}
