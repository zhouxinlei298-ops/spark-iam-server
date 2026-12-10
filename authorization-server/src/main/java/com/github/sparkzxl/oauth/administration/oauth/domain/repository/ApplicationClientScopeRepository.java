package com.github.sparkzxl.oauth.administration.oauth.domain.repository;

import com.baomidou.mybatisplus.extension.service.IService;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClientScope;

/**
 * <p>
 * 客户端Scope关联表 仓储类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:32:38
 */
public interface ApplicationClientScopeRepository extends IService<ApplicationClientScope> {

    /**
     * 列表（按应用ID）。
     *
     * @param appId 应用ID
     * @return 结果列表，无匹配记录时为空
     */
    List<ApplicationClientScope> listByAppId(String appId);

    /**
     * 查询应用ID协议列表。
     *
     * @param appId 应用ID
     * @return 结果列表，无匹配记录时为空
     */
    List<ApplicationClientScope> listByAppIdForProtocol(String appId);

    /**
     * 差异同步（按应用ID），保留仍关联 Scope 的授权策略。
     *
     * @param tenantId   租户ID
     * @param appId      应用ID
     * @param scopeCodes 目标作用域编码；新关联默认不自动授权，保留关联不改写 auto_approve
     */
    void replaceByAppId(String tenantId, String appId, Collection<String> scopeCodes);

    /**
     * remove（按应用ID）。
     *
     * @param appId 应用ID
     */
    void removeByAppId(String appId);

    /**
     * 失效单条关联写入后的协议查询缓存。
     *
     * <p>UI 的单条保存、更新和删除也会改变同意策略；写库成功后必须立即失效，
     * 失效失败不得静默吞掉，避免运行时继续消费旧授权策略。</p>
     *
     * @param appId 应用标识
     */
    void evictProtocolCacheByAppId(String appId);

    /**
     * 查询Distinct作用域编码列表（按租户ID）。
     *
     * @param tenantId 租户ID
     * @return 结果列表，无匹配记录时为空
     */
    Set<String> listDistinctScopeCodesByTenantId(String tenantId);

}
