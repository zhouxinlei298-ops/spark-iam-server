package com.github.sparkzxl.oauth.iam.authorization.infrastructure;

import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import com.github.sparkzxl.iam.spring.web.sso.SsoSessionCookieService;
import com.github.sparkzxl.iam.spring.web.sso.SsoSessionCookieSettings;
import com.github.sparkzxl.iam.sso.SsoSession;
import com.github.sparkzxl.iam.sso.SsoSessionService;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link SsoSessionEffect} 单元测试，覆盖补偿性提交语义。
 *
 * @author zhouxinlei
 * @since 2026-08-07
 */
@ExtendWith(MockitoExtension.class)
class SsoSessionEffectTest {

    private static final String COOKIE_NAME = "sso_session";

    @Mock
    private SsoSessionService ssoSessionService;
    @Mock
    private HttpServletRequest request;
    @Mock
    private HttpServletResponse response;

    private SsoSessionEffect effect;
    private AuthenticatedIdentity identity;

    @BeforeEach
    void setUp() {
        SsoSessionCookieService cookieService = new SsoSessionCookieService(
                new SsoSessionCookieSettings(COOKIE_NAME, false, "Lax"));
        effect = new SsoSessionEffect(serviceProvider(ssoSessionService), serviceProvider(cookieService));
        identity = new AuthenticatedIdentity(
                new IdentityPrincipal("subject-1", null, null, null, "tenant-1", null),
                java.util.Collections.emptySet(), null, null);
    }

    private static <T> ObjectProvider<T> serviceProvider(T value) {
        @SuppressWarnings("unchecked")
        ObjectProvider<T> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(value);
        return provider;
    }

    private SsoSession session(String id) {
        return new SsoSession(id, identity, Instant.now(), Instant.now(),
                Instant.now().plusSeconds(3600), Instant.now().plusSeconds(7200));
    }

    @Test
    void applyCreateCreatesSessionAndWritesCookie() {
        SsoSession session = session("new-session");
        when(ssoSessionService.create(identity, null, null)).thenReturn(session);

        effect.applyCreate(response, identity);
        verify(response).addHeader(eq("Set-Cookie"), anyString());
    }

    @Test
    void applyCreateUsesServerValidatedRememberMeLifetime() {
        SsoSession session = session("persistent-session");
        Duration lifetime = Duration.ofDays(30);
        when(ssoSessionService.create(identity, null, lifetime)).thenReturn(session);

        effect.applyCreate(response, identity, lifetime);
        verify(response).addHeader(eq("Set-Cookie"), anyString());
        verify(ssoSessionService, never()).create(identity);
    }

    @Test
    void applyCreateRevokesOnCookieWriteFailure() {
        SsoSession session = session("compensated-session");
        when(ssoSessionService.create(identity, null, null)).thenReturn(session);
        doThrow(new RuntimeException("cookie write failed"))
                .when(response).addHeader(eq("Set-Cookie"), anyString());

        assertThrows(RuntimeException.class,
                () -> effect.applyCreate(response, identity));

        verify(ssoSessionService).revoke("compensated-session");
    }

    @Test
    void applyCreateSkipsSsoWhenIdentityIsNull() {
        effect.applyCreate(response, null);
        verify(ssoSessionService, never()).create(any());
    }

    @Test
    void applyCreateSkipsSsoWhenServicesInactive() {
        SsoSessionEffect inactive = new SsoSessionEffect(
                serviceProvider(null), serviceProvider(null));
        inactive.applyCreate(response, identity);
    }

    @Test
    void applyRotateRotatesExistingSession() {
        SsoSession rotated = session("rotated-session");
        when(request.getCookies()).thenReturn(new Cookie[]{new Cookie(COOKIE_NAME, "old-session")});
        when(ssoSessionService.rotate("old-session", identity)).thenReturn(Optional.of(rotated));

        effect.applyRotate(request, response, identity);
        verify(response).addHeader(eq("Set-Cookie"), anyString());
        verify(ssoSessionService, never()).create(any());
    }

    @Test
    void applyRotateWithRememberMeReplacesSameSubjectSession() {
        SsoSession current = session("old-session");
        SsoSession created = session("persistent-session");
        when(request.getCookies()).thenReturn(new Cookie[]{new Cookie(COOKIE_NAME, "old-session")});
        when(ssoSessionService.resolve("old-session")).thenReturn(Optional.of(current));
        when(ssoSessionService.create(identity, Duration.ofDays(30))).thenReturn(created);

        effect.applyRotate(request, response, identity, Duration.ofDays(30));
        verify(ssoSessionService).revoke("old-session");
        verify(ssoSessionService, never()).rotate(anyString(), any());
        verify(response).addHeader(eq("Set-Cookie"), anyString());
    }

    @Test
    void applyRotateWithRememberMeDoesNotRevokeAnotherSubjectSession() {
        AuthenticatedIdentity otherSubject = new AuthenticatedIdentity(
                new IdentityPrincipal("subject-2", null, null, null, "tenant-1", null),
                java.util.Collections.emptySet(), null, null);
        SsoSession current = new SsoSession("old-session", otherSubject, Instant.now(), Instant.now(),
                Instant.now().plusSeconds(3600), Instant.now().plusSeconds(7200));
        SsoSession created = session("persistent-session");
        when(request.getCookies()).thenReturn(new Cookie[]{new Cookie(COOKIE_NAME, "old-session")});
        when(ssoSessionService.resolve("old-session")).thenReturn(Optional.of(current));
        when(ssoSessionService.create(identity, Duration.ofDays(30))).thenReturn(created);

        effect.applyRotate(request, response, identity, Duration.ofDays(30));
        verify(ssoSessionService, never()).revoke("old-session");
        verify(response).addHeader(eq("Set-Cookie"), anyString());
    }

    @Test
    void applyRotateWithRememberMeDoesNotRevokeSameSubjectFromAnotherTenant() {
        AuthenticatedIdentity anotherTenantIdentity = new AuthenticatedIdentity(
                new IdentityPrincipal("subject-1", null, null, null, "tenant-2", null),
                java.util.Collections.emptySet(), null, null);
        SsoSession current = new SsoSession("old-session", anotherTenantIdentity, Instant.now(), Instant.now(),
                Instant.now().plusSeconds(3600), Instant.now().plusSeconds(7200));
        SsoSession created = session("persistent-session");
        when(request.getCookies()).thenReturn(new Cookie[]{new Cookie(COOKIE_NAME, "old-session")});
        when(ssoSessionService.resolve("old-session")).thenReturn(Optional.of(current));
        when(ssoSessionService.create(identity, Duration.ofDays(30))).thenReturn(created);

        effect.applyRotate(request, response, identity, Duration.ofDays(30));
        verify(ssoSessionService, never()).revoke("old-session");
        verify(response).addHeader(eq("Set-Cookie"), anyString());
    }

    @Test
    void applyRotateFallsBackToCreateWhenNoExistingSession() {
        SsoSession created = session("fallback-session");
        when(request.getCookies()).thenReturn(null);
        when(ssoSessionService.create(identity)).thenReturn(created);

        effect.applyRotate(request, response, identity);
        verify(response).addHeader(eq("Set-Cookie"), anyString());
    }

    @Test
    void applyRotateRevokesRotatedSessionOnCookieWriteFailure() {
        SsoSession rotated = session("rotated-failed");
        when(request.getCookies()).thenReturn(new Cookie[]{new Cookie(COOKIE_NAME, "old-session")});
        when(ssoSessionService.rotate("old-session", identity)).thenReturn(Optional.of(rotated));
        doThrow(new RuntimeException("cookie write failed"))
                .when(response).addHeader(eq("Set-Cookie"), anyString());

        assertThrows(RuntimeException.class,
                () -> effect.applyRotate(request, response, identity));

        verify(ssoSessionService).revoke("rotated-failed");
    }

    @Test
    void applyRotateRevokesCreatedSessionOnCookieWriteFailure() {
        SsoSession created = session("fallback-failed");
        when(request.getCookies()).thenReturn(null);
        when(ssoSessionService.create(identity)).thenReturn(created);
        doThrow(new RuntimeException("cookie write failed"))
                .when(response).addHeader(eq("Set-Cookie"), anyString());

        assertThrows(RuntimeException.class,
                () -> effect.applyRotate(request, response, identity));

        verify(ssoSessionService).revoke("fallback-failed");
    }
}
