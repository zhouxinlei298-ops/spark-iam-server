package org.apollo.oauth.administration.api.organization;

import java.util.List;
import org.apollo.oauth.administration.api.identity.UserResult;
import org.apollo.oauth.administration.api.shared.PageResult;

/**
 * 组织管理Operations。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
public interface OrganizationAdministrationOperations {

    /**
     * 分页组织。
     *
     * @param query 查询参数
     * @return 分页结果
     */
    PageResult<OrganizationResult> pageOrganizations(OrganizationPageQuery query);

    /**
     * 查询组织列表。
     *
     * @param query 查询参数
     * @return 结果列表，无匹配记录时为空
     */
    List<OrganizationResult> listOrganizations(OrganizationQuery query);

    /**
     * recursive列表组织。
     *
     * @param query 查询参数
     * @return 结果列表，无匹配记录时为空
     */
    List<OrganizationResult> recursiveListOrganizations(OrganizationQuery query);

    /**
     * 统计组织。
     *
     * @param query 查询参数
     * @return 数量
     */
    Long countOrganizations(OrganizationQuery query);

    /**
     * 获取组织（按主键）。
     *
     * @param id 主键ID
     * @return 处理结果
     */
    OrganizationResult getOrganizationById(Long id);

    /**
     * 获取组织参数。
     *
     * @param query 查询参数
     * @return 处理结果
     */
    OrganizationResult getOrganizationByParam(OrganizationQuery query);

    /**
     * 查询全部父级ID。
     *
     * @param id 主键ID
     * @return 结果列表，无匹配记录时为空
     */
    List<Long> findAllParentIds(Long id);

    /**
     * 保存组织。
     *
     * @param command 命令参数
     * @return 受影响行数
     */
    Long saveOrganization(OrganizationSaveCommand command);

    /**
     * 更新组织。
     *
     * @param command 命令参数
     * @return 受影响行数
     */
    Long updateOrganization(OrganizationUpdateCommand command);

    /**
     * 删除组织（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    Boolean deleteOrganizationById(Long id);

    /**
     * 查询指定组织下的用户安全投影。
     *
     * @param query 组织查询条件
     * @return 用户安全投影列表；手机号、邮箱等受保护字段为掩码值，不返回业务密文或明文
     */
    List<UserResult> organizationUserList(OrganizationQuery query);
}
