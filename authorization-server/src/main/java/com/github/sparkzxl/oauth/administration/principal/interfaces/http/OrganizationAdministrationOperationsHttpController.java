package com.github.sparkzxl.oauth.administration.principal.interfaces.http;

import com.github.sparkzxl.integration.admin.api.principal.organization.result.OrganizationActionResult;
import com.github.sparkzxl.integration.admin.api.principal.organization.result.OrganizationWriteResult;
import com.github.sparkzxl.integration.admin.api.principal.organization.result.OrganizationCountResult;
import com.github.sparkzxl.web.annotation.ResponseResult;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.integration.admin.api.principal.user.result.UserResult;
import com.github.sparkzxl.integration.admin.api.principal.organization.OrganizationAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.principal.organization.query.OrganizationPageQuery;
import com.github.sparkzxl.integration.admin.api.principal.organization.query.OrganizationQuery;
import com.github.sparkzxl.integration.admin.api.principal.organization.result.OrganizationResult;
import com.github.sparkzxl.integration.admin.api.principal.organization.command.OrganizationSaveCommand;
import com.github.sparkzxl.integration.admin.api.principal.organization.command.OrganizationUpdateCommand;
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
 * 组织管理操作 HTTP 接口。
 *
 * @author zhouxinlei
 * @since 2026-07-21
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/internal/api/v1")
@RequiredArgsConstructor
public class OrganizationAdministrationOperationsHttpController {

    private final OrganizationAdministrationOperations operations;

    /**
     * 分页组织。
     *
     * @param query 查询参数
     * @return 分页结果
     */
    @PostMapping("/organizations:page")
    public PageResult<OrganizationResult> pageOrganizations(@RequestBody OrganizationPageQuery query) {
        return operations.pageOrganizations(query);
    }

    /**
     * 查询组织列表。
     *
     * @param query 查询参数
     * @return 结果列表，无匹配记录时为空
     */
    @PostMapping("/organizations:list")
    public List<OrganizationResult> listOrganizations(@RequestBody OrganizationQuery query) {
        return operations.listOrganizations(query);
    }

    /**
     * recursive列表组织。
     *
     * @param query 查询参数
     * @return 结果列表，无匹配记录时为空
     */
    @PostMapping("/organizations:list-recursive")
    public List<OrganizationResult> recursiveListOrganizations(@RequestBody OrganizationQuery query) {
        return operations.recursiveListOrganizations(query);
    }

    /**
     * 统计组织。
     *
     * @param query 查询参数
     * @return 数量
     */
    @PostMapping("/organizations:count")
    public Long countOrganizations(@RequestBody OrganizationQuery query) {
        OrganizationCountResult result = operations.countOrganizations(query);
        return result == null ? null : result.getCount();
    }

    /**
     * 获取组织（按主键）。
     *
     * @param id 主键ID
     * @return 处理结果
     */
    @GetMapping("/organizations/{id}")
    public OrganizationResult getOrganizationById(@PathVariable Long id) {
        return operations.getOrganizationById(id);
    }

    /**
     * 获取组织参数。
     *
     * @param query 查询参数
     * @return 处理结果
     */
    @PostMapping("/organizations:by-param")
    public OrganizationResult getOrganizationByParam(@RequestBody OrganizationQuery query) {
        return operations.getOrganizationByParam(query);
    }

    /**
     * 查询All父级ID。
     *
     * @param id 主键ID
     * @return 结果列表，无匹配记录时为空
     */
    @GetMapping("/organizations/{id}:parent-ids")
    public List<Long> findAllParentIds(@PathVariable Long id) {
        return operations.findAllParentIds(id);
    }

    /**
     * 保存组织。
     *
     * @param command command参数
     * @return 受影响行数
     */
    @PostMapping("/organizations")
    public Long saveOrganization(@RequestBody OrganizationSaveCommand command) {
        OrganizationWriteResult result = operations.saveOrganization(command);
        return result == null ? null : result.getId();
    }

    /**
     * 更新组织。
     *
     * @param id      主键ID
     * @param command command参数
     * @return 受影响行数
     */
    @PostMapping("/organizations/{id}")
    public Long updateOrganization(@PathVariable Long id, @RequestBody OrganizationUpdateCommand command) {
        bindPathId(id, command, OrganizationUpdateCommand::getId,
                OrganizationUpdateCommand::setId, "organization update");
        OrganizationWriteResult result = operations.updateOrganization(command);
        return result == null ? null : result.getId();
    }

    /**
     * 删除组织（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @DeleteMapping("/organizations/{id}")
    public Boolean deleteOrganizationById(@PathVariable Long id) {
        OrganizationActionResult result = operations.deleteOrganizationById(id);
        return result == null ? null : result.getSuccess();
    }

}
