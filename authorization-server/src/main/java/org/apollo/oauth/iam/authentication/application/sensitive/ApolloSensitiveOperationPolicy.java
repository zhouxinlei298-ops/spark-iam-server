package org.apollo.oauth.iam.authentication.application.sensitive;

import com.github.sparkzxl.iam.authentication.VerificationMethodRegistry;
import com.github.sparkzxl.iam.server.assurance.AcrLevel;
import com.github.sparkzxl.iam.server.operation.SensitiveOperation;
import com.github.sparkzxl.iam.server.operation.SensitiveOperationPolicy;
import com.github.sparkzxl.iam.server.operation.SensitiveOperationRequirement;
import java.time.Duration;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Objects;

/**
 * Apollo 敏感操作基线策略。
 *
 * <p>方法必须已在当前部署注册；未注册方法不会进入确认要求，避免把不可达方法作为可选降级。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-05
 */
public class ApolloSensitiveOperationPolicy implements SensitiveOperationPolicy {
    private final VerificationMethodRegistry registry;

    /**
     * ApolloSensitiveOperationPolicy构造器。
     *
     * @param registry 注册表参数
     */
    public ApolloSensitiveOperationPolicy(VerificationMethodRegistry registry) {
        this.registry = Objects.requireNonNull(registry, "registry must not be null");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public SensitiveOperationRequirement evaluate(SensitiveOperation operation) {
        if (operation == null || operation.operationType() == null) {
            throw new IllegalArgumentException("sensitive operation is invalid");
        }
        LinkedHashSet<String> methods = new LinkedHashSet<>(Arrays.asList(
                "WEBAUTHN", "TOTP", "SMS_OTP"));
        if (!registry.findByCode("WEBAUTHN").isPresent()) {
            throw new IllegalStateException("required confirmation method is unavailable");
        }
        return new SensitiveOperationRequirement(AcrLevel.MFA_STRONG, methods, "WEBAUTHN",
                Duration.ofMinutes(5), "执行敏感操作", "apollo-sensitive-operation-v1",
                "host-policy");
    }
}
