package com.github.sparkzxl.oauth.administration.platform.infrastructure.adapter;

import com.github.sparkzxl.cache.service.CacheService;
import com.github.sparkzxl.core.entity.cache.CacheKey;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantPasskeyConfigRepository;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantPasskeyConfig;
import com.github.sparkzxl.oauth.administration.shared.contract.application.PasskeyRpConfigurationSnapshot;
import com.github.sparkzxl.oauth.administration.shared.contract.application.TenantPasskeyRpConfigurationQuery;
import com.github.sparkzxl.oauth.administration.authentication.domain.model.TenantPasskeyWebAuthnPolicy;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.cache.AuthCacheKey;
import org.springframework.stereotype.Component;

/**
 * <p>
 * 数据库驱动的租户PasskeyRP配置查询
 * </p>
 * <p>
 * 读取顺序：缓存 → 数据库行校验。租户行不存在或未启用返回空（等价于今天的「未配置」）；
 * {@code rp_id}/{@code origins} 未通过WebAuthn 协议校验时记录 ERROR 并返回空，绝不返回半合法配置；
 * 空结果不写缓存，避免新配置延迟生效。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-18 00:00:00
 */
@Slf4j
@Component
public class DatabaseTenantPasskeyRpConfigurationQuery implements TenantPasskeyRpConfigurationQuery {

    private final TenantPasskeyConfigRepository repository;
    private final CacheService cacheService;

    /**
     * 创建数据库驱动的 RP 配置查询
     *
     * @param repository     租户PasskeyRP配置仓储
     * @param cacheService   缓存服务
     */
    public DatabaseTenantPasskeyRpConfigurationQuery(TenantPasskeyConfigRepository repository,
                                                     CacheService cacheService) {
        this.repository = repository;
        this.cacheService = cacheService;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<PasskeyRpConfigurationSnapshot> resolve(String tenantId, String clientId) {
        if (StringUtils.isBlank(tenantId) || StringUtils.isBlank(clientId)) {
            return Optional.empty();
        }
        String tenant = tenantId.trim();
        CacheKey cacheKey = AuthCacheKey.tenantPasskeyRpConfigKey(tenant, clientId.trim());
        PasskeyRpConfigurationSnapshot cached = cacheService.get(cacheKey, false);
        if (cached != null) {
            return Optional.of(cached);
        }
        TenantPasskeyConfig row = repository.findByTenantId(tenant).orElse(null);
        if (row == null || !Boolean.TRUE.equals(row.getEnabled())) {
            return Optional.empty();
        }
        Set<String> origins = splitOrigins(row.getOrigins());
        Optional<String> invalid = invalidReason(row, origins);
        if (invalid.isPresent()) {
            log.error("tenant passkey rp configuration rejected: tenantId={}, reason={}", tenant, invalid.get());
            return Optional.empty();
        }
        PasskeyRpConfigurationSnapshot snapshot =
                new PasskeyRpConfigurationSnapshot(tenant, row.getRpId().trim(), origins);
        cacheService.set(cacheKey, snapshot, false);
        return Optional.of(snapshot);
    }

    private Optional<String> invalidReason(TenantPasskeyConfig row, java.util.Set<String> origins) {
        return TenantPasskeyWebAuthnPolicy.invalidReason(row.getRpId(), origins);
    }

    private Set<String> splitOrigins(String csv) {
        if (StringUtils.isBlank(csv)) {
            return Collections.emptySet();
        }
        return Arrays.stream(csv.split(","))
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

}
