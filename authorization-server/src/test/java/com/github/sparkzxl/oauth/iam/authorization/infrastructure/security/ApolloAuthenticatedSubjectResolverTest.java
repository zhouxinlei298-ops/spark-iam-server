package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import com.github.sparkzxl.core.constant.BaseContextConstants;
import com.github.sparkzxl.iam.core.context.OauthContext;
import com.github.sparkzxl.iam.core.context.OauthContextHolder;
import com.github.sparkzxl.iam.core.context.TenantId;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import java.time.Instant;
import java.util.Collections;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.AuthenticatedSubject;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.ApolloUserDetailsService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * ApolloAuthenticated主体解析器测试。
 *
 * @author zhouxinlei
 * @since 2026-09-12
 */
@ExtendWith(MockitoExtension.class)
class ApolloAuthenticatedSubjectResolverTest {

    @Mock
    private ApolloUserDetailsService userDetailsService;

    @AfterEach
    void clearContext() {
        OauthContextHolder.clear();
    }

    @Test
    void failsClosedWithoutTrustedContext() {
        assertThatIllegalStateException().isThrownBy(() -> resolver().currentSubject())
                .withMessage("Authenticated request context is required");

        verify(userDetailsService, never()).loadBySubject(org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void failsClosedWhenContextIsIncomplete() {
        OauthContextHolder.bindDirect(OauthContext.of("client-a", OauthContext.Source.AUTHENTICATED_IDENTITY)
                .withTenantId(TenantId.of("tenant-a")));

        assertThatIllegalStateException().isThrownBy(() -> resolver().currentSubject())
                .withMessage("Authenticated request context is incomplete");
    }

    @Test
    void failsClosedWhenSubjectIsNotNumeric() {
        bind("tenant-a", "alice", "client-a");
        when(userDetailsService.loadBySubject("alice")).thenReturn(identity("alice", "tenant-a"));

        assertThatIllegalStateException().isThrownBy(() -> resolver().currentSubject())
                .withMessage("Authenticated subject is invalid");
    }

    @Test
    void failsClosedWhenTrustedIdentityIsUnavailable() {
        bind("tenant-a", "42", "client-a");
        when(userDetailsService.loadBySubject("42")).thenReturn(null);

        assertThatIllegalStateException().isThrownBy(() -> resolver().currentSubject())
                .withMessage("Authenticated subject is unavailable");
    }

    @Test
    void resolvesTenantClientAndIdentityFromTrustedContext() {
        bind("tenant-a", "42", "client-a");
        when(userDetailsService.loadBySubject("42")).thenReturn(identity("42", "tenant-a"));

        AuthenticatedSubject subject = resolver().currentSubject();

        assertThat(subject.userId()).isEqualTo(42L);
        assertThat(subject.tenantId()).isEqualTo("tenant-a");
        assertThat(subject.clientId()).isEqualTo("client-a");
        assertThat(subject.username()).isEqualTo("alice");
        assertThat(subject.displayName()).isEqualTo("Alice");
        assertThat(subject.accountName()).isEqualTo("alice");
    }

    private ApolloAuthenticatedSubjectResolver resolver() {
        return new ApolloAuthenticatedSubjectResolver(userDetailsService);
    }

    private static void bind(String tenantId, String subject, String clientId) {
        OauthContextHolder.bindDirect(OauthContext.of(clientId, OauthContext.Source.AUTHENTICATED_IDENTITY)
                .withTenantId(TenantId.of(tenantId))
                .withAttribute(BaseContextConstants.JWT_KEY_USER_ID, subject)
                .withAttribute(BaseContextConstants.JWT_KEY_ACCOUNT, "alice"));
    }

    private static AuthenticatedIdentity identity(String subject, String tenantId) {
        return new AuthenticatedIdentity(new IdentityPrincipal(subject, "alice", "Alice", null, tenantId,
                Collections.emptyMap()), Collections.emptySet(), Instant.now(), Collections.emptyMap());
    }
}
