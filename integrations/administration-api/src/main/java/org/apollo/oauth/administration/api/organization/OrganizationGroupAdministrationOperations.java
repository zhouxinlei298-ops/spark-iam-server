package org.apollo.oauth.administration.api.organization;

import java.util.List;
import org.apollo.oauth.administration.api.shared.PageResult;

/**
 * 组织组管理Operations。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
public interface OrganizationGroupAdministrationOperations {

    /**
     * 分页组织组。
     *
     * @param query 查询参数
     * @return 分页结果
     */
    PageResult<OrganizationGroupResult> pageOrganizationGroups(OrganizationGroupPageQuery query);

    /**
     * 查询组织组列表。
     *
     * @param query 查询参数
     * @return 结果列表，无匹配记录时为空
     */
    List<OrganizationGroupResult> listOrganizationGroups(OrganizationGroupQuery query);

    /**
     * 获取组织组（按主键）。
     *
     * @param id 主键ID
     * @return 处理结果
     */
    OrganizationGroupResult getOrganizationGroupById(Long id);

    /**
     * 保存组织组。
     *
     * @param command 命令参数
     * @return 是否成功
     */
    Boolean saveOrganizationGroup(OrganizationGroupSaveCommand command);

    /**
     * 更新组织组。
     *
     * @param command 命令参数
     * @return 是否成功
     */
    Boolean updateOrganizationGroup(OrganizationGroupUpdateCommand command);

    /**
     * 删除组织组（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    Boolean deleteOrganizationGroupById(Long id);
}
