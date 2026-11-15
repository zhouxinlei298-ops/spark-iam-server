package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.github.sparkzxl.iam.spring.boot.autoconfigure.sso.IamSsoProperties;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.config.ApolloDeploymentProperties;
import org.springframework.stereotype.Service;

/**
 * <p>
 * 读取部署级持久会话时长硬上限，供租户策略保存与展示统一截断。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-26 20:05:00
 */
@Service
public class PersistentSessionCeilingService {

    private static final int MIN_PERSISTENT_SESSION_SECONDS = 60;

    private final ApolloDeploymentProperties deploymentProperties;

    /**
     * 创建持久会话硬上限服务
     *
     * @param ssoProperties SSO 配置
     */
    public PersistentSessionCeilingService(ApolloDeploymentProperties deploymentProperties) {
        this.deploymentProperties = deploymentProperties;
    }

    /**
     * 读取以秒为单位的部署级持久会话硬上限。
     *
     * @return 硬上限秒数
     * @throws IllegalStateException 部署硬上限缺失或低于最小可配置时长时抛出
     */
    public int ceilingSeconds() {
        if (deploymentProperties == null || deploymentProperties.getSso() == null
                || deploymentProperties.getSso().getHardLimits() == null
                || deploymentProperties.getSso().getHardLimits().getMaxLifetimeCeiling() == null) {
            throw new IllegalStateException("SSO 部署硬上限未配置");
        }
        long seconds = deploymentProperties.getSso().getHardLimits().getMaxLifetimeCeiling().getSeconds();
        if (seconds < MIN_PERSISTENT_SESSION_SECONDS) {
            throw new IllegalStateException("SSO 部署硬上限低于持久会话最小时长");
        }
        return (int) Math.min(seconds, Integer.MAX_VALUE);
    }

    /**
     * 读取以秒为单位的部署级持久会话最小可配置时长。
     *
     * @return 最小时长秒数
     */
    public int minimumSeconds() {
        return MIN_PERSISTENT_SESSION_SECONDS;
    }

    /**
     * 将租户配置的持久会话时长截断到部署硬上限内。
     *
     * @param configuredSeconds 租户配置秒数
     * @return 有效秒数，小于等于部署硬上限
     */
    public int effectiveSeconds(Integer configuredSeconds) {
        if (configuredSeconds == null || configuredSeconds <= 0) {
            return 0;
        }
        return Math.min(configuredSeconds, ceilingSeconds());
    }
}
