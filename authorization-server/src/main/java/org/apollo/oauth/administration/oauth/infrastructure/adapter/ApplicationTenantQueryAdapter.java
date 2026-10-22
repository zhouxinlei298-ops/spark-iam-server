package org.apollo.oauth.administration.oauth.infrastructure.adapter;

import org.apollo.oauth.administration.authentication.application.port.ApplicationTenantQueryPort;
import org.apollo.oauth.administration.oauth.domain.repository.ApplicationRepository;
import org.apollo.oauth.administration.oauth.infrastructure.entity.Application;
import org.springframework.stereotype.Component;

/**
 * Translates OAuth persistence into the application ownership query.
 *
 * @author zhouxinlei
 * @since 2026-10-23
 */
@Component
public class ApplicationTenantQueryAdapter implements ApplicationTenantQueryPort {
    private final ApplicationRepository repository;

    public ApplicationTenantQueryAdapter(ApplicationRepository repository) {
        this.repository = repository;
    }

    @Override
    public String findTenantId(String appId) {
        Application application = repository.getByAppId(appId);
        return application == null ? null : application.getTenantId();
    }
}
