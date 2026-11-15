package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import java.util.Collections;
import com.github.sparkzxl.oauth.administration.shared.contract.scope.ScopePolicyQuery;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

/** Discovery 展示降级不等于授权允许，沿用框架默认元数据契约。 */
class ApolloDiscoveryScopeProviderTest {
    private final ScopePolicyQuery query = mock(ScopePolicyQuery.class);
    private final ApolloDiscoveryScopeProvider provider = new ApolloDiscoveryScopeProvider(query);

    @Test
    void returnsConfiguredScopes() {
        when(query.listDiscoveryEnabledScopeCodes()).thenReturn(Collections.singleton("profile"));
        assertThat(provider.discoveryScopes()).containsExactly("profile");
    }

    @Test
    void missingScopesRemainEmpty() {
        when(query.listDiscoveryEnabledScopeCodes()).thenReturn(Collections.emptySet());
        assertThat(provider.discoveryScopes()).isEmpty();
    }

    @Test
    void metadataSourceFailureKeepsExistingFrameworkFallbackSignal() {
        when(query.listDiscoveryEnabledScopeCodes()).thenThrow(new IllegalStateException("unavailable"));
        assertThat(provider.discoveryScopes()).isNull();
    }
}
