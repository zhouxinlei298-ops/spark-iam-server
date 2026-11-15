package com.github.sparkzxl.oauth.iam.authorization.infrastructure.flow.social.spi;

import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import com.github.sparkzxl.iam.server.user.UserIdentityNotFoundException;
import com.github.sparkzxl.iam.social.flow.account.SocialPrincipalResolver;
import com.github.sparkzxl.iam.social.flow.account.SocialPrincipalResult;
import com.github.sparkzxl.iam.social.profile.SocialIdentity;
import com.github.sparkzxl.iam.social.profile.SocialUserProfile;
import java.util.LinkedHashMap;
import java.util.Map;
import com.github.sparkzxl.oauth.administration.shared.contract.sociallogin.SocialUserRegistrationPort;
import com.github.sparkzxl.oauth.administration.shared.contract.sociallogin.SocialUserRegistrationCommand;
import com.github.sparkzxl.oauth.administration.shared.contract.sociallogin.SocialRegisteredUserSnapshot;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.shared.contract.sociallogin.SocialProviderSnapshot;
import com.github.sparkzxl.oauth.administration.principal.application.service.SocialUserBindingService;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.ApolloUserDetailsService;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.properties.SocialAutoRegistrationProperties;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository.ApolloSocialLoginProviderRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 解析社交身份到本地主体：先查已有绑定，未命中时按自动注册开关决定是否创建新账号。
 *
 * <p>合并了原 {@code ApolloSocialAccountLookup}、{@code ApolloSocialLocalAccountLookup}、
 * {@code ApolloSocialAccountRegistration} 和 {@code ApolloSocialAutoRegistrationPolicy} 的职责。</p>
 *
 * @author zhouxinlei
 * @since 2026-08-02
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class ApolloSocialPrincipalResolver implements SocialPrincipalResolver {

    private final ApolloSocialLoginProviderRepository providerRepository;
    private final SocialUserBindingService bindingService;
    private final ApolloUserDetailsService userDetailsService;
    private final SocialUserRegistrationPort registrationPort;
    private final SocialAutoRegistrationProperties autoRegistrationProperties;

    /**
     * ApolloSocialPrincipalResolver构造器。
     *
     * @param providerRepository              提供方Repository参数
     * @param bindingService                  绑定服务参数
     * @param userDetailsService              用户详情服务参数
     * @param registrationPort                principal 社交用户注册能力
     * @param autoRegistrationProperties      auto注册Properties参数
     */
    public ApolloSocialPrincipalResolver(ApolloSocialLoginProviderRepository providerRepository,
                                         SocialUserBindingService bindingService,
                                         ApolloUserDetailsService userDetailsService,
                                         SocialUserRegistrationPort registrationPort,
                                         SocialAutoRegistrationProperties autoRegistrationProperties) {
        this.providerRepository = providerRepository;
        this.bindingService = bindingService;
        this.userDetailsService = userDetailsService;
        this.registrationPort = registrationPort;
        this.autoRegistrationProperties = autoRegistrationProperties;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public SocialPrincipalResult resolve(SocialIdentity identity, SocialUserProfile profile) {
        if (identity == null || StringUtils.isBlank(identity.providerUserId())) {
            return SocialPrincipalResult.invalidIdentity();
        }
        SocialProviderSnapshot configuration = providerRepository
                .findEnabledConfiguration(identity.providerId())
                .orElse(null);
        if (configuration == null) {
            throw new IllegalStateException("Enabled social provider configuration is required");
        }
        java.util.Optional<Long> boundSubject = bindingService.findBoundSubject(
                configuration.getConfigurationId(), identity.providerUserId(), configuration.getTenantId());
        if (boundSubject.isPresent()) {
            try {
                return SocialPrincipalResult.mapped(loadPrincipal(boundSubject.get()));
            } catch (UserIdentityNotFoundException exception) {
                return SocialPrincipalResult.localPrincipalMissing();
            }
        }
        if (!autoRegistrationProperties.isEnabled() || profile == null) {
            return profile == null && autoRegistrationProperties.isEnabled()
                    ? SocialPrincipalResult.invalidIdentity()
                    : SocialPrincipalResult.bindingRequired();
        }
        return SocialPrincipalResult.mapped(registerUser(profile, configuration));
    }

    private IdentityPrincipal loadPrincipal(Long boundUserId) {
        return userDetailsService.loadBySubject(String.valueOf(boundUserId)).principal();
    }

    private IdentityPrincipal registerUser(SocialUserProfile profile, SocialProviderSnapshot configuration) {
        String username = generateUsername(profile);
        SocialRegisteredUserSnapshot user = registrationPort.register(SocialUserRegistrationCommand.builder()
                .tenantId(configuration.getTenantId()).username(username).displayName(profile.displayName())
                .rbacModel(autoRegistrationProperties.getDefaultRbacModel())
                .userType(autoRegistrationProperties.getDefaultUserType()).email(profile.email())
                .phoneNumber(profile.phoneNumber()).avatarUrl(profile.avatarUrl()).build());
        Map<String, Object> attributes = new LinkedHashMap<>();
        attributes.put("registration_source", "social:" + profile.providerId());
        return new IdentityPrincipal(
                String.valueOf(user.getId()),
                user.getUsername(),
                user.getNickname(),
                user.getEmail(),
                user.getTenantId(),
                attributes);
    }

    private String generateUsername(SocialUserProfile profile) {
        String prefix = autoRegistrationProperties.getUsernamePrefix();
        String base = prefix + "_" + profile.providerUserId();
        return base.length() > 64 ? base.substring(0, 64) : base;
    }

}
