package com.github.sparkzxl.oauth.administration.authentication.infrastructure.adapter;

import java.util.Optional;
import lombok.RequiredArgsConstructor;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantSsoPolicyRepository;
import com.github.sparkzxl.oauth.administration.shared.contract.sso.SsoPolicySnapshot;
import com.github.sparkzxl.oauth.administration.shared.contract.sso.SsoPolicyQuery;
import org.springframework.stereotype.Component;

/**
 * 在数据所有者边界转换快照，不解释缺失策略或吞掉数据源错误。
 *
 * @author zhouxinlei
 * @since 2026-10-23
 */
@Component
@RequiredArgsConstructor
public class SsoPolicyQueryAdapter implements SsoPolicyQuery {
    private final TenantSsoPolicyRepository repository;

    @Override
    public Optional<SsoPolicySnapshot> findByTenantId(String tenantId) {
        return repository.findByTenantId(tenantId).map(row -> SsoPolicySnapshot.builder()
                .idleTimeoutSeconds(row.getIdleTimeoutSeconds())
                .maxLifetimeSeconds(row.getMaxLifetimeSeconds())
                .enabled(row.getEnabled())
                .build());
    }
}
