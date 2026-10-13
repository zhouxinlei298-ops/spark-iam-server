package org.apollo.oauth.administration.organization.interfaces.http;

import com.github.sparkzxl.web.annotation.ResponseResult;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apollo.oauth.administration.api.organization.OrganizationScopeAdministrationOperations;
import org.apollo.oauth.administration.api.organization.OrganizationScopePageQuery;
import org.apollo.oauth.administration.api.organization.OrganizationScopeQuery;
import org.apollo.oauth.administration.api.organization.OrganizationScopeResult;
import org.apollo.oauth.administration.api.organization.OrganizationScopeSaveCommand;
import org.apollo.oauth.administration.api.shared.PageResult;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 组织作用域管理操作 HTTP 接口。
 *
 * @author zhouxinlei
 * @since 2026-07-21
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/api/v1")
@RequiredArgsConstructor
public class OrganizationScopeAdministrationOperationsHttpController {

    private final OrganizationScopeAdministrationOperations operations;

    /**
     * 分页组织作用域。
     *
     * @param query 查询参数
     * @return 分页结果
     */
    @PostMapping("/organization-scopes:page")
    public PageResult<OrganizationScopeResult> pageOrganizationScopes(@RequestBody OrganizationScopePageQuery query) {
        return operations.pageOrganizationScopes(query);
    }

    /**
     * 查询组织作用域列表。
     *
     * @param query 查询参数
     * @return 结果列表，无匹配记录时为空
     */
    @PostMapping("/organization-scopes:list")
    public List<OrganizationScopeResult> listOrganizationScopes(@RequestBody OrganizationScopeQuery query) {
        return operations.listOrganizationScopes(query);
    }

    /**
     * 保存组织作用域。
     *
     * @param command command参数
     * @return 是否成功
     */
    @PostMapping("/organization-scopes")
    public Boolean saveOrganizationScope(@RequestBody OrganizationScopeSaveCommand command) {
        return operations.saveOrganizationScope(command);
    }

    /**
     * 删除组织作用域（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @DeleteMapping("/organization-scopes/{id}")
    public Boolean deleteOrganizationScopeById(@PathVariable Long id) {
        return operations.deleteOrganizationScopeById(id);
    }
}
