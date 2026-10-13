package org.apollo.oauth.administration.identity.domain.repository;

import com.github.sparkzxl.mybatis.base.service.SuperCacheService;
import java.util.List;
import java.util.Map;
import org.apollo.oauth.administration.identity.infrastructure.entity.User;

/**
 * <p>
 * 用户信息 仓储类
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
public interface UserRepository extends SuperCacheService<User> {

    /**
     * 获取租户IDAnd用户名。
     *
     * @param tenantId 租户ID
     * @param username 用户名参数
     * @return 处理结果
     */
    User getByTenantIdAndUsername(String tenantId, String username);

    /**
     * 根据用户编码查询用户详情
     *
     * @param code 用户编码
     * @return User
     */
    User getByCode(String code);

    /**
     * 统计租户IDAnd用户名。
     *
     * @param tenantId 租户ID
     * @param username 用户名参数
     * @return 数量
     */
    long countByTenantIdAndUsername(String tenantId, String username);

    /**
     * 获取租户下的用户数量
     *
     * @param tenantIdList 租户id列表
     * @return Map<String, Integer>
     */
    Map<String, Integer> listByTenantIdList(List<String> tenantIdList);

    /**
     * 根据组织id集合查询用户列表
     *
     * @param organizationIdList 组织id集合
     * @return List<User>
     */
    List<User> listByOrganizationIdList(List<Long> organizationIdList);

}
