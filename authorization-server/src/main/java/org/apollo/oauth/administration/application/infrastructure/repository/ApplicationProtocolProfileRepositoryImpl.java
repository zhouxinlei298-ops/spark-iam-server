package org.apollo.oauth.administration.application.infrastructure.repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.apollo.oauth.administration.application.domain.repository.ApplicationProtocolProfileRepository;
import org.apollo.oauth.administration.application.infrastructure.entity.ApplicationProtocolProfile;
import org.apollo.oauth.administration.application.infrastructure.entity.ProtocolResourceBindingRow;
import org.apollo.oauth.administration.application.infrastructure.mapper.ApplicationProtocolProfileMapper;
import org.apollo.oauth.administration.application.infrastructure.mapper.ApplicationResourceBindingMapper;
import org.apollo.oauth.administration.shared.contract.application.ApplicationProtocolProfileSnapshot;
import org.apollo.oauth.administration.shared.contract.application.ApplicationProtocolProfileType;
import org.apollo.oauth.administration.shared.contract.application.ApplicationResourceBindingSnapshot;
import org.apollo.oauth.administration.shared.contract.application.ProtocolResourceUri;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * <p>
 * 无跨请求缓存的 profile 仓储；非法登记返回空，数据库故障向上传播
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-16
 */
@Repository
@RequiredArgsConstructor
public class ApplicationProtocolProfileRepositoryImpl implements ApplicationProtocolProfileRepository {
    private final ApplicationProtocolProfileMapper profileMapper;
    private final ApplicationResourceBindingMapper bindingMapper;

    /** {@inheritDoc} */
    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Optional<ApplicationProtocolProfileSnapshot> findByAppId(String appId) {
        if (appId == null || appId.trim().isEmpty()) {
            return Optional.empty();
        }
        ApplicationProtocolProfile row = profileMapper.findForProtocol(appId);
        if (row == null || !Boolean.TRUE.equals(row.getEnabled()) || !appId.equals(row.getAppId())
                || row.getTenantId() == null || row.getTenantId().trim().isEmpty()) {
            return Optional.empty();
        }
        // 两个查询处于同一只读事务；不复用既有 client 行缓存，避免多实例旧配置放行。
        List<ProtocolResourceBindingRow> bindings = bindingMapper.findForProtocol(appId);
        if (bindings == null) {
            return Optional.empty();
        }
        try {
            List<ApplicationResourceBindingSnapshot> resources = new ArrayList<>();
            for (ProtocolResourceBindingRow binding : bindings) {
                if (!row.getTenantId().equals(binding.getTenantId())) {
                    return Optional.empty();
                }
                if (binding.getEnabled() == null) {
                    return Optional.empty();
                }
                if (!Boolean.TRUE.equals(binding.getEnabled())) {
                    continue;
                }
                if (!Boolean.TRUE.equals(binding.getResourceEnabled()) || binding.getResourceTenantId() == null
                        || binding.getResourceVersion() == null || binding.getResourceVersion() < 1
                        || !("PLATFORM".equals(binding.getResourceScope())
                        || ("TENANT".equals(binding.getResourceScope())
                        && row.getTenantId().equals(binding.getResourceTenantId())))) {
                    return Optional.empty();
                }
                String normalized = ProtocolResourceUri.normalize(binding.getResourceIndicator());
                if (!normalized.equals(binding.getResourceIndicator())) {
                    return Optional.empty();
                }
                resources.add(new ApplicationResourceBindingSnapshot(normalized, binding.getAudience(),
                        binding.getVersion() == null ? 0 : binding.getVersion()));
            }
            return Optional.of(new ApplicationProtocolProfileSnapshot(row.getAppId(), row.getTenantId(),
                    ApplicationProtocolProfileType.fromValue(row.getProtocolProfile()),
                    row.getProfileVersion() == null ? 0 : row.getProfileVersion(), resources));
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }
    }

    /** {@inheritDoc} */
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void createDefault(String appId, String tenantId, Long actor) {
        if (appId == null || appId.trim().isEmpty() || tenantId == null || tenantId.trim().isEmpty()
                || profileMapper.insertDefault(com.baomidou.mybatisplus.core.toolkit.IdWorker.getId(), appId, tenantId, actor) != 1) {
            throw new IllegalStateException("Cannot initialize application protocol profile");
        }
    }

    /** {@inheritDoc} */
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void removeForApplication(String appId, String tenantId) {
        if (appId == null || appId.trim().isEmpty() || tenantId == null || tenantId.trim().isEmpty()) {
            throw new IllegalArgumentException("Application and tenant are required");
        }
        bindingMapper.deleteForApplication(appId, tenantId);
        profileMapper.deleteForApplication(appId, tenantId);
    }
}

