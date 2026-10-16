package org.apollo.oauth.administration.application.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.apache.commons.lang3.StringUtils;
import org.apollo.oauth.administration.application.application.model.ApiResourceVO;
import org.apollo.oauth.administration.application.application.model.ApiResourceSaveDTO;
import org.apollo.oauth.administration.application.application.model.ApplicationResourceBindingSaveDTO;
import org.apollo.oauth.administration.application.application.model.ApplicationProtocolProfileVO;
import org.apollo.oauth.administration.application.domain.repository.ApplicationProtocolProfileRepository;
import org.apollo.oauth.administration.application.infrastructure.entity.ApiResource;
import org.apollo.oauth.administration.application.infrastructure.mapper.ApiResourceMapper;
import org.apollo.oauth.administration.shared.contract.application.ApplicationProtocolProfileSnapshot;
import org.apollo.oauth.administration.shared.contract.application.ApplicationResourceBindingSnapshot;
import org.apollo.oauth.administration.shared.contract.application.ApiResourceRegistration;
import org.apollo.oauth.administration.shared.contract.application.ApplicationResourceBindingRegistration;
import org.apollo.oauth.administration.shared.application.port.CurrentTenantProvider;
import org.apollo.oauth.sharedkernel.oauth.OauthConstant;
import org.springframework.stereotype.Service;

/**
 * <p>
 * 资源目录与应用绑定只读服务实现。
 * </p>
 *
 * <p>绑定视图直接复用运行期同一份 fail-closed 查询，因此"前端看到的可选资源"与"运行期允许的
 * resource"永远同源；租户隔离由宿主既有的租户行策略对 {@code sys_api_resource} /
 * {@code sys_application_resource_binding} 生效，本实现不再叠加第二套可见范围规则。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-16
 */
@Service
public class ApplicationResourceCatalogServiceImpl implements ApplicationResourceCatalogService {

    private final ApplicationProtocolProfileRepository applicationProtocolProfileRepository;
    private final ApiResourceMapper apiResourceMapper;
    private final CurrentTenantProvider currentTenantProvider;

    /**
     * 创建只读目录服务。
     *
     * @param applicationProtocolProfileRepository 应用 profile 与绑定仓储
     * @param apiResourceMapper                    资源目录 Mapper
     * @param currentTenantProvider                当前租户读取端口（平台资源维护权限判定）
     */
    public ApplicationResourceCatalogServiceImpl(
            ApplicationProtocolProfileRepository applicationProtocolProfileRepository,
            ApiResourceMapper apiResourceMapper,
            CurrentTenantProvider currentTenantProvider) {
        this.applicationProtocolProfileRepository = applicationProtocolProfileRepository;
        this.apiResourceMapper = apiResourceMapper;
        this.currentTenantProvider = currentTenantProvider;
    }

    @Override
    public ApplicationProtocolProfileVO protocolProfile(String appId) {
        if (StringUtils.isBlank(appId)) {
            return null;
        }
        Optional<ApplicationProtocolProfileSnapshot> snapshot =
                applicationProtocolProfileRepository.findByAppId(appId);
        if (!snapshot.isPresent()) {
            // fail-closed：未登记/停用/非法配置一律不回落默认值，前端按"无可用资源"处理。
            return null;
        }
        ApplicationProtocolProfileSnapshot profile = snapshot.get();
        ApplicationProtocolProfileVO vo = new ApplicationProtocolProfileVO();
        vo.setAppId(profile.getAppId());
        vo.setTenantId(profile.getTenantId());
        vo.setProtocolProfile(profile.getProtocolProfile().value());
        vo.setProfileVersion(profile.getProfileVersion());
        List<ApplicationProtocolProfileVO.ResourceBindingVO> resources = new ArrayList<>();
        for (ApplicationResourceBindingSnapshot binding : profile.getResources()) {
            ApplicationProtocolProfileVO.ResourceBindingVO item =
                    new ApplicationProtocolProfileVO.ResourceBindingVO();
            item.setResourceIndicator(binding.getResourceIndicator());
            item.setAudience(binding.getAudience());
            item.setVersion(binding.getVersion());
            resources.add(item);
        }
        vo.setResources(resources);
        return vo;
    }

    @Override
    public Page<ApiResourceVO> resourcePage(Page<ApiResource> page, String resourceScope, Boolean enabled,
                                            String keyword) {
        Page<ApiResource> result = apiResourceMapper.selectPage(page, wrapper(resourceScope, enabled, keyword));
        Page<ApiResourceVO> converted = new Page<>(result.getCurrent(), result.getSize(),
                result.getTotal());
        converted.setRecords(convert(result.getRecords()));
        return converted;
    }

    @Override
    public List<ApiResourceVO> resourceList(String resourceScope) {
        return convert(apiResourceMapper.selectList(
                wrapper(resourceScope, Boolean.TRUE, null)
                        .orderByAsc(ApiResource::getResourceIndicator)));
    }

    private LambdaQueryWrapper<ApiResource> wrapper(String resourceScope, Boolean enabled, String keyword) {
        LambdaQueryWrapper<ApiResource> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.isNotBlank(resourceScope)) {
            wrapper.eq(ApiResource::getResourceScope, resourceScope.trim());
        }
        if (enabled != null) {
            wrapper.eq(ApiResource::getEnabled, enabled);
        }
        if (StringUtils.isNotBlank(keyword)) {
            wrapper.like(ApiResource::getResourceIndicator, keyword.trim());
        }
        return wrapper;
    }

    private List<ApiResourceVO> convert(List<ApiResource> rows) {
        List<ApiResourceVO> result = new ArrayList<>();
        if (rows == null) {
            return result;
        }
        for (ApiResource row : rows) {
            if (row == null) {
                continue;
            }
            ApiResourceVO vo = new ApiResourceVO();
            vo.setResourceIndicator(row.getResourceIndicator());
            vo.setDisplayName(row.getDisplayName());
            vo.setResourceType(row.getResourceType());
            vo.setResourceScope(row.getResourceScope());
            vo.setTenantId(row.getTenantId());
            vo.setDefaultAudience(row.getDefaultAudience());
            vo.setEnabled(row.getEnabled());
            vo.setVersion(row.getVersion());
            result.add(vo);
        }
        return result;
    }

    @Override
    public String saveResource(ApiResourceSaveDTO dto) {
        if (dto == null) {
            throw new IllegalArgumentException("resource registration is required");
        }
        ApiResourceRegistration registration = new ApiResourceRegistration(
                dto.getResourceIndicator(), dto.getDisplayName(), dto.getResourceType(),
                dto.getResourceScope(), dto.getDefaultAudience(), dto.getEnabled(),
                dto.getExpectedVersion());
        requirePlatformMaintainerWhenPlatformScoped(registration.getResourceIndicator(),
                registration.getResourceScope());
        return applicationProtocolProfileRepository.saveResource(registration);
    }

    @Override
    public String updateResourceStatus(String resourceIndicator, Boolean enabled, Long expectedVersion) {
        if (enabled == null) {
            throw new IllegalArgumentException("enabled is required");
        }
        requirePlatformMaintainerWhenPlatformScoped(resourceIndicator, null);
        applicationProtocolProfileRepository.updateResourceStatus(resourceIndicator, enabled,
                expectedVersion);
        return org.apollo.oauth.administration.shared.contract.application.ProtocolResourceUri
                .normalize(resourceIndicator);
    }

    @Override
    public String saveBinding(ApplicationResourceBindingSaveDTO dto) {
        if (dto == null) {
            throw new IllegalArgumentException("resource binding registration is required");
        }
        ApplicationResourceBindingRegistration registration = new ApplicationResourceBindingRegistration(
                dto.getAppId(), dto.getResourceIndicator(), dto.getAudience(), dto.getEnabled(),
                dto.getExpectedVersion());
        applicationProtocolProfileRepository.saveBinding(registration);
        return registration.getResourceIndicator();
    }

    @Override
    public String removeBinding(String appId, String resourceIndicator) {
        applicationProtocolProfileRepository.removeBinding(appId, resourceIndicator);
        return org.apollo.oauth.administration.shared.contract.application.ProtocolResourceUri
                .normalize(resourceIndicator);
    }

    /**
     * 平台共享资源（PLATFORM 行）只能由 master 租户维护。
     *
     * <p>判定同时覆盖"新建/改为 PLATFORM"与"修改既有 PLATFORM 行"两种情况：否则非 master 租户可以把
     * 平台行改成租户私有行，或反过来把租户行提升为平台共享。当前租户缺失时同样拒绝（fail-closed）。</p>
     *
     * @param resourceIndicator 资源 URI
     * @param requestedScope    请求中的目标范围；为空时只看已有行的范围
     */
    private void requirePlatformMaintainerWhenPlatformScoped(String resourceIndicator,
                                                             String requestedScope) {
        boolean platformScoped = ApiResourceRegistration.SCOPE_PLATFORM.equals(requestedScope)
                || ApiResourceRegistration.SCOPE_PLATFORM.equals(
                applicationProtocolProfileRepository.resourceScopeOf(resourceIndicator).orElse(null));
        if (!platformScoped) {
            return;
        }
        String tenantId = currentTenantProvider == null ? null : currentTenantProvider.currentTenantId();
        if (!OauthConstant.APP_ID_MASTER.equals(tenantId)) {
            throw new IllegalArgumentException("Platform resources can only be maintained by the '"
                    + OauthConstant.APP_ID_MASTER + "' tenant");
        }
    }
}
