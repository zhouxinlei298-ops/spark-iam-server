package org.apollo.oauth.administration.authentication.application.port;

/** 新租户默认认证流程选择初始化契约。 */
public interface AuthenticationFlowProvisioningPort {
    void initializeDefaultFlows(String tenantId);
}
