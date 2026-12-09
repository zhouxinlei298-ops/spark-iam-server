package com.github.sparkzxl.oauth.administration.oauth.application.service;

import com.github.sparkzxl.core.util.ArgumentAssert;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationVO;
import com.github.sparkzxl.oauth.administration.oauth.domain.model.ClientSecretHashes;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationClientSecretRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationRepository;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

/**
 * 应用客户端密钥明文镜像服务实现（ADR-0018）。
 *
 * @author zhouxinlei
 * @since 2026-12-09
 */
@Service
@RequiredArgsConstructor
public class ApplicationClientSecretMirrorServiceImpl implements ApplicationClientSecretMirrorService {

    private final ApplicationRepository applicationRepository;
    private final ApplicationClientSecretRepository applicationClientSecretRepository;

    /**
     * {@inheritDoc}
     */
    @Override
    public void mirrorIssued(Long applicationId, String appId, String issuedSecret) {
        ArgumentAssert.notNull(applicationId, "应用主键不能为空");
        ArgumentAssert.notBlank(appId, "应用ID不能为空");
        ArgumentAssert.notBlank(issuedSecret, "签发的客户端密钥不能为空");
        applicationRepository.updateSecretMirror(applicationId, appId, issuedSecret);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void mirrorRevoked(Long applicationId, String appId, String currentSecret, String revokedHash,
                              boolean rolledBack) {
        ArgumentAssert.notNull(applicationId, "应用主键不能为空");
        ArgumentAssert.notBlank(appId, "应用ID不能为空");
        if (rolledBack) {
            // 回滚恢复的上一把密钥明文已不可得：清空镜像，详情页与下载提示轮换后重新获取。
            applicationRepository.updateSecretMirror(applicationId, appId, null);
            return;
        }
        if (ClientSecretHashes.matches(currentSecret, revokedHash)) {
            // 被吊销的就是镜像指向的密钥：应用已无当前有效密钥，清空镜像。
            applicationRepository.updateSecretMirror(applicationId, appId, null);
        }
        // 吊销的是更早的过渡密钥：与镜像无关，不产生写入。
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<String> resolveDisplaySecret(String appId, String mirroredSecret) {
        if (StringUtils.isBlank(appId) || StringUtils.isBlank(mirroredSecret)) {
            return Optional.empty();
        }
        // 读时门控只认「ACTIVE 且未到期」的行（与管理面密钥列表同源，沿用其租户可见范围）。
        Set<String> activeHashes = applicationClientSecretRepository.listActiveHashesByAppId(appId);
        return activeHashes.contains(ClientSecretHashes.sha256(mirroredSecret))
                ? Optional.of(mirroredSecret) : Optional.empty();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void applyDisplayGate(List<ApplicationVO> targets) {
        List<ApplicationVO> pending = new ArrayList<>();
        Set<String> appIds = new LinkedHashSet<>();
        for (ApplicationVO target : targets == null ? Collections.<ApplicationVO>emptyList() : targets) {
            if (target != null && StringUtils.isNotBlank(target.getAppSecret())
                    && StringUtils.isNotBlank(target.getAppId())) {
                pending.add(target);
                appIds.add(target.getAppId());
            }
        }
        if (pending.isEmpty()) {
            return;
        }
        Map<String, Set<String>> activeHashesByAppId =
                applicationClientSecretRepository.mapActiveHashesByAppIds(appIds);
        for (ApplicationVO target : pending) {
            Set<String> activeHashes = activeHashesByAppId.get(target.getAppId());
            if (activeHashes == null || !activeHashes.contains(ClientSecretHashes.sha256(target.getAppSecret()))) {
                target.setAppSecret(null);
            }
        }
    }
}