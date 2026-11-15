package com.github.sparkzxl.oauth.administration.platform.application.service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.platform.application.model.InteractionFrontendPageVO;
import com.github.sparkzxl.oauth.administration.platform.application.model.InteractionFrontendVO;
import com.github.sparkzxl.oauth.administration.platform.application.model.TenantInteractionFrontendSaveCommand;
import com.github.sparkzxl.oauth.administration.platform.application.model.TenantInteractionFrontendVO;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.TenantInfoRepository;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.TenantInteractionFrontendRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.TenantInfo;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.TenantInteractionFrontend;
import com.github.sparkzxl.oauth.administration.shared.domain.model.InteractionFrontendRegistry;
import com.github.sparkzxl.oauth.administration.shared.domain.model.TenantFrontendBindingStatus;
import com.github.sparkzxl.oauth.administration.shared.application.port.RequestContextScope;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 租户交互页前端绑定平台管理服务。
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-10
 */
@Service
public class TenantInteractionFrontendApplicationService {

    private static final List<String> SUPPORTED_STATUSES = Collections.unmodifiableList(Arrays.asList(
            "DRAFT", "PUBLISHED", "DISABLED"));

    private final TenantInfoRepository tenantInfoRepository;
    private final TenantInteractionFrontendRepository repository;
    private final InteractionFrontendRegistry registry;
    private final RequestContextScope requestContextScope;

    /**
     * 创建平台管理服务。
     *
     * @param tenantInfoRepository 租户仓储
     * @param repository           绑定仓储
     * @param registry             前端登记表
     * @param requestContextScope  请求上下文作用域
     */
    public TenantInteractionFrontendApplicationService(TenantInfoRepository tenantInfoRepository,
                                                       TenantInteractionFrontendRepository repository,
                                                       InteractionFrontendRegistry registry,
                                                       RequestContextScope requestContextScope) {
        this.tenantInfoRepository = tenantInfoRepository;
        this.repository = repository;
        this.registry = registry;
        this.requestContextScope = requestContextScope;
    }

    /**
     * 只读展示部署级前端登记表。
     *
     * @return 登记项列表
     */
    public List<InteractionFrontendVO> registry() {
        List<InteractionFrontendVO> result = new ArrayList<>();
        for (InteractionFrontendRegistry.Frontend frontend : registry.list()) {
            InteractionFrontendVO item = new InteractionFrontendVO()
                    .setAppId(frontend.getAppId())
                    .setOrigin(frontend.getOrigin())
                    .setBasePath(frontend.getBasePath())
                    .setContractVersion(frontend.getContractVersion())
                    .setStatus(frontend.isActive() ? "ACTIVE" : "DRAIN")
                    .setDefaultFrontend(registry.find(registry.defaultAppId()).map(value -> value.getAppId()
                            .equals(frontend.getAppId())).orElse(false));
            for (com.github.sparkzxl.oauth.administration.shared.domain.model.InteractionPage page
                    : frontend.getPagePaths().keySet()) {
                item.getPages().add(new InteractionFrontendPageVO()
                        .setType(page.routeName())
                        .setPath(frontend.getPagePaths().get(page)));
            }
            result.add(item);
        }
        return result;
    }

    /**
     * 查询租户绑定详情。
     *
     * @param tenantId 租户 ID
     * @return 绑定视图
     */
    public TenantInteractionFrontendVO detail(String tenantId) {
        String tenant = requireTenant(tenantId);
        TenantInteractionFrontend row = repository.findByTenantId(tenant).orElse(null);
        TenantInteractionFrontendVO view = new TenantInteractionFrontendVO()
                .setTenantId(tenant)
                .setTenantName(requireTenantInfo(tenant).getName())
                .setFrontendAppIds(frontendAppIds());
        if (row == null) {
            return view;
        }
        return view.setFrontendAppId(row.getFrontendAppId())
                .setStatus(row.getStatus())
                .setPublishedVersion(row.getPublishedVersion())
                .setVersion(row.getVersion());
    }

    /**
     * 保存租户绑定并递增发布版本。
     *
     * @param command 保存命令
     * @return 保存成功返回 true
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean save(TenantInteractionFrontendSaveCommand command) {
        String tenant = requireTenant(command.getTenantId());
        requireTenantInfo(tenant);
        String frontendAppId = StringUtils.trimToEmpty(command.getFrontendAppId());
        String status = StringUtils.trimToEmpty(command.getStatus()).toUpperCase(Locale.ROOT);
        if (!SUPPORTED_STATUSES.contains(status)) {
            throw new IllegalArgumentException("租户交互前端绑定状态无效");
        }
        if (!registry.contains(frontendAppId)) {
            throw new IllegalArgumentException("前端未登记");
        }
        TenantInteractionFrontend existing = repository.findByTenantId(tenant).orElse(null);
        TenantInteractionFrontend next = new TenantInteractionFrontend()
                .setTenantId(tenant)
                .setFrontendAppId(frontendAppId)
                .setStatus(status);
        if (existing == null) {
            if (command.getVersion() != null) {
                throw new IllegalArgumentException("新建绑定不能携带乐观锁版本");
            }
            next.setVersion(0);
            next.setPublishedVersion("PUBLISHED".equals(status) ? 1 : null);
            return withTenantContext(tenant, () -> repository.save(next));
        }
        if (command.getVersion() == null || !command.getVersion().equals(existing.getVersion())) {
            throw new IllegalArgumentException("绑定已被其他管理员修改，请刷新后重试");
        }
        next.setId(existing.getId());
        next.setVersion(existing.getVersion());
        if ("PUBLISHED".equals(status)) {
            next.setPublishedVersion(existing.getPublishedVersion() == null
                    ? 1 : existing.getPublishedVersion() + 1);
        } else {
            next.setPublishedVersion(existing.getPublishedVersion());
        }
        return withTenantContext(tenant, () -> repository.updateById(next));
    }

    private List<String> frontendAppIds() {
        List<String> appIds = new ArrayList<>();
        for (InteractionFrontendRegistry.Frontend frontend : registry.list()) {
            appIds.add(frontend.getAppId());
        }
        return appIds;
    }

    private String requireTenant(String tenantId) {
        if (StringUtils.isBlank(tenantId)) {
            throw new IllegalArgumentException("租户不能为空");
        }
        return tenantId.trim();
    }

    private TenantInfo requireTenantInfo(String tenantId) {
        TenantInfo tenant = tenantInfoRepository.getByTenantId(tenantId);
        if (tenant == null) {
            throw new IllegalArgumentException("租户不存在");
        }
        return tenant;
    }

    private <T> T withTenantContext(String tenantId, Supplier<T> action) {
        return requestContextScope.runAsTenant(tenantId, action);
    }
}
