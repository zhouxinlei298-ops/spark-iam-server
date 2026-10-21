package org.apollo.oauth.administration.oauth.application.port;

import org.apollo.oauth.administration.oauth.application.model.ApplicationSaveDTO;

/** 在调用方租户事务内初始化应用及其客户端。 */
public interface ApplicationProvisioningPort {
    /**
     *
     * @param command
     */
    void provision(ApplicationSaveDTO command);
}
