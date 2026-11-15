package com.github.sparkzxl.oauth.administration.authentication.application.service;

import java.util.Optional;
import io.micrometer.core.instrument.MeterRegistry;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.platform.application.service.PersistentSessionCeilingService;
import com.github.sparkzxl.oauth.administration.authentication.application.model.AuthPageAppearanceView;
import com.github.sparkzxl.oauth.administration.authentication.application.model.PublicTenantAuthPolicyView;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantAuthPolicyProjection;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantLoginPolicy;
import com.github.sparkzxl.oauth.administration.shared.contract.application.TenantLoginMethod;
import com.github.sparkzxl.oauth.administration.shared.contract.application.TenantRegistrationMode;
import org.springframework.stereotype.Service;

/**
 * <p>
 * 租户登录页公开策略应用服务
 * </p>
 * <p>
 * 校验租户启用状态并输出登录页渲染所需的安全投影，接口层不再读取仓储或解释策略值。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-27 00:00:00
 */
@Service
public class TenantAuthPolicyApplicationService {

    private static final int PASSWORD_MIN_LENGTH = 12;
    private static final boolean PASSWORD_REQUIRE_MIXED_CASE = true;

    /**
     * 租户资料与登录策略的唯一读取入口（含租户级缓存，避免同一次登录往返重复读同两行）。
     */
    private final TenantAuthPolicyProjectionProvider projectionProvider;
    private final PersistentSessionCeilingService persistentSessionCeilingService;
    private final TenantAuthPageAppearanceResolver appearanceResolver;
    private final MeterRegistry meterRegistry;

    /**
     * 创建租户登录页公开策略应用服务
     *
     * @param projectionProvider              租户登录页策略投影提供者（租户 + 登录策略）
     * @param persistentSessionCeilingService 持久会话硬上限服务
     * @param appearanceResolver              appearance解析器参数
     * @param meterRegistry                   指标注册器（公开策略命中埋点，接口层保持只依赖应用服务）
     */
    public TenantAuthPolicyApplicationService(TenantAuthPolicyProjectionProvider projectionProvider,
                                              PersistentSessionCeilingService persistentSessionCeilingService,
                                              TenantAuthPageAppearanceResolver appearanceResolver,
                                              MeterRegistry meterRegistry) {
        this.projectionProvider = projectionProvider;
        this.persistentSessionCeilingService = persistentSessionCeilingService;
        this.appearanceResolver = appearanceResolver;
        this.meterRegistry = meterRegistry;
    }

    /**
     * 查询租户登录页公开策略
     *
     * @param tenant 租户 ID
     * @return 公开策略；租户不存在或禁用时返回空
     */
    public Optional<PublicTenantAuthPolicyView> publicPolicy(String tenant) {
        Optional<PublicTenantAuthPolicyView> policy = resolvePublicPolicy(tenant);
        meterRegistry.counter("authpage.policy.tenant", "result", policy.isPresent() ? "found" : "not-found").increment();
        return policy;
    }

    private Optional<PublicTenantAuthPolicyView> resolvePublicPolicy(String tenant) {
        TenantAuthPolicyProjection projection = projectionProvider.projection(tenant);
        if (!projection.tenantEnabled()) {
            return Optional.empty();
        }
        TenantLoginPolicy policy = projection.loginPolicy();
        AuthPageAppearanceView appearance = appearanceResolver.appearance(tenant, "LOGIN");
        boolean registrationEnabled = policy != null && TenantRegistrationMode.fromCode(policy.getRegistrationMode())
                .filter(TenantRegistrationMode::allowsIndependentRegistration).isPresent();
        PublicTenantAuthPolicyView.PasswordPolicyView passwordPolicy =
                new PublicTenantAuthPolicyView.PasswordPolicyView()
                        .setMinLength(PASSWORD_MIN_LENGTH)
                        .setRequireMixedCase(PASSWORD_REQUIRE_MIXED_CASE);
        return Optional.of(new PublicTenantAuthPolicyView()
                .setRegistrationEnabled(registrationEnabled)
                .setPasswordResetEnabled(policy != null && Boolean.TRUE.equals(policy.getPasswordResetEnabled()))
                .setRememberMeEnabled(policy != null && Boolean.TRUE.equals(policy.getRememberMeEnabled()))
                .setRememberMeMaxAgeSeconds(policy == null ? 0
                        : persistentSessionCeilingService.effectiveSeconds(policy.getRememberMeMaxAgeSeconds()))
                .setEnabledLoginMethods(TenantLoginMethod.wireValues(policy == null
                        ? null : policy.getAllowedLoginMethods()))
                .setPasswordPolicy(passwordPolicy)
                .setAppearance(appearance));
    }
}
