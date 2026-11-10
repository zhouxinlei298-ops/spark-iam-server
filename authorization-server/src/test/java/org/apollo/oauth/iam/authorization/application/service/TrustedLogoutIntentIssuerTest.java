package org.apollo.oauth.iam.authorization.application.service;

import org.apollo.oauth.bootstrap.config.TrustedLogoutIntentProperties;
import com.github.sparkzxl.iam.core.oauth2.LogoutConfirmationPolicy;
import com.github.sparkzxl.iam.server.client.RegisteredClient;
import com.github.sparkzxl.iam.server.client.RegisteredClientRepository;
import com.github.sparkzxl.iam.server.logout.InMemoryTrustedLogoutIntentStore;
import com.github.sparkzxl.iam.spring.web.server.configuration.AuthorizationServerWebSettings;
import com.github.sparkzxl.iam.spring.web.server.logout.LogoutSsoSession;
import com.github.sparkzxl.iam.spring.web.server.logout.LogoutSsoSessionResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.Collections;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 签发服务契约：服务凭据、SSO、客户端登记与回调校验。
  *
 * @author zhouxinlei
 * @since 2026-11-09
 */
class TrustedLogoutIntentIssuerTest {

    private static final String TOKEN = "0123456789abcdef0123456789abcdef";
    private static final String CALLBACK = "https://rp.example.com/cb";

    private final InMemoryTrustedLogoutIntentStore store = new InMemoryTrustedLogoutIntentStore();
    private final TrustedLogoutIntentProperties properties = new TrustedLogoutIntentProperties();

    @BeforeEach
    void setUp() {
        properties.setEnabled(true);
        properties.setServiceToken(TOKEN);
    }

    @SuppressWarnings("unchecked")
    private TrustedLogoutIntentIssuer issuer(LogoutSsoSessionResolver resolver,
                                             RegisteredClientRepository clients) {
        ObjectProvider<AuthorizationServerWebSettings> settings = mock(ObjectProvider.class);
        when(settings.getIfAvailable()).thenReturn(null);
        return new TrustedLogoutIntentIssuer(store, clients, resolver, settings, properties);
    }

    private static LogoutSsoSession sso() {
        return new LogoutSsoSession("sso-1", "generation-1", "https://issuer.example",
                "subject-1", "tenant-1");
    }

    private static RegisteredClient client() {
        return RegisteredClient.builder("rp").postLogoutRedirectUris(Collections.singleton(CALLBACK))
                .logoutConfirmationPolicy(LogoutConfirmationPolicy.TRUSTED_INTENT_ALLOWED).build();
    }

    @Test
    void issuesIntentForValidRequest() {
        TrustedLogoutIntentIssuer issuer = issuer(req -> Optional.of(sso()), id -> client());

        String intentId = issuer.issue(new MockHttpServletRequest(), "Bearer " + TOKEN, "rp",
                "state", CALLBACK, "http://localhost/oauth/logout?client_id=rp&state=state");

        assertNotNull(intentId);
        assertTrue(store.find(intentId, java.time.Instant.now()).isPresent());
    }

    @Test
    void rejectsMissingOrWrongToken() {
        TrustedLogoutIntentIssuer issuer = issuer(req -> Optional.of(sso()), id -> client());

        assertThrows(IllegalArgumentException.class, () -> issuer.issue(new MockHttpServletRequest(),
                null, "rp", "state", CALLBACK, "http://localhost/oauth/logout"));
        assertThrows(IllegalArgumentException.class, () -> issuer.issue(new MockHttpServletRequest(),
                "Bearer wrong-token-that-is-long-enough-123456", "rp", "state", CALLBACK,
                "http://localhost/oauth/logout"));
    }

    @Test
    void rejectsShortConfiguredToken() {
        properties.setServiceToken("short");
        TrustedLogoutIntentIssuer issuer = issuer(req -> Optional.of(sso()), id -> client());

        assertThrows(IllegalStateException.class, () -> issuer.issue(new MockHttpServletRequest(),
                "Bearer short", "rp", "state", CALLBACK, "http://localhost/oauth/logout"));
    }

    @Test
    void rejectsMissingSsoUnknownClientAndUnregisteredCallback() {
        TrustedLogoutIntentIssuer noSso = issuer(req -> Optional.empty(), id -> client());
        assertThrows(IllegalArgumentException.class, () -> noSso.issue(new MockHttpServletRequest(),
                "Bearer " + TOKEN, "rp", "state", CALLBACK, "http://localhost/oauth/logout"));

        TrustedLogoutIntentIssuer unknown = issuer(req -> Optional.of(sso()), id -> {
            throw new IllegalArgumentException("unknown");
        });
        assertThrows(IllegalArgumentException.class, () -> unknown.issue(new MockHttpServletRequest(),
                "Bearer " + TOKEN, "rp", "state", CALLBACK, "http://localhost/oauth/logout"));

        TrustedLogoutIntentIssuer wrongCallback = issuer(req -> Optional.of(sso()), id -> client());
        assertThrows(IllegalArgumentException.class, () -> wrongCallback.issue(new MockHttpServletRequest(),
                "Bearer " + TOKEN, "rp", "state", "https://evil.example/cb",
                "http://localhost/oauth/logout"));
    }
}
