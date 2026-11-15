package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import com.alibaba.cloud.nacos.NacosConfigManager;
import com.alibaba.nacos.api.config.ConfigService;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.properties.SocialLoginNacosSecretProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Nacos社交登录密钥Store测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@ExtendWith(MockitoExtension.class)
class NacosSocialLoginSecretStoreTest {

    @Mock
    private NacosConfigManager nacosConfigManager;

    private ConfigService configService;
    private NacosSocialLoginSecretStore secretStore;

    @BeforeEach
    void setUp() {
        configService = mock(ConfigService.class);
        when(nacosConfigManager.getConfigService()).thenReturn(configService);
        SocialLoginNacosSecretProperties properties = new SocialLoginNacosSecretProperties();
        properties.setEnabled(true);
        secretStore = new NacosSocialLoginSecretStore(nacosConfigManager, properties, com.github.sparkzxl.oauth.keyringtest.KeyringTestSupport.socialCipher());
    }

    @Test
    void storesOnlyEncryptedContentAndResolvesItFromTheExpectedReference() throws Exception {
        String clientSecret = "super-secret-value";
        ArgumentCaptor<String> content = ArgumentCaptor.forClass(String.class);
        when(configService.publishConfig(eq("apollo-oauth-social-secret-spc_42.yaml"),
                eq("APOLLO_SOCIAL_LOGIN_SECRET"), content.capture(), eq("yaml"))).thenReturn(true);

        String reference = secretStore.storeClientSecret("spc_42", clientSecret);

        assertEquals("nacos:apollo-oauth-social-secret-spc_42.yaml#client-secret", reference);
        assertFalse(content.getValue().contains(clientSecret));
        when(configService.getConfig(eq("apollo-oauth-social-secret-spc_42.yaml"),
                eq("APOLLO_SOCIAL_LOGIN_SECRET"), eq(3000L))).thenReturn(content.getValue());

        assertEquals(clientSecret, secretStore.resolveClientSecret(reference).orElseThrow(AssertionError::new));
        verify(configService).getConfig(eq("apollo-oauth-social-secret-spc_42.yaml"),
                eq("APOLLO_SOCIAL_LOGIN_SECRET"), eq(3000L));
    }

    @Test
    void rejectsReferencesOutsideTheDedicatedNacosDataIdNamespace() {
        assertThrows(IllegalArgumentException.class,
                () -> secretStore.resolveClientSecret("nacos:application.yaml#client-secret"));
    }

    @Test
    void rejectsWritesWhenTheSecretStoreIsDisabled() {
        SocialLoginNacosSecretProperties properties = new SocialLoginNacosSecretProperties();
        NacosSocialLoginSecretStore disabledStore = new NacosSocialLoginSecretStore(nacosConfigManager, properties, com.github.sparkzxl.oauth.keyringtest.KeyringTestSupport.socialCipher());

        assertThrows(IllegalStateException.class, () -> disabledStore.storeClientSecret("spc_42", "secret"));
    }

    @Test
    void springUsesTheNacosManagerConstructorForInjection() {
        NacosConfigManager nacosConfigManager = mock(NacosConfigManager.class);
        when(nacosConfigManager.getConfigService()).thenReturn(configService);
        SocialLoginNacosSecretProperties properties = new SocialLoginNacosSecretProperties();
        properties.setEnabled(true);

        new ApplicationContextRunner()
                .withUserConfiguration(SecretStoreConfiguration.class)
                .withBean(com.github.sparkzxl.security.keyring.api.SocialSecretStoreCipher.class, com.github.sparkzxl.oauth.keyringtest.KeyringTestSupport::socialCipher)
                .withBean(NacosConfigManager.class, () -> nacosConfigManager)
                .withBean(SocialLoginNacosSecretProperties.class, () -> properties)
                .run(context -> assertThat(context).hasSingleBean(NacosSocialLoginSecretStore.class));
    }

    /**
     * 密钥Store配置。
     *
     * @author zhouxinlei
     * @since 2026-10-08
     */
    @Configuration
    @Import(NacosSocialLoginSecretStore.class)
    static class SecretStoreConfiguration {
    }
}
