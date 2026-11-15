package com.github.sparkzxl.oauth.iam.authorization.application.sensitive;

import com.github.sparkzxl.iam.core.assurance.FactorCategory;
import com.github.sparkzxl.iam.core.assurance.FactorEvidence;
import com.github.sparkzxl.iam.server.assurance.AcrLevel;
import com.github.sparkzxl.iam.server.assurance.AcrSatisfactionPolicy;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.platform.application.port.SmsApiService;
import com.github.sparkzxl.oauth.administration.platform.domain.model.SmsTemplateEnum;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.MfaContactFacade;
import com.github.sparkzxl.oauth.iam.authorization.application.exception.SensitiveOperationException;
import com.github.sparkzxl.oauth.iam.authorization.application.port.SmsCodeService;
import com.github.sparkzxl.oauth.iam.authorization.application.port.TotpCodeVerifier;
import com.github.sparkzxl.oauth.iam.authorization.application.port.VerificationSecretCipher;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.VerificationCredential;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.UserVerificationCredentialRepository;
import com.github.sparkzxl.oauth.sharedkernel.identity.SubjectId;
import com.github.sparkzxl.oauth.sharedkernel.identity.TenantId;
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
 * <p>租户隔离：管理员切换工作租户后请求上下文是工作租户，而因子属于主体归属租户。本服务读写因子只走
 * {@code ForStepUp} 仓储方法与步进专用 WebAuthn 处理器（显式归属租户、不拼隐式租户条件），
 * 登录与自服务共享路径保留隐式租户双保险。</p>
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
    private static final String METHOD_WEBAUTHN = "WEBAUTHN";

    /**
     * 方法 → 类目/强度静态映射：与 verifyWebAuthn/verifyTotp/verifySms 实际产出的证据一致
     * （由 {@code SensitiveOperationFactorServiceMethodAcrTest} 锁定，0013 方案 §3.1）。
     */
    private static final java.util.Map<String, java.util.List<FactorCategory>> METHOD_CATEGORIES =
            new java.util.HashMap<>();
    private static final java.util.Map<String, Boolean> METHOD_STRONG = new java.util.HashMap<>();

    static {
        METHOD_CATEGORIES.put(METHOD_WEBAUTHN,
                java.util.Arrays.asList(FactorCategory.POSSESSION, FactorCategory.INHERENCE));
        METHOD_STRONG.put(METHOD_WEBAUTHN, Boolean.TRUE);
        METHOD_CATEGORIES.put(METHOD_TOTP,
                java.util.Collections.singletonList(FactorCategory.POSSESSION));
        METHOD_STRONG.put(METHOD_TOTP, Boolean.FALSE);
        METHOD_CATEGORIES.put(METHOD_SMS_OTP,
                java.util.Collections.singletonList(FactorCategory.POSSESSION));
        METHOD_STRONG.put(METHOD_SMS_OTP, Boolean.FALSE);
    }

    private static final AcrSatisfactionPolicy METHOD_ACR_POLICY = new AcrSatisfactionPolicy();
    /** 步进 WebAuthn 仪式的合成交互标识前缀（interactionId = 前缀 + 步进挑战ID）。 */
    public static final String WEBAUTHN_INTERACTION_PREFIX = "sensitive-op:";

    /** 断言 JSON 解析共享实例（ObjectMapper 对读取操作线程安全，避免逐请求新建）。 */
    private static final com.fasterxml.jackson.databind.ObjectMapper ASSERTION_MAPPER =
            new com.fasterxml.jackson.databind.ObjectMapper();

    private final UserVerificationCredentialRepository credentialRepository;
    private final VerificationSecretCipher secretCipher;
    private final TotpCodeVerifier totpCodeVerifier;
    private final SmsApiService smsApiService;
    private final SmsCodeService smsCodeService;
    private final MfaContactFacade contactFacade;
    private final SensitiveOperationChallengeStore challengeStore;
    /** 步进专用处理器；部署未装配 WebAuthn 栈时为 null，WEBAUTHN 按不可达 fail-closed。 */
    private final com.github.sparkzxl.iam.authentication.VerificationMethodHandler webAuthnHandler;
    private final com.github.sparkzxl.oauth.iam.authorization.domain.repository.PasskeyCredentialRepository passkeyCredentialRepository;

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
     * @param webAuthnHandlerProvider 步进专用 WebAuthn 处理器（独立存储，不与登录共享；部署未装配 WebAuthn 栈时缺失，WEBAUTHN 不可达）
     * @param passkeyCredentialRepository Passkey 凭证仓储（WEBAUTHN 可用性）
     */
    public SensitiveOperationFactorService(UserVerificationCredentialRepository credentialRepository,
                                           VerificationSecretCipher secretCipher,
                                           TotpCodeVerifier totpCodeVerifier,
                                           SmsApiService smsApiService,
                                           SmsCodeService smsCodeService,
                                           MfaContactFacade contactFacade,
                                           SensitiveOperationChallengeStore challengeStore,
                                           org.springframework.beans.factory.ObjectProvider<SensitiveOperationWebAuthnHandlerProvider> webAuthnHandlerProvider,
                                           com.github.sparkzxl.oauth.iam.authorization.domain.repository.PasskeyCredentialRepository passkeyCredentialRepository) {
        this.credentialRepository = credentialRepository;
        this.secretCipher = secretCipher;
        this.totpCodeVerifier = totpCodeVerifier;
        this.smsApiService = smsApiService;
        this.smsCodeService = smsCodeService;
        this.contactFacade = contactFacade;
        this.challengeStore = challengeStore;
        SensitiveOperationWebAuthnHandlerProvider provider = webAuthnHandlerProvider.getIfAvailable();
        this.webAuthnHandler = provider == null ? null : provider.stepUpHandler();
        this.passkeyCredentialRepository = passkeyCredentialRepository;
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
        if (hasPasskey(homeTenantId, userId)) {
            methods.add(METHOD_WEBAUTHN);
        }
        return methods;
    }

    private boolean hasPasskey(String homeTenantId, long userId) {
        try {
            // 051 评审修复：只计 ACTIVE 凭据，DISABLED/REVOKED 不再被误判为步进可达强因子。
            return passkeyCredentialRepository != null
                    && !passkeyCredentialRepository.findActiveByUserForStepUp(homeTenantId, userId).isEmpty();
        } catch (RuntimeException exception) {
            log.warn("Failed to query passkey credentials: {}", exception.getMessage());
            return false;
        }
    }

    /**
     * 发起步进 WebAuthn 仪式：复用框架处理器签发断言选项（挑战字节/RP/allowCredentials）。
     *
     * @param homeTenantId 主体归属租户
     * @param subject      主体标识
     * @param clientId     客户端标识
     * @param identity     当前认证身份
     * @param challengeId  步进挑战ID（合成 interactionId 的一部分）
     * @return 公开断言选项（challengeId/expiresAt/options），不含任何 secret
     */
    public java.util.Map<String, Object> beginWebAuthn(String homeTenantId, String subject, String clientId,
                                             com.github.sparkzxl.iam.core.user.AuthenticatedIdentity identity,
                                             String challengeId) {
        if (webAuthnHandler == null) {
            // 部署未装配 WebAuthn 栈：步进仪式不可用（调用方据此软降级剔除该方法）。
            throw new SensitiveOperationException(SensitiveOperationErrorCode.SENSITIVE_OPERATION_ACR_UNAVAILABLE,
                    "webauthn ceremony is unavailable");
        }
        com.github.sparkzxl.iam.authentication.VerificationRequest request = new com.github.sparkzxl.iam.authentication.VerificationRequest(
                homeTenantId, clientId, WEBAUTHN_INTERACTION_PREFIX + challengeId, identity,
                beginCommand(), java.time.Instant.now());
        java.util.Map<String, Object> data = webAuthnHandler.begin(request);
        Object publicData = data.get(com.github.sparkzxl.iam.webauthn.WebAuthnVerificationMethodHandler.PUBLIC_ATTRIBUTE);
        if (!(publicData instanceof java.util.Map)) {
            throw new SensitiveOperationException(SensitiveOperationErrorCode.SENSITIVE_OPERATION_ACR_UNAVAILABLE,
                    "webauthn ceremony is unavailable");
        }
        @SuppressWarnings("unchecked")
        java.util.Map<String, Object> options = (java.util.Map<String, Object>) publicData;
        return options;
    }

    private static com.github.sparkzxl.iam.authentication.VerificationCommand beginCommand() {
        return com.github.sparkzxl.iam.authentication.VerificationCommand
                .begin(com.github.sparkzxl.iam.authentication.VerificationMethod.WEBAUTHN);
    }

    /**
     * 校验步进 WebAuthn 断言并产出强持有因子证据（POSSESSION+INHERENCE，strong）。
     *
     * @param homeTenantId  主体归属租户
     * @param subject       主体标识
     * @param clientId      客户端标识
     * @param identity      当前认证身份
     * @param challengeId   步进挑战ID
     * @param assertionJson 断言 JSON（id/rawId/clientDataJSON/authenticatorData/signature/userHandle）
     * @return 强持有因子证据
     * @throws SensitiveOperationException 断言非法或校验失败（CODE_INVALID）时抛出
     */
    public FactorEvidence verifyWebAuthn(String homeTenantId, String subject, String clientId,
                                         com.github.sparkzxl.iam.core.user.AuthenticatedIdentity identity,
                                         String challengeId, String assertionJson) {
        if (webAuthnHandler == null) {
            // 无仪式栈则不可能有 WEBAUTHN 挑战在途：按无效码 fail-closed。
            throw invalidCode();
        }
        com.github.sparkzxl.iam.authentication.PasskeyAuthenticationProof proof;
        try {
            com.fasterxml.jackson.databind.JsonNode node =
                    ASSERTION_MAPPER.readTree(assertionJson);
            proof = new com.github.sparkzxl.iam.authentication.PasskeyAuthenticationProof(
                    node.path("challengeId").asText(""), node.path("id").asText(""),
                    node.path("rawId").asText(""), node.path("clientDataJSON").asText(""),
                    node.path("authenticatorData").asText(""), node.path("signature").asText(""),
                    node.path("userHandle").asText(null));
        } catch (java.io.IOException exception) {
            throw invalidCode();
        }
        com.github.sparkzxl.iam.authentication.VerificationRequest request =
                new com.github.sparkzxl.iam.authentication.VerificationRequest(homeTenantId, clientId,
                        WEBAUTHN_INTERACTION_PREFIX + challengeId, identity,
                        com.github.sparkzxl.iam.authentication.VerificationCommand
                                .complete(com.github.sparkzxl.iam.authentication.VerificationMethod.WEBAUTHN, proof),
                        java.time.Instant.now());
        try {
            webAuthnHandler.verify(request);
        } catch (RuntimeException exception) {
            log.info("Sensitive operation WebAuthn assertion rejected: {}", exception.getMessage());
            throw invalidCode();
        }
        return new FactorEvidence(subject, homeTenantId, clientId, METHOD_WEBAUTHN,
                new java.util.LinkedHashSet<>(java.util.Arrays.asList(FactorCategory.POSSESSION, FactorCategory.INHERENCE)), true,
                java.time.Instant.now());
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
            credentialRepository.recordFailureForStepUp(credential.tenantId(), credential.id(), Instant.now());
            throw invalidCode();
        }
        // D9：凭证级最近使用码护栏，覆盖校验器完整接受窗口，同码不重复接受（防肩窥重放）。
        if (!challengeStore.tryAcquireTotpReplayGuard(String.valueOf(credential.id()), code,
                totpCodeVerifier.replayWindowMillis())) {
            credentialRepository.recordFailureForStepUp(credential.tenantId(), credential.id(), Instant.now());
            throw invalidCode();
        }
        credentialRepository.recordSuccessForStepUp(credential.tenantId(), credential.id(), Instant.now());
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
     * 判定单条所选方法的全量证据能否独立满足要求的 ACR（0013 方案 §3.1）。
     *
     * <p>WEBAUTHN 单条证据即 {POSSESSION, INHERENCE}+strong，可独立满足 mfa-strong；
     * TOTP/SMS_OTP 单持有类目只能满足 PWD。PASSWORD 不参与（无步进单方法语义），
     * 未登记方法一律 false（fail-closed）。用于知识步需求判定：
     * 可独立满足时挑战不引入密码步。</p>
     *
     * @param method      所选验证方法
     * @param requiredAcr 要求等级
     * @return 单方法证据即可满足时 true
     */
    public boolean satisfiesAcrAlone(String method, AcrLevel requiredAcr) {
        java.util.List<FactorCategory> categories = METHOD_CATEGORIES.get(method);
        if (categories == null) {
            return false;
        }
        return METHOD_ACR_POLICY.satisfies(java.util.Collections.singletonList(
                new FactorEvidence("method-preview", "", "", method,
                        new java.util.LinkedHashSet<>(categories),
                        Boolean.TRUE.equals(METHOD_STRONG.get(method)), Instant.now())), requiredAcr);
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
            return credentialRepository.findActiveForStepUp(homeTenantId, userId, method);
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
