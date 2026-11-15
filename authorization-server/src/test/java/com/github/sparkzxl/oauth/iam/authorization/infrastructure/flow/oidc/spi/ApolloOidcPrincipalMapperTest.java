package com.github.sparkzxl.oauth.iam.authorization.infrastructure.flow.oidc.spi;

import com.github.sparkzxl.iam.core.extension.PrincipalMappingException;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import com.github.sparkzxl.iam.server.user.UserIdentityNotFoundException;
import java.time.Instant;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.ApolloUserDetailsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * ApolloOIDC主体Mapper测试。
 *
 * @author zhouxinlei
 * @since 2026-08-30
 */
@ExtendWith(MockitoExtension.class)
class ApolloOidcPrincipalMapperTest {

    @Mock
    private ApolloUserDetailsService userDetailsService;

    private ApolloOidcPrincipalMapper mapper;

    @BeforeEach
    void setUp() {
        mapper = new ApolloOidcPrincipalMapper(userDetailsService);
    }

    @Test
    void mapsOnlyTheVerifiedSubjectToLocalIdentity() {
        AuthenticatedIdentity identity = identity();
        Map<String, Object> claims = new HashMap<>();
        claims.put("preferred_username", "alice");
        when(userDetailsService.loadBySubject("external-subject")).thenReturn(identity);

        IdentityPrincipal result = mapper.map("generic-oidc", "external-subject", claims);

        assertSame(identity.principal(), result);
        verify(userDetailsService).loadBySubject("external-subject");
        verifyNoMoreInteractions(userDetailsService);
    }

    @Test
    void supportsSubjectLookupWhenThereAreNoVerifiedClaims() {
        AuthenticatedIdentity identity = identity();
        when(userDetailsService.loadBySubject("external-subject")).thenReturn(identity);

        assertSame(identity.principal(), mapper.map("generic-oidc",
                "external-subject", Collections.emptyMap()));
    }

    @Test
    void doesNotApplyWhenOnlyAnUntrustedUsernameClaimExists() {
        assertFalse(mapper.supports("generic-oidc", " ",
                Collections.singletonMap("preferred_username", "alice")));
        verify(userDetailsService, never()).loadBySubject(" ");
        verifyNoMoreInteractions(userDetailsService);
    }

    @Test
    void failsClosedWhenTheVerifiedSubjectIsUnknown() {
        when(userDetailsService.loadBySubject("unknown-subject")).thenThrow(
                new UserIdentityNotFoundException(UserIdentityNotFoundException.Reason.USER_NOT_FOUND));

        PrincipalMappingException exception = assertThrows(PrincipalMappingException.class,
                () -> mapper.map("generic-oidc", "unknown-subject", Collections.emptyMap()));

        assertSame(PrincipalMappingException.Reason.LOCAL_PRINCIPAL_NOT_FOUND, exception.reason());
    }

    @Test
    void supportsAVerifiedSubject() {
        assertTrue(mapper.supports("generic-oidc", "external-subject", Collections.emptyMap()));
    }

    private AuthenticatedIdentity identity() {
        IdentityPrincipal principal = new IdentityPrincipal("42", "alice", "Alice", null,
                "tenant-a", Collections.emptyMap());
        return new AuthenticatedIdentity(principal, Collections.emptySet(), Instant.now(),
                Collections.emptyMap());
    }
}
