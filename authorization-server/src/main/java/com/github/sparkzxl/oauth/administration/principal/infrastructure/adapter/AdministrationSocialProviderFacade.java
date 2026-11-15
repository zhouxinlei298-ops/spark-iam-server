package com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.shared.contract.sociallogin.SocialProviderFacade;
import com.github.sparkzxl.oauth.administration.shared.contract.sociallogin.SocialProviderSnapshot;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.SocialProviderConfigRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.SocialProviderRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.SocialProvider;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.SocialProviderConfig;
import org.springframework.stereotype.Component;

/**
 * 管理面社交提供者配置查询实现。
 *
 * <p>从 {@code sys_social_provider_config} 和 {@code sys_social_provider} 两张表组装
 * {@link SocialProviderSnapshot}，并保证只返回 {@code status=TRUE} 且 {@code secretState=READY}
 * 的配置。这是 {@link SocialProviderFacade} 契约在管理子域内的唯一实现。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Component
public class AdministrationSocialProviderFacade implements SocialProviderFacade {

    private final SocialProviderConfigRepository socialProviderConfigRepository;
    private final SocialProviderRepository socialProviderRepository;

    /**
     * AdministrationSocialProviderFacade构造器。
     *
     * @param socialProviderConfigRepository 社交提供方配置Repository参数
     * @param socialProviderRepository       社交提供方Repository参数
     */
    public AdministrationSocialProviderFacade(SocialProviderConfigRepository socialProviderConfigRepository,
                                              SocialProviderRepository socialProviderRepository) {
        this.socialProviderConfigRepository = socialProviderConfigRepository;
        this.socialProviderRepository = socialProviderRepository;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<SocialProviderSnapshot> findEnabledByPublicId(String publicId) {
        if (StringUtils.isBlank(publicId)) {
            return Optional.empty();
        }
        SocialProviderConfig configuration = socialProviderConfigRepository.findEnabledByPublicIdForProtocol(publicId.trim());
        return snapshot(configuration);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean checkExistByPublicId(String publicId, String tenantId) {
        if (StringUtils.isBlank(publicId)) {
            return false;
        }
        SocialProviderConfig configuration = socialProviderConfigRepository.findEnabledByPublicIdForProtocol(publicId.trim());
        return ObjectUtils.isNotEmpty(configuration) && tenantId.equals(configuration.getTenantId());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<SocialProviderSnapshot> findEnabledByTenantId(String tenantId) {
        if (StringUtils.isBlank(tenantId)) {
            return Collections.emptyList();
        }
        List<SocialProviderConfig> configurations = socialProviderConfigRepository
                .listEnabledByTenantIdForProtocol(tenantId.trim());
        if (configurations == null || configurations.isEmpty()) {
            return Collections.emptyList();
        }
        List<SocialProviderSnapshot> snapshots = new ArrayList<>();
        for (SocialProviderConfig configuration : configurations) {
            snapshot(configuration).ifPresent(snapshots::add);
        }
        return snapshots;
    }

    /**
     * 将配置实体和关联的提供者实体组装为只读快照。
     *
     * @param configuration 提供者配置实体
     * @return 快照；配置或提供者不可用时为空
     */
    private Optional<SocialProviderSnapshot> snapshot(SocialProviderConfig configuration) {
        if (configuration == null || configuration.getId() == null) {
            return Optional.empty();
        }
        SocialProvider provider = socialProviderRepository.findEnabledByIdForProtocol(configuration.getProviderId());
        if (provider == null) {
            return Optional.empty();
        }
        return Optional.of(new SocialProviderSnapshot(configuration.getId(), configuration.getTenantId(),
                configuration.getPublicId(), configuration.getConfigCode(),
                StringUtils.defaultIfBlank(configuration.getDisplayName(), provider.getDisplayName()),
                provider.getIcon(), configuration.getEntryMode(), provider.getAdapterType(),
                provider.getAdapterSource(), configuration.getClientId(), configuration.getClientSecretRef(),
                configuration.getAllowedScopes(), configuration.getAdapterSettings(), configuration.getBindingPolicy()));
    }
}
