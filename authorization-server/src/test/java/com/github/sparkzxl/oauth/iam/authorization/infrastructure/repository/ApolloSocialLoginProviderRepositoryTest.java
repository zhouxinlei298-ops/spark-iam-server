package com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.iam.social.justauth.DefaultJustAuthOperations;
import com.github.sparkzxl.iam.social.justauth.JustAuthSocialLoginAdapter;
import com.github.sparkzxl.iam.social.provider.SocialLoginProvider;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import com.github.sparkzxl.oauth.administration.shared.contract.sociallogin.SocialProviderFacade;
import com.github.sparkzxl.oauth.administration.shared.contract.sociallogin.SocialProviderSnapshot;
import com.github.sparkzxl.oauth.iam.authorization.application.service.SocialCallbackUriFactory;
import com.github.sparkzxl.oauth.iam.authorization.application.service.SocialLoginSecretResolver;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Apollo社交登录提供方Repository测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
class ApolloSocialLoginProviderRepositoryTest {

    private final SocialProviderFacade socialProviderFacade = mock(SocialProviderFacade.class);
    private final SocialLoginSecretResolver socialLoginSecretResolver = mock(SocialLoginSecretResolver.class);
    private final SocialCallbackUriFactory socialCallbackUriFactory = mock(SocialCallbackUriFactory.class);
    private final ApolloSocialLoginProviderRepository repository = new ApolloSocialLoginProviderRepository(
            socialProviderFacade, socialLoginSecretResolver, socialCallbackUriFactory, new ObjectMapper());

    @Test
    void mapsReadyProviderConfigurationToJustAuthProvider() {
        SocialProviderSnapshot configuration = configuration();
        when(socialProviderFacade.findEnabledByPublicId("spc_42")).thenReturn(Optional.of(configuration));
        when(socialLoginSecretResolver.resolveClientSecret(configuration.getClientSecretReference())).thenReturn("client-secret");
        when(socialCallbackUriFactory.interactionCallbackUri())
                .thenReturn("https://iam.example.test/oauth/interactions/social/callback");

        Optional<SocialLoginProvider> resolved = repository.findByProviderId("spc_42");

        assertTrue(resolved.isPresent());
        assertEquals("spc_42", resolved.get().providerId());
        assertEquals("Tenant Gitee", resolved.get().displayName());
        assertEquals(JustAuthSocialLoginAdapter.ADAPTER_ID,
                resolved.get().providerMetadata().get(JustAuthSocialLoginAdapter.METADATA_ADAPTER));
        assertEquals("gitee", resolved.get().providerMetadata().get(DefaultJustAuthOperations.META_JUSTAUTH_SOURCE));
        assertEquals("client-id", resolved.get().providerMetadata().get(DefaultJustAuthOperations.META_CLIENT_ID));
        assertEquals("client-secret", resolved.get().providerMetadata().get(DefaultJustAuthOperations.META_CLIENT_SECRET));
        assertEquals("https://iam.example.test/oauth/interactions/social/callback",
                resolved.get().providerMetadata().get("redirect-uri"));
        // ignore 开关已从 SparkIAM metadata 契约中删除：metadata 不再包含可关闭 state/redirect 校验的键
        assertFalse(resolved.get().providerMetadata().containsKey("justauth-ignore-check-state"));
        assertFalse(resolved.get().providerMetadata().containsKey("justauth-ignore-check-redirect-uri"));
        assertEquals("true", resolved.get().providerMetadata().get(DefaultJustAuthOperations.META_PKCE));
        assertEquals("agent-id", resolved.get().providerMetadata().get(DefaultJustAuthOperations.META_AGENT_ID));
    }

    @Test
    void hidesConfigurationsWithMissingSecretsOrDisabledDirectories() {
        SocialProviderSnapshot missingSecret = configuration("{\"agentId\":\"agent-id\",\"enablePkce\":true}", null);
        when(socialProviderFacade.findEnabledByPublicId("spc_42")).thenReturn(Optional.of(missingSecret));
        assertFalse(repository.findByProviderId("spc_42").isPresent());
    }

    @Test
    void tenantEntrySecretResolutionFailurePropagates() {
        SocialProviderSnapshot configuration = configuration();
        IllegalStateException failure = new IllegalStateException("unavailable");
        when(socialProviderFacade.findEnabledByTenantId("tenant-a")).thenReturn(Collections.singletonList(configuration));
        when(socialLoginSecretResolver.resolveClientSecret(configuration.getClientSecretReference()))
                .thenThrow(failure);

        IllegalStateException thrown = assertThrows(IllegalStateException.class,
                () -> repository.findEnabledByTenantId("tenant-a"));

        assertSame(failure, thrown);
    }

    @Test
    void rejectsUnknownAdapterSettings() {
        SocialProviderSnapshot configuration = configuration("{\"redirectUri\":\"https://bad.example\"}");

        assertThrows(IllegalArgumentException.class, () -> repository.toProvider(configuration));
    }

    @Test
    void acceptsEmptyAdapterSettingsSerializedAsJsonString() {
        SocialProviderSnapshot configuration = configuration("\"{}\"");
        when(socialLoginSecretResolver.resolveClientSecret(configuration.getClientSecretReference()))
                .thenReturn("client-secret");
        when(socialCallbackUriFactory.interactionCallbackUri())
                .thenReturn("https://iam.example.test/oauth/interactions/social/callback");

        SocialLoginProvider provider = repository.toProvider(configuration);

        assertEquals("false", provider.providerMetadata().get(DefaultJustAuthOperations.META_PKCE));
        assertFalse(provider.providerMetadata().containsKey(DefaultJustAuthOperations.META_AGENT_ID));
    }

    @Test
    void acceptsEmptyAdapterSettingsWithoutParsing() {
        ObjectMapper objectMapper = mock(ObjectMapper.class);
        ApolloSocialLoginProviderRepository emptySettingsRepository = new ApolloSocialLoginProviderRepository(
                socialProviderFacade, socialLoginSecretResolver, socialCallbackUriFactory, objectMapper);
        SocialProviderSnapshot configuration = configuration("{}");
        when(socialLoginSecretResolver.resolveClientSecret(configuration.getClientSecretReference()))
                .thenReturn("client-secret");
        when(socialCallbackUriFactory.interactionCallbackUri())
                .thenReturn("https://iam.example.test/oauth/interactions/social/callback");

        SocialLoginProvider provider = emptySettingsRepository.toProvider(configuration);

        assertEquals("false", provider.providerMetadata().get(DefaultJustAuthOperations.META_PKCE));
        assertFalse(provider.providerMetadata().containsKey(DefaultJustAuthOperations.META_AGENT_ID));
        verifyNoInteractions(objectMapper);
    }

    private SocialProviderSnapshot configuration() {
        return configuration("{\"agentId\":\"agent-id\",\"enablePkce\":true}");
    }

    private SocialProviderSnapshot configuration(String adapterSettings) {
        return configuration(adapterSettings, "nacos:apollo-oauth-social-secret-spc_42.yaml#client-secret");
    }

    private SocialProviderSnapshot configuration(String adapterSettings, String clientSecretReference) {
        return new SocialProviderSnapshot(42L, "tenant-a", "spc_42", null, "Tenant Gitee", null,
                null, "JUSTAUTH", "gitee", "client-id", clientSecretReference, null, adapterSettings, null);
    }
}
