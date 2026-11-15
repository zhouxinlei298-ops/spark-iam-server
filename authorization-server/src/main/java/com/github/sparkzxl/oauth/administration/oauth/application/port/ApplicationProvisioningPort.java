package com.github.sparkzxl.oauth.administration.oauth.application.port;

import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationSaveDTO;

/**
 * <p>
 * 租户应用初始化端口。
 * </p>
 *
 * <p>OAuth 应用领域负责应用和客户端初始化；调用方保持原有租户上下文与事务边界，Port 不携带持久化实体。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-18
 * @see com.github.sparkzxl.oauth.administration.oauth.infrastructure.adapter.ApplicationProvisioningAdapter
 */
public interface ApplicationProvisioningPort {

    /**
     * 按租户初始化命令创建应用及其默认客户端。
     *
     * @param command 应用初始化命令
     */
    void provision(ApplicationSaveDTO command);
}
