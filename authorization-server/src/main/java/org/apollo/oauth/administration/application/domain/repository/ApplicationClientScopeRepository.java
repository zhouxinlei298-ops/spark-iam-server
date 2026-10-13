package org.apollo.oauth.administration.application.domain.repository;

import com.baomidou.mybatisplus.extension.service.IService;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import org.apollo.oauth.administration.application.infrastructure.entity.ApplicationClientScope;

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
     * 替换（按应用ID）。
     *
     * @param tenantId   租户ID
     * @param appId      应用ID
     * @param scopeCodes 作用域编码参数
     */
    void replaceByAppId(String tenantId, String appId, Collection<String> scopeCodes);

    /**
     * remove（按应用ID）。
     *
     * @param appId 应用ID
     */
    void removeByAppId(String appId);

    /**
     * 查询Distinct作用域编码列表（按租户ID）。
     *
     * @param tenantId 租户ID
     * @return 结果列表，无匹配记录时为空
     */
    Set<String> listDistinctScopeCodesByTenantId(String tenantId);

}
