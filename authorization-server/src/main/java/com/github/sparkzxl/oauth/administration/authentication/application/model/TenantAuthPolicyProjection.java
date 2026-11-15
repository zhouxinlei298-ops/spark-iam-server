package com.github.sparkzxl.oauth.administration.authentication.application.model;

import java.io.Serializable;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.TenantInfo;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantLoginPolicy;

/**
 * <p>
 * 租户登录页事实投影：租户资料 + 当前启用的登录策略。
 * </p>
 *
 * <p>登录页策略接口、注册页策略接口、授权交互与交互恢复都要读同两行数据；此前各自直接查仓储，
 * 一次登录往返会把同一行读 3–4 次。本投影把这两行合成一次读取，并由
 * {@code TenantAuthPolicyProjectionProvider} 以租户为键缓存与失效。</p>
 *
 * <p>不可变值对象，可安全进入缓存；租户缺失或禁用时 {@code loginPolicy} 为 {@code null}
 * （禁用租户不需要读策略，保持既有 fail-closed 语义）。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-21
 */
public final class TenantAuthPolicyProjection implements Serializable {

    private static final long serialVersionUID = 1L;

    private final TenantInfo tenant;
    private final TenantLoginPolicy loginPolicy;

    private TenantAuthPolicyProjection(TenantInfo tenant, TenantLoginPolicy loginPolicy) {
        this.tenant = tenant;
        this.loginPolicy = loginPolicy;
    }

    /**
     * 构造投影。
     *
     * @param tenant      租户资料，缺失时为 {@code null}
     * @param loginPolicy 当前启用的登录策略，无策略或租户不可用时为 {@code null}
     * @return 投影
     */
    public static TenantAuthPolicyProjection of(TenantInfo tenant, TenantLoginPolicy loginPolicy) {
        return new TenantAuthPolicyProjection(tenant, loginPolicy);
    }

    /**
     * @return 租户资料；不存在时为 {@code null}
     */
    public TenantInfo tenant() {
        return tenant;
    }

    /**
     * @return 当前启用的登录策略；无策略时为 {@code null}
     */
    public TenantLoginPolicy loginPolicy() {
        return loginPolicy;
    }

    /**
     * 判断租户是否存在且启用。
     *
     * @return 存在且启用时返回 {@code true}
     */
    public boolean tenantEnabled() {
        return tenant != null && Boolean.TRUE.equals(tenant.getStatus());
    }
}
