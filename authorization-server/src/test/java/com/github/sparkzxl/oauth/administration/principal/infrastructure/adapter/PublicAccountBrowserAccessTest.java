package com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter;

import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import javax.servlet.http.Cookie;
import com.github.sparkzxl.oauth.administration.principal.application.service.PublicAccountOpaqueCredential;
import com.github.sparkzxl.oauth.administration.principal.application.service.PublicAccountRequestRateLimiter;
import com.github.sparkzxl.oauth.administration.principal.application.service.PublicRegistrationStateStore;
import com.github.sparkzxl.oauth.administration.shared.domain.model.DeploymentContractTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** HTTP 证明适配验证：安全 Cookie 与歧义输入均不产生有效业务许可。 */
class PublicAccountBrowserAccessTest {
    private final PublicRegistrationStateStore flows = mock(PublicRegistrationStateStore.class);
    private final PublicAccountRequestRateLimiter budgets = mock(PublicAccountRequestRateLimiter.class);
    private final PublicAccountClientAddressResolver addresses = mock(PublicAccountClientAddressResolver.class);
    private final com.github.sparkzxl.oauth.administration.principal.application.port.PublicAccountOperationJournal operations =
            mock(com.github.sparkzxl.oauth.administration.principal.application.port.PublicAccountOperationJournal.class);
    private final com.github.sparkzxl.oauth.administration.principal.application.port.PublicPasswordResetRevocationStatus revocations =
            mock(com.github.sparkzxl.oauth.administration.principal.application.port.PublicPasswordResetRevocationStatus.class);
    private final DefaultPublicAccountBrowserAccess access = new DefaultPublicAccountBrowserAccess(flows, budgets,
            addresses, operations, revocations,
            DeploymentContractTestSupport.contract("https://iam.example.test"));
    private final DefaultPublicAccountBrowserAccess httpAccess = new DefaultPublicAccountBrowserAccess(flows, budgets,
            addresses, operations, revocations,
            DeploymentContractTestSupport.contract("http://iam.intranet.test"));

    @Test
    void recoveryChecksBrowserBeforeDatabaseAndReturnsOnlyCommittedClassification() {
        when(budgets.allow(anyString(), anyString(), anyString(), any(), anyInt(), any())).thenReturn(true);
        MockHttpServletRequest request = new MockHttpServletRequest();
        assertThat(access.recover(request, "flow-1", "tenant", "registration", "COMPLETE").getStatusCodeValue()).isEqualTo(403);
        verifyNoInteractions(operations);
        when(flows.claimBrowser(anyString(), anyString(), anyString(), any(), any(), isNull(), eq("COMPLETE"), eq(true)))
                .thenReturn(Optional.of(Collections.singletonMap("actionTicket", "test-rotated-ticket")));
        when(operations.completed("tenant", "registration", "flow-1")).thenReturn(Optional.of(
                new com.github.sparkzxl.oauth.administration.principal.application.model.PublicAccountOperationResult("ACTIVE", 7L)));
        ResponseEntity<Map<String, Object>> result = access.recover(request, "flow-1", "tenant", "registration", "COMPLETE");
        assertThat(result.getBody()).containsEntry("status", "ACTIVE").containsEntry("nextAction", "LOGIN");
        assertThat(result.getBody()).hasSize(2);
        assertThat(result.getHeaders().getCacheControl()).isEqualTo("no-store");
        verify(operations).completed("tenant", "registration", "flow-1");
    }

    @Test
    void resetRecoveryAndFinishNeverReturnLoginOrNewWriteGrant() {
        when(budgets.allow(anyString(), anyString(), anyString(), any(), anyInt(), any())).thenReturn(true);
        when(flows.claimBrowser(anyString(), anyString(), eq("password-reset"), any(), any(), isNull(), eq("COMPLETE"), eq(true)))
                .thenReturn(Optional.of(Collections.singletonMap("actionTicket", "test-rotated-ticket")));
        when(operations.completed("tenant", "password-reset", "flow-1")).thenReturn(Optional.of(
                new com.github.sparkzxl.oauth.administration.principal.application.model.PublicAccountOperationResult("PASSWORD_RESET", 7L)));
        when(revocations.status("tenant", "flow-1")).thenReturn("PENDING");
        ResponseEntity<Map<String, Object>> result = access.recover(new MockHttpServletRequest(), "flow-1", "tenant",
                "password-reset", "COMPLETE");
        assertThat(result.getBody()).hasSize(2).containsEntry("status", "PASSWORD_RESET_PENDING")
                .containsEntry("nextAction", "WAIT_FOR_REVOCATION");
        assertThat(access.finish(result, Collections.singletonMap("actionTicket", "must-not-return")).getBody())
                .isEqualTo(result.getBody());
        when(operations.completed("tenant", "password-reset", "flow-1")).thenThrow(new IllegalStateException("unavailable"));
        assertThat(access.recover(new MockHttpServletRequest(), "flow-1", "tenant", "password-reset", "COMPLETE")
                .getStatusCodeValue()).isEqualTo(503);
        doReturn(Optional.of(new com.github.sparkzxl.oauth.administration.principal.application.model.PublicAccountOperationResult(
                "PASSWORD_RESET", 7L))).when(operations).completed("tenant", "password-reset", "flow-1");
        doReturn("COMPLETED").when(revocations).status("tenant", "flow-1");
        ResponseEntity<Map<String, Object>> completed = access.recover(new MockHttpServletRequest(), "flow-1",
                "tenant", "password-reset", "COMPLETE");
        assertThat(completed.getBody()).containsEntry("status", "PASSWORD_RESET_COMPLETED").containsEntry("nextAction", "LOGIN");
        assertThat(access.finish(completed, Collections.singletonMap("actionTicket", "must-not-return")).getBody())
                .isEqualTo(completed.getBody());
        when(revocations.status("tenant", "flow-1")).thenReturn("FAILED");
        assertThat(access.recover(new MockHttpServletRequest(), "flow-1", "tenant", "password-reset", "COMPLETE")
                .getStatusCodeValue()).isEqualTo(503);
    }

    @Test
    void initializesHostOnlySecureHttpOnlyCookie() {
        when(flows.bindBrowser(eq("flow-1"), eq("tenant"), eq("registration"), anyString()))
                .thenReturn(Optional.of(Collections.singletonMap("nextAction", "SEND_CODE")));
        ResponseEntity<Map<String, Object>> result = access.initialize(new MockHttpServletRequest(),
                ResponseEntity.ok(Collections.singletonMap("registrationId", "flow-1")),
                "tenant", "registration", "registrationId");
        assertThat(result.getHeaders().getFirst("Set-Cookie"))
                .startsWith("__Host-public-account=").contains("Secure", "HttpOnly", "Path=/", "SameSite=Lax")
                .doesNotContain("Domain=");
        assertThat(result.getBody()).containsEntry("flowId", "flow-1");
    }

    @Test
    void duplicateCookieCannotInitializeOrReplaceBrowserBinding() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie(DefaultPublicAccountBrowserAccess.COOKIE_NAME,
                PublicAccountOpaqueCredential.generate()), new Cookie(DefaultPublicAccountBrowserAccess.COOKIE_NAME,
                PublicAccountOpaqueCredential.generate()));
        assertThat(access.initialize(request, ResponseEntity.ok(Collections.singletonMap("registrationId", "flow-1")),
                "tenant", "registration", "registrationId").getStatusCodeValue()).isEqualTo(403);
        verifyNoInteractions(flows);
    }

    @Test
    void duplicateProofHeaderIsPassedAsMissingAndCannotClaim() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        String browser = PublicAccountOpaqueCredential.generate();
        request.setCookies(new Cookie(DefaultPublicAccountBrowserAccess.COOKIE_NAME, browser));
        request.addHeader(DefaultPublicAccountBrowserAccess.CSRF_HEADER, "one");
        request.addHeader(DefaultPublicAccountBrowserAccess.CSRF_HEADER, "two");
        assertThat(access.authorize(request, "flow-1", "tenant", "registration", "SEND_CODE")).isEmpty();
        verify(flows).claimBrowser(eq("flow-1"), eq("tenant"), eq("registration"), eq(browser),
                isNull(), isNull(), eq("SEND_CODE"), eq(false));
    }

    @Test
    void initializesPlainHttpCookieWhenBrowserOriginIsNotHttps() {
        when(flows.bindBrowser(eq("flow-1"), eq("tenant"), eq("registration"), anyString()))
                .thenReturn(Optional.of(Collections.singletonMap("nextAction", "COMPLETE")));
        ResponseEntity<Map<String, Object>> result = httpAccess.initialize(new MockHttpServletRequest(),
                ResponseEntity.ok(Collections.singletonMap("registrationId", "flow-1")),
                "tenant", "registration", "registrationId");
        assertThat(result.getHeaders().getFirst("Set-Cookie"))
                .startsWith(DefaultPublicAccountBrowserAccess.HTTP_COOKIE_NAME + "=")
                .contains("HttpOnly", "Path=/", "SameSite=Lax")
                .doesNotContain("Secure", "Domain=");
    }
}
