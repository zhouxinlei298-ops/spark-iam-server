package com.github.sparkzxl.oauth.administration.oauth.infrastructure.adapter;

import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.Application;
import com.github.sparkzxl.oauth.administration.shared.contract.application.OAuthClientContextNotFoundException;
import com.github.sparkzxl.oauth.administration.shared.contract.application.OAuthClientContextSnapshot;
import com.github.sparkzxl.oauth.administration.shared.contract.application.OAuthClientContextSnapshotQuery;
import com.github.sparkzxl.oauth.sharedkernel.application.ApplicationId;
import com.github.sparkzxl.oauth.sharedkernel.identity.TenantId;
import org.springframework.stereotype.Component;


/**
 * 从应用归属关系读取请求上下文的轻量适配器。
 *
 * <p>授权请求在最早期只需要知道 client_id 属于哪个租户，用来建立 {@link OauthContext}。
 * 协议详情（verifier、policy、scope 等）和客户端配置完整性由
 * {@link RegisteredClientSnapshotQuery} 在后续阶段校验，本适配器不做重复查询。</p>
 *
 * @author zhouxinlei
 * @since 2026-07-28
 */
@Component
public class OAuthClientContextSnapshotQueryAdapter implements OAuthClientContextSnapshotQuery {

    private final ApplicationRepository applicationRepository;

    /**
     * OAuthClientContextSnapshotQueryAdapter构造器。
     *
     * @param applicationRepository 应用Repository参数
     */
    public OAuthClientContextSnapshotQueryAdapter(ApplicationRepository applicationRepository) {
        this.applicationRepository = applicationRepository;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public OAuthClientContextSnapshot findByClientId(ApplicationId clientId) {
        if (clientId == null || StringUtils.isBlank(clientId.getValue())) {
            throw new OAuthClientContextNotFoundException();
        }
        Application application = applicationRepository.getByAppId(clientId.getValue());
        if (application == null || StringUtils.isBlank(application.getTenantId())) {
            throw new OAuthClientContextNotFoundException();
        }
        return new OAuthClientContextSnapshot(ApplicationId.of(application.getAppId()), TenantId.of(application.getTenantId()));
    }
}
