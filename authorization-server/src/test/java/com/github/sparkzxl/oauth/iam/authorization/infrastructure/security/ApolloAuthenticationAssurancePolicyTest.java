package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import com.github.sparkzxl.iam.authentication.VerificationMethodRegistry;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import com.github.sparkzxl.iam.server.assurance.AuthenticationAssuranceContext;
import com.github.sparkzxl.iam.server.assurance.AuthenticationAssuranceDecision;
import com.github.sparkzxl.iam.server.authorization.AuthorizationEndpointRequest;
import com.github.sparkzxl.iam.server.client.RegisteredClient;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/**
 * 宿主认证保障判定测试：核心只在 ACR 未满足时咨询本策略，因此这里验证“还差哪一等级”。
 *
 * @author zhouxinlei
 * @since 2026-09-14
 */
@ExtendWith(MockitoExtension.class)
class ApolloAuthenticationAssurancePolicyTest {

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

    private ApolloAuthenticationAssurancePolicy policy;

    @BeforeEach
    void setUp() {
        policy = new ApolloAuthenticationAssurancePolicy(policyQuery, contactFacade, credentialRepository,
                methodResolver());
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
    void requiresStepUpWhenClientFloorIsUnmetAndApplicationPolicyTriggers() {
        when(policyQuery.findActive(TENANT, TENANT)).thenReturn(Optional.of(
                new ApplicationVerificationPolicySnapshot("ALWAYS", Collections.<String>emptySet(),
                        methods("TOTP"), "TOTP", MFA)));
        when(credentialRepository.findActive(eq(TENANT), anyLong(), eq("TOTP")))
                .thenReturn(Optional.of(credential()));

        AuthenticationAssuranceDecision decision = policy.evaluate(
                context(client(MFA), null, identity("urn:spark-iam:acr:pwd")));

        assertTrue(decision.isMfaRequired());
        assertEquals(MFA, decision.requiredAcr());
        assertEquals("TOTP", decision.mfaDecision().channel());
        assertTrue(decision.mfaDecision().bound());
    }

    @Test
    void satisfiedWhenAchievedLevelMeetsTheClientFloor() {
        AuthenticationAssuranceDecision decision = policy.evaluate(
                context(client(MFA), null, identity(MFA)));

        assertFalse(decision.isMfaRequired());
        assertNull(decision.requiredAcr());
    }

    @Test
    void satisfiedWhenTheOnlyUnmetRequirementIsUnregistered() {
        // 未登记 URN 由核心按 fail-closed 处理；宿主不猜测其语义，也不报告可达升级等级。
        AuthenticationAssuranceDecision decision = policy.evaluate(
                context(client(null), "urn:acme:acr:unknown", identity(MFA)));

        assertFalse(decision.isMfaRequired());
    }

    @Test
    void reportsStrongestUnmetRequirementFromRequestAcrValues() {
        when(policyQuery.findActive(TENANT, TENANT)).thenReturn(Optional.of(
                new ApplicationVerificationPolicySnapshot("ALWAYS", Collections.<String>emptySet(),
                        methods("TOTP"), "TOTP", MFA_STRONG)));
        when(credentialRepository.findActive(eq(TENANT), anyLong(), anyString()))
                .thenReturn(Optional.of(credential()));

        AuthenticationAssuranceDecision decision = policy.evaluate(
                context(client(null), MFA_STRONG, identity(MFA)));

        assertTrue(decision.isMfaRequired());
        assertEquals(MFA_STRONG, decision.requiredAcr());
    }

    @Test
    void applicationPolicySatisfiedWhenNotTriggered() {
        when(policyQuery.findActive(TENANT, TENANT)).thenReturn(Optional.of(
                new ApplicationVerificationPolicySnapshot("ON_SENSITIVE",
                        new LinkedHashSet<>(Collections.singleton("sensitive")),
                        methods("TOTP"), "TOTP", MFA)));

        AuthenticationAssuranceDecision decision = policy.evaluate(
                context(client(null), null, identity("urn:spark-iam:acr:pwd")));

        assertFalse(decision.isMfaRequired(), "an untriggered application policy adds no requirement");
    }

    private static RegisteredClient client(String minimumAcrValue) {
        return RegisteredClient.builder(TENANT)
                .redirectUris(Collections.singleton("https://app.example.com/callback"))
                .scopes(methods("openid"))
                .minimumAcrValue(minimumAcrValue)
                .build();
    }

    private static AuthenticationAssuranceContext context(RegisteredClient client,
                                                          String requestAcrValues,
                                                          AuthenticatedIdentity identity) {
        AuthorizationEndpointRequest request = new AuthorizationEndpointRequest(TENANT, "code",
                "https://app.example.com/callback", methods("openid"), "state", "challenge", "S256",
                null, null, null, requestAcrValues, null, null, null);
        return new AuthenticationAssuranceContext(client, request, methods("openid"), identity,
                Collections.<String, Object>emptyMap());
    }

    private static AuthenticatedIdentity identity(String acr) {
        IdentityPrincipal principal = new IdentityPrincipal(SUBJECT, "admin", "Admin", "admin@example.com",
                TENANT, Collections.<String, Object>emptyMap());
        Map<String, Object> claims = new LinkedHashMap<>();
        if (acr != null) {
            claims.put("acr", acr);
        }
        return new AuthenticatedIdentity(principal, Collections.emptySet(), Instant.now(),
                Collections.unmodifiableMap(claims));
    }

    private static VerificationCredential credential() {
        return new VerificationCredential(1L, TENANT, Long.parseLong(SUBJECT), "TOTP", "instance-1",
                VerificationCredential.STATUS_ACTIVE, "TOTP", "ciphertext", null, null,
                java.time.LocalDateTime.now(), null, 0, null);
    }

    @SafeVarargs
    private static <T> Set<T> methods(T... values) {
        return new LinkedHashSet<>(Arrays.asList(values));
    }
}
