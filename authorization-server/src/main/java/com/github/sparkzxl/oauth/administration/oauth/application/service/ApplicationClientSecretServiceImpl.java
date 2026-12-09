package com.github.sparkzxl.oauth.administration.oauth.application.service;

import com.github.sparkzxl.core.util.ArgumentAssert;
import com.github.sparkzxl.iam.core.util.DigestAlgorithm;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientSecretIssueResult;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientSecretView;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationClientSecretRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.Application;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClientSecret;
import com.github.sparkzxl.oauth.administration.shared.application.port.CurrentTenantProvider;
import com.github.sparkzxl.oauth.administration.shared.contract.application.AppTypeEnum;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 应用客户端密钥服务实现。
 *
 * @author zhouxinlei
 * @since 2026-07-26
 */
@Service
@RequiredArgsConstructor
public class ApplicationClientSecretServiceImpl implements ApplicationClientSecretService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String ACTIVE = "ACTIVE";
    private static final String RETIRING = "RETIRING";
    /** 旧密钥 RETIRING 宽限期小时数（051 §11 缺陷 2 / M3）。 */
    private static final long RETIRED_GRACE_PERIOD_HOURS = 24;
    private static final String REVOKED = "REVOKED";

    private final ApplicationClientSecretRepository applicationClientSecretRepository;
    private final ApplicationRepository applicationRepository;
    private final CurrentTenantProvider currentTenantProvider;

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public ApplicationClientSecretIssueResult generate(String appId, LocalDateTime expiresAt) {
        Application application = requireConfidentialApplication(appId);
        ArgumentAssert.isTrue(applicationClientSecretRepository.listByAppId(application.getAppId()).isEmpty(),
                "应用已存在客户端密钥，请使用轮换操作");
        return issue(application, expiresAt);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public ApplicationClientSecretIssueResult rotate(String appId, LocalDateTime expiresAt) {
        Application application = requireConfidentialApplication(appId);
        // 051 M3：旧密钥 RETIRING 宽限 24h（原到期更晚则保留原到期），到期即失效，不再永生。
        applicationClientSecretRepository.retireActiveByAppId(application.getAppId(),
                java.time.LocalDateTime.now().plusHours(RETIRED_GRACE_PERIOD_HOURS));
        return issue(application, expiresAt);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean revoke(Long id) {
        ArgumentAssert.notNull(id, "密钥ID不能为空");
        ApplicationClientSecret secret = applicationClientSecretRepository.getById(id);
        ArgumentAssert.notNull(secret, "客户端密钥不存在");
        requireConfidentialApplication(secret.getAppId());
        if (REVOKED.equals(secret.getStatus())) {
            return true;
        }
        boolean revoked = applicationClientSecretRepository.updateById(new ApplicationClientSecret()
                .setId(secret.getId()).setStatus(REVOKED));
        // 轮换回滚（2026-12-08 演练实证缺口）：吊销的是轮换产物（ACTIVE）且同应用存在宽限期内
        // 的 RETIRING 旧密钥时，立即恢复其为 ACTIVE——与前端「误轮换可即时吊销新密钥回滚到旧密钥」
        // 的承诺一致；否则旧密钥宽限截止后失效、新密钥已吊销，应用将无可用密钥。
        if (revoked && ACTIVE.equals(secret.getStatus())) {
            applicationClientSecretRepository.restoreRetiringByAppId(secret.getAppId());
        }
        return revoked;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<ApplicationClientSecretView> listByApplication(String appId) {
        Application application = requireConfidentialApplication(appId);
        List<ApplicationClientSecretView> views = new ArrayList<>();
        for (ApplicationClientSecret secret : applicationClientSecretRepository.listByAppId(application.getAppId())) {
            views.add(new ApplicationClientSecretView(secret.getId(), secret.getAppId(), secret.getSecretHint(),
                    secret.getStatus(), secret.getIssuedAt(), secret.getExpiresAt()));
        }
        return views;
    }

    private ApplicationClientSecretIssueResult issue(Application application, LocalDateTime expiresAt) {
        validateExpiry(expiresAt);
        String rawSecret = randomSecret();
        ApplicationClientSecret secret = new ApplicationClientSecret()
                .setTenantId(application.getTenantId())
                .setAppId(application.getAppId())
                .setSecretHash(sha256Verifier(rawSecret))
                .setSecretHint(rawSecret.substring(rawSecret.length() - 4))
                .setStatus(ACTIVE)
                .setIssuedAt(LocalDateTime.now())
                .setExpiresAt(expiresAt);
        applicationClientSecretRepository.save(secret);
        return new ApplicationClientSecretIssueResult(secret.getId(), secret.getAppId(), rawSecret,
                secret.getSecretHint(), secret.getExpiresAt());
    }

    private Application requireConfidentialApplication(String appId) {
        ArgumentAssert.notBlank(appId, "应用ID不能为空");
        Application application = applicationRepository.getByAppId(appId);
        ArgumentAssert.notNull(application, "应用不存在");
        ArgumentAssert.notBlank(application.getTenantId(), "应用租户不能为空");
        ArgumentAssert.isTrue(AppTypeEnum.SERVER.getCode().equalsIgnoreCase(application.getAppType()),
                "仅服务端应用可以管理客户端密钥");
        String requestTenantId = currentTenantProvider.currentTenantId();
        ArgumentAssert.isTrue(StringUtils.isBlank(requestTenantId)
                        || StringUtils.equals(requestTenantId, application.getTenantId()),
                "无权操作其他租户的应用密钥");
        return application;
    }

    private void validateExpiry(LocalDateTime expiresAt) {
        ArgumentAssert.isTrue(expiresAt == null || expiresAt.isAfter(LocalDateTime.now()), "密钥到期时间必须晚于当前时间");
    }

    private String randomSecret() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String sha256Verifier(String value) {
        try {
            byte[] digest = MessageDigest.getInstance(DigestAlgorithm.SHA_256.jcaName())
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder result = new StringBuilder("{sha256}");
            for (byte item : digest) {
                result.append(String.format("%02x", item & 0xff));
            }
            return result.toString();
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 must be available", exception);
        }
    }
}
