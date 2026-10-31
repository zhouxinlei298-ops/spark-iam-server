package org.apollo.oauth.iam.authorization.application.sensitive;

import com.github.sparkzxl.iam.core.assurance.FactorCategory;
import com.github.sparkzxl.iam.core.assurance.FactorEvidence;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import org.apollo.oauth.administration.platform.application.port.SmsApiService;
import org.apollo.oauth.administration.platform.domain.model.SmsTemplateEnum;
import org.apollo.oauth.administration.shared.contract.identity.MfaContactFacade;
import org.apollo.oauth.iam.authorization.application.exception.SensitiveOperationException;
import org.apollo.oauth.iam.authorization.application.port.SmsCodeService;
import org.apollo.oauth.iam.authorization.application.port.TotpCodeVerifier;
import org.apollo.oauth.iam.authorization.application.port.VerificationSecretCipher;
import org.apollo.oauth.iam.authorization.domain.model.VerificationCredential;
import org.apollo.oauth.iam.authorization.domain.repository.UserVerificationCredentialRepository;
import org.apollo.oauth.sharedkernel.identity.SubjectId;
import org.apollo.oauth.sharedkernel.identity.TenantId;
import org.springframework.stereotype.Service;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

/**
 * 敏感操作步进因子服务：可用因子查询、TOTP/SMS 验证与会话知识因子解析（051 方案 §4.5）。
 *
 * <p>全部能力复用登录侧同源内核：TOTP 凭证校验、SMS 通道与验证码存储（与登录侧共享
 * 键空间，实现"按主体+手机号统一频控"，§4.8）。步进验证产生的 {@link FactorEvidence}
 * 只在本方法返回时创建，是服务端可信证据的唯一来源。</p>
 *
 * <p>知识因子（B13）：管理台 Bearer 身份仅经 BFF 密码登录建立；claims 携带 amr 时必须
 * 含 {@code pwd}，amr 缺失（token 刷新后 claims 重载）按"密码建立的 BFF 会话"处理。
 * 未来管理台接入非密码登录通道时，此假设必须重新评审。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-31
 */
@Slf4j
@Service
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class SensitiveOperationFactorService {

    private static final String METHOD_TOTP = "TOTP";
    private static final String METHOD_SMS_OTP = "SMS_OTP";

    private final UserVerificationCredentialRepository credentialRepository;
    private final VerificationSecretCipher secretCipher;
    private final TotpCodeVerifier totpCodeVerifier;
    private final SmsApiService smsApiService;
    private final SmsCodeService smsCodeService;
    private final MfaContactFacade contactFacade;
    private final SensitiveOperationChallengeStore challengeStore;

    /**
     * 创建步进因子服务。
     *
     * @param credentialRepository 附加验证凭据仓储
     * @param secretCipher         敏感材料加密端口
     * @param totpCodeVerifier     TOTP 动态码校验端口
     * @param smsApiService        短信发送服务
     * @param smsCodeService       验证码校验服务
     * @param contactFacade        受控联系方式查询
     * @param challengeStore       步进挑战存储（TOTP 同码防重放护栏）
     */
    public SensitiveOperationFactorService(UserVerificationCredentialRepository credentialRepository,
                                           VerificationSecretCipher secretCipher,
                                           TotpCodeVerifier totpCodeVerifier,
                                           SmsApiService smsApiService,
                                           SmsCodeService smsCodeService,
                                           MfaContactFacade contactFacade,
                                           SensitiveOperationChallengeStore challengeStore) {
        this.credentialRepository = credentialRepository;
        this.secretCipher = secretCipher;
        this.totpCodeVerifier = totpCodeVerifier;
        this.smsApiService = smsApiService;
        this.smsCodeService = smsCodeService;
        this.contactFacade = contactFacade;
        this.challengeStore = challengeStore;
    }

    /**
     * 查询主体当前可用的步进持有因子（持有 ACTIVE 凭证），顺序 TOTP 优先。
     *
     * @param homeTenantId 主体归属租户
     * @param userId       主体用户 ID
     * @return 可用方法集合（TOTP / SMS_OTP）
     */
    public Set<String> availablePossessionMethods(String homeTenantId, long userId) {
        Set<String> methods = new LinkedHashSet<>();
        if (findActive(homeTenantId, userId, METHOD_TOTP).isPresent()) {
            methods.add(METHOD_TOTP);
        }
        if (findActive(homeTenantId, userId, METHOD_SMS_OTP).isPresent()) {
            methods.add(METHOD_SMS_OTP);
        }
        return methods;
    }

    /**
     * 发送步进 SMS 验证码；通道异常即失败（fail-closed，B8）。
     *
     * @param homeTenantId 主体归属租户
     * @param userId       主体用户 ID
     * @param subject      主体标识
     * @throws SensitiveOperationException 发送失败或投递目标不可用时抛出
     */
    public void sendSmsCode(String homeTenantId, long userId, String subject) {
        String target = smsDeliveryTarget(homeTenantId, userId, subject);
        try {
            Boolean sent = smsApiService.sendVerificationCode(target, SmsTemplateEnum.LOGIN);
            if (!Boolean.TRUE.equals(sent)) {
                throw new SensitiveOperationException(SensitiveOperationErrorCode.SENSITIVE_OPERATION_SMS_UNAVAILABLE,
                        "SMS verification code was not sent");
            }
        } catch (SensitiveOperationException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            // 60s 冷却与通道故障统一按发送失败 fail-closed；冷却由前端计时与 SMS 键 TTL 兜底。
            log.info("Sensitive operation SMS delivery failed: {}", exception.getMessage());
            throw new SensitiveOperationException(SensitiveOperationErrorCode.SENSITIVE_OPERATION_SMS_UNAVAILABLE,
                    "SMS verification code delivery failed", exception, null);
        }
    }

    /**
     * 校验 TOTP 动态码并产出持有因子证据。
     *
     * @param homeTenantId 主体归属租户
     * @param userId       主体用户 ID
     * @param subject      主体标识
     * @param clientId     客户端标识
     * @param code         六位动态码
     * @return 持有因子证据（verifiedAt 为当下）
     * @throws SensitiveOperationException 校验失败（CODE_INVALID）时抛出
     */
    public FactorEvidence verifyTotp(String homeTenantId, long userId, String subject,
                                     String clientId, String code) {
        VerificationCredential credential = findActive(homeTenantId, userId, METHOD_TOTP)
                .orElseThrow(() -> new SensitiveOperationException(
                        SensitiveOperationErrorCode.SENSITIVE_OPERATION_FACTOR_REQUIRED,
                        "TOTP credential is not available"));
        if (!credential.isUsableAt(Instant.now())) {
            throw new SensitiveOperationException(
                    SensitiveOperationErrorCode.SENSITIVE_OPERATION_FACTOR_REQUIRED,
                    "TOTP credential is not usable");
        }
        boolean verified;
        try {
            verified = totpCodeVerifier.verify(secretCipher.decrypt(credential.secretCiphertext()),
                    Integer.parseInt(code));
        } catch (RuntimeException exception) {
            verified = false;
        }
        if (!verified) {
            credentialRepository.recordFailure(credential.id(), Instant.now());
            throw invalidCode();
        }
        // D9：凭证级最近使用码护栏，30 秒窗口内同码不重复接受（防肩窥重放）。
        if (!challengeStore.tryAcquireTotpReplayGuard(String.valueOf(credential.id()), code)) {
            credentialRepository.recordFailure(credential.id(), Instant.now());
            throw invalidCode();
        }
        credentialRepository.recordSuccess(credential.id(), Instant.now());
        return possessionEvidence(subject, homeTenantId, clientId, METHOD_TOTP);
    }

    /**
     * 校验 SMS 验证码并产出持有因子证据（验证码一次性消费，验证后即焚）。
     *
     * @param homeTenantId 主体归属租户
     * @param userId       主体用户 ID
     * @param subject      主体标识
     * @param clientId     客户端标识
     * @param code         六位验证码
     * @return 持有因子证据（verifiedAt 为当下）
     * @throws SensitiveOperationException 校验失败（CODE_INVALID）时抛出
     */
    public FactorEvidence verifySms(String homeTenantId, long userId, String subject,
                                    String clientId, String code) {
        String target = smsDeliveryTarget(homeTenantId, userId, subject);
        boolean verified;
        try {
            verified = smsCodeService.checkVerificationCode(target, code, SmsTemplateEnum.LOGIN);
        } catch (RuntimeException exception) {
            log.info("Sensitive operation SMS code check failed: {}", exception.getMessage());
            throw invalidCode();
        }
        if (!verified) {
            throw invalidCode();
        }
        return possessionEvidence(subject, homeTenantId, clientId, METHOD_SMS_OTP);
    }

    /**
     * 解析会话知识因子证据：密码建立的 BFF 会话（amr 含 pwd 或 claims 已重载）。
     *
     * @param identity 当前认证身份
     * @param clientId 客户端标识
     * @return 知识因子证据；会话非密码建立时为空（调用方按 ACR 不可达 fail-closed）
     */
    public Optional<FactorEvidence> knowledgeEvidence(AuthenticatedIdentity identity, String clientId) {
        if (identity.authenticatedAt() == null) {
            return Optional.empty();
        }
        if (!isPasswordEstablished(identity)) {
            return Optional.empty();
        }
        return Optional.of(new FactorEvidence(identity.principal().subject(),
                identity.principal().tenantId(), clientId, "PASSWORD",
                java.util.Collections.singleton(FactorCategory.KNOWLEDGE), false,
                identity.authenticatedAt()));
    }

    private boolean isPasswordEstablished(AuthenticatedIdentity identity) {
        Object raw = identity.claims() == null ? null : identity.claims().get("amr");
        if (!(raw instanceof List)) {
            // token 刷新后 claims 重载，amr 缺失按"密码建立的 BFF 会话"处理（见类 javadoc 假设）。
            return true;
        }
        for (Object item : (List<?>) raw) {
            if ("pwd".equals(String.valueOf(item))) {
                return true;
            }
        }
        return false;
    }

    private FactorEvidence possessionEvidence(String subject, String homeTenantId, String clientId,
                                              String method) {
        return new FactorEvidence(subject, homeTenantId, clientId, method,
                java.util.Collections.singleton(FactorCategory.POSSESSION), false, Instant.now());
    }

    private String smsDeliveryTarget(String homeTenantId, long userId, String subject) {
        VerificationCredential credential = findActive(homeTenantId, userId, METHOD_SMS_OTP)
                .orElseThrow(() -> new SensitiveOperationException(
                        SensitiveOperationErrorCode.SENSITIVE_OPERATION_FACTOR_REQUIRED,
                        "SMS credential is not available"));
        if (credential.hasBoundTarget()) {
            return secretCipher.decrypt(credential.targetCiphertext());
        }
        return contactFacade.revealPhoneNumber(TenantId.of(homeTenantId), SubjectId.of(subject));
    }

    private Optional<VerificationCredential> findActive(String homeTenantId, long userId,
                                                        String method) {
        try {
            return credentialRepository.findActive(homeTenantId, userId, method);
        } catch (RuntimeException exception) {
            log.warn("Failed to query verification credential: {}", exception.getMessage());
            return Optional.empty();
        }
    }

    private static SensitiveOperationException invalidCode() {
        return new SensitiveOperationException(SensitiveOperationErrorCode.SENSITIVE_OPERATION_CODE_INVALID,
                "verification code is invalid");
    }
}
