package org.apollo.oauth.administration.authentication.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.github.sparkzxl.iam.core.oauth2.ExtensionOAuth2Grant;
import com.github.sparkzxl.iam.core.oauth2.OAuth2Grant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.apollo.oauth.administration.application.domain.repository.ApplicationClientFlowBindingRepository;
import org.apollo.oauth.administration.application.infrastructure.entity.Application;
import org.apollo.oauth.administration.application.infrastructure.entity.ApplicationClient;
import org.apollo.oauth.administration.application.infrastructure.entity.ApplicationClientFlowBinding;
import org.apollo.oauth.administration.platform.domain.repository.TenantFlowSelectionRepository;
import org.apollo.oauth.administration.platform.infrastructure.entity.TenantFlowSelection;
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
public class TenantAuthenticationFlowProvisioner {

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
    private final ApplicationClientFlowBindingRepository applicationClientFlowBindingRepository;

    /**
     * 为新租户批量创建 INHERIT_DEFAULT 选择状态。
     *
     * <p>不复制 Flow Definition 和 Execution。租户在未自定义时运行时读取平台当前已发布版本。</p>
     *
     * @param tenantId 租户 ID
     */
    public void initializeDefaultFlows(String tenantId) {
        List<org.apollo.oauth.administration.platform.infrastructure.entity.TenantFlowSelection> selections = new ArrayList<>();
        for (String flowType : ALL_FLOW_TYPES) {
            selections.add(new org.apollo.oauth.administration.platform.infrastructure.entity.TenantFlowSelection()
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

    /**
     * 为新客户端创建 INHERIT_TENANT 绑定，不指定自定义 Flow。
     *
     * <p>V2 模型下客户端默认继承租户级选择。
     * 只有显式需求才创建客户端级覆盖（CUSTOM）。</p>
     *
     * @param application 应用主数据
     * @param client      应用客户端
     */
    public void bindClient(Application application, ApplicationClient client) {
        if (application == null || client == null || StringUtils.isBlank(application.getTenantId())) {
            return;
        }
        if (supports(client, OAuth2Grant.AUTHORIZATION_CODE.value())) {
            ensureBinding(application.getTenantId(), application.getAppId(), BROWSER_FLOW_TYPE);
        }
        if (supports(client, ExtensionOAuth2Grant.EXTENSION_PASSWORD.value())
                || supports(client, ExtensionOAuth2Grant.EXTENSION_CA.value())) {
            ensureBinding(application.getTenantId(), application.getAppId(), DIRECT_GRANT_FLOW_TYPE);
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

    private void ensureBinding(String tenantId, String clientId, String flowType) {
        ApplicationClientFlowBinding existing = applicationClientFlowBindingRepository.getOne(
                new LambdaQueryWrapper<ApplicationClientFlowBinding>()
                        .eq(ApplicationClientFlowBinding::getTenantId, tenantId)
                        .eq(ApplicationClientFlowBinding::getClientId, clientId)
                        .eq(ApplicationClientFlowBinding::getFlowType, flowType));
        if (existing == null) {
            applicationClientFlowBindingRepository.save(new ApplicationClientFlowBinding()
                    .setTenantId(tenantId)
                    .setClientId(clientId)
                    .setFlowType(flowType)
                    .setSelectionMode("INHERIT_TENANT")
                    .setLockVersion(0));
        }
    }

    private boolean supports(ApplicationClient client, String grantType) {
        if (StringUtils.isBlank(client.getGrantTypes())) {
            return false;
        }
        return Arrays.asList(client.getGrantTypes().toLowerCase(Locale.ROOT).split("[\\s,]+")).contains(grantType);
    }
}
