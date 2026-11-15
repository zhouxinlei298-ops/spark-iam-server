package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import com.github.sparkzxl.iam.authentication.VerificationMethod;
import com.github.sparkzxl.iam.server.assurance.AcrLoaMapping;
import com.github.sparkzxl.iam.server.assurance.AuthenticationAssuranceContext;
import com.github.sparkzxl.iam.server.assurance.AuthenticationAssuranceDecision;
import com.github.sparkzxl.iam.server.assurance.AuthenticationAssurancePolicy;
import com.github.sparkzxl.iam.server.assurance.MfaEnforcementDecision;
import com.github.sparkzxl.iam.server.client.RegisteredClient;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.shared.contract.application.ApplicationVerificationPolicyQuery;
import com.github.sparkzxl.oauth.administration.shared.contract.application.ApplicationVerificationPolicySnapshot;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.MfaContactFacade;
import com.github.sparkzxl.oauth.iam.authorization.application.VerificationMethodResolver;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.UserVerificationCredentialRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * <p>
 * 客户端 ACR 策略与应用附加验证策略的认证保障判定。
 * </p>
 *
 * <p>这是 SparkIAM 协议核心 {@link AuthenticationAssurancePolicy} 端口的宿主实现。核心只在
 * “ACR 要求未满足”时咨询本策略，因此本类只回答“还差哪一等级”，并给出展示安全的默认方法提示；
 * “宿主是否真的能达到该等级”由 {@link ApolloAuthenticationAssuranceCapability} 证明，
 * 两者都通过后才由核心下发升级信号。</p>
 *
 * <p>判定只读取客户端 ACR 策略（{@code minimum_acr_value} / {@code acr_values} /
 * {@code default_acr_values} / {@code acr_loa_map}）与应用附加验证策略快照，不读取 Flow 类型，
 * 保持“认证不依赖 Flow”的边界。任何无法证明的情况都返回 {@code satisfied}，
 * 由核心维持 fail-closed（{@code login_required}），不静默放行。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-14
 */
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class ApolloAuthenticationAssurancePolicy implements AuthenticationAssurancePolicy {

    /**
     * 升级原因：客户端 ACR 策略或应用附加验证策略要求更高保障。
     */
    private static final String STEP_UP_REASON = "client or application assurance policy requires a higher ACR";

    private final ApplicationVerificationPolicyQuery policyQuery;
    private final MfaContactFacade contactFacade;
    private final UserVerificationCredentialRepository credentialRepository;
    /**
     * 附加验证方法解析：内建与宿主自定义编码统一走注册表。
     */
    private final VerificationMethodResolver verificationMethodResolver;

    /**
     * 创建宿主认证保障策略。
     *
     * @param policyQuery                应用附加验证策略查询
     * @param contactFacade              受控联系方式查询，用于给出短信展示目标
     * @param credentialRepository       用户已绑定附加验证凭据仓储
     * @param verificationMethodResolver 附加验证方法解析器
     */
    public ApolloAuthenticationAssurancePolicy(ApplicationVerificationPolicyQuery policyQuery,
                                               MfaContactFacade contactFacade,
                                               UserVerificationCredentialRepository credentialRepository,
                                               VerificationMethodResolver verificationMethodResolver) {
        this.policyQuery = Objects.requireNonNull(policyQuery, "policyQuery must not be null");
        this.contactFacade = Objects.requireNonNull(contactFacade, "contactFacade must not be null");
        this.credentialRepository = Objects.requireNonNull(credentialRepository,
                "credentialRepository must not be null");
        this.verificationMethodResolver = Objects.requireNonNull(verificationMethodResolver,
                "verificationMethodResolver must not be null");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public AuthenticationAssuranceDecision evaluate(AuthenticationAssuranceContext context) {
        String requiredAcr = strongestUnmetRequirement(context);
        if (requiredAcr == null) {
            return AuthenticationAssuranceDecision.satisfied();
        }
        return AuthenticationAssuranceDecision.mfaRequired(mfaDecision(context), requiredAcr, STEP_UP_REASON);
    }

    /**
     * 计算当前身份尚未达到的最强要求等级。
     *
     * <p>要求来源：客户端 {@code minimum_acr_value} 下限、请求 {@code acr_values}（缺省时用
     * {@code default_acr_values}），以及应用附加验证策略触发时的 {@code target_acr}。
     * 未登记（含未映射的自定义 URN）的要求不计入：核心已按 fail-closed 处理，
     * 本策略不猜测其语义。</p>
     *
     * @param context 认证保障上下文
     * @return 最强未达要求 URN；全部已达到或无法证明时返回 {@code null}
     */
    private String strongestUnmetRequirement(AuthenticationAssuranceContext context) {
        AcrLoaMapping mapping = ApolloAssurancePolicySupport.mapping(context.client());
        String achieved = ApolloAssurancePolicySupport.achievedAcr(context.identity());
        String strongest = null;
        int strongestRank = -1;
        for (String candidate : requirements(context)) {
            Integer rank = mapping.loaRank(candidate);
            if (rank == null || rank <= strongestRank) {
                continue;
            }
            if (!ApolloAssurancePolicySupport.satisfies(achieved, candidate, mapping)) {
                strongest = candidate;
                strongestRank = rank;
            }
        }
        return strongest;
    }

    /**
     * 收集本次请求的 ACR 要求集合（不做满足判定）。
     *
     * @param context 认证保障上下文
     * @return 去重后的要求 URN 集合
     */
    private Set<String> requirements(AuthenticationAssuranceContext context) {
        Set<String> requirements = new LinkedHashSet<>();
        RegisteredClient client = context.client();
        if (StringUtils.isNotBlank(client.minimumAcrValue())) {
            requirements.add(client.minimumAcrValue().trim());
        }
        if (StringUtils.isNotBlank(context.request().acrValues())) {
            for (String value : context.request().acrValues().split("\\s+")) {
                if (StringUtils.isNotBlank(value)) {
                    requirements.add(value.trim());
                }
            }
        } else if (client.defaultAcrValues() != null) {
            for (String value : client.defaultAcrValues()) {
                if (StringUtils.isNotBlank(value)) {
                    requirements.add(value.trim());
                }
            }
        }
        ApplicationVerificationPolicySnapshot policy = activePolicy(context);
        if (policy != null && ApolloAssurancePolicySupport.triggered(context, policy)
                && StringUtils.isNotBlank(policy.targetAcr())) {
            requirements.add(policy.targetAcr().trim());
        }
        return requirements;
    }

    /**
     * 组装默认方法提示：优先应用策略默认方法，否则回退到 TOTP。
     *
     * <p>只携带展示安全字段（方法编码、脱敏目标、是否已绑定）；不包含任何服务端挑战属性。</p>
     *
     * @param context 认证保障上下文
     * @return MFA 执行决策
     */
    private MfaEnforcementDecision mfaDecision(AuthenticationAssuranceContext context) {
        ApplicationVerificationPolicySnapshot policy = activePolicy(context);
        VerificationMethod method = policy == null
                ? null : ApolloAssurancePolicySupport.verificationMethod(
                verificationMethodResolver, policy.defaultMethod());
        if (method == null) {
            method = VerificationMethod.TOTP;
        }
        String tenantId = ApolloAssurancePolicySupport.tenant(context);
        String subject = ApolloAssurancePolicySupport.subject(context);
        boolean bound = ApolloAssurancePolicySupport.bound(tenantId, subject, method, credentialRepository);
        String maskedTarget = VerificationMethod.SMS_OTP.equals(method)
                ? ApolloAssurancePolicySupport.maskedPhoneNumber(tenantId, subject, contactFacade) : null;
        return MfaEnforcementDecision.required(method.value(), maskedTarget, bound);
    }

    private ApplicationVerificationPolicySnapshot activePolicy(AuthenticationAssuranceContext context) {
        String tenantId = ApolloAssurancePolicySupport.tenant(context);
        if (tenantId == null) {
            return null;
        }
        return policyQuery.findActive(tenantId, context.applicationId()).orElse(null);
    }
}
