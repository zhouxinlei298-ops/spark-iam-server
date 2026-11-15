package com.github.sparkzxl.oauth.iam.authorization.infrastructure.flow.social.spi;

import com.github.sparkzxl.iam.social.flow.account.SocialBindingPersister;
import com.github.sparkzxl.iam.social.profile.SocialIdentity;
import com.github.sparkzxl.iam.social.profile.SocialUserProfile;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.shared.contract.sociallogin.SocialProviderSnapshot;
import com.github.sparkzxl.oauth.administration.principal.application.service.SocialUserBindingService;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository.ApolloSocialLoginProviderRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 幂等保存社交绑定并刷新资料到 {@code sys_social_user}。
 *
 * <p>已存在绑定且指向同一本地主体时更新展示字段（昵称、头像、脱敏邮箱/手机号）并刷新
 * {@code profile_updated_at}；不存在时创建新绑定行。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class ApolloSocialBindingPersister implements SocialBindingPersister {

    private final ApolloSocialLoginProviderRepository providerRepository;
    private final SocialUserBindingService bindingService;

    /**
     * ApolloSocialBindingPersister构造器。
     *
     * @param providerRepository 提供方Repository参数
     * @param bindingService     绑定服务参数
     */
    public ApolloSocialBindingPersister(ApolloSocialLoginProviderRepository providerRepository,
                                        SocialUserBindingService bindingService) {
        this.providerRepository = providerRepository;
        this.bindingService = bindingService;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void persist(SocialIdentity identity, SocialUserProfile profile, String localSubject) {
        if (identity == null || profile == null || StringUtils.isBlank(localSubject)) {
            throw new IllegalArgumentException("Social binding input is required");
        }
        SocialProviderSnapshot configuration = providerRepository
                .findEnabledConfiguration(identity.providerId())
                .orElseThrow(() -> new IllegalStateException("Enabled social provider configuration is required"));
        bindingService.bindOrUpdate(
                configuration.getConfigurationId(),
                configuration.getTenantId(),
                identity,
                profile,
                Long.valueOf(localSubject));
    }
}
