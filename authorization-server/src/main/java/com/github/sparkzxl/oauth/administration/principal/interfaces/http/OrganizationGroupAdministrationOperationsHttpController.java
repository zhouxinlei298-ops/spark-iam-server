package com.github.sparkzxl.oauth.administration.principal.interfaces.http;

import com.github.sparkzxl.integration.admin.api.principal.organization.result.OrganizationGroupActionResult;
import com.github.sparkzxl.web.annotation.ResponseResult;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.integration.admin.api.principal.organization.OrganizationGroupAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.principal.organization.query.OrganizationGroupPageQuery;
import com.github.sparkzxl.integration.admin.api.principal.organization.query.OrganizationGroupQuery;
import com.github.sparkzxl.integration.admin.api.principal.organization.result.OrganizationGroupResult;
import com.github.sparkzxl.integration.admin.api.principal.organization.command.OrganizationGroupSaveCommand;
import com.github.sparkzxl.integration.admin.api.principal.organization.command.OrganizationGroupUpdateCommand;
import com.github.sparkzxl.integration.admin.api.shared.paging.PageResult;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import static com.github.sparkzxl.oauth.administration.shared.interfaces.http.AdministrationPathIdGuard.bindPathId;

/**
 * 组织组管理操作 HTTP 接口。
 *
 * @author zhouxinlei
 * @since 2026-07-21
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/internal/api/v1")
@RequiredArgsConstructor
public class OrganizationGroupAdministrationOperationsHttpController {

    private final OrganizationGroupAdministrationOperations operations;

    /**
     * 分页组织组。
     *
     * @param query 查询参数
     * @return 分页结果
     */
    @PostMapping("/organization-groups:page")
    public PageResult<OrganizationGroupResult> pageOrganizationGroups(@RequestBody OrganizationGroupPageQuery query) {
        return operations.pageOrganizationGroups(query);
    }

    /**
     * 查询组织组列表。
     *
     * @param query 查询参数
     * @return 结果列表，无匹配记录时为空
     */
    @PostMapping("/organization-groups:list")
    public List<OrganizationGroupResult> listOrganizationGroups(@RequestBody OrganizationGroupQuery query) {
        return operations.listOrganizationGroups(query);
    }

    /**
     * 获取组织组（按主键）。
     *
     * @param id 主键ID
     * @return 处理结果
     */
    @GetMapping("/organization-groups/{id}")
    public OrganizationGroupResult getOrganizationGroupById(@PathVariable Long id) {
        return operations.getOrganizationGroupById(id);
    }

    /**
     * 保存组织组。
     *
     * @param command command参数
     * @return 是否成功
     */
    @PostMapping("/organization-groups")
    public Boolean saveOrganizationGroup(@RequestBody OrganizationGroupSaveCommand command) {
        OrganizationGroupActionResult result = operations.saveOrganizationGroup(command);
        return result == null ? null : result.getSuccess();
    }

    /**
     * 更新组织组。
     *
     * @param id      主键ID
     * @param command command参数
     * @return 是否成功
     */
    @PostMapping("/organization-groups/{id}")
    public Boolean updateOrganizationGroup(@PathVariable Long id, @RequestBody OrganizationGroupUpdateCommand command) {
        bindPathId(id, command, OrganizationGroupUpdateCommand::getId,
                OrganizationGroupUpdateCommand::setId, "organization-group update");
        OrganizationGroupActionResult result = operations.updateOrganizationGroup(command);
        return result == null ? null : result.getSuccess();
    }

    /**
     * 删除组织组（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @DeleteMapping("/organization-groups/{id}")
    public Boolean deleteOrganizationGroupById(@PathVariable Long id) {
        OrganizationGroupActionResult result = operations.deleteOrganizationGroupById(id);
        return result == null ? null : result.getSuccess();
    }
}
