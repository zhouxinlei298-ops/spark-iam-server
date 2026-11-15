package com.github.sparkzxl.oauth.administration.oauth.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.github.sparkzxl.iam.core.oauth2.ExtensionOAuth2Grant;
import com.github.sparkzxl.iam.core.oauth2.OAuth2Grant;
import java.util.Arrays;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationClientFlowBindingRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.Application;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClient;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClientFlowBinding;
import org.springframework.stereotype.Service;

/**
 * 客户端领域负责默认 Flow 绑定的持久化。
 *
 * @author zhouxinlei
 * @since 2026-10-23
 */
@Service
@RequiredArgsConstructor
public class ApplicationClientFlowProvisioner {
    private static final String BROWSER_FLOW_TYPE = "browser";
    private static final String DIRECT_GRANT_FLOW_TYPE = "direct-grant";
    private final ApplicationClientFlowBindingRepository applicationClientFlowBindingRepository;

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
