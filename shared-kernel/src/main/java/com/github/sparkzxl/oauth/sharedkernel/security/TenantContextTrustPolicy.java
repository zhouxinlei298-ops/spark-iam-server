package com.github.sparkzxl.oauth.sharedkernel.security;

import java.util.Arrays;
import java.util.List;

/**
 * {@code tenantId} 请求头的可信路由策略（A-03，2026-11-05）。
 *
 * <p>sparkzxl {@code BootContextFilter} 会把 {@code tenantId} 请求头无条件写入
 * {@code RequestLocalContextHolder}，MyBatis-Plus 租户拦截器以该值为隐式 SQL 条件——
 * 未认证请求可借头伪造租户。目标不变量：<b>租户只能来自已认证身份、BFF 会话、协议上下文、
 * 路径租户或签名 BFF 头；不能来自未认证请求头。</b></p>
 *
 * <p>本策略声明「保留头」的极小集合：这些路由由 {@code IamAdminBearerInterceptor}
 * （order -100）在校验 Bearer 后覆写租户上下文（身份租户或验签工作租户），
 * 头只作为其验签输入，不直接落 SQL。其余路由一律清空 fail-closed。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-05
 */
public final class TenantContextTrustPolicy {

    /**
     * 保留头的路由前缀：admin 边界（含挂入同一拦截器的三个历史裸前缀）。
     * {@code /openapi/sms} 已下线，不保留。
     */
    private static final List<String> HEADER_TRUSTED_PREFIXES = Arrays.asList(
            "/admin/",
            "/password-security/",
            "/user-role-relation/",
            "/social-provider-secret-audit/");

    private TenantContextTrustPolicy() {
    }

    /**
     * 判断路径是否保留 {@code tenantId} 请求头（由 admin 边界验签覆写）。
     *
     * @param path 去除 contextPath 后的请求路径
     * @return 保留返回 true；不可信路由应清空 ThreadLocal 租户
     */
    public static boolean keepsTenantHeader(String path) {
        if (path == null) {
            return false;
        }
        if ("/admin".equals(path)) {
            return true;
        }
        for (String prefix : HEADER_TRUSTED_PREFIXES) {
            if (path.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }
}
