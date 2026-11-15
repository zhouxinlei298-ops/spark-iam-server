package com.github.sparkzxl.oauth.administration.oauth.infrastructure.adapter;

import java.util.Optional;
import lombok.RequiredArgsConstructor;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationTokenPolicyRepository;
import com.github.sparkzxl.oauth.administration.shared.contract.token.ApplicationTokenPolicySnapshot;
import com.github.sparkzxl.oauth.administration.shared.contract.token.ApplicationTokenPolicyQuery;
import org.springframework.stereotype.Component;

/**
 * 在数据所有者边界转换快照，不解释缺失策略或吞掉数据源错误。
 *
 * @author zhouxinlei
 * @since 2026-10-23
 */
@Component
@RequiredArgsConstructor
public class ApplicationTokenPolicyQueryAdapter implements ApplicationTokenPolicyQuery {
    private final ApplicationTokenPolicyRepository repository;

    @Override
    public Optional<ApplicationTokenPolicySnapshot> findByAppId(String appId) {
        return repository.findByAppId(appId).map(row -> ApplicationTokenPolicySnapshot.builder()
                .accessTokenTtlOverride(row.getAccessTokenTtlOverride())
                .refreshTokenTtlOverride(row.getRefreshTokenTtlOverride())
                .authorizationCodeTtlOverride(row.getAuthorizationCodeTtlOverride())
                .idTokenTtlOverride(row.getIdTokenTtlOverride())
                .build());
    }
}
