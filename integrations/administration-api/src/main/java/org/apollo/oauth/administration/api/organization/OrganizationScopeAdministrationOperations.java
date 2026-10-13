package org.apollo.oauth.administration.api.organization;

import java.util.List;
import org.apollo.oauth.administration.api.shared.PageResult;

/**
 * 组织作用域管理Operations。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
public interface OrganizationScopeAdministrationOperations {

    /**
     * 分页组织作用域。
     *
     * @param query 查询参数
     * @return 分页结果
     */
    PageResult<OrganizationScopeResult> pageOrganizationScopes(OrganizationScopePageQuery query);

    /**
     * 查询组织作用域列表。
     *
     * @param query 查询参数
     * @return 结果列表，无匹配记录时为空
     */
    List<OrganizationScopeResult> listOrganizationScopes(OrganizationScopeQuery query);

    /**
     * 保存组织作用域。
     *
     * @param command 命令参数
     * @return 是否成功
     */
    Boolean saveOrganizationScope(OrganizationScopeSaveCommand command);

    /**
     * 删除组织作用域（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    Boolean deleteOrganizationScopeById(Long id);
}
