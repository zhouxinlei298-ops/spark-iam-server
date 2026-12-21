package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import com.github.sparkzxl.iam.authentication.VerificationMethodRegistry;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import com.github.sparkzxl.iam.flow.FlowContext;
import com.github.sparkzxl.iam.server.flow.builtin.AssuranceDecision;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import com.github.sparkzxl.oauth.administration.shared.contract.application.ApplicationVerificationPolicyQuery;
import com.github.sparkzxl.oauth.administration.shared.contract.application.ApplicationVerificationPolicySnapshot;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.MfaContactFacade;
import com.github.sparkzxl.oauth.iam.authorization.application.VerificationMethodResolver;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.UserVerificationCredentialRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationVerificationPolicyEntity;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Apollo应用VerificationAssurance策略测试。
 *
 * @author zhouxinlei
 * @since 2026-09-12
 */
class ApolloApplicationVerificationAssurancePolicyTest {
    private final MfaContactFacade contactFacade = mock(MfaContactFacade.class);
    private final UserVerificationCredentialRepository credentialRepository =
            mock(UserVerificationCredentialRepository.class);
    private final ApolloApplicationVerificationAssurancePolicy policy =
            policyOf(
                    (tenantId, appId) -> Optional.of(snapshot()), contactFacade);

    @Test
    void passkeyIsAcceptedWithoutAdditionalVerification() {
        FlowContext context = context("PASSKEY");
        AssuranceDecision decision = policy.assess(context);
        assertThat(decision.required()).isFalse();
    }

    @Test
    void completedVerificationIsAcceptedWhenAssuranceIsAssessedAgain() {
        FlowContext context = context("PASSWORD");
        context.set("verification_method", "TOTP");
        context.set("verification_acr", "urn:spark-iam:acr:mfa");

        AssuranceDecision decision = policy.assess(context);

        assertThat(decision.required()).isFalse();
        assertThat(decision.acr()).isEqualTo("urn:spark-iam:acr:mfa");
    }

    @Test
    void onlyExposesRegisteredAcrLevelsInTheAssuranceDecision() {
        // 已登记等级原样透出，供框架据此判定
        FlowContext registered = context("PASSKEY");
        registered.set("authentication_acr", "urn:spark-iam:acr:mfa");
        assertThat(policy.assess(registered).acr()).isEqualTo("urn:spark-iam:acr:mfa");

        // 未登记的自定义 URN / 历史别名不对外声明，交给框架按可信证据推导
        FlowContext mechanismUrn = context("PASSKEY");
        mechanismUrn.set("authentication_acr", "urn:spark-iam:acr:passkey-user-verified");
        assertThat(policy.assess(mechanismUrn).acr()).isNull();

        FlowContext legacyAlias = context("PASSKEY");
        legacyAlias.set("authentication_acr", "urn:spark-iam:acr:pwd-otp");
        assertThat(policy.assess(legacyAlias).acr()).isNull();

        // 没有声明值时不再回退历史别名
        FlowContext absent = context("PASSKEY");
        absent.attributes().remove("authentication_acr");
        assertThat(policy.assess(absent).acr()).isNull();
    }

    @Test
    void highAcrPolicyTriggersOnlyWhenTheRequestReachesTheTargetLevel() {
        when(contactFacade.revealPhoneNumber(any(), any())).thenReturn("13800138000");
        ApplicationVerificationPolicySnapshot highAcr = new ApplicationVerificationPolicySnapshot(
                "ON_HIGH_ACR", Collections.emptySet(), set("SMS_OTP"), "SMS_OTP", "urn:spark-iam:acr:mfa");
        ApolloApplicationVerificationAssurancePolicy scoped =
                policyOf((tenantId, appId) -> Optional.of(highAcr),
                        contactFacade);

        // 请求达到目标等级 → 触发附加验证
        assertThat(scoped.assess(context("PASSWORD", "urn:spark-iam:acr:mfa")).required()).isTrue();
        // 请求低于目标等级 → 不触发
        assertThat(scoped.assess(context("PASSWORD", "urn:spark-iam:acr:pwd")).required()).isFalse();
        // 未登记 URN 无法证明等级 → 不触发（不猜测语义）
        assertThat(scoped.assess(context("PASSWORD", "urn:example:acr:unknown")).required()).isFalse();
    }

    @Test
    void highAcrPolicyWithoutConfiguredTargetNeverTriggers() {
        ApplicationVerificationPolicySnapshot withoutTarget = new ApplicationVerificationPolicySnapshot(
                "ON_HIGH_ACR", Collections.emptySet(), set("SMS_OTP"), "SMS_OTP");
        ApolloApplicationVerificationAssurancePolicy scoped =
                policyOf((tenantId, appId) -> Optional.of(withoutTarget),
                        contactFacade);

        assertThat(scoped.assess(context("PASSWORD", "urn:spark-iam:acr:mfa-strong")).required()).isFalse();
    }

    @Test
    void alwaysPolicyRequiresConfiguredDefaultMethod() {
        when(contactFacade.revealPhoneNumber(any(), any())).thenReturn("13800138000");
        AssuranceDecision decision = policy.assess(context("PASSWORD"));
        assertThat(decision.required()).isTrue();
        assertThat(decision.method().value()).isEqualTo("SMS_OTP");
        assertThat(decision.maskedTarget()).isEqualTo("138****8000");
    }

    @Test
    void sensitiveScopePolicySkipsPasswordWithoutRequestedScope() {
        when(contactFacade.revealPhoneNumber(any(), any())).thenReturn("13800138000");
        ApplicationVerificationPolicySnapshot sensitive = new ApplicationVerificationPolicySnapshot(
                "ON_SENSITIVE", set("payments"), set("SMS_OTP"), "SMS_OTP");
        ApolloApplicationVerificationAssurancePolicy scoped =
                policyOf((tenantId, appId) -> Optional.of(sensitive),
                        contactFacade);
        assertThat(scoped.assess(context("PASSWORD")).required()).isFalse();
    }

    /**
     * 决策 D7：`userChoiceAllowed` 必须显式下发，前端不再用"允许方法数 &gt; 1"近似。
     */
    @Test
    void exposesUserChoiceAllowedExplicitlyInChallengePublicAttributes() {
        when(contactFacade.revealPhoneNumber(any(), any())).thenReturn("13800138000");
        ApplicationVerificationPolicySnapshot noChoice = new ApplicationVerificationPolicySnapshot(
                "ALWAYS", Collections.emptySet(), set("TOTP", "SMS_OTP"), "TOTP", null, false);
        ApolloApplicationVerificationAssurancePolicy strict =
                policyOf((tenantId, appId) -> Optional.of(noChoice),
                        contactFacade);

        AssuranceDecision decision = strict.assess(context("PASSWORD"));

        assertThat(decision.required()).isTrue();
        assertThat(decision.publicAttributes()).containsEntry("userChoiceAllowed", Boolean.FALSE);

        // 单方法策略同样显式下发 true，避免前端把"缺失"当成"禁止"。
        // TOTP 只有已绑定凭据时才可用，这里先打桩为已绑定，确保走"需要附加验证"路径。
        com.github.sparkzxl.oauth.iam.authorization.domain.model.VerificationCredential bound = credential();
        when(credentialRepository.findActive("tenant-a", 1L, "TOTP")).thenReturn(Optional.of(bound));
        ApplicationVerificationPolicySnapshot single = new ApplicationVerificationPolicySnapshot(
                "ALWAYS", Collections.emptySet(), set("TOTP"), "TOTP");
        ApolloApplicationVerificationAssurancePolicy defaulted =
                policyOf((tenantId, appId) -> Optional.of(single),
                        contactFacade);
        assertThat(defaulted.assess(context("PASSWORD")).publicAttributes())
                .containsEntry("userChoiceAllowed", Boolean.TRUE);
    }

    /**
     * 决策 D5：策略要求附加验证但没有绑定凭据时必须 fail-closed 并下发可配置引导，
     * 不得静默跳过强制 2FA。
     */
    @Test
    void requiresEnrollmentGuidanceWhenNoCredentialIsBound() {
        ApplicationVerificationPolicySnapshot totpOnly = new ApplicationVerificationPolicySnapshot(
                "ALWAYS", Collections.emptySet(), set("TOTP"), "TOTP", null, true,
                "请先在安全设置绑定 TOTP", "/user/setting");
        ApolloApplicationVerificationAssurancePolicy strict =
                policyOf((tenantId, appId) -> Optional.of(totpOnly), contactFacade);

        AssuranceDecision decision = strict.assess(context("PASSWORD"));

        assertThat(decision.required()).isFalse();
        assertThat(decision.requiresEnrollment()).isTrue();
        // 策略声明的候选方法按"默认方法优先"下发，由框架判定哪些方法支持交互内绑定。
        assertThat(decision.enrollmentMethods()).containsExactly(
                com.github.sparkzxl.iam.authentication.VerificationMethod.TOTP);
        // 引导文案/跳转目标属于业务侧配置，保留在策略快照上（框架不承载产品措辞）。
        assertThat(totpOnly.enrollmentGuidanceMessage()).isEqualTo("请先在安全设置绑定 TOTP");
        assertThat(totpOnly.enrollmentGuidanceUrl()).isEqualTo("/user/setting");
    }

    /**
     * 策略允许多个方法但都没有绑定时，候选集合保持策略顺序且默认方法优先，
     * 便于框架优先绑定默认方法。
     */
    @Test
    void enrollmentCandidatesKeepPolicyOrderWithDefaultMethodFirst() {
        ApplicationVerificationPolicySnapshot multi = new ApplicationVerificationPolicySnapshot(
                "ALWAYS", Collections.emptySet(), set("SMS_OTP", "TOTP"), "TOTP");
        ApolloApplicationVerificationAssurancePolicy policy =
                policyOf((tenantId, appId) -> Optional.of(multi), contactFacade);

        AssuranceDecision decision = policy.assess(context("PASSWORD"));

        assertThat(decision.requiresEnrollment()).isTrue();
        assertThat(decision.enrollmentMethods()).containsExactly(
                com.github.sparkzxl.iam.authentication.VerificationMethod.TOTP,
                com.github.sparkzxl.iam.authentication.VerificationMethod.SMS_OTP);
    }

    @Test
    void proceedsWithVerificationWhenTheCredentialIsBound() {
        com.github.sparkzxl.oauth.iam.authorization.domain.model.VerificationCredential bound = credential();
        when(credentialRepository.findActive("tenant-a", 1L, "TOTP")).thenReturn(Optional.of(bound));
        ApplicationVerificationPolicySnapshot totpOnly = new ApplicationVerificationPolicySnapshot(
                "ALWAYS", Collections.emptySet(), set("TOTP"), "TOTP");
        ApolloApplicationVerificationAssurancePolicy policy =
                policyOf((tenantId, appId) -> Optional.of(totpOnly), contactFacade);

        AssuranceDecision decision = policy.assess(context("PASSWORD"));

        assertThat(decision.required()).isTrue();
        assertThat(decision.requiresEnrollment()).isFalse();
        assertThat(decision.method().value()).isEqualTo("TOTP");
    }

    /**
     * 已绑定凭据（策略只读取"是否存在"，这里构造真实实例，避免 mock final 类）。
     *
     * @return TOTP 已生效凭据
     */
    private static com.github.sparkzxl.oauth.iam.authorization.domain.model.VerificationCredential credential() {
        return new com.github.sparkzxl.oauth.iam.authorization.domain.model.VerificationCredential(
                1L, "tenant-a", 1L, "TOTP", "DEFAULT", "ACTIVE", "TOTP", "ciphertext",
                null, null, java.time.LocalDateTime.now(), null, 0, null);
    }

    private FlowContext context(String authenticationMethod) {
        return context(authenticationMethod, null);
    }

    private FlowContext context(String authenticationMethod, String acrValues) {
        IdentityPrincipal principal = new IdentityPrincipal("1", "alice", "Alice", null,
                "tenant-a", Collections.emptyMap());
        AuthenticatedIdentity identity = new AuthenticatedIdentity(principal, Collections.emptySet(),
                Instant.now(), Collections.emptyMap());
        java.util.Map<String, Object> clientAttributes = new java.util.LinkedHashMap<>();
        if (acrValues != null) {
            clientAttributes.put("acr_values", acrValues);
        }
        FlowContext context = new FlowContext("web-client", clientAttributes);
        context.setIdentity(identity);
        context.set("authentication_method", authenticationMethod);
        context.set("authentication_acr", "urn:spark-iam:acr:pwd");
        return context;
    }

    private ApplicationVerificationPolicySnapshot snapshot() {
        return new ApplicationVerificationPolicySnapshot("ALWAYS", Collections.emptySet(),
                set("SMS_OTP", "TOTP"), "SMS_OTP");
    }

    /**
     * 构造被测策略（凭据仓储统一使用替身；默认"未绑定"，需要时用例内再打桩）。
     *
     * @param query    策略查询
     * @param contacts 联系方式查询
     * @return 被测策略
     */
    private ApolloApplicationVerificationAssurancePolicy policyOf(ApplicationVerificationPolicyQuery query,
                                                                  MfaContactFacade contacts) {
        return new ApolloApplicationVerificationAssurancePolicy(query, contacts, credentialRepository,
                methodResolver());
    }

    /**
     * 测试用附加验证方法解析器。
     *
     * <p>注册表为空时内建编码仍按框架内建声明解析，因此既有策略用例无需装配 handler。</p>
     *
     * @return 附加验证方法解析器
     */
    private static VerificationMethodResolver methodResolver() {
        return new VerificationMethodResolver(new VerificationMethodRegistry(Collections.emptyList()));
    }

    private static Set<String> set(String... values) {
        return new LinkedHashSet<>(java.util.Arrays.asList(values));
    }
}
