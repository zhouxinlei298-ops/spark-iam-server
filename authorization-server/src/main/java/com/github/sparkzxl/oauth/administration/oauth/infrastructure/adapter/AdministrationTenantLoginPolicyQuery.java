package com.github.sparkzxl.oauth.administration.oauth.infrastructure.adapter;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationMfaRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.Application;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationMfa;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantAuthPolicyProjection;
import com.github.sparkzxl.oauth.administration.platform.application.service.PersistentSessionCeilingService;
import com.github.sparkzxl.oauth.administration.authentication.application.service.TenantAuthPolicyProjectionProvider;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantLoginPolicy;
import com.github.sparkzxl.oauth.administration.shared.contract.application.ApplicationMfaPolicySnapshot;
import com.github.sparkzxl.oauth.administration.shared.contract.application.LoginPolicySnapshot;
import com.github.sparkzxl.oauth.administration.shared.contract.application.TenantLoginPolicyQuery;
import com.github.sparkzxl.oauth.administration.shared.contract.application.TenantRegistrationMode;
import com.github.sparkzxl.oauth.sharedkernel.application.ApplicationId;
import com.github.sparkzxl.oauth.sharedkernel.identity.TenantId;
import com.github.sparkzxl.oauth.sharedkernel.mfa.MfaSceneEnum;
import org.springframework.stereotype.Component;

/**
 * <p>
 * 租户登录策略查询适配器
 * </p>
 * <p>
 * 以可信 OAuth 应用为入口解析所属租户，并聚合租户登录策略与应用 MFA 配置，
 * 向授权运行时输出不可变登录策略快照。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-26 22:18:00
 */
@Component
public class AdministrationTenantLoginPolicyQuery implements TenantLoginPolicyQuery {
    private final ApplicationRepository applicationRepository;
    /**
     * 租户资料与登录策略的唯一读取入口（含租户级缓存，避免交互与恢复各读一遍同两行）。
     */
    private final TenantAuthPolicyProjectionProvider projectionProvider;
    private final ApplicationMfaRepository applicationMfaRepository;
    private final PersistentSessionCeilingService persistentSessionCeiling;

    /**
     * 创建租户登录策略查询适配器
     *
     * @param applicationRepository    应用仓储
     * @param projectionProvider       租户登录页策略投影提供者（租户 + 登录策略）
     * @param applicationMfaRepository 应用 MFA 配置仓储
     * @param persistentSessionCeiling 持久会话硬上限服务
     */
    public AdministrationTenantLoginPolicyQuery(ApplicationRepository applicationRepository,
                                                TenantAuthPolicyProjectionProvider projectionProvider,
                                                ApplicationMfaRepository applicationMfaRepository,
                                                PersistentSessionCeilingService persistentSessionCeiling) {
        this.applicationRepository = applicationRepository;
        this.projectionProvider = projectionProvider;
        this.applicationMfaRepository = applicationMfaRepository;
        this.persistentSessionCeiling = persistentSessionCeiling;
    }

    /**
     * 按可信应用 ID 查询租户登录策略快照
     *
     * @param applicationId 应用 ID
     * @return 应用、租户和策略均有效时返回登录策略快照
     */
    @Override
    public Optional<LoginPolicySnapshot> findByApplicationId(ApplicationId applicationId) {
        if (applicationId == null) {
            return Optional.empty();
        }
        Application app = applicationRepository.getByAppId(applicationId.getValue());
        if (app == null || !Boolean.TRUE.equals(app.getStatus()) || StringUtils.isBlank(app.getTenantId())) return Optional.empty();
        TenantAuthPolicyProjection projection = projectionProvider.projection(app.getTenantId());
        if (!projection.tenantEnabled()) return Optional.empty();
        TenantLoginPolicy policy = projection.loginPolicy();
        String methods = policy == null || StringUtils.isBlank(policy.getAllowedLoginMethods()) ? "" : policy.getAllowedLoginMethods();
        ApplicationMfa mfa = applicationMfaRepository.getMfaByAppIdAndScene(app.getAppId(), MfaSceneEnum.LOGIN.getCode());
        ApplicationMfaPolicySnapshot mfaSnapshot = mfa == null ? null : new ApplicationMfaPolicySnapshot(
                mfa.getTriggerMode(), split(mfa.getTriggerScopes()), split(mfa.getChannelPriority()),
                mfa.getTargetAcr(), Boolean.TRUE.equals(mfa.getRememberDevice()), mfa.getRememberTtl(),
                Boolean.TRUE.equals(mfa.getEnabled()));
        boolean registrationEnabled = policy != null
                && TenantRegistrationMode.fromCode(policy.getRegistrationMode())
                .filter(TenantRegistrationMode::allowsIndependentRegistration)
                .isPresent();
        return Optional.of(new LoginPolicySnapshot(ApplicationId.of(app.getAppId()), TenantId.of(app.getTenantId()),
                app.getAppName(), app.getAppType(), app.getIcon(), methods, mfaSnapshot,
                registrationEnabled,
                policy != null && Boolean.TRUE.equals(policy.getPasswordResetEnabled()),
                policy != null && Boolean.TRUE.equals(policy.getRememberMeEnabled()),
                effectiveRememberMeSeconds(policy)));
    }

    /**
     * 计算受部署硬上限约束的记住我时长
     *
     * @param policy 租户登录策略
     * @return 有效秒数
     */
    private int effectiveRememberMeSeconds(TenantLoginPolicy policy) {
        return policy == null ? 0 : persistentSessionCeiling.effectiveSeconds(policy.getRememberMeMaxAgeSeconds());
    }

    /**
     * 拆分逗号分隔的配置值
     *
     * @param csv 逗号分隔字符串
     * @return 配置值列表
     */
    private static List<String> split(String csv) {
        if (StringUtils.isBlank(csv)) return Collections.emptyList();
        return Arrays.asList(csv.split(","));
    }
}
