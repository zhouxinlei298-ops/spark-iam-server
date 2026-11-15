package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import com.github.sparkzxl.iam.authentication.VerificationMethodRegistry;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import com.github.sparkzxl.iam.server.assurance.AuthenticationAssuranceCapabilityResult;
import com.github.sparkzxl.iam.server.assurance.AuthenticationAssuranceContext;
import com.github.sparkzxl.iam.server.assurance.AuthenticationAssuranceDecision;
import com.github.sparkzxl.iam.server.assurance.MfaEnforcementDecision;
import com.github.sparkzxl.iam.server.authorization.AuthorizationEndpointRequest;
import com.github.sparkzxl.iam.server.client.RegisteredClient;
import com.github.sparkzxl.iam.server.interaction.AuthorizationInteractionOrchestrator;
import com.github.sparkzxl.iam.server.interaction.AuthorizationInteractionOutcome;
import com.github.sparkzxl.iam.server.interaction.AuthorizationInteractionRequest;
import com.github.sparkzxl.iam.server.interaction.AuthorizationInteractionResume;
import java.time.Instant;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import com.github.sparkzxl.oauth.administration.shared.contract.application.ApplicationVerificationPolicyQuery;
import com.github.sparkzxl.oauth.administration.shared.contract.application.ApplicationVerificationPolicySnapshot;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.MfaContactFacade;
import com.github.sparkzxl.oauth.iam.authorization.application.VerificationMethodResolver;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.VerificationCredential;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.UserVerificationCredentialRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/**
 * 宿主认证保障可达性测试：只有“策略触发且确有可用方法达到要求等级”才允许核心下发升级信号。
 *
 * @author zhouxinlei
 * @since 2026-09-14
 */
@ExtendWith(MockitoExtension.class)
class ApolloAuthenticationAssuranceCapabilityTest {

    private static final String TENANT = "master";
    private static final String SUBJECT = "1248084109452902400";
    private static final String MFA = "urn:spark-iam:acr:mfa";
    private static final String MFA_STRONG = "urn:spark-iam:acr:mfa-strong";

    @Mock
    private ApplicationVerificationPolicyQuery policyQuery;
    @Mock
    private MfaContactFacade contactFacade;
    @Mock
    private UserVerificationCredentialRepository credentialRepository;
    @Mock
    private ObjectProvider<AuthorizationInteractionOrchestrator> interactionOrchestrator;

    private ApolloAuthenticationAssuranceCapability capability;

    @BeforeEach
    void setUp() {
        capability = new ApolloAuthenticationAssuranceCapability(policyQuery, contactFacade, credentialRepository,
                interactionOrchestrator, methodResolver());
    }

    /**
     * 测试用附加验证方法解析器；注册表为空时内建编码仍按框架内建声明解析。
     *
     * @return 附加验证方法解析器
     */
    private static VerificationMethodResolver methodResolver() {
        return new VerificationMethodResolver(new VerificationMethodRegistry(Collections.emptyList()));
    }

    @Test
    void supportedWhenTriggeredPolicyHasBoundTotpReachingMfa() {
        when(interactionOrchestrator.getIfAvailable()).thenReturn(mockOrchestrator());
        stubPolicy(new ApplicationVerificationPolicySnapshot("ALWAYS", Collections.<String>emptySet(),
                methods("TOTP"), "TOTP", MFA));
        when(credentialRepository.findActive(eq(TENANT), anyLong(), eq("TOTP")))
                .thenReturn(Optional.of(credential("TOTP")));

        AuthenticationAssuranceCapabilityResult result = capability.assess(context(), decision(MFA));

        assertTrue(result.isSupported());
    }

    @Test
    void unsupportedWithoutAnActiveApplicationPolicy() {
        when(interactionOrchestrator.getIfAvailable()).thenReturn(mockOrchestrator());

        AuthenticationAssuranceCapabilityResult result = capability.assess(context(), decision(MFA));

        assertFalse(result.isSupported(), "no active policy means no reachable step-up");
    }

    @Test
    void unsupportedWhenPolicyDoesNotTrigger() {
        when(interactionOrchestrator.getIfAvailable()).thenReturn(mockOrchestrator());
        stubPolicy(new ApplicationVerificationPolicySnapshot("ON_SENSITIVE",
                new LinkedHashSet<>(Collections.singleton("sensitive")), methods("TOTP"), "TOTP", MFA));

        AuthenticationAssuranceCapabilityResult result = capability.assess(context(), decision(MFA));

        assertFalse(result.isSupported(), "an untriggered policy cannot be materialized");
    }

    @Test
    void unsupportedWhenNoUsableMethodIsBound() {
        when(interactionOrchestrator.getIfAvailable()).thenReturn(mockOrchestrator());
        stubPolicy(new ApplicationVerificationPolicySnapshot("ALWAYS", Collections.<String>emptySet(),
                methods("TOTP"), "TOTP", MFA));
        when(credentialRepository.findActive(eq(TENANT), anyLong(), anyString()))
                .thenReturn(Optional.empty());

        AuthenticationAssuranceCapabilityResult result = capability.assess(context(), decision(MFA));

        assertFalse(result.isSupported(), "an unbound method must not be advertised as reachable");
    }

    @Test
    void unsupportedWhenTotpCannotReachAStrongRequirement() {
        when(interactionOrchestrator.getIfAvailable()).thenReturn(mockOrchestrator());
        stubPolicy(new ApplicationVerificationPolicySnapshot("ALWAYS", Collections.<String>emptySet(),
                methods("TOTP"), "TOTP", MFA));
        when(credentialRepository.findActive(eq(TENANT), anyLong(), eq("TOTP")))
                .thenReturn(Optional.of(credential("TOTP")));

        AuthenticationAssuranceCapabilityResult result = capability.assess(context(), decision(MFA_STRONG));

        assertFalse(result.isSupported(), "TOTP-only cannot reach mfa-strong");
    }

    @Test
    void supportedWhenWebauthnSecondFactorReachesStrongRequirement() {
        when(interactionOrchestrator.getIfAvailable()).thenReturn(mockOrchestrator());
        stubPolicy(new ApplicationVerificationPolicySnapshot("ALWAYS", Collections.<String>emptySet(),
                methods("WEBAUTHN"), "WEBAUTHN", MFA_STRONG));
        when(credentialRepository.findActive(eq(TENANT), anyLong(), eq("WEBAUTHN")))
                .thenReturn(Optional.of(credential("WEBAUTHN")));

        AuthenticationAssuranceCapabilityResult result = capability.assess(context(), decision(MFA_STRONG));

        assertTrue(result.isSupported());
    }

    @Test
    void unsupportedWhenRequiredAcrIsNotRegistered() {
        AuthenticationAssuranceCapabilityResult result =
                capability.assess(context(), decision("urn:acme:acr:unknown"));

        assertFalse(result.isSupported(), "an unregistered requirement is never reachable");
    }

    /**
     * 编排未启用（如 spark-iam.flow.enabled=false）时宿主没有升级执行者：
     * 必须返回 unsupported，让核心保持 login_required，而不是下发无法完成的验证交互。
     */
    @Test
    void unsupportedWhenNoInteractionExecutorIsWired() {
        when(interactionOrchestrator.getIfAvailable()).thenReturn(null);

        AuthenticationAssuranceCapabilityResult result = capability.assess(context(), decision(MFA));

        assertFalse(result.isSupported(), "without an orchestrator the host cannot materialize step-up");
    }

    private static AuthorizationInteractionOrchestrator mockOrchestrator() {
        return new AuthorizationInteractionOrchestrator() {
            @Override
            public AuthorizationInteractionOutcome evaluate(AuthorizationInteractionRequest request) {
                return AuthorizationInteractionOutcome.NotApplicable.instance();
            }

            @Override
            public AuthorizationInteractionOutcome resume(AuthorizationInteractionResume resume) {
                return AuthorizationInteractionOutcome.NotApplicable.instance();
            }
        };
    }

    private void stubPolicy(ApplicationVerificationPolicySnapshot snapshot) {
        when(policyQuery.findActive(TENANT, TENANT)).thenReturn(Optional.of(snapshot));
    }

    private static AuthenticationAssuranceContext context() {
        RegisteredClient client = RegisteredClient.builder(TENANT)
                .redirectUris(Collections.singleton("https://app.example.com/callback"))
                .scopes(methods("openid"))
                .build();
        AuthorizationEndpointRequest request = new AuthorizationEndpointRequest(TENANT, "code",
                "https://app.example.com/callback", methods("openid"), "state", "challenge", "S256");
        return new AuthenticationAssuranceContext(client, request, methods("openid"), identity(),
                Collections.<String, Object>emptyMap());
    }

    private static AuthenticationAssuranceDecision decision(String requiredAcr) {
        return AuthenticationAssuranceDecision.mfaRequired(
                MfaEnforcementDecision.required("TOTP"), requiredAcr, "step-up required");
    }

    private static AuthenticatedIdentity identity() {
        IdentityPrincipal principal = new IdentityPrincipal(SUBJECT, "admin", "Admin", "admin@example.com",
                TENANT, Collections.<String, Object>emptyMap());
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("acr", "urn:spark-iam:acr:pwd");
        return new AuthenticatedIdentity(principal, Collections.emptySet(), Instant.now(),
                Collections.unmodifiableMap(claims));
    }

    private static VerificationCredential credential(String method) {
        return new VerificationCredential(1L, TENANT, Long.parseLong(SUBJECT), method, "instance-1",
                VerificationCredential.STATUS_ACTIVE, method, "ciphertext", null, null,
                java.time.LocalDateTime.now(), null, 0, null);
    }

    @SafeVarargs
    private static <T> Set<T> methods(T... values) {
        return new LinkedHashSet<>(Arrays.asList(values));
    }
}
