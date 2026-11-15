package com.github.sparkzxl.oauth.iam.authorization.application;

import com.github.sparkzxl.iam.authentication.VerificationMethod;
import com.github.sparkzxl.iam.authentication.VerificationMethodRegistry;
import com.github.sparkzxl.iam.core.context.TenantId;
import com.github.sparkzxl.sms.autoconfigure.SmsProperties;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.shared.contract.application.ApplicationVerificationPolicySnapshot;
import com.github.sparkzxl.oauth.administration.shared.contract.application.EnabledVerificationPolicyQuery;
import com.github.sparkzxl.oauth.iam.authorization.application.port.CurrentSubjectProvider;
import com.github.sparkzxl.oauth.iam.authorization.application.port.WebAuthnRelyingPartyPort;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.AuthenticatedSubject;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.VerificationCredential;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.UserVerificationCredentialRepository;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/**
 * <p>
 * 当前主体的可用附加验证方式（服务端能力下发）。
 * </p>
 *
 * <p>用户设置页的"建议完成项"只能推荐用户真正能完成的方式：本服务把"这个部署/租户/主体是否具备该方式"
 * 收敛成一个服务端结论，前端不再靠"列表是否为空"猜测。判定口径：</p>
 * <ul>
 *   <li>本地凭据型方式（TOTP / 恢复码）：宿主注册了对应处理器即可用；</li>
 *   <li>短信：部署已开启短信，且租户内至少有一条启用策略允许 {@code SMS_OTP}；主体已绑定短信凭据时始终可管理；</li>
 *   <li>Passkey：当前租户 + 客户端能解析出 WebAuthn RP 配置，或主体已登记 Passkey 凭据。</li>
 * </ul>
 *
 * <p>能力查询失败一律按"不额外推荐"处理：已注册的本地方式照常返回，问不到状态的远程/策略型方式不返回，
 * 避免把"查不到"误报成"需要配置"。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-16
 */
@Service
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class VerificationCapabilityService {

    private final VerificationMethodRegistry registry;
    private final CurrentSubjectProvider subjectProvider;
    private final UserVerificationCredentialRepository credentialRepository;
    private final EnabledVerificationPolicyQuery policyQuery;
    private final WebAuthnRelyingPartyPort relyingPartyPort;
    private final SmsProperties smsProperties;

    /**
     * 创建附加验证能力查询服务。
     *
     * @param registry                 附加验证方法注册表
     * @param subjectProvider          当前受信主体端口
     * @param credentialRepository     附加验证凭据仓储
     * @param policyQuery              租户级启用策略查询
     * @param relyingPartyPortProvider WebAuthn RP 解析器；未启用 Passkey 时可为空
     * @param smsPropertiesProvider    短信部署配置；未配置短信 starter 时可为空
     * @throws IllegalArgumentException 必需依赖为空时抛出
     */
    public VerificationCapabilityService(VerificationMethodRegistry registry,
                                         CurrentSubjectProvider subjectProvider,
                                         UserVerificationCredentialRepository credentialRepository,
                                         EnabledVerificationPolicyQuery policyQuery,
                                         ObjectProvider<WebAuthnRelyingPartyPort> relyingPartyPortProvider,
                                         ObjectProvider<SmsProperties> smsPropertiesProvider) {
        this.registry = Objects.requireNonNull(registry, "registry must not be null");
        this.subjectProvider = Objects.requireNonNull(subjectProvider, "subjectProvider must not be null");
        this.credentialRepository = Objects.requireNonNull(credentialRepository,
                "credentialRepository must not be null");
        this.policyQuery = Objects.requireNonNull(policyQuery, "policyQuery must not be null");
        this.relyingPartyPort = relyingPartyPortProvider == null ? null : relyingPartyPortProvider.getIfAvailable();
        this.smsProperties = smsPropertiesProvider == null ? null : smsPropertiesProvider.getIfAvailable();
    }

    /**
     * 查询当前主体可用的附加验证方式。
     *
     * @return 按稳定顺序排列的可用方式集合
     */
    public Set<VerificationMethod> applicableMethods() {
        AuthenticatedSubject subject = subjectProvider.currentSubject();
        Set<VerificationMethod> methods = new LinkedHashSet<>();
        addIfRegistered(methods, VerificationMethod.TOTP);
        addIfRegistered(methods, VerificationMethod.RECOVERY_CODE);
        if (isSmsApplicable(subject)) {
            addIfRegistered(methods, VerificationMethod.SMS_OTP);
        }
        if (isPasskeyApplicable(subject)) {
            addIfRegistered(methods, VerificationMethod.WEBAUTHN);
        }
        return methods;
    }

    /**
     * 判断短信附加验证是否适用
     *
     * @param subject 当前主体
     * @return 适用时返回 true
     */
    private boolean isSmsApplicable(AuthenticatedSubject subject) {
        if (hasActiveCredential(subject, VerificationMethod.SMS_OTP)) {
            return true;
        }
        if (smsProperties == null || !smsProperties.isEnabled()) {
            return false;
        }
        List<ApplicationVerificationPolicySnapshot> policies;
        try {
            policies = policyQuery.findEnabled(subject.tenantId());
        } catch (RuntimeException exception) {
            return false;
        }
        if (policies == null || policies.isEmpty()) {
            return false;
        }
        for (ApplicationVerificationPolicySnapshot policy : policies) {
            if (policy != null && policy.allowedMethods().contains(VerificationMethod.SMS_OTP.value())) {
                return true;
            }
        }
        return false;
    }

    /**
     * 判断 Passkey 是否适用
     *
     * @param subject 当前主体
     * @return 适用时返回 true
     */
    private boolean isPasskeyApplicable(AuthenticatedSubject subject) {
        if (hasActiveCredential(subject, VerificationMethod.WEBAUTHN)) {
            return true;
        }
        if (relyingPartyPort == null || StringUtils.isBlank(subject.clientId())) {
            return false;
        }
        try {
            return relyingPartyPort.resolve(TenantId.of(subject.tenantId()), subject.clientId()).isPresent();
        } catch (RuntimeException exception) {
            return false;
        }
    }

    private boolean hasActiveCredential(AuthenticatedSubject subject, VerificationMethod method) {
        List<VerificationCredential> credentials;
        try {
            credentials = credentialRepository.findByUser(subject.tenantId(), subject.userId());
        } catch (RuntimeException exception) {
            return false;
        }
        if (credentials == null) {
            return false;
        }
        for (VerificationCredential credential : credentials) {
            if (credential != null && method.value().equals(credential.method()) && credential.isActive()) {
                return true;
            }
        }
        return false;
    }

    private void addIfRegistered(Set<VerificationMethod> methods, VerificationMethod method) {
        if (registry.find(method).isPresent()) {
            methods.add(method);
        }
    }
}
