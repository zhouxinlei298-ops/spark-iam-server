package com.github.sparkzxl.oauth.administration.oauth.infrastructure.repository;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationProtocolProfileRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationProtocolProfile;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ProtocolResourceBindingRow;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper.ApplicationProtocolProfileMapper;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper.ApplicationResourceBindingMapper;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper.ApiResourceMapper;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApiResource;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationResourceBinding;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationProtocolProfile;
import com.github.sparkzxl.oauth.administration.shared.contract.application.ApiResourceRegistration;
import com.github.sparkzxl.oauth.administration.shared.contract.application.ApplicationResourceBindingRegistration;
import com.github.sparkzxl.oauth.administration.shared.contract.application.ApplicationProtocolProfileSnapshot;
import com.github.sparkzxl.oauth.administration.shared.contract.application.ApplicationProtocolProfileType;
import com.github.sparkzxl.oauth.administration.shared.contract.application.ApplicationResourceBindingSnapshot;
import com.github.sparkzxl.oauth.administration.shared.contract.application.ProtocolResourceUri;
import com.github.sparkzxl.oauth.administration.shared.contract.application.RegisteredResourceContractEntry;
import com.github.sparkzxl.oauth.administration.shared.contract.application.RegisteredResourceContractQuery;
import com.github.sparkzxl.oauth.administration.shared.contract.application.RegisteredResourceContractSnapshot;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * <p>
 * 无跨请求缓存的 profile 仓储；非法登记返回空，数据库故障向上传播
 * </p>
 *
 * <p>契约查询 {@link #findContractByAppId(String)} 复用同一准入快照并补充目录展示名，
 * fail-closed 语义与运行期读取完全一致。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-16
 */
@Repository
@RequiredArgsConstructor
public class ApplicationProtocolProfileRepositoryImpl implements ApplicationProtocolProfileRepository,
        RegisteredResourceContractQuery {
    private final ApplicationProtocolProfileMapper profileMapper;
    private final ApplicationResourceBindingMapper bindingMapper;
    private final ApiResourceMapper apiResourceMapper;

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
                    row.getProfileVersion() == null ? 0 : row.getProfileVersion(), resources,
                    Boolean.TRUE.equals(row.getIntrospectionCallerTrusted()),
                    Boolean.TRUE.equals(row.getIntrospectionExposable())));
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }
    }

    /**
     * 契约查询：准入校验完全复用 {@link #findByAppId(String)}，仅补充目录展示名。
     *
     * <p>外层方法持有 REPEATABLE_READ 只读事务，内部两次读取（准入快照与展示名投影）
     * 处于同一事务快照；展示名行取自同一联查投影，孤儿行在准入校验中已被拒绝，
     * 缺失展示名只降级为 {@code null}，不影响契约下发范围。</p>
     *
     * @param appId 可信应用标识
     * @return 契约快照；准入校验 fail-closed 时为空
     */
    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Optional<RegisteredResourceContractSnapshot> findContractByAppId(String appId) {
        return findByAppId(appId).map(profile -> {
            Map<String, String> displayNames = new HashMap<>();
            for (ProtocolResourceBindingRow row : bindingMapper.findForProtocol(appId)) {
                if (row != null && row.getResourceDisplayName() != null) {
                    displayNames.put(row.getResourceIndicator(), row.getResourceDisplayName());
                }
            }
            List<RegisteredResourceContractEntry> entries = new ArrayList<>();
            for (ApplicationResourceBindingSnapshot binding : profile.getResources()) {
                entries.add(new RegisteredResourceContractEntry(binding.getResourceIndicator(),
                        binding.getAudience(),
                        displayNames.get(binding.getResourceIndicator()), binding.getVersion()));
            }
            return new RegisteredResourceContractSnapshot(profile.getAppId(), profile.getTenantId(),
                    profile.getProfileVersion(), entries);
        });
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

    /** {@inheritDoc} */
    @Override
    @Transactional
    public String saveResource(ApiResourceRegistration registration) {
        String indicator = registration.getResourceIndicator();
        ApiResource existing = apiResourceMapper.selectOne(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<ApiResource>lambdaQuery()
                        .eq(ApiResource::getResourceIndicator, indicator));
        if (existing == null) {
            if (registration.getExpectedVersion() != null) {
                throw new IllegalArgumentException("Resource is not registered: " + indicator);
            }
            ApiResource row = new ApiResource();
            row.setId(com.baomidou.mybatisplus.core.toolkit.IdWorker.getId());
            row.setResourceIndicator(indicator);
            row.setDisplayName(registration.getDisplayName());
            // resource_type 列无非空默认值；类型是可选描述字段，缺省写空串而不是让 INSERT 失败
            row.setResourceType(registration.getResourceType() == null ? "" : registration.getResourceType());
            row.setResourceScope(registration.getResourceScope());
            row.setDefaultAudience(registration.getDefaultAudience());
            row.setEnabled(registration.getEnabled());
            row.setVersion(1L);
            if (apiResourceMapper.insert(row) != 1) {
                throw new IllegalStateException("Cannot register resource: " + indicator);
            }
            return indicator;
        }
        requireVersion(existing.getVersion(), registration.getExpectedVersion(), "Resource");
        ApiResource update = new ApiResource();
        update.setId(existing.getId());
        update.setDisplayName(registration.getDisplayName());
        update.setResourceType(registration.getResourceType());
        update.setResourceScope(registration.getResourceScope());
        update.setDefaultAudience(registration.getDefaultAudience());
        update.setEnabled(registration.getEnabled());
        update.setVersion(existing.getVersion() + 1);
        apiResourceMapper.updateById(update);
        return indicator;
    }

    /** {@inheritDoc} */
    @Override
    @Transactional
    public void updateResourceStatus(String resourceIndicator, boolean enabled, Long expectedVersion) {
        String indicator = ProtocolResourceUri.normalize(resourceIndicator);
        ApiResource existing = apiResourceMapper.selectOne(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<ApiResource>lambdaQuery()
                        .eq(ApiResource::getResourceIndicator, indicator));
        if (existing == null) {
            throw new IllegalArgumentException("Resource is not registered: " + indicator);
        }
        if (!enabled) {
            // 停用前预检：仍被绑定的资源一旦停用，那些应用的运行期读取会立刻失败关闭。
            long bound = bindingMapper.countEnabledForResource(indicator);
            if (bound > 0) {
                throw new IllegalArgumentException("Resource is still bound by " + bound
                        + " enabled application binding(s); remove those bindings before disabling: "
                        + indicator);
            }
        }
        requireVersion(existing.getVersion(), expectedVersion, "Resource");
        ApiResource update = new ApiResource();
        update.setId(existing.getId());
        update.setEnabled(enabled);
        update.setVersion(existing.getVersion() + 1);
        apiResourceMapper.updateById(update);
    }

    /** {@inheritDoc} */
    @Override
    @Transactional
    public void saveBinding(ApplicationResourceBindingRegistration registration) {
        ApplicationProtocolProfile profile = profileMapper.findForProtocol(registration.getAppId());
        if (profile == null || !Boolean.TRUE.equals(profile.getEnabled())
                || profile.getTenantId() == null || profile.getTenantId().trim().isEmpty()) {
            throw new IllegalArgumentException("Application protocol profile is not registered: "
                    + registration.getAppId());
        }
        ApiResource resource = apiResourceMapper.selectOne(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<ApiResource>lambdaQuery()
                        .eq(ApiResource::getResourceIndicator, registration.getResourceIndicator()));
        if (resource == null || !Boolean.TRUE.equals(resource.getEnabled())) {
            throw new IllegalArgumentException("Resource is not registered or disabled: "
                    + registration.getResourceIndicator());
        }
        boolean platformShared = ApiResourceRegistration.SCOPE_PLATFORM.equals(resource.getResourceScope());
        if (!platformShared && !profile.getTenantId().equals(resource.getTenantId())) {
            throw new IllegalArgumentException("Tenant resource belongs to another tenant: "
                    + registration.getResourceIndicator());
        }
        ApplicationResourceBinding existing = bindingMapper.selectOne(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<ApplicationResourceBinding>lambdaQuery()
                        .eq(ApplicationResourceBinding::getAppId, registration.getAppId())
                        .eq(ApplicationResourceBinding::getResourceIndicator,
                                registration.getResourceIndicator()));
        if (existing == null) {
            if (registration.getExpectedVersion() != null) {
                throw new IllegalArgumentException("Binding is not registered: "
                        + registration.getResourceIndicator());
            }
            ApplicationResourceBinding row = new ApplicationResourceBinding();
            row.setId(com.baomidou.mybatisplus.core.toolkit.IdWorker.getId());
            row.setAppId(registration.getAppId());
            row.setTenantId(profile.getTenantId());
            row.setResourceIndicator(registration.getResourceIndicator());
            row.setAudience(registration.getAudience());
            row.setEnabled(registration.getEnabled());
            row.setVersion(1L);
            if (bindingMapper.insert(row) != 1) {
                throw new IllegalStateException("Cannot register resource binding");
            }
            return;
        }
        requireVersion(existing.getVersion(), registration.getExpectedVersion(), "Binding");
        ApplicationResourceBinding update = new ApplicationResourceBinding();
        update.setId(existing.getId());
        update.setAudience(registration.getAudience());
        update.setEnabled(registration.getEnabled());
        update.setVersion(existing.getVersion() + 1);
        bindingMapper.updateById(update);
    }

    /** {@inheritDoc} */
    @Override
    @Transactional
    public void removeBinding(String appId, String resourceIndicator) {
        if (appId == null || appId.trim().isEmpty()) {
            throw new IllegalArgumentException("appId is required");
        }
        String indicator = ProtocolResourceUri.normalize(resourceIndicator);
        bindingMapper.delete(com.baomidou.mybatisplus.core.toolkit.Wrappers
                .<ApplicationResourceBinding>lambdaQuery()
                .eq(ApplicationResourceBinding::getAppId, appId.trim())
                .eq(ApplicationResourceBinding::getResourceIndicator, indicator));
    }

    /** {@inheritDoc} */
    @Override
    @Transactional
    public void saveIntrospectionScope(String appId, String tenantId, boolean trusted,
            boolean exposable, long expectedVersion, Long actor) {
        ApplicationProtocolProfile profile = profileMapper.findForProtocol(appId);
        if (profile == null || !Boolean.TRUE.equals(profile.getEnabled())
                || !appId.equals(profile.getAppId()) || !tenantId.equals(profile.getTenantId())) {
            throw new IllegalArgumentException("Application protocol profile is not registered in current tenant");
        }
        requireVersion(profile.getProfileVersion(), expectedVersion, "Profile");
        if (profileMapper.saveIntrospectionScope(appId, tenantId, trusted, exposable,
                expectedVersion, actor) != 1) {
            throw new IllegalArgumentException("Profile version conflict; reload before saving");
        }
    }

    private static void requireVersion(Long current, Long expected, String subject) {
        if (expected == null) {
            throw new IllegalArgumentException(subject + " already exists; expectedVersion is required");
        }
        if (!expected.equals(current)) {
            throw new IllegalArgumentException(subject + " version conflict: expected " + expected
                    + " but was " + current);
        }
    }

    /** {@inheritDoc} */
    @Override
    @Transactional(readOnly = true)
    public Optional<String> resourceScopeOf(String resourceIndicator) {
        String indicator = ProtocolResourceUri.normalize(resourceIndicator);
        ApiResource existing = apiResourceMapper.selectOne(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<ApiResource>lambdaQuery()
                        .eq(ApiResource::getResourceIndicator, indicator));
        return existing == null ? Optional.empty() : Optional.ofNullable(existing.getResourceScope());
    }

    /** {@inheritDoc} */
    @Override
    @Transactional(readOnly = true)
    public long countEnabledBindings(String resourceIndicator) {
        return bindingMapper.countEnabledForResource(ProtocolResourceUri.normalize(resourceIndicator));
    }
}

