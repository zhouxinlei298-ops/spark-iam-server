package org.apollo.oauth.administration.organization.interfaces.http;

import com.github.sparkzxl.web.annotation.ResponseResult;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apollo.oauth.administration.api.organization.OrganizationGroupAdministrationOperations;
import org.apollo.oauth.administration.api.organization.OrganizationGroupPageQuery;
import org.apollo.oauth.administration.api.organization.OrganizationGroupQuery;
import org.apollo.oauth.administration.api.organization.OrganizationGroupResult;
import org.apollo.oauth.administration.api.organization.OrganizationGroupSaveCommand;
import org.apollo.oauth.administration.api.organization.OrganizationGroupUpdateCommand;
import org.apollo.oauth.administration.api.shared.PageResult;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.apollo.oauth.administration.shared.interfaces.http.AdministrationPathIdGuard.bindPathId;

/**
 * 组织组管理操作 HTTP 接口。
 *
 * @author zhouxinlei
 * @since 2026-07-21
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/api/v1")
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
        return operations.saveOrganizationGroup(command);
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
        return operations.updateOrganizationGroup(command);
    }

    /**
     * 删除组织组（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @DeleteMapping("/organization-groups/{id}")
    public Boolean deleteOrganizationGroupById(@PathVariable Long id) {
        return operations.deleteOrganizationGroupById(id);
    }
}
