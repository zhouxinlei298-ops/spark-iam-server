package org.apollo.oauth.iam.federation.social.login.infrastructure.flow.spi;

import cn.hutool.core.util.IdUtil;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import com.github.sparkzxl.iam.server.user.UserIdentityNotFoundException;
import com.github.sparkzxl.iam.social.flow.account.SocialPrincipalResolver;
import com.github.sparkzxl.iam.social.flow.account.SocialPrincipalResult;
import com.github.sparkzxl.iam.social.profile.SocialIdentity;
import com.github.sparkzxl.iam.social.profile.SocialUserProfile;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apollo.oauth.administration.identity.domain.repository.UserRepository;
import org.apollo.oauth.administration.identity.infrastructure.entity.User;
import org.apollo.oauth.administration.shared.contract.sociallogin.SocialProviderSnapshot;
import org.apollo.oauth.administration.shared.infrastructure.utils.PasswordUtils;
import org.apollo.oauth.administration.sociallogin.application.service.SocialUserBindingService;
import org.apollo.oauth.iam.authentication.infrastructure.security.ApolloUserDetailsService;
import org.apollo.oauth.iam.federation.social.login.infrastructure.properties.SocialAutoRegistrationProperties;
import org.apollo.oauth.iam.federation.social.login.infrastructure.repository.ApolloSocialLoginProviderRepository;
import org.apollo.protection.sdk.write.ProtectionTransactionOperations;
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
    private final UserRepository userRepository;
    private final SocialAutoRegistrationProperties autoRegistrationProperties;
    private final ProtectionTransactionOperations protectionTransactionOperations;

    /**
     * ApolloSocialPrincipalResolver构造器。
     *
     * @param providerRepository              提供方Repository参数
     * @param bindingService                  绑定服务参数
     * @param userDetailsService              用户详情服务参数
     * @param userRepository                  用户Repository参数
     * @param autoRegistrationProperties      auto注册Properties参数
     * @param protectionTransactionOperations protectionTransactionOperations参数
     */
    public ApolloSocialPrincipalResolver(ApolloSocialLoginProviderRepository providerRepository,
                                         SocialUserBindingService bindingService,
                                         ApolloUserDetailsService userDetailsService,
                                         UserRepository userRepository,
                                         SocialAutoRegistrationProperties autoRegistrationProperties,
                                         ProtectionTransactionOperations protectionTransactionOperations) {
        this.providerRepository = providerRepository;
        this.bindingService = bindingService;
        this.userDetailsService = userDetailsService;
        this.userRepository = userRepository;
        this.autoRegistrationProperties = autoRegistrationProperties;
        this.protectionTransactionOperations = protectionTransactionOperations;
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
        User user = new User()
                .setId(IdUtil.getSnowflakeNextId())
                .setUsername(username)
                .setUserCode(IdUtil.fastSimpleUUID())
                .setName(StringUtils.isNotBlank(profile.displayName()) ? profile.displayName() : username)
                .setRbacModel(autoRegistrationProperties.getDefaultRbacModel())
                .setNickname(profile.displayName())
                .setPassword(PasswordUtils.encodePassword(IdUtil.fastSimpleUUID()))
                .setEmail(nonBlank(profile.email()))
                .setPhoneNumber(nonBlank(profile.phoneNumber()))
                .setAvatar(profile.avatarUrl())
                .setTenantId(configuration.getTenantId())
                .setStatus(Boolean.TRUE)
                .setUserType(autoRegistrationProperties.getDefaultUserType());
        try {
            protectionTransactionOperations.save(user, configuration.getTenantId(), user.getId(), command -> {
                if (!userRepository.save(user)) {
                    throw new IllegalStateException("Auto-registered social user could not be saved");
                }
                return Boolean.TRUE;
            });
        } catch (Exception e) {
            log.error("Failed to persist auto-registered social user: username={}, tenantId={}",
                    username, configuration.getTenantId(), e);
            throw new IllegalStateException(String.format(
                    "Failed to persist auto-registered social user: username=%s, tenantId=%s",
                    username, configuration.getTenantId()), e);
        }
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

    private String nonBlank(String value) {
        return StringUtils.isNotBlank(value) ? value : null;
    }
}
