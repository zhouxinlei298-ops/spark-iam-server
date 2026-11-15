package com.github.sparkzxl.oauth.iam.authorization.infrastructure.flow.oauth2.spi;

import com.github.sparkzxl.iam.core.extension.PrincipalMappingException;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import com.github.sparkzxl.iam.oauth2.client.userinfo.OAuth2UserProfile;
import com.github.sparkzxl.iam.server.user.UserIdentityNotFoundException;
import java.time.Instant;
import java.util.Collections;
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
 * ApolloO认证2主体Mapper测试。
 *
 * @author zhouxinlei
 * @since 2026-08-30
 */
@ExtendWith(MockitoExtension.class)
class ApolloOAuth2PrincipalMapperTest {

    @Mock
    private ApolloUserDetailsService userDetailsService;

    private ApolloOAuth2PrincipalMapper mapper;

    @BeforeEach
    void setUp() {
        mapper = new ApolloOAuth2PrincipalMapper(userDetailsService);
    }

    @Test
    void mapsOnlyTheRemoteSubjectToLocalIdentity() {
        AuthenticatedIdentity identity = identity();
        when(userDetailsService.loadBySubject("remote-subject")).thenReturn(identity);

        IdentityPrincipal result = mapper.map("generic-oauth2",
                profile("remote-subject", "alice"));

        assertSame(identity.principal(), result);
        verify(userDetailsService).loadBySubject("remote-subject");
        verifyNoMoreInteractions(userDetailsService);
    }

    @Test
    void doesNotApplyWhenOnlyAnUntrustedUsernameExists() {
        assertFalse(mapper.supports("generic-oauth2", profile(null, "alice")));
        verify(userDetailsService, never()).loadBySubject(null);
        verifyNoMoreInteractions(userDetailsService);
    }

    @Test
    void doesNotApplyForAMissingProfile() {
        assertFalse(mapper.supports("generic-oauth2", null));
        verifyNoMoreInteractions(userDetailsService);
    }

    @Test
    void failsClosedWhenTheRemoteSubjectIsUnknown() {
        when(userDetailsService.loadBySubject("unknown-subject")).thenThrow(
                new UserIdentityNotFoundException(UserIdentityNotFoundException.Reason.USER_NOT_FOUND));

        PrincipalMappingException exception = assertThrows(PrincipalMappingException.class,
                () -> mapper.map("generic-oauth2", profile("unknown-subject", "alice")));

        assertSame(PrincipalMappingException.Reason.LOCAL_PRINCIPAL_NOT_FOUND, exception.reason());
    }

    @Test
    void supportsAProfileWithASubject() {
        assertTrue(mapper.supports("generic-oauth2", profile("remote-subject", "alice")));
    }

    private OAuth2UserProfile profile(String subject, String username) {
        return new OAuth2UserProfile("generic-oauth2", subject, username, username,
                null, null, Collections.emptyMap());
    }

    private AuthenticatedIdentity identity() {
        IdentityPrincipal principal = new IdentityPrincipal("42", "alice", "Alice", null,
                "tenant-a", Collections.emptyMap());
        return new AuthenticatedIdentity(principal, Collections.emptySet(), Instant.now(),
                Collections.emptyMap());
    }
}
