package com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository;

import com.github.sparkzxl.iam.server.token.ClientTokenPolicyOverride;
import java.time.Duration;
import com.github.sparkzxl.oauth.administration.shared.contract.application.RegisteredClientSnapshot;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Apollo令牌策略适配器。
 *
 * @author zhouxinlei
 * @since 2026-09-05
 */
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class ApolloTokenPolicyAdapter {

    /**
     * 转换为覆盖。
     *
     * @param snapshot 快照参数
     * @return 处理结果
     */
    public ClientTokenPolicyOverride toOverride(RegisteredClientSnapshot snapshot) {
        return ClientTokenPolicyOverride.builder(snapshot.getApplicationId().getValue())
                .authorizationCodeTtl(duration(snapshot.getAuthorizationCodeTtlSeconds()))
                .accessTokenTtl(duration(snapshot.getAccessTokenTtlSeconds()))
                .refreshTokenTtl(duration(snapshot.getRefreshTokenTtlSeconds()))
                .idTokenTtl(duration(snapshot.getIdTokenTtlSeconds()))
                .build();
    }

    private Duration duration(Long seconds) {
        return seconds == null ? null : Duration.ofSeconds(seconds.longValue());
    }
}
