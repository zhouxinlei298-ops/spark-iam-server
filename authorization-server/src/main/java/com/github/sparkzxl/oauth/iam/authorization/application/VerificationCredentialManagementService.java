package com.github.sparkzxl.oauth.iam.authorization.application;

import com.github.sparkzxl.oauth.administration.platform.domain.model.SmsTemplateEnum;
import com.github.sparkzxl.iam.authentication.VerificationMethod;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.iam.authorization.application.model.TotpEnrollmentQrMaterial;
import com.github.sparkzxl.core.support.ArgumentException;
import com.github.sparkzxl.oauth.iam.authorization.application.port.CurrentSubjectProvider;
import com.github.sparkzxl.oauth.iam.authorization.application.port.SmsCodeService;
import com.github.sparkzxl.oauth.iam.authorization.application.port.TotpCodeVerifier;
import com.github.sparkzxl.oauth.iam.authorization.application.port.TotpEnrollmentQrGenerator;
import com.github.sparkzxl.oauth.iam.authorization.application.port.VerificationSecretCipher;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.AuthenticatedSubject;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.VerificationCredential;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.PasskeyCredentialRepository;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.UserVerificationCredentialRepository;
import com.github.sparkzxl.oauth.sharedkernel.common.PhoneNumberUtil;
import com.github.sparkzxl.oauth.administration.platform.application.port.SmsApiService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/**
 * <p>
 * 已登录用户附加验证凭据管理服务。
 * </p>
 * <p>
 * 负责 TOTP 绑定的发起与确认、凭据查询和停用。绑定过程分两步：发起时只返回一次性二维码材料，
 * secret 以密文写入凭据表并保持 DISABLED；确认动态码成功后才原子转为 ACTIVE。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 00:00:00
 */
@Service
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class VerificationCredentialManagementService {

    private static final String INSTANCE_DEFAULT = "DEFAULT";
    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String STATUS_DISABLED = "DISABLED";
    private static final String TOTP_DISPLAY_NAME = "身份验证器应用";
    private static final String SMS_DISPLAY_NAME = "短信验证";

    private final CurrentSubjectProvider subjectProvider;
    private final TotpEnrollmentQrGenerator qrGenerator;
    private final VerificationSecretCipher secretCipher;
    private final TotpCodeVerifier totpCodeVerifier;
    private final UserVerificationCredentialRepository credentialRepository;
    private final SmsApiService smsApiService;
    private final SmsCodeService smsCodeService;
    private final Clock clock;
    /**
     * 附加验证方法解析：内建与宿主自定义编码统一走注册表。
     */
    private final VerificationMethodResolver verificationMethodResolver;
    /**
     * 用户安全活动统一审计发布器。
     */
    private final SecurityActivityAuditPublisher auditPublisher;
    /** Passkey 凭证仓储（D6 计入步进可达因子）；历史装配无此依赖时允许为空。 */
    private PasskeyCredentialRepository passkeyCredentialRepository;

    /**
     * 创建附加验证凭据管理服务。
     *
     * @param subjectProvider            当前受信主体端口
     * @param qrGenerator                TOTP 绑定材料生成器
     * @param secretCipher               敏感材料加密端口
     * @param totpCodeVerifier           TOTP 动态码校验端口
     * @param credentialRepository       附加验证凭据仓储
     * @param smsApiService              短信发送服务
     * @param smsCodeService             短信验证码校验服务
     * @param clock                      时间源
     * @param verificationMethodResolver 附加验证方法解析器
     * @param auditPublisher             用户安全活动统一审计发布器
     * @throws IllegalArgumentException 依赖为空时抛出
     */
    public VerificationCredentialManagementService(CurrentSubjectProvider subjectProvider,
                                                   TotpEnrollmentQrGenerator qrGenerator,
                                                   VerificationSecretCipher secretCipher,
                                                   TotpCodeVerifier totpCodeVerifier,
                                                   UserVerificationCredentialRepository credentialRepository,
                                                   SmsApiService smsApiService,
                                                   SmsCodeService smsCodeService,
                                                   Clock clock,
                                                   VerificationMethodResolver verificationMethodResolver,
                                                   SecurityActivityAuditPublisher auditPublisher) {
        this.subjectProvider = Objects.requireNonNull(subjectProvider, "subjectProvider must not be null");
        this.qrGenerator = Objects.requireNonNull(qrGenerator, "qrGenerator must not be null");
        this.secretCipher = Objects.requireNonNull(secretCipher, "secretCipher must not be null");
        this.totpCodeVerifier = Objects.requireNonNull(totpCodeVerifier, "totpCodeVerifier must not be null");
        this.credentialRepository = Objects.requireNonNull(credentialRepository,
                "credentialRepository must not be null");
        this.smsApiService = Objects.requireNonNull(smsApiService, "smsApiService must not be null");
        this.smsCodeService = Objects.requireNonNull(smsCodeService, "smsCodeService must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
        this.verificationMethodResolver = Objects.requireNonNull(verificationMethodResolver,
                "verificationMethodResolver must not be null");
        this.auditPublisher = Objects.requireNonNull(auditPublisher, "auditPublisher must not be null");
    }

    /**
     * 注入 Passkey 凭证仓储（D6 计入步进可达因子）。
     *
     * @param passkeyCredentialRepository Passkey 凭证仓储
     */
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    public void setPasskeyCredentialRepository(PasskeyCredentialRepository passkeyCredentialRepository) {
        this.passkeyCredentialRepository = passkeyCredentialRepository;
    }

    /**
     * 查询当前用户已绑定的附加验证凭据。
     *
     * @return 凭据视图，不包含任何 secret 材料
     */
    public List<VerificationCredentialView> list() {
        AuthenticatedSubject subject = subjectProvider.currentSubject();
        return credentialRepository.findForManagementByUser(subject.tenantId(), subject.userId())
                .stream().map(VerificationCredentialManagementService::view).collect(Collectors.toList());
    }

    /**
     * 发起 TOTP 绑定，返回一次性二维码材料。
     *
     * @return TOTP 绑定视图，仅包含 otpauth URI
     * @throws IllegalStateException 已存在生效的 TOTP 绑定时抛出
     */
    public TotpEnrollmentView startTotpEnrollment() {
        AuthenticatedSubject subject = subjectProvider.currentSubject();
        Optional<VerificationCredential> existing = credentialRepository.findInstance(subject.tenantId(),
                subject.userId(), VerificationMethod.TOTP.value(), INSTANCE_DEFAULT);
        if (existing.isPresent() && existing.get().isActive()) {
            throw new IllegalStateException("TOTP is already bound");
        }
        TotpEnrollmentQrMaterial material = qrGenerator.generate(accountName(subject));
        credentialRepository.savePendingSecret(subject.tenantId(), subject.userId(),
                VerificationMethod.TOTP.value(), INSTANCE_DEFAULT, secretCipher.encrypt(material.secret()),
                TOTP_DISPLAY_NAME, now());
        return new TotpEnrollmentView(INSTANCE_DEFAULT, material.otpAuthUri());
    }

    /**
     * 使用动态码确认当前待生效的 TOTP 绑定。
     *
     * @param code 动态码
     * @return 确认成功时返回 {@code true}
     * @throws IllegalArgumentException 动态码格式非法或校验失败时抛出
     * @throws IllegalStateException    没有待确认绑定或状态转换失败时抛出
     */
    public boolean confirmTotpEnrollment(String code) {
        AuthenticatedSubject subject = subjectProvider.currentSubject();
        VerificationCredential pending = credentialRepository.findInstance(subject.tenantId(),
                subject.userId(), VerificationMethod.TOTP.value(), INSTANCE_DEFAULT).orElse(null);
        if (pending == null || !pending.isPendingConfirmation()) {
            throw new IllegalStateException("No pending TOTP enrollment is available");
        }
        int otpCode;
        try {
            otpCode = Integer.parseInt(StringUtils.trimToEmpty(code));
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("TOTP code is invalid");
        }
        String secret = secretCipher.decrypt(pending.secretCiphertext());
        boolean verified;
        try {
            verified = totpCodeVerifier.verify(secret, otpCode);
        } catch (RuntimeException exception) {
            verified = false;
        }
        if (!verified) {
            credentialRepository.recordFailure(pending.tenantId(), pending.id(), now());
            throw new IllegalArgumentException("TOTP verification failed");
        }
        if (!credentialRepository.activatePending(pending.id(), now())) {
            throw new IllegalStateException("TOTP enrollment confirmation failed");
        }
        auditPublisher.publishSuccess(SecurityActivityAuditPublisher.TOTP_ENROLLMENT_CONFIRMED, subject);
        return true;
    }

    /**
     * 停用当前用户的附加验证凭据。
     *
     * @param method     附加验证方法
     * @param instanceId 实例标识
     * @return 是否停用成功
     */
    public boolean disable(String method, String instanceId) {
        AuthenticatedSubject subject = subjectProvider.currentSubject();
        VerificationMethod verificationMethod = verificationMethod(method);
        assertNotLastStepUpFactor(subject, verificationMethod);
        boolean disabled = credentialRepository.disable(subject.tenantId(), subject.userId(), verificationMethod.value(),
                instanceId(instanceId), now());
        if (disabled) {
            if (isStepUpFactor(verificationMethod)) {
                // D6 并发后置复核：check-then-act 窗口内两个解绑可同时通过前置守卫，
                // 停用成功后复核剩余可达因子，归零即抛出回滚，避免并发解绑使因子清零。
                // 仅步进因子需要复核（恢复码停用不承担 D6 语义）。
                assertHasRemainingStepUpFactor(subject);
            }
            auditPublisher.publishSuccess(SecurityActivityAuditPublisher.VERIFICATION_CREDENTIAL_DISABLED,
                    subject);
        }
        return disabled;
    }

    /**
     * D6 最后一个生效因子守卫：解绑将使步进可达因子（TOTP/SMS_OTP/WEBAUTHN）归零时直接拒绝。
     *
     * <p>恢复码是登录兜底知识因子，不计入步进可达因子（D10）；Passkey 凭证可承载
     * WEBAUTHN 第二因子，计入。无因子可验的解绑不走验证，走管理员线下流程（D10）。</p>
     *
     * @param subject 当前主体
     * @param method  待停用的验证方法
     * @throws ArgumentException 解绑后将无任何步进可达因子时抛出
     */
    private void assertNotLastStepUpFactor(AuthenticatedSubject subject, VerificationMethod method) {
        if (!isStepUpFactor(method)) {
            return;
        }
        if (countRemainingStepUpFactors(subject, method.value()) == 0) {
            throw new ArgumentException("不能停用最后一个生效验证因子，请先绑定其他因子或联系管理员线下处理");
        }
    }

    /**
     * D6 后置复核：不区分待停用方法，统计当前剩余步进可达因子（并发窗口收口）。
     *
     * @param subject 当前主体
     * @throws ArgumentException 剩余步进可达因子为零时抛出
     */
    private void assertHasRemainingStepUpFactor(AuthenticatedSubject subject) {
        if (countRemainingStepUpFactors(subject, null) == 0) {
            throw new ArgumentException("不能停用最后一个生效验证因子，请先绑定其他因子或联系管理员线下处理");
        }
    }

    private int countRemainingStepUpFactors(AuthenticatedSubject subject, String excludedMethod) {
        int remaining = 0;
        for (VerificationCredential credential : credentialRepository
                .findByUser(subject.tenantId(), subject.userId())) {
            if (credential.isActive() && isStepUpValue(credential.method())
                    && !Objects.equals(credential.method(), excludedMethod)) {
                remaining++;
            }
        }
        if (passkeyCredentialRepository != null
                && !passkeyCredentialRepository.findActiveByUser(subject.tenantId(),
                        subject.userId()).isEmpty()) {
            remaining++;
        }
        return remaining;
    }

    private static boolean isStepUpFactor(VerificationMethod method) {
        return method == VerificationMethod.TOTP || method == VerificationMethod.SMS_OTP
                || method == VerificationMethod.WEBAUTHN;
    }

    private static boolean isStepUpValue(String methodValue) {
        return VerificationMethod.TOTP.value().equals(methodValue)
                || VerificationMethod.SMS_OTP.value().equals(methodValue)
                || VerificationMethod.WEBAUTHN.value().equals(methodValue);
    }

    /**
     * 发起短信手机号绑定，向待绑定手机号发送验证码。
     *
     * <p>绑定成功前凭据保持未确认状态；重新绑定会使原生效手机号立即失效，避免未确认目标被用于验证。</p>
     *
     * @param phoneNumber 待绑定手机号
     * @return 短信绑定发起结果，只包含脱敏投递目标
     * @throws IllegalArgumentException 手机号格式非法时抛出
     * @throws IllegalStateException    短信发送失败或绑定材料未持久化时抛出
     */
    public SmsEnrollmentView startSmsEnrollment(String phoneNumber) {
        AuthenticatedSubject subject = subjectProvider.currentSubject();
        String target = StringUtils.trimToEmpty(phoneNumber);
        if (!PhoneNumberUtil.isValidMobile(target)) {
            throw new IllegalArgumentException("phone number is invalid");
        }
        String masked = maskPhoneNumber(target);
        credentialRepository.savePendingTarget(subject.tenantId(), subject.userId(),
                VerificationMethod.SMS_OTP.value(), INSTANCE_DEFAULT, secretCipher.encrypt(target), masked,
                SMS_DISPLAY_NAME, now());
        Boolean sent = smsApiService.sendVerificationCode(target, SmsTemplateEnum.CHANGE_PHONE);
        if (!Boolean.TRUE.equals(sent)) {
            throw new IllegalStateException("Unable to send verification code");
        }
        return new SmsEnrollmentView(INSTANCE_DEFAULT, masked);
    }

    /**
     * 使用短信验证码确认当前待生效的手机号绑定。
     *
     * @param code 短信验证码
     * @return 确认成功时返回 {@code true}
     * @throws IllegalArgumentException 验证码为空、格式非法或校验失败时抛出
     * @throws IllegalStateException    没有待确认绑定、绑定材料不可读或状态转换失败时抛出
     */
    public boolean confirmSmsEnrollment(String code) {
        AuthenticatedSubject subject = subjectProvider.currentSubject();
        VerificationCredential pending = credentialRepository.findInstance(subject.tenantId(),
                subject.userId(), VerificationMethod.SMS_OTP.value(), INSTANCE_DEFAULT).orElse(null);
        if (pending == null || !pending.isPendingConfirmation() || !pending.hasBoundTarget()) {
            throw new IllegalStateException("No pending SMS enrollment is available");
        }
        String normalizedCode = StringUtils.trimToEmpty(code);
        if (!normalizedCode.matches("[0-9]{6}")) {
            throw new IllegalArgumentException("SMS code is invalid");
        }
        String target = secretCipher.decrypt(pending.targetCiphertext());
        boolean verified;
        try {
            verified = smsCodeService.checkVerificationCode(target, normalizedCode,
                    SmsTemplateEnum.CHANGE_PHONE);
        } catch (RuntimeException exception) {
            verified = false;
        }
        if (!verified) {
            credentialRepository.recordFailure(pending.tenantId(), pending.id(), now());
            throw new IllegalArgumentException("SMS verification failed");
        }
        if (!credentialRepository.activatePending(pending.id(), now())) {
            throw new IllegalStateException("SMS enrollment confirmation failed");
        }
        auditPublisher.publishSuccess(SecurityActivityAuditPublisher.SMS_ENROLLMENT_CONFIRMED, subject);
        return true;
    }

    /**
     * 生成仅用于展示的手机号脱敏文本。
     *
     * @param phoneNumber 已通过格式校验的手机号
     * @return 形如 {@code 138****8000} 的脱敏手机号
     */
    private static String maskPhoneNumber(String phoneNumber) {
        return phoneNumber.substring(0, 3) + "****" + phoneNumber.substring(phoneNumber.length() - 4);
    }

    private VerificationMethod verificationMethod(String value) {
        VerificationMethod method = verificationMethodResolver.resolveOrNull(value);
        if (method == null) {
            throw new IllegalArgumentException("verification method is invalid");
        }
        if (VerificationMethod.RECOVERY_CODE.equals(method)) {
            throw new IllegalArgumentException("recovery codes are managed separately");
        }
        return method;
    }

    private static String instanceId(String value) {
        String normalized = StringUtils.trimToNull(value);
        return normalized == null ? INSTANCE_DEFAULT : normalized;
    }

    private static String accountName(AuthenticatedSubject subject) {
        return subject.accountName();
    }

    private Instant now() {
        return Instant.now(clock);
    }

    private static VerificationCredentialView view(VerificationCredential credential) {
        return new VerificationCredentialView(credential.method(), credential.instanceId(),
                credential.displayName(), credential.targetMasked(), credential.status(),
                credential.verifiedAt(), credential.lastUsedAt(), credential.isPendingConfirmation());
    }

    /**
     * 附加验证凭据视图，不暴露 secret 与投递目标密文。
     *
     * @author zhouxinlei
     * @since 2026-09-12
     */
    public static final class VerificationCredentialView {
        private final String verificationMethod;
        private final String instanceId;
        private final String displayName;
        private final String targetMasked;
        private final String status;
        private final LocalDateTime verifiedAt;
        private final LocalDateTime lastUsedAt;
        private final boolean pendingConfirmation;

        /**
         * VerificationCredentialView构造器。
         *
         * @param verificationMethod  verificationMethod参数
         * @param instanceId          instanceID
         * @param displayName         display名称参数
         * @param targetMasked        目标Masked参数
         * @param status              状态
         * @param verifiedAt          verified时间参数
         * @param lastUsedAt          最近Used时间参数
         * @param pendingConfirmation 待处理Confirmation参数
         */
        public VerificationCredentialView(String verificationMethod, String instanceId, String displayName,
                                          String targetMasked, String status, LocalDateTime verifiedAt,
                                          LocalDateTime lastUsedAt, boolean pendingConfirmation) {
            this.verificationMethod = verificationMethod;
            this.instanceId = instanceId;
            this.displayName = displayName;
            this.targetMasked = targetMasked;
            this.status = status;
            this.verifiedAt = verifiedAt;
            this.lastUsedAt = lastUsedAt;
            this.pendingConfirmation = pendingConfirmation;
        }

        /**
         * 获取VerificationMethod。
         *
         * @return 字符串结果
         */
        public String getVerificationMethod() {
            return verificationMethod;
        }

        /**
         * 获取InstanceID。
         *
         * @return 字符串结果
         */
        public String getInstanceId() {
            return instanceId;
        }

        /**
         * 获取Display名称。
         *
         * @return 字符串结果
         */
        public String getDisplayName() {
            return displayName;
        }

        /**
         * 获取目标Masked。
         *
         * @return 字符串结果
         */
        public String getTargetMasked() {
            return targetMasked;
        }

        /**
         * 获取状态。
         *
         * @return 字符串结果
         */
        public String getStatus() {
            return status;
        }

        /**
         * 获取Verified时间。
         *
         * @return 处理结果
         */
        public LocalDateTime getVerifiedAt() {
            return verifiedAt;
        }

        /**
         * 获取最近Used时间。
         *
         * @return 处理结果
         */
        public LocalDateTime getLastUsedAt() {
            return lastUsedAt;
        }

        /**
         * 判断待处理Confirmation。
         *
         * @return 是否成功
         */
        public boolean isPendingConfirmation() {
            return pendingConfirmation;
        }
    }

    /**
     * TOTP 绑定材料视图，仅包含客户端展示所需的 otpauth URI。
     *
     * @author zhouxinlei
     * @since 2026-09-12
     */
    public static final class TotpEnrollmentView {
        private final String instanceId;
        private final String otpAuthUri;

        /**
         * TotpEnrollmentView构造器。
         *
         * @param instanceId instanceID
         * @param otpAuthUri otp认证URI参数
         */
        public TotpEnrollmentView(String instanceId, String otpAuthUri) {
            this.instanceId = instanceId;
            this.otpAuthUri = otpAuthUri;
        }

        /**
         * 获取InstanceID。
         *
         * @return 字符串结果
         */
        public String getInstanceId() {
            return instanceId;
        }

        /**
         * 获取Otp认证URI。
         *
         * @return 字符串结果
         */
        public String getOtpAuthUri() {
            return otpAuthUri;
        }
    }

    /**
     * 短信手机号绑定发起视图，仅包含脱敏投递目标。
     *
     * @author zhouxinlei
     * @since 2026-09-12
     */
    public static final class SmsEnrollmentView {
        private final String instanceId;
        private final String targetMasked;

        /**
         * SmsEnrollmentView构造器。
         *
         * @param instanceId   instanceID
         * @param targetMasked 目标Masked参数
         */
        public SmsEnrollmentView(String instanceId, String targetMasked) {
            this.instanceId = instanceId;
            this.targetMasked = targetMasked;
        }

        /**
         * 获取InstanceID。
         *
         * @return 字符串结果
         */
        public String getInstanceId() {
            return instanceId;
        }

        /**
         * 获取目标Masked。
         *
         * @return 字符串结果
         */
        public String getTargetMasked() {
            return targetMasked;
        }
    }
}
