package com.github.sparkzxl.oauth.administration.oauth.domain.repository;

import com.baomidou.mybatisplus.extension.service.IService;
import java.time.LocalDateTime;
import java.util.List;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClient;

/**
 * <p>
 * 应用客户端配置 仓储类
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-04-26
 */
public interface ApplicationClientRepository extends IService<ApplicationClient> {

    /**
     * 根据应用ID查询应用客户端配置
     *
     * @param appId 应用ID
     * @return ApplicationClient
     */
    ApplicationClient getByAppId(String appId);

    /**
     * 按应用标识更新客户端行的登录与退出回调地址。
     *
     * @param appId             应用标识
     * @param redirectUri       登录回调地址
     * @param logoutRedirectUri 退出回调地址
     * @param updatedAt         更新时间
     * @param updatedBy         更新人
     * @return 影响行数
     */
    int updateRedirectUrisByAppId(String appId, String redirectUri, String logoutRedirectUri,
                                  LocalDateTime updatedAt, Long updatedBy);

    /**
     * 查询协议判定使用的客户端行（可复用短 TTL 缓存）。
     *
     * <p>与 {@link #getByAppId(String)} 同源，区别只在读取策略：协议链路一次登录会多次解析同一客户端，
     * 因此该读取允许短 TTL 复用；管理端列表/编辑仍走实时读取，避免后台看到陈旧配置。</p>
     *
     * @param appId 应用ID
     * @return ApplicationClient
     */
    ApplicationClient getByAppIdForProtocol(String appId);

    /**
     * 查询租户内可用的客户端配置。
     *
     * @param tenantId 租户标识
     * @return 客户端配置列表
     */
    List<ApplicationClient> listAvailableByTenantId(String tenantId);

    /**
     * 查询租户内未删除的客户端配置。
     *
     * <p>该方法面向凭证撤销等安全清理场景，允许返回已禁用但未删除的客户端，
     * 以便历史授权凭证不会因客户端停用而逃过撤销。</p>
     *
     * @param tenantId 租户标识
     * @return 未删除的客户端配置列表
     */
    List<ApplicationClient> listNotDeletedByTenantId(String tenantId);

    /**
     * 根据应用ID删除客户端配置
     *
     * @param appId 应用ID
     */
    void removeByAppId(String appId);

}
