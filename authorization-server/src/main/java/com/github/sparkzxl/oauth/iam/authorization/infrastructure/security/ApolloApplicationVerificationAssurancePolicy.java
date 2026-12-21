package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import cn.hutool.core.util.DesensitizedUtil;
import com.github.sparkzxl.iam.authentication.AuthenticationMethod;
import com.github.sparkzxl.iam.authentication.VerificationMethod;
import com.github.sparkzxl.iam.flow.FlowContext;
import com.github.sparkzxl.iam.server.assurance.AcrLevel;
import com.github.sparkzxl.iam.server.assurance.AcrSatisfactionPolicy;
import com.github.sparkzxl.iam.server.flow.FlowContextAccessor;
import com.github.sparkzxl.iam.server.flow.builtin.AssuranceAssessmentPolicy;
import com.github.sparkzxl.iam.server.flow.builtin.AssuranceDecision;
import java.util.*;
import com.github.sparkzxl.oauth.administration.shared.contract.application.ApplicationVerificationPolicyQuery;
import com.github.sparkzxl.oauth.administration.shared.contract.application.ApplicationVerificationPolicySnapshot;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.MfaContactFacade;
import com.github.sparkzxl.oauth.iam.authorization.application.VerificationMethodResolver;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.UserVerificationCredentialRepository;
import com.github.sparkzxl.oauth.sharedkernel.identity.SubjectId;
import com.github.sparkzxl.oauth.sharedkernel.identity.TenantId;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * <p>
 * 按应用评估附加验证需求，Passkey 不默认触发附加验证。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-11 13:00:00
 */
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class ApolloApplicationVerificationAssurancePolicy implements AssuranceAssessmentPolicy {
    /**
     * 短信验证码产品冷却时间，与短信一次性存储的 TTL 保持一致。
     */
    private static final int SMS_RESEND_COOLDOWN_SECONDS = 60;

    private final ApplicationVerificationPolicyQuery policyQuery;
    private final MfaContactFacade contactFacade;
    /**
     * 已绑定凭据查询：策略要求附加验证但主体没有可用凭据时必须引导绑定，而不是静默跳过。
     */
    private final UserVerificationCredentialRepository credentialRepository;
    /**
     * 附加验证方法解析：内建与宿主自定义编码统一走注册表。
     */
    private final VerificationMethodResolver verificationMethodResolver;
    private final AcrSatisfactionPolicy acrSatisfactionPolicy = new AcrSatisfactionPolicy();

    /**
     * 创建应用附加验证策略。
     *
     * @param policyQuery                策略查询
     * @param contactFacade              受控联系方式查询
     * @param credentialRepository       用户已绑定附加验证凭据仓储
     * @param verificationMethodResolver 附加验证方法解析器
     * @throws IllegalArgumentException 依赖为空时抛出
     */
    public ApolloApplicationVerificationAssurancePolicy(ApplicationVerificationPolicyQuery policyQuery,
                                                        MfaContactFacade contactFacade,
                                                        UserVerificationCredentialRepository credentialRepository,
                                                        VerificationMethodResolver verificationMethodResolver) {
        this.policyQuery = Objects.requireNonNull(policyQuery, "policyQuery must not be null");
        this.contactFacade = Objects.requireNonNull(contactFacade, "contactFacade must not be null");
        this.credentialRepository = Objects.requireNonNull(credentialRepository, "credentialRepository must not be null");
        this.verificationMethodResolver = Objects.requireNonNull(verificationMethodResolver,
                "verificationMethodResolver must not be null");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public AssuranceDecision assess(FlowContext context) {
        if (context.identity() == null || AuthenticationMethod.PASSKEY.value().equals(context.getString("authentication_method"))) {
            return AssuranceDecision.accepted(acr(context), amr(context));
        }
        // 同一次交互内附加验证已经成功完成时，assurance-assessment 任务会在 verification 之后再次
        // 调用本策略。这里必须接受本次附加验证结果，否则始终触发的策略会再次要求验证（死循环），
        // 表现为验证码校验成功后仍返回 assurance_required。verification_method/acr 只在完整验证
        // 成功后由 VerificationTask 写入上下文。
        if (context.getString("verification_method") != null) {
            return AssuranceDecision.accepted(context.getString("verification_acr"), amr(context));
        }
        String tenantId = tenant(context);
        ApplicationVerificationPolicySnapshot policy = policyQuery.findActive(tenantId, context.clientId())
                .orElse(null);
        if (policy == null || !triggered(context, policy)) {
            return AssuranceDecision.accepted(acr(context), amr(context));
        }
        VerificationMethod defaultMethod = verificationMethodResolver.require(policy.defaultMethod());
        Map<String, String> maskedTargets = maskedTargets(tenantId, context, policy);
        if (maskedTargets.isEmpty()) {
            // 策略要求附加验证，但当前主体没有任何可用凭据：fail-closed 并下发可配置引导，
            // 不得静默跳过强制 2FA（决策 D5）。
            return AssuranceDecision.enrollmentRequired(enrollmentCandidates(policy));
        }
        if (!maskedTargets.containsKey(defaultMethod.value())) {
            // 默认方法在当前主体上不可用；仍允许策略内其他可用方法，全部不可用时视为无需附加验证。
            VerificationMethod fallback = firstUsable(policy, maskedTargets, defaultMethod);
            if (fallback == null) {
                return AssuranceDecision.enrollmentRequired(enrollmentCandidates(policy));
            }
            defaultMethod = fallback;
        }
        Set<VerificationMethod> allowed = new LinkedHashSet<>();
        for (String method : policy.allowedMethods()) {
            VerificationMethod candidate = verificationMethodResolver.resolveOrNull(method);
            if (candidate == null) {
                continue;
            }
            if (maskedTargets.containsKey(candidate.value())) {
                allowed.add(candidate);
            }
        }
        if (allowed.isEmpty()) {
            return AssuranceDecision.enrollmentRequired(enrollmentCandidates(policy));
        }
        allowed.remove(defaultMethod);
        Set<VerificationMethod> ordered = new LinkedHashSet<>();
        ordered.add(defaultMethod);
        ordered.addAll(allowed);
        return AssuranceDecision.required(defaultMethod, ordered, maskedTargets,
                publicAttributes(ordered, policy.userChoiceAllowed()));
    }

    /**
     * 解析策略允许的绑定候选方法，默认方法优先。
     *
     * <p>候选是否支持在授权交互内绑定由框架按方法能力描述器判定；本方法只按业务策略给出
     * 有序、去重的候选取值，不猜测方法能力。策略未登记的方法一律跳过。</p>
     *
     * @param policy 应用附加验证策略
     * @return 有序候选方法集合；策略无可用取值时为空集合
     */
    private Set<VerificationMethod> enrollmentCandidates(ApplicationVerificationPolicySnapshot policy) {
        Set<VerificationMethod> candidates = new LinkedHashSet<>();
        VerificationMethod preferred = parseMethod(policy.defaultMethod());
        if (preferred != null) {
            candidates.add(preferred);
        }
        for (String method : policy.allowedMethods()) {
            VerificationMethod candidate = parseMethod(method);
            if (candidate != null) {
                candidates.add(candidate);
            }
        }
        return candidates;
    }

    /**
     * 解析策略中的附加验证方法编码
     *
     * @param value 方法编码
     * @return 已登记的方法；空值或未登记取值返回 {@code null}
     */
    private VerificationMethod parseMethod(String value) {
        return verificationMethodResolver.resolveOrNull(value);
    }

    /**
     * 解析策略允许且当前主体可用的投递目标。
     *
     * <p>SMS 需要租户内可读的手机号；无法读取时该方法不进入允许集合，避免产生必然失败的挑战。</p>
     *
     * @param tenantId 租户
     * @param context  Flow 上下文
     * @param policy   应用附加验证策略
     * @return “方法编码 -> 脱敏展示目标”映射；无目标的方法为 null 值
     */
    private Map<String, String> maskedTargets(String tenantId, FlowContext context,
                                              ApplicationVerificationPolicySnapshot policy) {
        Map<String, String> targets = new LinkedHashMap<>();
        for (String method : policy.allowedMethods()) {
            VerificationMethod candidate = verificationMethodResolver.resolveOrNull(method);
            if (candidate == null) {
                continue;
            }
            if (candidate.equals(VerificationMethod.TOTP) || candidate.equals(VerificationMethod.WEBAUTHN)) {
                // 只有已绑定凭据的方法才是"当前主体可用"的方法；未绑定时方法不进入可用集合。
                if (!hasBoundCredential(tenantId, context, candidate)) {
                    continue;
                }
                targets.put(candidate.value(), null);
                continue;
            }
            if (!candidate.equals(VerificationMethod.SMS_OTP)) {
                targets.put(candidate.value(), null);
                continue;
            }
            String target = contactFacade.revealPhoneNumber(TenantId.of(tenantId),
                    SubjectId.of(context.identity().principal().subject()));
            if (target != null && !target.trim().isEmpty()) {
                targets.put(candidate.value(), DesensitizedUtil.mobilePhone(target));
            }
        }
        return targets;
    }

    /**
     * 判断主体是否已绑定该方法可用的凭据。
     *
     * <p>主体标识不是数字主键（例如联合身份）时不做绑定检查，保持既有行为，避免误判为"未绑定"。</p>
     *
     * @param tenantId 租户
     * @param context  Flow 上下文
     * @param method   附加验证方法
     * @return 已绑定返回 true；主体非数字主键时返回 true（不拦截）
     */
    private boolean hasBoundCredential(String tenantId, FlowContext context, VerificationMethod method) {
        String subject = context.identity() == null || context.identity().principal() == null
                ? null : context.identity().principal().subject();
        long userId;
        try {
            userId = Long.parseLong(subject);
        } catch (RuntimeException exception) {
            return true;
        }
        return credentialRepository.findActive(tenantId, userId, method.value()).isPresent();
    }

    /**
     * 在策略允许集合内选择第一个可用的非默认方法。
     *
     * @param policy        应用附加验证策略
     * @param maskedTargets 已解析的可用目标
     * @param excluded      需要排除的方法
     * @return 可用方法；没有其他可用方法时返回 {@code null}
     */
    private VerificationMethod firstUsable(ApplicationVerificationPolicySnapshot policy,
                                           Map<String, String> maskedTargets, VerificationMethod excluded) {
        for (String method : policy.allowedMethods()) {
            VerificationMethod candidate = verificationMethodResolver.resolveOrNull(method);
            if (candidate == null) {
                continue;
            }
            if (!candidate.equals(excluded) && maskedTargets.containsKey(candidate.value())) {
                return candidate;
            }
        }
        return null;
    }

    /**
     * 构造可公开的交互属性。
     *
     * @param allowed           允许的附加验证方法
     * @param userChoiceAllowed 策略是否允许用户切换方法
     * @return 公开属性；始终显式下发 {@code userChoiceAllowed}，SMS 可重发时附带冷却时间
     */
    private Map<String, Object> publicAttributes(Set<VerificationMethod> allowed, boolean userChoiceAllowed) {
        Map<String, Object> attributes = new LinkedHashMap<>();
        // 显式暴露策略开关，前端不再用"允许方法数 > 1"近似。
        attributes.put("userChoiceAllowed", userChoiceAllowed);
        if (allowed.contains(VerificationMethod.SMS_OTP)) {
            attributes.put("resendAfterSeconds", SMS_RESEND_COOLDOWN_SECONDS);
        }
        return attributes;
    }

    private boolean triggered(FlowContext context, ApplicationVerificationPolicySnapshot policy) {
        String mode = policy.triggerMode().toUpperCase();
        if ("ALWAYS".equals(mode)) return true;
        if ("ON_SENSITIVE".equals(mode)) {
            Set<String> scopes = FlowContextAccessor.getScopes(context);
            return policy.triggerScopes().stream().anyMatch(scopes::contains);
        }
        if ("ON_HIGH_ACR".equals(mode)) {
            // 按策略 target_acr 做 LoA 偏序比较：请求的任一 acr_value 达到或超过目标等级即触发；
            // 未登记 URN 无法证明等级，一律不满足（不猜测语义）。
            String target = policy.targetAcr();
            if (target == null) {
                return false;
            }
            String requested = stringValue(context.clientAttributes().get("acr_values"));
            if (requested == null) {
                return false;
            }
            for (String value : requested.trim().split("[\\s,]+")) {
                if (!value.isEmpty() && acrSatisfactionPolicy.satisfies(value, target)) {
                    return true;
                }
            }
            return false;
        }
        return false;
    }

    private String tenant(FlowContext context) {
        String tenantId = stringValue(context.clientAttributes().get(FlowContext.KEY_TENANT_ID));
        if (tenantId == null && context.identity().principal().tenantId() != null) {
            tenantId = context.identity().principal().tenantId();
        }
        if (tenantId == null || tenantId.trim().isEmpty()) {
            throw new IllegalArgumentException("tenant is required");
        }
        return tenantId;
    }

    private String acr(FlowContext context) {
        // 方案二：只有 AcrLevel 已登记的等级才作为对外 ACR。未登记取值（机制自报的
        // Passkey/Social URN、历史别名 urn:spark-iam:acr:pwd-otp）一律不外发，
        // 返回 null 让框架按可信 FactorEvidence 推导，避免绕过严格断言。
        String declared = context.getString("authentication_acr");
        return AcrLevel.fromUrn(declared) == null ? null : declared;
    }

    private Set<String> amr(FlowContext context) {
        Object value = context.attributes().get("authentication_amr");
        if (!(value instanceof Collection)) return Collections.emptySet();
        Set<String> result = new LinkedHashSet<>();
        for (Object item : (Collection<?>) value) {
            if (item != null) result.add(String.valueOf(item));
        }
        return Collections.unmodifiableSet(result);
    }

    private static String stringValue(Object value) {
        return value == null ? null : String.valueOf(value);
    }
}
