package com.github.sparkzxl.oauth.administration.authentication.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantFlowSelectionRepository;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantFlowSelection;
import org.springframework.stereotype.Service;

/**
 * V2 租户 Flow 初始化器。
 *
 * <p>新租户只初始化 {@code INHERIT_DEFAULT} 选择状态，不复制定义和 Execution。
 * 首次自定义时采用 copy-on-write，从平台默认已发布版本创建租户草稿。</p>
 *
 * @author zhouxinlei
 * @since 2026-07-31
 */
@Service
@RequiredArgsConstructor
public class TenantAuthenticationFlowProvisioner implements com.github.sparkzxl.oauth.administration.authentication.application.port.AuthenticationFlowProvisioningPort {

    private static final String BROWSER_FLOW_TYPE = "browser";
    private static final String DIRECT_GRANT_FLOW_TYPE = "direct-grant";
    private static final String SOCIAL_FLOW_TYPE = "social-login";
    private static final String OAUTH2_FLOW_TYPE = "oauth2-client-login";
    private static final String OIDC_FLOW_TYPE = "oidc-client-login";

    /**
     * V2 支持的全部 FlowType（新租户为每一类创建 INHERIT_DEFAULT 选择）
     */
    private static final String[] ALL_FLOW_TYPES = {
            BROWSER_FLOW_TYPE, DIRECT_GRANT_FLOW_TYPE, SOCIAL_FLOW_TYPE,
            OAUTH2_FLOW_TYPE, OIDC_FLOW_TYPE
    };

    private final TenantFlowSelectionRepository tenantFlowSelectionRepository;

    /**
     * 为新租户批量创建 INHERIT_DEFAULT 选择状态。
     *
     * <p>不复制 Flow Definition 和 Execution。租户在未自定义时运行时读取平台当前已发布版本。</p>
     *
     * @param tenantId 租户 ID
     */
    public void initializeDefaultFlows(String tenantId) {
        List<com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantFlowSelection> selections = new ArrayList<>();
        for (String flowType : ALL_FLOW_TYPES) {
            selections.add(new com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantFlowSelection()
                    .setTenantId(tenantId)
                    .setFlowType(flowType)
                    .setSelectionMode("INHERIT_DEFAULT")
                    .setLockVersion(0));
        }
        tenantFlowSelectionRepository.saveBatch(selections);
    }

    /**
     * 确保已有租户的选择状态完整（幂等）。
     *
     * @param tenantId 租户 ID
     */
    public void ensureDefaultFlows(String tenantId) {
        for (String flowType : ALL_FLOW_TYPES) {
            ensureSelection(tenantId, flowType);
        }
    }

    private void ensureSelection(String tenantId, String flowType) {
        TenantFlowSelection existing =
                tenantFlowSelectionRepository.getOne(new LambdaQueryWrapper<TenantFlowSelection>()
                        .eq(TenantFlowSelection::getTenantId, tenantId)
                        .eq(TenantFlowSelection::getFlowType, flowType));
        if (existing == null) {
            tenantFlowSelectionRepository.save(new TenantFlowSelection()
                    .setTenantId(tenantId)
                    .setFlowType(flowType)
                    .setSelectionMode("INHERIT_DEFAULT")
                    .setLockVersion(0));
        }
    }

}
