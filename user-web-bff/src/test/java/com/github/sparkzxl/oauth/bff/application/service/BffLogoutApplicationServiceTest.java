package com.github.sparkzxl.oauth.bff.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import com.github.sparkzxl.iam.bff.BffLogoutTransaction;
import com.github.sparkzxl.iam.oauth2.client.registration.OAuth2ClientRegistration;
import com.github.sparkzxl.iam.oidc.client.flow.OidcClientRegistration;
import com.github.sparkzxl.iam.oidc.client.flow.OidcClientRegistrationRepository;

import java.net.URI;
import java.time.Instant;
import java.util.Collections;
import java.util.Optional;
import javax.servlet.http.Cookie;

import com.github.sparkzxl.iam.bff.BffLogoutTransactionStore;
import com.github.sparkzxl.oauth.bff.infrastructure.security.ApolloWebBffAuthenticationFilter;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffProperties;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffSession;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffSessionCookieService;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffSessionStore;
import com.github.sparkzxl.oauth.bff.infrastructure.security.InMemoryBffLogoutTransactionStore;
import com.github.sparkzxl.oauth.bff.interfaces.controller.BffLogoutController;
import com.github.sparkzxl.oauth.sharedkernel.deployment.DeploymentContract;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * 验证退出先终止本地会话，回调只消费浏览器绑定的独立状态且不生成结果凭据。
 *
 * @author zhouxinlei
 * @since 2026-10-09
 */
class BffLogoutApplicationServiceTest {

    private static final URI SIGNED_OUT_URI = URI.create("https://web.example.com/signed-out");
    private static final URI MASTER_SIGNED_OUT_URI =
            URI.create("https://web.example.com/tenant/master/signed-out");
    private final BffProperties properties = new BffProperties();
    private final BffSessionStore sessions = mock(BffSessionStore.class);
    private final BffLogoutTransactionStore transactions = mock(BffLogoutTransactionStore.class);
    private final InMemoryBffLogoutTransactionStore storedStates = new InMemoryBffLogoutTransactionStore();
    private final OidcClientRegistrationRepository registrations = mock(OidcClientRegistrationRepository.class);
    private final BffSessionTokenRevocationSupport revocation = mock(BffSessionTokenRevocationSupport.class);
    private BffLogoutApplicationService service;
    private BffSession session;
    private BffSession sessionWithoutIdToken;

    @BeforeEach
    void setup() {
        doAnswer(call -> {
            storedStates.saveIfAbsent(call.getArgument(0), call.getArgument(1));
            return null;
        }).when(transactions).saveIfAbsent(any(BffLogoutTransaction.class), any());
        when(transactions.consume(anyString(), anyString(), any())).thenAnswer(call ->
                storedStates.consume(call.getArgument(0), call.getArgument(1), call.getArgument(2)));
        properties.setCookieSecure(false);
        properties.setCookieName("BFF_LOCAL");
        DeploymentContract contract = new DeploymentContract("https://web.example.com", "http://127.0.0.1:8701",
                "https://web.example.com/api");
        BffSessionCookieService cookies = new BffSessionCookieService(properties, null, null);
        BffSessionApplicationService sessionService = new BffSessionApplicationService(sessions, cookies,
                revocation, null, new BffResponseAssembler(properties, null, null, contract),
                mock(TenantSwitchApplicationService.class), null);
        service = new BffLogoutApplicationService(properties, transactions, sessionService, registrations, contract);
        session = new BffSession("session", new AuthenticatedIdentity(new IdentityPrincipal("user", "alice", "Alice",
                null, "tenant", Collections.emptyMap()), Collections.emptySet(), Instant.now(), Collections.emptyMap()),
                "rp", "csrf", "access", "refresh", "Bearer", Instant.now().plusSeconds(60), Collections.emptySet(),
                Instant.now().plusSeconds(60), "tenant");
        sessionWithoutIdToken = session;
        // 标准 OIDC 退出的 id_token_hint 来自服务端会话保存的 ID Token。
        session = session.withIdToken("id-token-1");
        OAuth2ClientRegistration registration = OAuth2ClientRegistration.builder("rp").clientId("rp-client")
                .tokenEndpoint(URI.create("https://op.example.com/token"))
                .endSessionEndpoint(URI.create("https://op.example.com/logout"))
                .postLogoutRedirectUri(URI.create("https://web.example.com/api/bff/logout-callback")).build();
        when(registrations.findByRegistrationId("rp")).thenReturn(Optional.of(new OidcClientRegistration(
                registration, URI.create("https://op.example.com"), null, "RS256")));
        when(sessions.findSession("session")).thenReturn(Optional.of(session));
    }

    @Test
    void deletesLocalSessionBeforeRevocationAndCallbackNeedsOnlyBoundCookie() {
        MockHttpServletResponse response = new MockHttpServletResponse();
        String logoutUri = service.initiate(authenticatedRequest(), response).getBody().get("logoutUri");
        assertThat(logoutUri).startsWith("https://op.example.com/logout?")
                .contains("id_token_hint=id-token-1")
                .doesNotContain("logout_intent", "access=", "refresh=");
        InOrder order = inOrder(sessions, revocation);
        order.verify(sessions).removeSession("session");
        order.verify(revocation).revokeQuietly(session);
        String state = state(logoutUri);
        Cookie bound = binding(response, state);
        MockHttpServletRequest callback = new MockHttpServletRequest();
        callback.setCookies(bound);
        MockHttpServletResponse completed = new MockHttpServletResponse();
        assertThat(service.callback(state, callback, completed).getHeaders().getLocation())
                .isEqualTo(MASTER_SIGNED_OUT_URI);
        assertThat(completed.getHeaders("Set-Cookie")).hasSize(1);
        assertThat(completed.getHeader("Set-Cookie")).contains("Max-Age=0").doesNotContain("result");
        assertThat(storedStates.consume(state, bound.getValue())).isFalse();
        assertThat(service.callback(state, callback, new MockHttpServletResponse()).getHeaders().getLocation())
                .isEqualTo(SIGNED_OUT_URI);
        verify(sessions, times(1)).removeSession("session");
    }

    @Test
    void wrongBrowserCannotConsumeCallback() {
        MockHttpServletResponse response = new MockHttpServletResponse();
        String state = state(service.initiate(authenticatedRequest(), response).getBody().get("logoutUri"));
        Cookie bound = binding(response, state);
        MockHttpServletRequest wrongBrowser = new MockHttpServletRequest();
        wrongBrowser.setCookies(new Cookie(bound.getName(), "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA"));
        MockHttpServletResponse rejected = new MockHttpServletResponse();
        assertThat(service.callback(state, wrongBrowser, rejected).getHeaders().getLocation()).isEqualTo(SIGNED_OUT_URI);
        assertThat(rejected.getHeaders("Set-Cookie")).isEmpty();
        assertThat(storedStates.consume(state, bound.getValue())).isTrue();
    }

    @Test
    void missingSessionCannotInitiateAndDirectCallbackIsNeutral() {
        assertThat(service.initiate(new MockHttpServletRequest(), new MockHttpServletResponse()).getStatusCodeValue())
                .isEqualTo(401);
        assertThat(service.callback(null, new MockHttpServletRequest(), new MockHttpServletResponse())
                .getHeaders().getLocation()).isEqualTo(SIGNED_OUT_URI);
        verify(sessions, never()).removeSession(anyString());
        verify(transactions, never()).saveIfAbsent(any(BffLogoutTransaction.class), any());
    }

    @Test
    void sessionWithoutIdTokenOnlyLogsOutLocallyWithoutClaimingGlobalLogout() {
        MockHttpServletRequest request = authenticatedRequest();
        request.setAttribute(ApolloWebBffAuthenticationFilter.BFF_SESSION_ATTRIBUTE, sessionWithoutIdToken);
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertThat(service.initiate(request, response).getBody())
                .containsEntry("logoutUri", MASTER_SIGNED_OUT_URI.toString());

        verify(sessions).removeSession("session");
        verify(transactions, never()).saveIfAbsent(any(BffLogoutTransaction.class), any());
        assertThat(response.getHeaders("Set-Cookie")).hasSize(1);
    }

    @Test
    void localLogoutFailureDoesNotNavigateToProvider() {
        doThrow(new IllegalStateException("session store unavailable")).when(sessions).removeSession("session");
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertThat(service.initiate(authenticatedRequest(), response).getStatusCodeValue()).isEqualTo(503);
        assertThat(response.getHeaders("Set-Cookie")).isEmpty();
    }

    @Test
    void missingRegistrationStillLogsOutLocallyWithoutCreatingCallback() {
        when(registrations.findByRegistrationId("rp")).thenReturn(Optional.empty());
        MockHttpServletResponse response = new MockHttpServletResponse();
        assertThat(service.initiate(authenticatedRequest(), response).getBody())
                .containsEntry("logoutUri", MASTER_SIGNED_OUT_URI.toString());
        verify(sessions).removeSession("session");
        verify(transactions, never()).saveIfAbsent(any(BffLogoutTransaction.class), any());
        assertThat(response.getHeaders("Set-Cookie")).hasSize(1);
    }

    @Test
    void callbackStorageFailureStillLogsOutLocallyAndReturnsNeutralPage() {
        doThrow(new IllegalStateException("unavailable")).when(transactions)
                .saveIfAbsent(any(BffLogoutTransaction.class), any());
        MockHttpServletResponse response = new MockHttpServletResponse();
        assertThat(service.initiate(authenticatedRequest(), response).getBody())
                .containsEntry("logoutUri", MASTER_SIGNED_OUT_URI.toString());
        verify(sessions).removeSession("session");
        verify(revocation).revokeQuietly(session);
        assertThat(response.getHeaders("Set-Cookie")).hasSize(1);
    }

    @Test
    void controllerExposesOnlyProtectedInitiationAndIndependentCallback() throws Exception {
        assertThat(BffLogoutController.class.getAnnotation(RequestMapping.class).value()).containsExactly("/bff");
        assertThat(BffLogoutController.class.getMethod("initiate", javax.servlet.http.HttpServletRequest.class,
                javax.servlet.http.HttpServletResponse.class).getAnnotation(PostMapping.class).value())
                .containsExactly("/logout-oidc");
        assertThat(BffLogoutController.class.getMethod("callback", String.class, javax.servlet.http.HttpServletRequest.class,
                javax.servlet.http.HttpServletResponse.class).getAnnotation(GetMapping.class).value())
                .containsExactly("/logout-callback");
        assertThat(BffLogoutController.class.getDeclaredMethods()).hasSize(2);
    }

    private MockHttpServletRequest authenticatedRequest() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute(ApolloWebBffAuthenticationFilter.BFF_SESSION_ATTRIBUTE, session);
        request.setCookies(new Cookie("BFF_LOCAL", "session"));
        return request;
    }

    private static String state(String logoutUri) {
        return UriComponentsBuilder.fromUriString(logoutUri).build().getQueryParams().getFirst("state");
    }

    private static Cookie binding(MockHttpServletResponse response, String state) {
        return response.getHeaders("Set-Cookie").stream().map(BffLogoutApplicationServiceTest::cookie)
                .filter(item -> item.getName().endsWith(state)).findFirst().get();
    }

    private static Cookie cookie(String header) {
        String[] pair = header.split(";", 2)[0].split("=", 2);
        return new Cookie(pair[0], pair[1]);
    }
}
