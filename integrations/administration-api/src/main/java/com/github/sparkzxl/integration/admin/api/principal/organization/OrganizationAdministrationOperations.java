package com.github.sparkzxl.integration.admin.api.principal.organization;

import com.github.sparkzxl.integration.admin.api.principal.organization.result.OrganizationActionResult;
import com.github.sparkzxl.integration.admin.api.principal.organization.result.OrganizationWriteResult;
import com.github.sparkzxl.integration.admin.api.principal.organization.result.OrganizationCountResult;
import com.github.sparkzxl.integration.admin.api.principal.organization.command.OrganizationSaveCommand;
import com.github.sparkzxl.integration.admin.api.principal.organization.command.OrganizationUpdateCommand;
import com.github.sparkzxl.integration.admin.api.principal.organization.query.OrganizationPageQuery;
import com.github.sparkzxl.integration.admin.api.principal.organization.query.OrganizationQuery;
import com.github.sparkzxl.integration.admin.api.principal.organization.result.OrganizationResult;

import java.util.List;
import com.github.sparkzxl.integration.admin.api.shared.paging.PageResult;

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
    OrganizationCountResult countOrganizations(OrganizationQuery query);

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
     * @return 包含实体 ID的结果
     */
    OrganizationWriteResult saveOrganization(OrganizationSaveCommand command);

    /**
     * 更新组织。
     *
     * @param command 命令参数
     * @return 包含实体 ID的结果
     */
    OrganizationWriteResult updateOrganization(OrganizationUpdateCommand command);

    /**
     * 删除组织（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    OrganizationActionResult deleteOrganizationById(Long id);

}
