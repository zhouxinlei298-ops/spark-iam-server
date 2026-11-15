package com.github.sparkzxl.oauth.administration.authentication.application.port;

/**
 * <p>
 * 新租户默认认证流程初始化端口。
 * </p>
 *
 * <p>认证领域负责创建默认流程选择状态；平台流程定义和已发布执行定义不被复制，运行时继续继承平台默认版本。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-18
 * @see com.github.sparkzxl.oauth.administration.authentication.application.service.TenantAuthenticationFlowProvisioner
 */
public interface AuthenticationFlowProvisioningPort {

    /**
     * 为新租户初始化全部默认流程选择。
     *
     * @param tenantId 新租户 ID
     */
    void initializeDefaultFlows(String tenantId);
}
