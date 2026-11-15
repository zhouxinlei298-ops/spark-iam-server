package com.github.sparkzxl.oauth.iam.authorization.infrastructure.handler;

import com.github.sparkzxl.iam.core.oauth2.OAuth2ErrorCodes;
import com.github.sparkzxl.oauth.administration.platform.domain.model.SmsTemplateEnum;
import com.github.sparkzxl.iam.authentication.OtpVerificationProof;
import com.github.sparkzxl.iam.authentication.VerificationCommand;
import com.github.sparkzxl.iam.authentication.VerificationErrorCode;
import com.github.sparkzxl.iam.authentication.VerificationEvidence;
import com.github.sparkzxl.iam.authentication.VerificationMethod;
import com.github.sparkzxl.iam.authentication.VerificationMethodDescriptor;
import com.github.sparkzxl.iam.authentication.VerificationMethodHandler;
import com.github.sparkzxl.iam.authentication.VerificationProof;
import com.github.sparkzxl.iam.authentication.VerificationRequest;
import com.github.sparkzxl.iam.authentication.VerificationResult;
import com.github.sparkzxl.iam.core.exception.IamException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.MfaContactFacade;
import com.github.sparkzxl.oauth.iam.authorization.application.port.SmsCodeService;
import com.github.sparkzxl.oauth.iam.authorization.application.port.VerificationSecretCipher;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.VerificationChallengeBinding;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.VerificationCredential;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.UserVerificationCredentialRepository;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository.ApolloVerificationChallengeStore;
import com.github.sparkzxl.oauth.sharedkernel.identity.SubjectId;
import com.github.sparkzxl.oauth.sharedkernel.identity.TenantId;
import com.github.sparkzxl.oauth.administration.platform.application.port.SmsApiService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * <p>
 * 发起、重发和校验登录短信验证码。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-11 13:00:00
 */
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class ApolloSmsOtpVerificationMethodHandler implements VerificationMethodHandler {
    /**
     * 短信验证码一次性存储的有效期，与短信发送侧的缓存有效期保持一致。
     */
    private static final Duration CHALLENGE_TTL = Duration.ofMinutes(1);
    /**
     * 单个 Challenge 允许的最大验证次数，达到后锁定并要求重新发起。
     */
    private static final int MAX_ATTEMPTS = 5;

    private final SmsApiService smsApiService;
    private final SmsCodeService smsCodeService;
    private final MfaContactFacade contactFacade;
    private final ApolloVerificationChallengeStore challengeStore;
    private final UserVerificationCredentialRepository credentialRepository;
    private final VerificationSecretCipher secretCipher;

    /**
     * 创建短信附加验证处理器。
     *
     * @param smsApiService        短信发送服务
     * @param smsCodeService       验证码校验服务
     * @param contactFacade        受控联系方式查询
     * @param challengeStore       附加验证 Challenge 生命周期存储
     * @param credentialRepository 附加验证凭据仓储
     * @param secretCipher         投递目标解密端口
     * @throws IllegalArgumentException 依赖为空时抛出
     */
    public ApolloSmsOtpVerificationMethodHandler(SmsApiService smsApiService, SmsCodeService smsCodeService,
                                                 MfaContactFacade contactFacade,
                                                 ApolloVerificationChallengeStore challengeStore,
                                                 UserVerificationCredentialRepository credentialRepository,
                                                 VerificationSecretCipher secretCipher) {
        this.smsApiService = Objects.requireNonNull(smsApiService, "smsApiService must not be null");
        this.smsCodeService = Objects.requireNonNull(smsCodeService, "smsCodeService must not be null");
        this.contactFacade = Objects.requireNonNull(contactFacade, "contactFacade must not be null");
        this.challengeStore = Objects.requireNonNull(challengeStore, "challengeStore must not be null");
        this.credentialRepository = Objects.requireNonNull(credentialRepository,
                "credentialRepository must not be null");
        this.secretCipher = Objects.requireNonNull(secretCipher, "secretCipher must not be null");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public VerificationMethodDescriptor descriptor() {
        return new VerificationMethodDescriptor(VerificationMethod.SMS_OTP, true, true);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public java.util.Map<String, Object> begin(VerificationRequest request) {
        send(request);
        return java.util.Collections.emptyMap();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void resend(VerificationRequest request) {
        send(request);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public VerificationResult verify(VerificationRequest request) {
        VerificationProof proof = proof(request);
        if (!(proof instanceof OtpVerificationProof)) {
            throw rejected("SMS OTP proof is required");
        }
        VerificationChallengeBinding binding = binding(request);
        LocalDateTime now = timestamp(request.now());
        String challengeId = challengeStore.claim(binding, now)
                .orElseThrow(() -> rejected("SMS challenge is not available"));
        boolean verified;
        try {
            verified = smsCodeService.checkVerificationCode(binding.deliveryTarget(),
                    ((OtpVerificationProof) proof).value(), SmsTemplateEnum.LOGIN);
        } catch (RuntimeException exception) {
            challengeStore.fail(challengeId, MAX_ATTEMPTS);
            throw exception;
        }
        if (!verified) {
            challengeStore.fail(challengeId, MAX_ATTEMPTS);
            throw rejected("SMS verification failed");
        }
        if (!challengeStore.complete(challengeId, now)) {
            throw new IllegalStateException("SMS challenge completion failed");
        }
        return result(request);
    }

    private void send(VerificationRequest request) {
        VerificationChallengeBinding binding = binding(request);
        challengeStore.invalidate(binding);
        challengeStore.start(binding, CHALLENGE_TTL, timestamp(request.now()));
        try {
            Boolean sent = smsApiService.sendVerificationCode(binding.deliveryTarget(), SmsTemplateEnum.LOGIN);
            if (!Boolean.TRUE.equals(sent)) {
                throw new IllegalStateException("Unable to send verification code");
            }
        } catch (RuntimeException exception) {
            challengeStore.invalidate(binding);
            throw exception;
        }
    }

    private VerificationChallengeBinding binding(VerificationRequest request) {
        String target = deliveryTarget(request);
        if (target == null || target.trim().isEmpty()) {
            throw rejected("SMS target is not available");
        }
        long userId;
        try {
            userId = Long.parseLong(request.identity().principal().subject());
        } catch (NumberFormatException exception) {
            throw new IamException(OAuth2ErrorCodes.INVALID_REQUEST, "verification subject is invalid");
        }
        return new VerificationChallengeBinding(request.tenantId(), userId, request.clientId(),
                request.interactionId(), VerificationMethod.SMS_OTP.value(), target.trim());
    }

    /**
     * 解析短信投递目标：优先使用已确认的手机号绑定，未绑定时回退到用户资料中的受控手机号。
     *
     * @param request 附加验证请求
     * @return 短信投递目标
     */
    private String deliveryTarget(VerificationRequest request) {
        long userId;
        try {
            userId = Long.parseLong(request.identity().principal().subject());
        } catch (NumberFormatException exception) {
            throw new IamException(OAuth2ErrorCodes.INVALID_REQUEST, "verification subject is invalid");
        }
        VerificationCredential credential = credentialRepository.findActive(request.tenantId(), userId,
                VerificationMethod.SMS_OTP.value()).orElse(null);
        if (credential != null && credential.hasBoundTarget()) {
            return secretCipher.decrypt(credential.targetCiphertext());
        }
        return contactFacade.revealPhoneNumber(TenantId.of(request.tenantId()),
                SubjectId.of(request.identity().principal().subject()));
    }

    private static LocalDateTime timestamp(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneId.systemDefault());
    }

    private static VerificationProof proof(VerificationRequest request) {
        if (!(request.command() instanceof VerificationCommand.Complete)) {
            throw new IamException(VerificationErrorCode.VERIFICATION_COMMAND_REQUIRED.code(),
                    "verification completion command is required");
        }
        return ((VerificationCommand.Complete) request.command()).proof();
    }

    private static VerificationResult result(VerificationRequest request) {
        Set<String> amr = new LinkedHashSet<>(Collections.singletonList("otp"));
        amr.add("sms");
        VerificationEvidence evidence = new VerificationEvidence(VerificationMethod.SMS_OTP,
                request.identity().principal().subject(), request.tenantId(), request.clientId(),
                request.now(), "urn:spark-iam:acr:pwd-otp", amr);
        return new VerificationResult(evidence);
    }

    private static IamException rejected(String message) {
        return new IamException(VerificationErrorCode.VERIFICATION_CODE_INVALID.code(), message);
    }
}
