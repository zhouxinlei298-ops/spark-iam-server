package org.apollo.oauth.administration.oauth.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.apollo.oauth.administration.oauth.application.model.ApplicationSaveDTO;
import org.apollo.oauth.administration.oauth.application.port.ApplicationProvisioningPort;
import org.apollo.oauth.administration.oauth.application.service.ApplicationService;
import org.springframework.stereotype.Component;

/** 复用应用领域既有初始化规则。 */
@Component
@RequiredArgsConstructor
public class ApplicationProvisioningAdapter implements ApplicationProvisioningPort {
    private final ApplicationService applicationService;

    @Override
    public void provision(ApplicationSaveDTO command) {
        applicationService.save(command);
    }
}
