package com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.iam.social.justauth.DefaultJustAuthOperations;
import com.github.sparkzxl.iam.social.justauth.JustAuthSocialLoginAdapter;
import com.github.sparkzxl.iam.social.provider.SocialLoginProvider;
import com.github.sparkzxl.iam.social.provider.SocialLoginProviderRepository;
import java.util.*;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.shared.contract.sociallogin.SocialProviderFacade;
import com.github.sparkzxl.oauth.administration.shared.contract.sociallogin.SocialProviderSnapshot;
import com.github.sparkzxl.oauth.iam.authorization.application.service.SocialCallbackUriFactory;
import com.github.sparkzxl.oauth.iam.authorization.application.service.SocialLoginSecretResolver;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.AuthorizationSocialProviderSnapshot;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.AuthorizationSocialProviderFacade;
import com.github.sparkzxl.oauth.sharedkernel.identity.TenantId;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Apollo社交登录提供方仓储。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class ApolloSocialLoginProviderRepository implements SocialLoginProviderRepository,
        AuthorizationSocialProviderFacade {

    private static final String SECRET_STATE_READY = "READY";
    private static final String ADAPTER_TYPE_JUSTAUTH = "JUSTAUTH";

    private final SocialProviderFacade socialProviderFacade;
    private final SocialLoginSecretResolver socialLoginSecretResolver;
    private final SocialCallbackUriFactory socialCallbackUriFactory;
    private final ObjectMapper objectMapper;

    /**
     * ApolloSocialLoginProviderRepository构造器。
     *
     * @param socialProviderFacade      社交提供方Facade参数
     * @param socialLoginSecretResolver 社交登录密钥解析器参数
     * @param socialCallbackUriFactory  社交回调URI工厂参数
     * @param objectMapper              objectMapper参数
     */
    public ApolloSocialLoginProviderRepository(SocialProviderFacade socialProviderFacade,
                                               SocialLoginSecretResolver socialLoginSecretResolver,
                                               SocialCallbackUriFactory socialCallbackUriFactory,
                                               ObjectMapper objectMapper) {
        this.socialProviderFacade = socialProviderFacade;
        this.socialLoginSecretResolver = socialLoginSecretResolver;
        this.socialCallbackUriFactory = socialCallbackUriFactory;
        this.objectMapper = objectMapper;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<SocialLoginProvider> findByProviderId(String providerId) {
        return findEnabledConfiguration(providerId).map(this::toProvider);
    }

    /**
     * 查询启用配置。
     *
     * @param providerId 提供方ID
     * @return 查询结果，可能为空
     */
    public Optional<SocialProviderSnapshot> findEnabledConfiguration(String providerId) {
        if (StringUtils.isBlank(providerId)) {
            return Optional.empty();
        }
        SocialProviderSnapshot configuration = socialProviderFacade.findEnabledByPublicId(providerId.trim()).orElse(null);
        if (configuration == null || StringUtils.isBlank(configuration.getClientSecretReference())) {
            return Optional.empty();
        }
        return Optional.of(configuration);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<AuthorizationSocialProviderSnapshot> findEnabledByProviderId(String providerId) {
        return findEnabledConfiguration(providerId)
                .map(configuration -> snapshot(configuration, toProvider(configuration)));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean checkExistByProviderId(String providerId, TenantId tenantId) {
        if (StringUtils.isBlank(providerId) || ObjectUtils.isEmpty(tenantId)) {
            return false;
        }
        return socialProviderFacade.checkExistByPublicId(providerId.trim(), tenantId.getValue());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<AuthorizationSocialProviderSnapshot> findEnabledByTenantId(TenantId tenantId) {
        if (tenantId == null) {
            return Collections.emptyList();
        }
        List<AuthorizationSocialProviderSnapshot> providers = new ArrayList<>();
        for (SocialProviderSnapshot configuration : enabledConfigurations(tenantId.getValue())) {
            providers.add(snapshot(configuration, toProvider(configuration)));
        }
        return providers;
    }

    /**
     * 转换为提供方。
     *
     * @param configuration 配置参数
     * @return 处理结果
     */
    public SocialLoginProvider toProvider(SocialProviderSnapshot configuration) {
        if (configuration == null || StringUtils.isBlank(configuration.getPublicId())
                || StringUtils.isBlank(configuration.getClientSecretReference())) {
            throw new IllegalArgumentException("Enabled social provider configuration is required");
        }
        if (!ADAPTER_TYPE_JUSTAUTH.equals(configuration.getAdapterType())
                || StringUtils.isBlank(configuration.getAdapterSource())) {
            throw new IllegalArgumentException("Enabled JustAuth social provider is required");
        }
        return new SocialLoginProvider(configuration.getPublicId(), configuration.getDisplayName(), null, null, null,
                metadata(configuration));
    }

    /**
     * 查询启用（按租户ID）。
     *
     * @param tenantId 租户ID
     * @return 结果列表，无匹配记录时为空
     */
    public List<SocialLoginProvider> findEnabledByTenantId(String tenantId) {
        if (StringUtils.isBlank(tenantId)) {
            return java.util.Collections.emptyList();
        }
        List<SocialLoginProvider> providers = new ArrayList<>();
        for (SocialProviderSnapshot configuration : enabledConfigurations(tenantId)) {
            providers.add(toProvider(configuration));
        }
        return providers;
    }

    private List<SocialProviderSnapshot> enabledConfigurations(String tenantId) {
        return socialProviderFacade.findEnabledByTenantId(tenantId);
    }

    private AuthorizationSocialProviderSnapshot snapshot(SocialProviderSnapshot configuration,
                                                         SocialLoginProvider provider) {
        return new AuthorizationSocialProviderSnapshot(TenantId.of(configuration.getTenantId()),
                values(configuration.getAllowedScopes()), provider);
    }

    private Set<String> values(String source) {
        if (StringUtils.isBlank(source)) {
            return java.util.Collections.emptySet();
        }
        Set<String> values = new LinkedHashSet<>();
        for (String value : source.split("[\\s,]+")) {
            if (StringUtils.isNotBlank(value)) {
                values.add(value.trim());
            }
        }
        return values;
    }

    private Map<String, Object> metadata(SocialProviderSnapshot configuration) {
        AdapterSettings settings = adapterSettings(configuration.getAdapterSettings());
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put(JustAuthSocialLoginAdapter.METADATA_ADAPTER, JustAuthSocialLoginAdapter.ADAPTER_ID);
        metadata.put(DefaultJustAuthOperations.META_JUSTAUTH_SOURCE, configuration.getAdapterSource());
        metadata.put(DefaultJustAuthOperations.META_CLIENT_ID, configuration.getClientId());
        metadata.put(DefaultJustAuthOperations.META_CLIENT_SECRET, socialLoginSecretResolver.resolveClientSecret(configuration.getClientSecretReference()));
        metadata.put("redirect-uri", socialCallbackUriFactory.interactionCallbackUri());
        metadata.put(DefaultJustAuthOperations.META_PKCE, String.valueOf(settings.enablePkce));
        if (settings.agentId != null) {
            metadata.put(DefaultJustAuthOperations.META_AGENT_ID, settings.agentId);
        }
        return metadata;
    }

    private AdapterSettings adapterSettings(String value) {
        if (StringUtils.isBlank(value) || "{}".equals(value.trim())) {
            return new AdapterSettings(null, false);
        }
        try {
            JsonNode root = objectMapper.readTree(value);
            if (root != null && root.isTextual()) {
                root = objectMapper.readTree(root.textValue());
            }
            if (root == null || !root.isObject()) {
                throw new IllegalArgumentException("Invalid social provider adapter settings");
            }
            String agentId = null;
            boolean enablePkce = false;
            Iterator<Map.Entry<String, JsonNode>> fields = root.fields();
            while (fields.hasNext()) {
                Map.Entry<String, JsonNode> field = fields.next();
                if ("agentId".equals(field.getKey()) && field.getValue().isTextual()
                        && field.getValue().textValue().length() <= 128) {
                    agentId = StringUtils.trimToNull(field.getValue().textValue());
                } else if ("enablePkce".equals(field.getKey()) && field.getValue().isBoolean()) {
                    enablePkce = field.getValue().booleanValue();
                } else {
                    throw new IllegalArgumentException("Invalid social provider adapter settings");
                }
            }
            return new AdapterSettings(agentId, enablePkce);
        } catch (Exception exception) {
            throw new IllegalArgumentException("Invalid social provider adapter settings", exception);
        }
    }

    /**
     * 适配器设置。
     *
     * @author zhouxinlei
     * @since 2026-10-08
     */
    private static class AdapterSettings {

        private final String agentId;
        private final boolean enablePkce;

        private AdapterSettings(String agentId, boolean enablePkce) {
            this.agentId = agentId;
            this.enablePkce = enablePkce;
        }
    }
}
