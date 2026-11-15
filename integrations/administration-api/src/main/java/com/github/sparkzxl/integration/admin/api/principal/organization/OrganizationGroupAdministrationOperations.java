package com.github.sparkzxl.integration.admin.api.principal.organization;

import com.github.sparkzxl.integration.admin.api.principal.organization.result.OrganizationGroupActionResult;
import com.github.sparkzxl.integration.admin.api.principal.organization.command.OrganizationGroupSaveCommand;
import com.github.sparkzxl.integration.admin.api.principal.organization.command.OrganizationGroupUpdateCommand;
import com.github.sparkzxl.integration.admin.api.principal.organization.query.OrganizationGroupPageQuery;
import com.github.sparkzxl.integration.admin.api.principal.organization.query.OrganizationGroupQuery;
import com.github.sparkzxl.integration.admin.api.principal.organization.result.OrganizationGroupResult;

import java.util.List;
import com.github.sparkzxl.integration.admin.api.shared.paging.PageResult;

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
    OrganizationGroupActionResult saveOrganizationGroup(OrganizationGroupSaveCommand command);

    /**
     * 更新组织组。
     *
     * @param command 命令参数
     * @return 是否成功
     */
    OrganizationGroupActionResult updateOrganizationGroup(OrganizationGroupUpdateCommand command);

    /**
     * 删除组织组（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    OrganizationGroupActionResult deleteOrganizationGroupById(Long id);
}
