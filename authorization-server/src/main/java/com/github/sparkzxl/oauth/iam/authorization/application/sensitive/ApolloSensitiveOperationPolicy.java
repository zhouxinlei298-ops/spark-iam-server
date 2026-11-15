package com.github.sparkzxl.oauth.iam.authorization.application.sensitive;

import com.github.sparkzxl.iam.authentication.VerificationMethod;
import com.github.sparkzxl.iam.authentication.VerificationMethodRegistry;
import com.github.sparkzxl.iam.server.assurance.AcrLevel;
import com.github.sparkzxl.iam.server.operation.SensitiveOperation;
import com.github.sparkzxl.iam.server.operation.SensitiveOperationPolicy;
import com.github.sparkzxl.iam.server.operation.SensitiveOperationRequirement;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Apollo 敏感操作确认策略：按 {@link SensitiveOperationType} 注册表 tier 驱动（051 方案 §4.4）。
 *
 * <p>方法必须已在当前部署注册；方法不可达时从 allowedMethods 剔除而非抛异常，
 * 全部不可达才会因要求集为空而 fail-closed。Tier-1 要求 {@code mfa-strong}，只允许能产出强因子的
 * WEBAUTHN（TOTP / SMS_OTP 与会话密码组合只能达成 {@code mfa}，下发即让用户输完码必然失败，违反 B2）；
 * Tier-2 要求 {@code mfa}，允许 TOTP / SMS_OTP / WEBAUTHN。
 * 挑战流程保证验证强度：知识因子来自 BFF 密码登录会话（受 maxAuthenticationAge 约束），
 * 持有因子只在挑战验证成功时产生。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-05
 */
public class ApolloSensitiveOperationPolicy implements SensitiveOperationPolicy {

    /**
     * 认证最大年龄：与 BFF 管理会话时长对齐（D2 常量，M1 不做运行期配置）。
     */
    private static final Duration MAX_AUTHENTICATION_AGE = Duration.ofHours(12);

    /**
     * 策略版本（审计与挑战链路引用）。
     */
    public static final String POLICY_VERSION = "apollo-sensitive-operation-v1";

    private static final Set<String> TIER_ALLOWED_METHODS =
            new LinkedHashSet<>(java.util.Arrays.asList("TOTP", "SMS_OTP", "WEBAUTHN"));

    /**
     * Tier-1（mfa-strong）只允许能产出强因子的方法。
     */
    private static final Set<String> STRONG_ALLOWED_METHODS =
            new LinkedHashSet<>(java.util.Collections.singletonList("WEBAUTHN"));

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
        SensitiveOperationType type = SensitiveOperationType.parse(operation.operationType());
        if (type == null) {
            throw new IllegalArgumentException("sensitive operation type is not registered");
        }
        return evaluate(type, operation.operationReference());
    }

    /**
     * 按场景枚举行评估确认要求（挑战创建前置校验使用，不必先构造框架操作对象）。
     *
     * @param type               场景枚举行
     * @param operationReference 操作引用（用于摘要渲染）
     * @return 确认要求快照
     * @throws IllegalStateException 无任何可达方法时抛出（调用方按 ACR 不可达 fail-closed）
     */
    public SensitiveOperationRequirement evaluate(SensitiveOperationType type,
                                                  String operationReference) {
        if (type == null) {
            throw new IllegalArgumentException("sensitive operation type is required");
        }
        // D1：Passkey 步进落地后 Tier-1 达成 mfa-strong（WEBAUTHN 强因子）；Tier-2 保持 mfa。
        boolean strong = type.tier() == SensitiveOperationType.Tier.TIER_1;
        LinkedHashSet<String> reachable = new LinkedHashSet<>();
        for (String method : strong ? STRONG_ALLOWED_METHODS : TIER_ALLOWED_METHODS) {
            if (registry.findByCode(method).isPresent()) {
                reachable.add(method);
            }
        }
        if (reachable.isEmpty()) {
            throw new IllegalStateException("no confirmation method is reachable");
        }
        String defaultMethod = reachable.contains("TOTP") ? "TOTP" : reachable.iterator().next();
        AcrLevel requiredAcr = strong ? AcrLevel.MFA_STRONG : AcrLevel.MFA;
        return new SensitiveOperationRequirement(requiredAcr, reachable, defaultMethod,
                MAX_AUTHENTICATION_AGE, type.renderSummary(operationReference),
                currentVersion(), "host-policy");
    }

    /**
     * 当前策略版本：基础版本 + 可达方法集合摘要。
     *
     * <p>方法集合变化（启用/停用）会产生新版本；证据消费端在授权线性化点比较该版本，
     * 跨版本证据一律拒绝，避免“验证后策略变更”被继续执行。</p>
     *
     * @return 当前策略版本
     */
    public String currentVersion() {
        List<String> codes = new ArrayList<>();
        for (VerificationMethod method : registry.methods()) {
            codes.add(method.value());
        }
        Collections.sort(codes);
        return POLICY_VERSION + ":" + digest(String.join(",", codes));
    }

    private static String digest(String material) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(material.getBytes(StandardCharsets.UTF_8));
            StringBuilder value = new StringBuilder();
            for (int i = 0; i < 6; i++) {
                value.append(String.format("%02x", hash[i]));
            }
            return value.toString();
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is unavailable", ex);
        }
    }
}
