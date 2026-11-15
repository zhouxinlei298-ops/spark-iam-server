package com.github.sparkzxl.oauth.iam.authorization.infrastructure.handler;

import com.github.sparkzxl.iam.authentication.RecoveryCodeVerificationProof;
import com.github.sparkzxl.iam.authentication.VerificationCommand;
import com.github.sparkzxl.iam.authentication.VerificationErrorCode;
import com.github.sparkzxl.iam.authentication.VerificationEvidence;
import com.github.sparkzxl.iam.authentication.VerificationMethod;
import com.github.sparkzxl.iam.authentication.VerificationMethodDescriptor;
import com.github.sparkzxl.iam.authentication.VerificationMethodHandler;
import com.github.sparkzxl.iam.authentication.VerificationRequest;
import com.github.sparkzxl.iam.authentication.VerificationResult;
import com.github.sparkzxl.iam.core.exception.IamException;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.RecoveryCodeValue;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.RecoveryCodeRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * <p>
 * 原子消费一次性恢复码，只产出附加验证证据。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-11 13:00:00
 */
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class ApolloRecoveryCodeVerificationMethodHandler implements VerificationMethodHandler {
    private final RecoveryCodeRepository recoveryCodeRepository;

    /**
     * 创建恢复码附加验证处理器。
     *
     * @param recoveryCodeRepository 恢复码仓储
     * @throws IllegalArgumentException 仓储为空时抛出
     */
    public ApolloRecoveryCodeVerificationMethodHandler(RecoveryCodeRepository recoveryCodeRepository) {
        this.recoveryCodeRepository = Objects.requireNonNull(recoveryCodeRepository,
                "recoveryCodeRepository must not be null");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public VerificationMethodDescriptor descriptor() {
        return new VerificationMethodDescriptor(VerificationMethod.RECOVERY_CODE, false, false);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public VerificationResult verify(VerificationRequest request) {
        if (!(request.command() instanceof VerificationCommand.Complete)) {
            throw new IamException(VerificationErrorCode.VERIFICATION_COMMAND_REQUIRED.code(),
                    "verification completion command is required");
        }
        VerificationCommand.Complete command = (VerificationCommand.Complete) request.command();
        if (!(command.proof() instanceof RecoveryCodeVerificationProof)) {
            throw rejected("recovery code proof is required");
        }
        long userId;
        try {
            userId = Long.parseLong(request.identity().principal().subject());
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("verification subject is invalid");
        }
        RecoveryCodeValue value = RecoveryCodeValue.of(
                ((RecoveryCodeVerificationProof) command.proof()).value());
        if (!recoveryCodeRepository.consumeActive(request.tenantId(), userId, value.digest(), request.now())) {
            throw rejected("recovery code verification failed");
        }
        Set<String> amr = new LinkedHashSet<>(Collections.singletonList("recovery_code"));
        VerificationEvidence evidence = new VerificationEvidence(VerificationMethod.RECOVERY_CODE,
                request.identity().principal().subject(), request.tenantId(), request.clientId(),
                request.now(), "urn:spark-iam:acr:pwd-otp", amr);
        return new VerificationResult(evidence);
    }

    private static IamException rejected(String message) {
        return new IamException(VerificationErrorCode.VERIFICATION_CODE_INVALID.code(), message);
    }

}
