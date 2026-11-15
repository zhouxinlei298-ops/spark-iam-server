package com.github.sparkzxl.oauth.iam.authorization.infrastructure.handler;

import com.github.sparkzxl.iam.authentication.*;
import com.github.sparkzxl.iam.core.exception.IamException;
import com.github.sparkzxl.iam.core.oauth2.OAuth2ErrorCodes;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.iam.authorization.application.model.TotpEnrollmentQrMaterial;
import com.github.sparkzxl.oauth.iam.authorization.application.port.TotpCodeVerifier;
import com.github.sparkzxl.oauth.iam.authorization.application.port.TotpEnrollmentQrGenerator;
import com.github.sparkzxl.oauth.iam.authorization.application.port.VerificationSecretCipher;
import com.github.sparkzxl.oauth.iam.authorization.application.sensitive.TotpReplayGuard;
import com.github.sparkzxl.oauth.iam.authorization.application.service.InteractionTotpEnrollmentStore;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.InteractionTotpEnrollment;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.VerificationCredential;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.UserVerificationCredentialRepository;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.properties.TotpEnrollmentProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.*;

/**
 * <p>
 * 校验已绑定 TOTP 凭据，并支持在授权交互内完成绑定，只产出附加验证证据。
 * </p>
 *
 * <p>方法处理器不得创建或替换主体：交互内绑定只把待确认密钥写入凭据表（DISABLED），
 * 只有用户提交正确动态码后才原子转为 ACTIVE，再把本次绑定投影为附加验证证据。
 * 待确认材料与失败计数由交互级一次性存储承载，过期即失效。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-11 13:00:00
 */
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class ApolloTotpVerificationMethodHandler implements VerificationMethodHandler {
    /**
     * 交互内绑定下发的公开数据键：是否需要先完成绑定。
     */
    private static final String PUBLIC_ENROLLMENT_REQUIRED = "enrollmentRequired";
    /**
     * 交互内绑定下发的公开数据键：二维码材料剩余有效秒数。
     */
    private static final String PUBLIC_EXPIRES_IN = "expiresIn";
    private static final String INSTANCE_DEFAULT = "DEFAULT";
    private static final String DISPLAY_NAME = "身份验证器应用";

    private final TotpCodeVerifier totpCodeVerifier;
    private final UserVerificationCredentialRepository credentialRepository;
    private final VerificationSecretCipher secretCipher;
    private final TotpEnrollmentQrGenerator qrGenerator;
    private final InteractionTotpEnrollmentStore enrollmentStore;
    private final TotpEnrollmentProperties enrollmentProperties;
    private TotpReplayGuard totpReplayGuard;

    /**
     * 创建 TOTP 附加验证处理器。
     *
     * @param totpCodeVerifier     TOTP 动态码校验端口
     * @param credentialRepository 附加验证凭据仓储
     * @param secretCipher         敏感材料加密端口
     * @param qrGenerator          交互内绑定材料生成器
     * @param enrollmentStore      交互级待确认绑定存储
     * @param enrollmentProperties 交互内绑定配置
     * @throws IllegalArgumentException 依赖为空时抛出
     */
    public ApolloTotpVerificationMethodHandler(TotpCodeVerifier totpCodeVerifier,
                                               UserVerificationCredentialRepository credentialRepository,
                                               VerificationSecretCipher secretCipher,
                                               TotpEnrollmentQrGenerator qrGenerator,
                                               InteractionTotpEnrollmentStore enrollmentStore,
                                               TotpEnrollmentProperties enrollmentProperties) {
        this.totpCodeVerifier = Objects.requireNonNull(totpCodeVerifier, "totpCodeVerifier must not be null");
        this.credentialRepository = Objects.requireNonNull(credentialRepository,
                "credentialRepository must not be null");
        this.secretCipher = Objects.requireNonNull(secretCipher, "secretCipher must not be null");
        this.qrGenerator = Objects.requireNonNull(qrGenerator, "qrGenerator must not be null");
        this.enrollmentStore = Objects.requireNonNull(enrollmentStore, "enrollmentStore must not be null");
        this.enrollmentProperties = Objects.requireNonNull(enrollmentProperties,
                "enrollmentProperties must not be null");
    }

    /**
     * 注入 TOTP 同码防重放窄端口：登录路径与 step-up 路径共用 credentialId+code 占位，
     * TTL 覆盖校验器完整接受窗口；未装配（无 Redis 部署形态）降级放行并告警，
     * 不阻断登录主链路。
     *
     * @param totpReplayGuard TOTP 防重放端口，不允许为空
     */
    @Autowired(required = false)
    public void setTotpReplayGuard(TotpReplayGuard totpReplayGuard) {
        this.totpReplayGuard = Objects.requireNonNull(totpReplayGuard, "totpReplayGuard");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public VerificationMethodDescriptor descriptor() {
        // 绑定能力由部署配置决定：未启用交互内绑定时，框架只按"需要先完成绑定"的 fail-closed 结果处理。
        boolean enrollmentEnabled = enrollmentProperties.isEnabled();
        return new VerificationMethodDescriptor(VerificationMethod.TOTP, enrollmentEnabled, false,
                enrollmentEnabled);
    }

    /**
     * 发起附加验证：已绑定凭据时无附加数据，未绑定时下发一次性的交互内绑定材料。
     *
     * <p>同一次交互重复发起时复用既有待确认绑定，不轮换 secret，避免刷新页面导致二维码失效。</p>
     *
     * <p>挑战公开数据只声明"需要先完成绑定"，不含 {@code otpauth} URI 或任何 secret；
     * 二维码材料由宿主在交互 + CSRF 校验后按不透明引用单独读取（避免同一 secret 在多处留存）。</p>
     *
     * @param request 附加验证请求
     * @return 公开挑战数据；无需绑定且已绑定时为空映射
     */
    @Override
    public Map<String, Object> begin(VerificationRequest request) {
        if (boundCredential(request) != null) {
            return Collections.emptyMap();
        }
        if (!enrollmentProperties.isEnabled()) {
            return Collections.emptyMap();
        }
        Optional<InteractionTotpEnrollment> existing = enrollmentStore.find(request.interactionId());
        return existing.map(interactionTotpEnrollment -> enrollmentNotice(requireOwnership(interactionTotpEnrollment, request))).orElseGet(() -> enrollmentNotice(startEnrollment(request)));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public VerificationResult verify(VerificationRequest request) {
        VerificationProof proof = proof(request);
        if (!(proof instanceof OtpVerificationProof)) {
            throw rejected("TOTP OTP proof is required");
        }
        String value = ((OtpVerificationProof) proof).value();
        if (value == null || !value.matches("[0-9]{6}")) {
            throw rejected("TOTP format is invalid");
        }
        VerificationCredential credential = boundCredential(request);
        if (credential == null) {
            return completeEnrollment(request, value);
        }
        if (!credential.isUsableAt(request.now())) {
            throw rejected("TOTP credential is not available");
        }
        String secret = secretCipher.decrypt(credential.secretCiphertext());
        boolean verified;
        try {
            verified = totpCodeVerifier.verify(secret, Integer.parseInt(value));
        } catch (RuntimeException exception) {
            verified = false;
        }
        if (!verified) {
            credentialRepository.recordFailure(credential.tenantId(), credential.id(), request.now());
            throw rejected("TOTP verification failed");
        }
        if (totpReplayGuard != null
                && !totpReplayGuard.tryAcquireTotpReplayGuard(String.valueOf(credential.id()), value,
                        totpCodeVerifier.replayWindowMillis())) {
            // A-13（2026-11-05）：同窗同码已被消费（登录与 step-up 共用守卫），拒绝重放
            throw rejected("TOTP code already used");
        }
        credentialRepository.recordSuccess(credential.tenantId(), credential.id(), request.now());
        return result(request);
    }

    /**
     * 发起交互内绑定：生成密钥材料，写入待确认凭据并记录交互级一次性材料。
     *
     * @param request 附加验证请求
     * @return 本次交互的待确认绑定
     */
    private InteractionTotpEnrollment startEnrollment(VerificationRequest request) {
        long userId = userId(request.identity());
        Duration ttl = enrollmentProperties.getTtl();
        TotpEnrollmentQrMaterial material = qrGenerator.generate(accountName(request));
        credentialRepository.savePendingSecret(request.tenantId(), userId, VerificationMethod.TOTP.value(),
                INSTANCE_DEFAULT, secretCipher.encrypt(material.secret()), DISPLAY_NAME, request.now());
        InteractionTotpEnrollment enrollment = new InteractionTotpEnrollment(request.interactionId(),
                subject(request), request.tenantId(), request.clientId(), material.secret(),
                material.otpAuthUri(), request.now().plus(ttl));
        enrollmentStore.save(enrollment, ttl);
        return enrollment;
    }

    /**
     * 完成交互内绑定：校验动态码后原子激活待确认凭据，并消费一次性材料。
     *
     * @param request 附加验证请求
     * @param value   六位动态码
     * @return 附加验证结果
     */
    private VerificationResult completeEnrollment(VerificationRequest request, String value) {
        InteractionTotpEnrollment enrollment = enrollmentStore.find(request.interactionId()).orElse(null);
        if (enrollment == null) {
            throw rejected("TOTP credential is not available");
        }
        requireOwnership(enrollment, request);
        VerificationCredential pending = credentialRepository
                .findInstance(request.tenantId(), userId(request.identity()), VerificationMethod.TOTP.value(),
                        INSTANCE_DEFAULT)
                .filter(VerificationCredential::isPendingConfirmation)
                .orElse(null);
        if (pending == null) {
            throw rejected("TOTP enrollment is not available");
        }
        if (!enrollment.secret().equals(secretCipher.decrypt(pending.secretCiphertext()))) {
            // 待确认凭据已被其它请求覆盖：本次交互的绑定材料不再可信，fail-closed。
            enrollmentStore.remove(request.interactionId());
            throw rejected("TOTP enrollment does not match the pending credential");
        }
        boolean verified;
        try {
            verified = totpCodeVerifier.verify(enrollment.secret(), Integer.parseInt(value));
        } catch (RuntimeException exception) {
            verified = false;
        }
        if (!verified) {
            int attempts = enrollmentStore.recordFailedAttempt(request.interactionId(), enrollmentProperties.getTtl());
            credentialRepository.recordFailure(pending.tenantId(), pending.id(), request.now());
            if (attempts >= enrollmentProperties.getMaxAttempts()) {
                enrollmentStore.remove(request.interactionId());
            }
            throw rejected("TOTP verification failed");
        }
        if (!credentialRepository.activatePending(pending.id(), request.now())) {
            throw new IllegalStateException("TOTP enrollment activation failed");
        }
        enrollmentStore.consume(request.interactionId());
        return result(request);
    }

    /**
     * 组装不含 secret 的绑定声明
     *
     * @param enrollment 交互级待确认绑定
     * @return 只包含"需要绑定"与剩余有效秒数的公开数据
     */
    private Map<String, Object> enrollmentNotice(InteractionTotpEnrollment enrollment) {
        long expiresIn = Math.max(0L, Duration.between(Instant.now(), enrollment.expiresAt()).getSeconds());
        Map<String, Object> data = new LinkedHashMap<>();
        data.put(PUBLIC_ENROLLMENT_REQUIRED, Boolean.TRUE);
        data.put(PUBLIC_EXPIRES_IN, expiresIn);
        return data;
    }

    /**
     * 校验待确认绑定与本次验证上下文一致
     *
     * @param enrollment 交互级待确认绑定
     * @param request    附加验证请求
     * @return 校验通过的待确认绑定
     * @throws IamException 绑定归属与当前主体/租户/客户端不一致时抛出
     */
    private static InteractionTotpEnrollment requireOwnership(InteractionTotpEnrollment enrollment,
                                                              VerificationRequest request) {
        if (!Objects.equals(enrollment.tenantId(), request.tenantId())
                || !Objects.equals(enrollment.clientId(), request.clientId())
                || !Objects.equals(enrollment.subject(), subject(request))) {
            throw rejected("TOTP enrollment does not match the current verification");
        }
        return enrollment;
    }

    /**
     * 读取主体已生效的 TOTP 凭据
     *
     * @param request 附加验证请求
     * @return 已生效凭据；未绑定时返回 {@code null}
     */
    private VerificationCredential boundCredential(VerificationRequest request) {
        return credentialRepository.findActive(request.tenantId(),
                userId(request.identity()), VerificationMethod.TOTP.value()).orElse(null);
    }

    private static String subject(VerificationRequest request) {
        return request.identity() == null || request.identity().principal() == null
                ? null : request.identity().principal().subject();
    }

    private static String accountName(VerificationRequest request) {
        String username = request.identity() == null || request.identity().principal() == null
                ? null : request.identity().principal().username();
        return StringUtils.isBlank(username) ? subject(request) : username;
    }

    private static VerificationProof proof(VerificationRequest request) {
        if (!(request.command() instanceof VerificationCommand.Complete)) {
            throw new IamException(VerificationErrorCode.VERIFICATION_COMMAND_REQUIRED.code(),
                    "verification completion command is required");
        }
        return ((VerificationCommand.Complete) request.command()).proof();
    }

    private static Long userId(AuthenticatedIdentity identity) {
        try {
            return Long.valueOf(identity.principal().subject());
        } catch (NumberFormatException exception) {
            throw new IamException(OAuth2ErrorCodes.INVALID_REQUEST, "verification subject is invalid");
        }
    }

    private static IamException rejected(String message) {
        return new IamException(VerificationErrorCode.VERIFICATION_CODE_INVALID.code(), message);
    }

    private static VerificationResult result(VerificationRequest request) {
        Set<String> amr = new LinkedHashSet<>(Collections.singletonList("otp"));
        amr.add("totp");
        VerificationEvidence evidence = new VerificationEvidence(VerificationMethod.TOTP,
                request.identity().principal().subject(), request.tenantId(), request.clientId(),
                request.now(), "urn:spark-iam:acr:pwd-otp", amr);
        return new VerificationResult(evidence);
    }
}
