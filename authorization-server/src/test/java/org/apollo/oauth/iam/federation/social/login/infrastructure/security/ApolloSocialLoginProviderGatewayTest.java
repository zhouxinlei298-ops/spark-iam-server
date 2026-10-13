package org.apollo.oauth.iam.federation.social.login.infrastructure.security;

import com.github.sparkzxl.iam.social.adapter.SocialLoginAdapterResult;
import com.github.sparkzxl.iam.social.adapter.SocialLoginProviderAdapter;
import com.github.sparkzxl.iam.social.authorization.SocialAuthorizationTransaction;
import com.github.sparkzxl.iam.social.authorization.ValidatedSocialCallback;
import com.github.sparkzxl.iam.social.error.SocialLoginException;
import com.github.sparkzxl.iam.social.flow.model.SocialLoginResult;
import com.github.sparkzxl.iam.social.profile.SocialUserProfile;
import com.github.sparkzxl.iam.social.provider.SocialLoginProvider;
import java.net.URI;
import java.util.Collections;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Apollo社交登录提供方Gateway测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
class ApolloSocialLoginProviderGatewayTest {

    private final SocialLoginProviderAdapter adapter = mock(SocialLoginProviderAdapter.class);
    private final SocialLoginProvider provider = new SocialLoginProvider("gitee", "Gitee", null, null, null);
    private final ApolloSocialLoginProviderGateway gateway =
            new ApolloSocialLoginProviderGateway(Collections.singletonList(adapter));

    @Test
    void delegatesAuthorizationAndCallbackToConfiguredAdapter() {
        SocialAuthorizationTransaction transaction = new SocialAuthorizationTransaction(provider,
                "framework-state", URI.create("https://app.example/callback"),
                Collections.singleton("read:user"), java.time.Instant.now().plusSeconds(300));
        ValidatedSocialCallback callback = new ValidatedSocialCallback(provider, "framework-state",
                "provider-code", null, null, URI.create("https://app.example/callback"), Collections.emptyMap());
        SocialUserProfile profile = new SocialUserProfile("gitee", "provider-user", "alice", "Alice",
                "alice@example.test", null, Collections.emptyMap());
        when(adapter.supports(provider)).thenReturn(true);
        when(adapter.beginAuthorization(transaction)).thenReturn("https://provider.example/authorize");
        when(adapter.completeAuthorization(callback)).thenReturn(new SocialLoginAdapterResult(null, profile));

        assertEquals("https://provider.example/authorize", gateway.beginAuthorization(transaction));
        SocialLoginResult result = gateway.completeAuthorization(callback);

        assertEquals("gitee", result.provider().providerId());
        assertEquals("provider-user", result.profile().providerUserId());
        verify(adapter, times(2)).supports(provider);
        verify(adapter, times(1)).beginAuthorization(transaction);
        verify(adapter, times(1)).completeAuthorization(callback);
    }

    @Test
    void rejectsProvidersWithoutAnAdapter() {
        when(adapter.supports(provider)).thenReturn(false);

        assertThrows(SocialLoginException.class, () -> gateway.completeAuthorization(
                new ValidatedSocialCallback(provider, "framework-state", "provider-code", null, null,
                        URI.create("https://app.example/callback"), Collections.emptyMap())));
    }
}
