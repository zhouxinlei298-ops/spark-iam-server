package com.github.sparkzxl.oauth.iam.authorization.infrastructure.config;

import com.github.sparkzxl.oauth.iam.authorization.infrastructure.totp.PerCredentialSecretRepository;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.totp.TotpProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * <p>
 * 附加验证 TOTP 校验器装配。
 * </p>
 * <p>
 * 该 bean 不依赖 SparkIAM 开关：TOTP 附加验证 Handler 与已登录用户的绑定流程都按类型注入它，
 * 缺失会导致容器启动失败。
 * secret 解析被限制为按凭据读取，因此这里装配拒绝用户名查询的凭据仓库。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 00:00:00
 */
@Configuration
public class VerificationProviderConfiguration {

    /**
     * 创建 TOTP 校验器。
     *
     * @return 基于按凭据 secret 的 TOTP 校验器
     */
    @Bean
    @ConditionalOnMissingBean(TotpProvider.class)
    public TotpProvider totpProvider() {
        return TotpProvider.withDefaultConfig(new PerCredentialSecretRepository());
    }
}
