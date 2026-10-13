package org.apollo.oauth.iam.federation.social.login.application.service;

import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import com.github.sparkzxl.iam.server.token.AccessToken;
import com.github.sparkzxl.iam.server.token.Authorization;
import com.github.sparkzxl.iam.server.token.AuthorizationService;
import com.github.sparkzxl.iam.server.token.AuthorizationTokenType;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Optional;
import org.apollo.oauth.administration.api.authentication.TokenUserInfoResult;
import org.apollo.oauth.administration.shared.contract.identity.UserProfileQuery;
import org.apollo.oauth.administration.shared.contract.identity.UserProfileSnapshot;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

/**
 * 令牌用户信息Compatibility服务实现测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@ExtendWith(MockitoExtension.class)
class TokenUserInfoCompatibilityServiceImplTest {

    @Mock
    private AuthorizationService authorizationService;
    @Mock
    private UserProfileQuery userProfileQuery;

    @Test
    void resolvesUserInfoFromAnActiveAuthorization() {
        IdentityPrincipal principal = new IdentityPrincipal("42", "alice", "Alice", "alice@example.com",
                "tenant-a", Collections.emptyMap());
        AuthenticatedIdentity identity = new AuthenticatedIdentity(principal, Collections.emptySet(), Instant.now(),
                Collections.emptyMap());
        AccessToken accessToken = new AccessToken("access-token", Instant.now().minusSeconds(10),
                Instant.now().plusSeconds(300), false, null);
        Authorization authorization = new Authorization("auth-1", "family-1", "server-client", "42", identity,
                null, Collections.emptySet(), accessToken, null, Instant.now(), Collections.emptyMap());
        UserProfileSnapshot detail = new UserProfileSnapshot("42", null, null, null, null, null,
                "alice", "Alice", null, null, null, null, null, null, null, null, null, Boolean.TRUE,
                null, null, null, null, new LinkedHashMap<String, Object>());
        when(authorizationService.findByToken("access-token", AuthorizationTokenType.ACCESS_TOKEN))
                .thenReturn(Optional.of(authorization));
        when(userProfileQuery.findByUsername("tenant-a", "alice")).thenReturn(detail);

        TokenUserInfoResult response = service().userinfo("access-token");

        assertEquals("42", response.getId());
        assertEquals("alice", response.getUsername());
        assertEquals("Alice", response.getName());
    }

    private TokenUserInfoCompatibilityServiceImpl service() {
        return new TokenUserInfoCompatibilityServiceImpl(authorizationService, userProfileQuery);
    }
}
