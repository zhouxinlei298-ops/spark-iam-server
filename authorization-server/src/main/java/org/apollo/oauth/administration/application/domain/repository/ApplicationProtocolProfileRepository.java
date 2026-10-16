package org.apollo.oauth.administration.application.domain.repository;

import org.apollo.oauth.administration.shared.contract.application.ApplicationProtocolProfileQuery;

/**
 * <p>
 * 应用 profile 仓储端口；资源目录和绑定是唯一事实来源
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-16
 */
public interface ApplicationProtocolProfileRepository extends ApplicationProtocolProfileQuery {
    /**
     * 为新应用登记默认 profile，必须加入应用创建事务。
     * @param appId 已保存应用标识
     * @param tenantId 已保存应用租户
     * @param actor 已保存应用创建人
     * @throws IllegalStateException 插入失败时抛出
     */
    void createDefault(String appId, String tenantId, Long actor);
    /**
     * 同事务删除应用 profile 与资源绑定，不删除共享资源目录。
     * @param appId 已删除应用的可信标识
     * @param tenantId 已删除应用所属租户
     * @throws IllegalArgumentException 应用或租户为空时抛出
     */
    void removeForApplication(String appId, String tenantId);
}

