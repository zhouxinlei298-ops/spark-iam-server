package com.github.sparkzxl.oauth.iam.authorization.infrastructure.config;

import com.github.sparkzxl.iam.core.context.TenantId;
import com.github.sparkzxl.iam.webauthn.WebAuthnOperation;
import com.github.sparkzxl.iam.webauthn.WebAuthnPolicy;
import com.github.sparkzxl.iam.webauthn.WebAuthnPolicyResolver;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import com.github.sparkzxl.oauth.iam.authorization.application.port.PasskeyRegistrationPolicy;
import com.github.sparkzxl.oauth.iam.authorization.application.port.WebAuthnRelyingPartyPort;

/**
 * <p>
 * Apollo 租户 RP 配置和部署安全参数映射为 SparkIAM 策略快照
 * </p>
 *
 * <p>
 * RP 配置缺失、端口异常或返回空时抛出异常；{@code resolve} 本身不回退默认策略。
 * 第二因子固定 UV=REQUIRED，Apollo Flow 宿主边界不因策略化装配而变化。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-05 20:34:04
 */
public final class ApolloWebAuthnPolicyResolver implements WebAuthnPolicyResolver {

    private static final Set<String> ALLOWED_ALGORITHMS = new LinkedHashSet<>(Arrays.asList("ES256", "RS256"));

    private final WebAuthnRelyingPartyPort relyingPartyPort;
    private final PasskeyRegistrationPolicy registrationPolicy;
    private final ApolloWebAuthnRpProperties properties;

    /**
     * ApolloWebAuthnPolicyResolver构造器。
     *
     * @param relyingPartyPort   relyingPartyPort参数
     * @param registrationPolicy 注册策略参数
     * @param properties         properties参数
     */
    public ApolloWebAuthnPolicyResolver(WebAuthnRelyingPartyPort relyingPartyPort,
                                        PasskeyRegistrationPolicy registrationPolicy,
                                        ApolloWebAuthnRpProperties properties) {
        this.relyingPartyPort = Objects.requireNonNull(relyingPartyPort, "relyingPartyPort must not be null");
        this.registrationPolicy = Objects.requireNonNull(registrationPolicy,
                "registrationPolicy must not be null");
        this.properties = Objects.requireNonNull(properties, "properties must not be null");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public WebAuthnPolicy resolve(TenantId tenantId, String clientId, WebAuthnOperation operation) {
        if (tenantId == null || tenantId.value().trim().isEmpty()
                || clientId == null || clientId.trim().isEmpty() || operation == null) {
            throw new IllegalArgumentException("webauthn policy binding is invalid");
        }
        if (!relyingPartyPort.resolve(tenantId, clientId.trim()).isPresent()) {
            throw new IllegalStateException("tenant passkey RP configuration is unavailable");
        }
        if (registrationPolicy.maxCredentials() < 1) {
            throw new IllegalStateException("tenant passkey credential limit is invalid");
        }
        return WebAuthnPolicy.builder()
                .challengeTtl(properties.getChallengeTtl())
                .timeout(properties.getTimeout())
                .userVerification(WebAuthnPolicy.UserVerification.REQUIRED)
                .residentKey(WebAuthnPolicy.ResidentKey.REQUIRED)
                .allowedAlgorithms(ALLOWED_ALGORITHMS)
                .maxCredentialsPerUser(registrationPolicy.maxCredentials())
                .attestationPolicy(WebAuthnPolicy.AttestationPolicy.MONITOR)
                .backupPolicy(WebAuthnPolicy.BackupPolicy.MONITOR)
                .policyVersion("apollo-passkey-policy-v1")
                .build();
    }
}
