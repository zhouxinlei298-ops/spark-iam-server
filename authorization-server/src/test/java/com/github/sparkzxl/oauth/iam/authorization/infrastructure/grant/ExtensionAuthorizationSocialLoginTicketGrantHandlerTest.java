package com.github.sparkzxl.oauth.iam.authorization.infrastructure.grant;

import com.github.sparkzxl.iam.core.oauth2.OAuth2ClientAuthenticationMethods;
import com.github.sparkzxl.iam.core.oauth2.SocialLoginTicketGrant;
import com.github.sparkzxl.iam.core.token.TokenPair;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import com.github.sparkzxl.iam.server.client.RegisteredClient;
import com.github.sparkzxl.iam.server.grant.AuthorizationGrantContext;
import com.github.sparkzxl.iam.server.token.InMemoryAuthorizationService;
import com.github.sparkzxl.iam.server.token.endpoint.TokenEndpointRequest;
import com.github.sparkzxl.iam.server.token.endpoint.TokenIssuanceResult;
import com.github.sparkzxl.iam.server.token.issuance.TokenIssuanceService;
import com.github.sparkzxl.iam.server.token.issuance.TokenIssuanceSupport;
import com.github.sparkzxl.iam.social.flow.client.SocialLoginProviderGateway;
import com.github.sparkzxl.iam.social.profile.SocialIdentity;
import com.github.sparkzxl.iam.social.profile.SocialUserProfile;
import com.github.sparkzxl.iam.social.ticket.InMemorySocialLoginTicketStore;
import com.github.sparkzxl.iam.social.ticket.SocialLoginTicketExchanger;
import com.github.sparkzxl.iam.social.ticket.SocialLoginTicketIssuer;
import com.github.sparkzxl.iam.social.ticket.SocialLoginTicketStore;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.AuthenticatedIdentitySnapshot;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.IdentitySnapshotNotFoundException;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.UserIdentityQuery;
import com.github.sparkzxl.oauth.iam.authorization.application.service.LoginAuditApplicationService;
import com.github.sparkzxl.oauth.sharedkernel.identity.SubjectId;
import com.github.sparkzxl.oauth.sharedkernel.identity.TenantId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Extension授权社交登录Ticket授权许可处理器测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@ExtendWith(MockitoExtension.class)
class ExtensionAuthorizationSocialLoginTicketGrantHandlerTest {

    private final InMemorySocialLoginTicketStore ticketStore = new InMemorySocialLoginTicketStore();

    @Mock
    private UserIdentityQuery userIdentityQuery;
    @Mock
    private LoginAuditApplicationService loginAuditApplicationService;
    @Mock
    private SocialLoginProviderGateway providerGateway;

    private SocialLoginTicketExchanger exchanger;
    private ExtensionAuthorizationSocialLoginTicketGrantHandler flow;

    @BeforeEach
    void setUp() {
        SocialLoginTicketIssuer issuer = new SocialLoginTicketIssuer(ticketStore, Duration.ofMinutes(3));
        exchanger = new SocialLoginTicketExchanger(ticketStore);
        flow = new ExtensionAuthorizationSocialLoginTicketGrantHandler(exchanger, userIdentityQuery, loginAuditApplicationService);
    }

    @Test
    void exchangesValidTicketAndReloadsIdentity() {
        String ticket = issueTicket("tenant-a", "42");
        when(userIdentityQuery.findBySubjectId(SubjectId.of("42")))
                .thenReturn(identity("tenant-a", "42"));

        Optional<AuthenticatedIdentity> result = flow.authenticate(
                requestWithTicket(ticket), confidentialClient("tenant-a"), Collections.emptySet());

        assertTrue(result.isPresent());
        assertEquals("42", result.get().principal().subject());
        assertEquals("tenant-a", result.get().principal().tenantId());
        verify(loginAuditApplicationService, never()).recordSocialLoginTicketSuccess(any(), any());
    }

    @Test
    void preservesTheReloadedSnapshotGeneration() {
        String ticket = issueTicket("tenant-a", "42");
        when(userIdentityQuery.findBySubjectId(SubjectId.of("42")))
                .thenReturn(identity("tenant-a", "42", 52L));

        Optional<AuthenticatedIdentity> result = flow.authenticate(
                requestWithTicket(ticket), confidentialClient("tenant-a"), Collections.emptySet());

        assertTrue(result.isPresent());
        assertEquals(Long.valueOf(52L), result.get().credentialGeneration());
    }

    @Test
    void reloadedLegacySnapshotStaysNullInsteadOfPromotingCustomAttributes() {
        String ticket = issueTicket("tenant-a", "42");
        LinkedHashMap<String, String> attributes = new LinkedHashMap<>();
        attributes.put("credential_generation", "999");
        when(userIdentityQuery.findBySubjectId(SubjectId.of("42")))
                .thenReturn(identity("tenant-a", "42", null, attributes));

        Optional<AuthenticatedIdentity> result = flow.authenticate(
                requestWithTicket(ticket), confidentialClient("tenant-a"), Collections.emptySet());

        assertTrue(result.isPresent());
        assertNull(result.get().credentialGeneration());
    }

    @Test
    void recordsSuccessOnlyAfterCompleteIssuesToken() {
        String ticket = issueTicket("tenant-a", "42");
        when(userIdentityQuery.findBySubjectId(SubjectId.of("42")))
                .thenReturn(identity("tenant-a", "42"));
        RegisteredClient client = confidentialClient("tenant-a");
        TokenEndpointRequest request = requestWithTicket(ticket);
        TokenIssuanceSupport support = TokenIssuanceSupport.builder((identity, tokenRequest) ->
                        new TokenPair("access-token", null, "Bearer", Instant.now().plusSeconds(300), tokenRequest.scopes()))
                .authorizationService(new InMemoryAuthorizationService()).build();
        AuthorizationGrantContext context = new AuthorizationGrantContext(request, client,
                new TokenIssuanceService(support));

        AuthenticatedIdentity authenticated = flow.start(context).initialIdentity();
        TokenIssuanceResult result = flow.complete(context, authenticated, Collections.emptySet());

        assertTrue(result.isTokenIssued());
        verify(loginAuditApplicationService).recordSocialLoginTicketSuccess(42L, "tenant-a");
    }

    @Test
    void rejectsCrossTenantTicket() {
        String ticket = issueTicket("tenant-b", "42");

        Optional<AuthenticatedIdentity> result = flow.authenticate(
                requestWithTicket(ticket), confidentialClient("tenant-a"), Collections.emptySet());

        assertFalse(result.isPresent());
        verify(userIdentityQuery, never()).findBySubjectId(any());
    }

    @Test
    void rejectsAlreadyConsumedTicket() {
        String ticket = issueTicket("tenant-a", "42");
        // 仅消费一次
        exchanger.exchange(ticket, "server-client");

        Optional<AuthenticatedIdentity> result = flow.authenticate(
                requestWithTicket(ticket), confidentialClient("tenant-a"), Collections.emptySet());

        assertFalse(result.isPresent());
    }

    @Test
    void rejectsPublicClient() {
        Optional<AuthenticatedIdentity> result = flow.authenticate(
                requestWithTicket("any"), publicClient("tenant-a"), Collections.emptySet());

        assertFalse(result.isPresent());
    }

    @Test
    void rejectsWhenIdentityNotFound() {
        String ticket = issueTicket("tenant-a", "42");
        when(userIdentityQuery.findBySubjectId(SubjectId.of("42"))).thenThrow(
                new IdentitySnapshotNotFoundException(IdentitySnapshotNotFoundException.Reason.USER_NOT_FOUND));

        Optional<AuthenticatedIdentity> result = flow.authenticate(
                requestWithTicket(ticket), confidentialClient("tenant-a"), Collections.emptySet());

        assertFalse(result.isPresent());
        verify(loginAuditApplicationService, never()).recordSocialLoginTicketSuccess(any(), any());
    }

    @Test
    void ticketStoreFailurePropagatesInsteadOfReturningEmpty() {
        IllegalStateException failure = new IllegalStateException("ticket store unavailable");
        SocialLoginTicketStore ticketStore = org.mockito.Mockito.mock(SocialLoginTicketStore.class);
        when(ticketStore.consume("ticket", "server-client")).thenThrow(failure);
        ExtensionAuthorizationSocialLoginTicketGrantHandler failingFlow =
                new ExtensionAuthorizationSocialLoginTicketGrantHandler(
                        new SocialLoginTicketExchanger(ticketStore), userIdentityQuery, loginAuditApplicationService);

        IllegalStateException thrown = assertThrows(IllegalStateException.class, () -> failingFlow.authenticate(
                requestWithTicket("ticket"), confidentialClient("tenant-a"), Collections.emptySet()));

        assertSame(failure, thrown);
        verify(userIdentityQuery, never()).findBySubjectId(any());
        verify(loginAuditApplicationService, never()).recordSocialLoginTicketSuccess(any(), any());
    }

    @Test
    void rejectsBlankTicket() {
        Optional<AuthenticatedIdentity> result = flow.authenticate(
                requestWithTicket(""), confidentialClient("tenant-a"), Collections.emptySet());

        assertFalse(result.isPresent());
    }

    private String issueTicket(String tenantId, String subject) {
        SocialUserProfile profile = new SocialUserProfile("gitee", "pu-1", "alice", "Alice",
                null, null, Collections.emptyMap());
        IdentityPrincipal principal = new IdentityPrincipal(subject, "alice", "Alice",
                null, tenantId, Collections.emptyMap());
        SocialLoginTicketIssuer issuer = new SocialLoginTicketIssuer(ticketStore, Duration.ofMinutes(3));
        SocialIdentity socialIdentity = SocialIdentity.from(profile);
        return issuer.issue(principal, socialIdentity, "server-client").value();
    }

    private TokenEndpointRequest requestWithTicket(String ticket) {
        Map<String, String> parameters = new LinkedHashMap<>();
        parameters.put("ticket", ticket);
        return TokenEndpointRequest.unauthenticated()
                .grant(SocialLoginTicketGrant.GRANT_TYPE)
                .clientId("server-client")
                .clientSecret("secret")
                .scopes(Collections.emptySet())
                .additionalParameters(parameters)
                .build();
    }

    private RegisteredClient confidentialClient(String tenantId) {
        return RegisteredClient.builder("server-client")
                .clientSecretHash("hash")
                .clientAuthenticationMethod(OAuth2ClientAuthenticationMethods.CLIENT_SECRET_POST)
                .attributes(tenantId == null ? Collections.emptyMap()
                        : Collections.singletonMap("tenant_id", tenantId))
                .build();
    }

    private RegisteredClient publicClient(String tenantId) {
        return RegisteredClient.builder("portal")
                .clientAuthenticationMethod("none")
                .attributes(Collections.singletonMap("tenant_id", tenantId))
                .build();
    }

    private AuthenticatedIdentitySnapshot identity(String tenantId, String subject) {
        return identity(tenantId, subject, null);
    }

    private AuthenticatedIdentitySnapshot identity(String tenantId, String subject, Long credentialGeneration) {
        return identity(tenantId, subject, credentialGeneration, Collections.emptyMap());
    }

    private AuthenticatedIdentitySnapshot identity(String tenantId, String subject, Long credentialGeneration,
                                                   Map<String, String> attributes) {
        return new AuthenticatedIdentitySnapshot(SubjectId.of(subject), TenantId.of(tenantId),
                "alice", "Alice", "Alice", "alice@example.com", null, null, null, null, null, null,
                null, null, attributes, credentialGeneration);
    }
}
