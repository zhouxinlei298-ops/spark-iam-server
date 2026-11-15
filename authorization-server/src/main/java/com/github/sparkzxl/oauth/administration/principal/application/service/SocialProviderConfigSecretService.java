package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.github.sparkzxl.iam.core.util.DigestAlgorithm;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.shared.application.port.AuthenticatedUserContext;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.SocialProviderConfigRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.SocialProviderSecretAuditRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.SocialProviderConfig;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.SocialProviderSecretAudit;
import com.github.sparkzxl.oauth.iam.authorization.application.service.SocialLoginSecretStore;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 社交提供方配置密钥服务。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SocialProviderConfigSecretService {

    private static final String SECRET_STATE_READY = "READY";
    private static final String SECRET_STATE_ROTATING = "ROTATING";
    private static final String OPERATION_WRITE = "WRITE";
    private static final String OPERATION_ROTATE = "ROTATE";

    private final SocialProviderConfigRepository socialProviderConfigRepository;
    private final SocialLoginSecretStore socialLoginSecretStore;
    private final SocialProviderSecretAuditRepository socialProviderSecretAuditRepository;
    private final AuthenticatedUserContext authenticatedUserContext;

    /**
     * 写入客户端密钥。
     *
     * @param providerConfigId 提供方配置ID
     * @param clientSecret     客户端密钥参数
     * @return 是否成功
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean writeClientSecret(Long providerConfigId, String clientSecret) {
        if (providerConfigId == null) {
            throw new IllegalArgumentException("Social provider configuration ID is required");
        }
        SocialProviderConfig configuration = socialProviderConfigRepository.getById(providerConfigId);
        if (configuration == null || configuration.getPublicId() == null || configuration.getPublicId().trim().isEmpty()) {
            throw new IllegalArgumentException("Social provider configuration is unavailable");
        }
        boolean firstSecret = configuration.getClientSecretRef() == null;
        markRotating(providerConfigId);
        String reference = socialLoginSecretStore.storeClientSecret(configuration.getPublicId(), clientSecret);
        if (!socialProviderConfigRepository.update(new SocialProviderConfig()
                        .setClientSecretRef(reference)
                        .setSecretState(SECRET_STATE_READY)
                        .setStatus(Boolean.FALSE),
                new LambdaUpdateWrapper<SocialProviderConfig>().eq(SocialProviderConfig::getId, providerConfigId))) {
            throw new IllegalStateException("Unable to update social provider secret state");
        }
        recordAudit(configuration, reference, firstSecret);
        log.info("Stored social login client secret for provider configuration {}", providerConfigId);
        return true;
    }

    private void markRotating(Long providerConfigId) {
        if (!socialProviderConfigRepository.update(new SocialProviderConfig()
                        .setSecretState(SECRET_STATE_ROTATING)
                        .setStatus(Boolean.FALSE),
                new LambdaUpdateWrapper<SocialProviderConfig>().eq(SocialProviderConfig::getId, providerConfigId))) {
            throw new IllegalStateException("Unable to prepare social provider secret rotation");
        }
    }

    private void recordAudit(SocialProviderConfig configuration, String reference, boolean firstSecret) {
        SocialProviderSecretAudit audit = new SocialProviderSecretAudit()
                .setProviderConfigId(configuration.getId())
                .setTenantId(configuration.getTenantId())
                .setOperatorUserId(authenticatedUserContext.requiredUserId())
                .setOperatorUserName(operatorName())
                .setOperation(firstSecret ? OPERATION_WRITE : OPERATION_ROTATE)
                .setReferenceDigest(referenceDigest(reference));
        if (!socialProviderSecretAuditRepository.save(audit)) {
            throw new IllegalStateException("Unable to audit social provider secret update");
        }
    }

    private String operatorName() {
        return authenticatedUserContext.operatorName();
    }

    private String referenceDigest(String reference) {
        try {
            byte[] digest = MessageDigest.getInstance(DigestAlgorithm.SHA_256.jcaName())
                    .digest(reference.getBytes(StandardCharsets.UTF_8));
            StringBuilder value = new StringBuilder(digest.length * 2);
            for (byte currentByte : digest) {
                value.append(String.format("%02x", currentByte));
            }
            return value.toString();
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }
}
