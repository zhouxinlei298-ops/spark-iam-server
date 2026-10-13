package org.apollo.oauth.iam.federation.social.login.application.service;

import com.github.sparkzxl.iam.spring.web.server.configuration.AuthorizationServerWebSettings;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 社交回调URI工厂测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
class SocialCallbackUriFactoryTest {

    @Test
    void derivesTheFixedCallbackFromTheHttpsIssuer() {
        SocialCallbackUriFactory factory =
                new SocialCallbackUriFactory(webSettings("https://iam.example.com/"));

        assertEquals("https://iam.example.com/oauth/interactions/social/callback", factory.interactionCallbackUri());
    }

    @Test
    void rejectsNonHttpsNonLocalhostIssuer() {
        assertThrows(IllegalStateException.class,
                () -> new SocialCallbackUriFactory(webSettings("http://iam.example.com")).interactionCallbackUri());
    }

    private AuthorizationServerWebSettings webSettings(String issuer) {
        return AuthorizationServerWebSettings.builder()
                .issuer(issuer)
                .build();
    }
}
