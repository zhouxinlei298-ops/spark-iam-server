package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import com.github.sparkzxl.iam.authentication.VerificationMethod;
import com.github.sparkzxl.iam.server.assurance.AcrLoaMapping;
import com.github.sparkzxl.iam.server.assurance.AuthenticationAssuranceCapability;
import com.github.sparkzxl.iam.server.assurance.AuthenticationAssuranceCapabilityResult;
import com.github.sparkzxl.iam.server.assurance.AuthenticationAssuranceContext;
import com.github.sparkzxl.iam.server.assurance.AuthenticationAssuranceDecision;
import com.github.sparkzxl.iam.server.interaction.AuthorizationInteractionOrchestrator;
import java.util.Objects;
import java.util.Set;
import com.github.sparkzxl.oauth.administration.shared.contract.application.ApplicationVerificationPolicyQuery;
import com.github.sparkzxl.oauth.administration.shared.contract.application.ApplicationVerificationPolicySnapshot;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.MfaContactFacade;
import com.github.sparkzxl.oauth.iam.authorization.application.VerificationMethodResolver;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.UserVerificationCredentialRepository;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * <p>
 * Apollo 的认证保障可达性证明。
 * </p>
 *
 * <p>这是 SparkIAM 协议核心 {@link AuthenticationAssuranceCapability} 端口的宿主实现：
 * 核心判定“还差哪一等级”后，由本类证明宿主当前是否具备可达的附加验证方法。可达性只取决于
 * 应用附加验证策略（是否触发、允许哪些方法）与主体可用的凭据 / 联系方式，
 * 不依赖 Flow 的具体类型。</p>
 *
 * <p>可达性还要求宿主确实有<b>升级执行者</b>：Apollo 的附加验证由编排（Flow）承载，
 * 因此未装配 {@link AuthorizationInteractionOrchestrator}（例如 {@code spark-iam.flow.enabled=false}）
 * 时直接返回 {@code unsupported}，让核心保持 {@code login_required}，
 * 而不是下发一个宿主无法完成的验证交互。</p>
 *
 * <p>可达等级按方法的因子类别保守估计：TOTP / 短信验证码补“持有”因子（可达 {@code mfa}），
 * WebAuthn 第二因素补“持有 + 固有”且计入强因子（可达 {@code mfa-strong}），恢复码只证明
 * 知识因子、不抬升等级。任一无法证明的情况都返回 {@code unsupported}，由核心保持
 * fail-closed（{@code login_required}），不签发低于要求的授权码。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-14
 */
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class ApolloAuthenticationAssuranceCapability implements AuthenticationAssuranceCapability {

    private final ApplicationVerificationPolicyQuery policyQuery;
    private final MfaContactFacade contactFacade;
    private final UserVerificationCredentialRepository credentialRepository;
    private final ObjectProvider<AuthorizationInteractionOrchestrator> interactionOrchestrator;
    /**
     * 附加验证方法解析：内建与宿主自定义编码统一走注册表。
     */
    private final VerificationMethodResolver verificationMethodResolver;

    /**
     * 创建宿主认证保障能力证明。
     *
     * @param policyQuery                应用附加验证策略查询
     * @param contactFacade              受控联系方式查询，用于判断短信方法是否可用
     * @param credentialRepository       用户已绑定附加验证凭据仓储
     * @param interactionOrchestrator    交互编排器提供者；缺省表示宿主未启用编排，附加验证不可达
     * @param verificationMethodResolver 附加验证方法解析器
     */
    public ApolloAuthenticationAssuranceCapability(ApplicationVerificationPolicyQuery policyQuery,
                                                   MfaContactFacade contactFacade,
                                                   UserVerificationCredentialRepository credentialRepository,
                                                   ObjectProvider<AuthorizationInteractionOrchestrator>
                                                           interactionOrchestrator,
                                                   VerificationMethodResolver verificationMethodResolver) {
        this.policyQuery = Objects.requireNonNull(policyQuery, "policyQuery must not be null");
        this.contactFacade = Objects.requireNonNull(contactFacade, "contactFacade must not be null");
        this.credentialRepository = Objects.requireNonNull(credentialRepository,
                "credentialRepository must not be null");
        this.interactionOrchestrator = Objects.requireNonNull(interactionOrchestrator,
                "interactionOrchestrator must not be null");
        this.verificationMethodResolver = Objects.requireNonNull(verificationMethodResolver,
                "verificationMethodResolver must not be null");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public AuthenticationAssuranceCapabilityResult assess(AuthenticationAssuranceContext context,
                                                          AuthenticationAssuranceDecision decision) {
        AcrLoaMapping mapping = ApolloAssurancePolicySupport.mapping(context.client());
        Integer requiredRank = decision == null ? null : mapping.loaRank(decision.requiredAcr());
        if (requiredRank == null) {
            return AuthenticationAssuranceCapabilityResult.unsupported(
                    "required ACR is not a registered or mapped level");
        }
        if (interactionOrchestrator.getIfAvailable() == null) {
            return AuthenticationAssuranceCapabilityResult.unsupported(
                    "no interaction orchestrator is wired (orchestration disabled)");
        }
        Integer reachableRank = reachableRank(context);
        if (reachableRank == null) {
            return AuthenticationAssuranceCapabilityResult.unsupported(
                    "application verification policy offers no usable step-up method");
        }
        if (reachableRank < requiredRank) {
            return AuthenticationAssuranceCapabilityResult.unsupported(
                    "usable step-up methods cannot reach the required ACR");
        }
        return AuthenticationAssuranceCapabilityResult.supported();
    }

    /**
     * 计算当前请求可达的最高 ACR 等级秩。
     *
     * @param context 认证保障上下文
     * @return 可达等级秩；策略未触发或无可用方法时返回 null
     */
    private Integer reachableRank(AuthenticationAssuranceContext context) {
        String tenantId = ApolloAssurancePolicySupport.tenant(context);
        if (tenantId == null) {
            return null;
        }
        ApplicationVerificationPolicySnapshot policy =
                policyQuery.findActive(tenantId, context.applicationId()).orElse(null);
        if (policy == null || !ApolloAssurancePolicySupport.triggered(context, policy)) {
            return null;
        }
        Set<VerificationMethod> usable = ApolloAssurancePolicySupport.usableMethods(context, policy,
                verificationMethodResolver, credentialRepository, contactFacade);
        Integer reachable = null;
        for (VerificationMethod method : usable) {
            Integer rank = ApolloAssurancePolicySupport.reachableRank(method);
            if (rank != null && (reachable == null || rank > reachable)) {
                reachable = rank;
            }
        }
        return reachable;
    }
}
