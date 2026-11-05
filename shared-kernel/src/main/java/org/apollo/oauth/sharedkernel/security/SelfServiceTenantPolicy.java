package org.apollo.oauth.sharedkernel.security;

/**
 * <p>
 * 个人自服务路由始终使用认证主体租户，不能委托工作租户。
 * </p>
 *
 * <p>2026-11-05（U3/A-24）起自服务迁往 {@code /me}；旧 {@code /admin/personal}
 * 前缀作为过渡别名保留（双前缀一个版本），别名删除后本策略只认 {@code /me}。</p>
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

    /**
     * 过渡期旧前缀别名（U5 收窄时删除）。
     */
    private static final String LEGACY_PERSONAL_BASE = "/admin/personal";

    private SelfServiceTenantPolicy() {
    }

    /**
     * uses身份租户。
     *
     * @param path path参数
     * @return 是否成功
     */
    public static boolean usesIdentityTenant(String path) {
        return within(path, SELF_SERVICE_BASE) || within(path, LEGACY_PERSONAL_BASE);
    }

    private static boolean within(String path, String base) {
        return path != null && (path.equals(base) || path.startsWith(base + "/"));
    }
}
