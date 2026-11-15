package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import cn.hutool.core.util.DesensitizedUtil;
import com.github.sparkzxl.iam.authentication.VerificationMethod;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.server.assurance.AcrLevel;
import com.github.sparkzxl.iam.server.assurance.AcrLoaMapping;
import com.github.sparkzxl.iam.server.assurance.AcrSatisfactionPolicy;
import com.github.sparkzxl.iam.server.assurance.AuthenticationAssuranceContext;
import com.github.sparkzxl.iam.server.client.RegisteredClient;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.shared.contract.application.ApplicationVerificationPolicySnapshot;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.MfaContactFacade;
import com.github.sparkzxl.oauth.iam.authorization.application.VerificationMethodResolver;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.UserVerificationCredentialRepository;
import com.github.sparkzxl.oauth.sharedkernel.identity.SubjectId;
import com.github.sparkzxl.oauth.sharedkernel.identity.TenantId;

/**
 * <p>
 * 宿主认证保障判定的共用读模型：ACR 映射、达成等级、策略触发与可用方法。
 * </p>
 *
 * <p>供 {@link ApolloAuthenticationAssurancePolicy}（判定“还差哪一等级”）与
 * {@link ApolloAuthenticationAssuranceCapability}（证明“能不能达到”）共用，避免两处各自
 * 解释客户端 ACR 策略、应用附加验证触发条件与凭据可用性而产生口径漂移。</p>
 *
 * <p>所有方法都不抛异常：宿主配置缺失或主体非数值主键时返回“无法证明”，由调用方按
 * fail-closed 处理。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-14
 */
final class ApolloAssurancePolicySupport {

    private static final String TRIGGER_ALWAYS = "ALWAYS";
    private static final String TRIGGER_ON_SENSITIVE = "ON_SENSITIVE";
    private static final String TRIGGER_ON_HIGH_ACR = "ON_HIGH_ACR";

    private static final AcrSatisfactionPolicy ACR_SATISFACTION_POLICY = new AcrSatisfactionPolicy();

    private ApolloAssurancePolicySupport() {
    }

    /**
     * 组装客户端可见的 ACR → LoA 映射；客户端配置非法时退回内置等级。
     *
     * @param client 已注册客户端
     * @return ACR 映射
     */
    static AcrLoaMapping mapping(RegisteredClient client) {
        try {
            return AcrLoaMapping.withOverrides(client == null ? null : client.acrLoaMap());
        } catch (RuntimeException invalidClientMapping) {
            return AcrLoaMapping.defaults();
        }
    }

    /**
     * 判断已达成 ACR 是否达到要求等级。
     *
     * @param achievedAcr 已达成 URN；无法证明时为 null
     * @param requiredAcr 要求 URN
     * @param mapping     ACR 映射
     * @return 达到时返回 true
     */
    static boolean satisfies(String achievedAcr, String requiredAcr, AcrLoaMapping mapping) {
        return ACR_SATISFACTION_POLICY.satisfies(achievedAcr, requiredAcr, mapping);
    }

    /**
     * 读取身份上已登记的 {@code acr} 声明。
     *
     * @param identity 已认证身份
     * @return ACR URN；未声明时返回 null
     */
    static String achievedAcr(AuthenticatedIdentity identity) {
        if (identity == null || identity.claims() == null) {
            return null;
        }
        Object acr = identity.claims().get("acr");
        return acr == null ? null : String.valueOf(acr);
    }

    /**
     * 解析租户标识。
     *
     * @param context 认证保障上下文
     * @return 租户标识；无法解析时返回 null
     */
    static String tenant(AuthenticationAssuranceContext context) {
        AuthenticatedIdentity identity = context.identity();
        String tenantId = identity == null || identity.principal() == null
                ? null : identity.principal().tenantId();
        return StringUtils.isBlank(tenantId) ? null : tenantId.trim();
    }

    /**
     * 解析主体标识。
     *
     * @param context 认证保障上下文
     * @return 主体标识；无法解析时返回 null
     */
    static String subject(AuthenticationAssuranceContext context) {
        AuthenticatedIdentity identity = context.identity();
        return identity == null || identity.principal() == null ? null : identity.principal().subject();
    }

    /**
     * 判断应用附加验证策略是否对本次请求触发。
     *
     * @param context 认证保障上下文
     * @param policy  应用附加验证策略快照
     * @return 触发时返回 true
     */
    static boolean triggered(AuthenticationAssuranceContext context,
                             ApplicationVerificationPolicySnapshot policy) {
        if (policy == null) {
            return false;
        }
        String mode = policy.triggerMode() == null ? "" : policy.triggerMode().toUpperCase();
        if (TRIGGER_ALWAYS.equals(mode)) {
            return true;
        }
        if (TRIGGER_ON_SENSITIVE.equals(mode)) {
            return policy.triggerScopes().stream().anyMatch(context.scopes()::contains);
        }
        if (TRIGGER_ON_HIGH_ACR.equals(mode)) {
            return satisfies(achievedAcr(context.identity()), policy.targetAcr(), mapping(context.client()));
        }
        return false;
    }

    /**
     * 计算策略允许且当前主体可用的附加验证方法。
     *
     * <p>只有已绑定凭据的方法（TOTP / WebAuthn 第二因素）或可读取到联系方式的短信才是
     * “当前主体可用”的方法；未绑定的方法不进入集合，避免产生必然失败的挑战。</p>
     *
     * @param context              认证保障上下文
     * @param policy               应用附加验证策略快照
     * @param credentialRepository 凭据仓储
     * @param contactFacade        联系方式查询
     * @return 可用方法集合；无可用方法时为空集合
     */
    static Set<VerificationMethod> usableMethods(AuthenticationAssuranceContext context,
                                                 ApplicationVerificationPolicySnapshot policy,
                                                 VerificationMethodResolver verificationMethodResolver,
                                                 UserVerificationCredentialRepository credentialRepository,
                                                 MfaContactFacade contactFacade) {
        if (policy == null || policy.allowedMethods() == null || policy.allowedMethods().isEmpty()) {
            return Collections.emptySet();
        }
        String tenantId = tenant(context);
        String subject = subject(context);
        Set<VerificationMethod> usable = new LinkedHashSet<>();
        for (String value : policy.allowedMethods()) {
            VerificationMethod method = verificationMethod(verificationMethodResolver, value);
            if (method == null) {
                continue;
            }
            if (VerificationMethod.SMS_OTP.equals(method)) {
                if (maskedPhoneNumber(tenantId, subject, contactFacade) != null) {
                    usable.add(method);
                }
                continue;
            }
            if (bound(tenantId, subject, method, credentialRepository)) {
                usable.add(method);
            }
        }
        return usable;
    }

    /**
     * 计算某附加验证方法可达的最高 ACR 等级秩。
     *
     * <p>TOTP / 短信验证码只补“持有”因子（可达成 {@code mfa}），WebAuthn 第二因素补
     * “持有 + 固有”且计入强因子（可达成 {@code mfa-strong}）；恢复码只证明知识因子，
     * 不抬升等级。</p>
     *
     * @param method 附加验证方法
     * @return 可达等级秩；方法不抬升等级时返回 null
     */
    static Integer reachableRank(VerificationMethod method) {
        if (VerificationMethod.WEBAUTHN.equals(method)) {
            return AcrLevel.MFA_STRONG.loaRank();
        }
        if (VerificationMethod.TOTP.equals(method) || VerificationMethod.SMS_OTP.equals(method)) {
            return AcrLevel.MFA.loaRank();
        }
        return null;
    }

    /**
     * 判断主体是否已绑定该方法可用的凭据。
     *
     * @param tenantId             租户标识
     * @param subject              主体标识
     * @param method               附加验证方法
     * @param credentialRepository 凭据仓储
     * @return 已绑定返回 true；主体非数值主键或租户缺失时按保守可达处理（返回 true）
     */
    static boolean bound(String tenantId, String subject, VerificationMethod method,
                         UserVerificationCredentialRepository credentialRepository) {
        Long userId = numericSubject(subject);
        if (userId == null || tenantId == null) {
            return true;
        }
        if (!VerificationMethod.TOTP.equals(method) && !VerificationMethod.WEBAUTHN.equals(method)) {
            return true;
        }
        return credentialRepository.findActive(tenantId, userId, method.value()).isPresent();
    }

    /**
     * 读取脱敏后的短信展示目标。
     *
     * @param tenantId      租户标识
     * @param subject       主体标识
     * @param contactFacade 联系方式查询
     * @return 脱敏手机号；无法读取时返回 null
     */
    static String maskedPhoneNumber(String tenantId, String subject, MfaContactFacade contactFacade) {
        Long userId = numericSubject(subject);
        if (userId == null || tenantId == null) {
            return null;
        }
        String target = contactFacade.revealPhoneNumber(TenantId.of(tenantId), SubjectId.of(String.valueOf(userId)));
        return StringUtils.isBlank(target) ? null : DesensitizedUtil.mobilePhone(target);
    }

    /**
     * 解析附加验证方法编码。
     *
     * @param verificationMethodResolver 附加验证方法解析器
     * @param value                      方法编码
     * @return 方法；空值或未支持时返回 null
     */
    static VerificationMethod verificationMethod(VerificationMethodResolver verificationMethodResolver, String value) {
        return verificationMethodResolver.resolveOrNull(value);
    }

    private static Long numericSubject(String subject) {
        if (StringUtils.isBlank(subject)) {
            return null;
        }
        try {
            return Long.parseLong(subject);
        } catch (RuntimeException notANumericSubject) {
            return null;
        }
    }
}
