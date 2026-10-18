package org.apollo.oauth.administration.principal.domain.repository;

import com.github.sparkzxl.mybatis.base.service.SuperCacheService;
import java.util.List;
import java.util.Map;
import org.apollo.oauth.administration.principal.infrastructure.entity.User;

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
     * 按用户ID和当前版本更新基本资料，成功时将数据库版本递增一次。
     *
     * <p>不修改密码、用户编码、租户或联系方式验证状态。职位状态未提交时保留原值。</p>
     *
     * @param user 已读取并校验的用户资料，携带当前版本
     * @param contactUpdates 保护流程确认的EMAIL/PHONE变更；缺少键表示保留，值为null表示清空
     * @return 更新成功为true；记录不存在或版本不匹配为false
     */
    boolean updateProfile(User user, Map<String, String> contactUpdates);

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
