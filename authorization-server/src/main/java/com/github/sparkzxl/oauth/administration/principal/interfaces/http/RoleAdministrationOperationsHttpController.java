package com.github.sparkzxl.oauth.administration.principal.interfaces.http;

import com.github.sparkzxl.integration.admin.api.principal.access.result.RoleActionResult;
import com.github.sparkzxl.integration.admin.api.principal.access.result.RoleWriteResult;
import com.github.sparkzxl.web.annotation.ResponseResult;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.integration.admin.api.principal.access.RoleAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.principal.access.query.RolePageQuery;
import com.github.sparkzxl.integration.admin.api.principal.access.query.RoleQuery;
import com.github.sparkzxl.integration.admin.api.principal.access.result.RoleResult;
import com.github.sparkzxl.integration.admin.api.principal.access.command.RoleSaveCommand;
import com.github.sparkzxl.integration.admin.api.principal.access.command.RoleUpdateCommand;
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
 * 角色管理操作 HTTP 接口。
 *
 * @author zhouxinlei
 * @since 2026-07-21
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/internal/api/v1")
@RequiredArgsConstructor
public class RoleAdministrationOperationsHttpController {

    private final RoleAdministrationOperations operations;

    /**
     * 分页角色。
     *
     * @param query 查询参数
     * @return 分页结果
     */
    @PostMapping("/roles:page")
    public PageResult<RoleResult> pageRoles(@RequestBody RolePageQuery query) {
        return operations.pageRoles(query);
    }

    /**
     * 查询角色列表。
     *
     * @param query 查询参数
     * @return 结果列表，无匹配记录时为空
     */
    @PostMapping("/roles:list")
    public List<RoleResult> listRoles(@RequestBody RoleQuery query) {
        return operations.listRoles(query);
    }

    /**
     * 获取角色（按主键）。
     *
     * @param id 主键ID
     * @return 处理结果
     */
    @GetMapping("/roles/{id}")
    public RoleResult getRoleById(@PathVariable Long id) {
        return operations.getRoleById(id);
    }

    /**
     * 保存角色。
     *
     * @param command command参数
     * @return 受影响行数
     */
    @PostMapping("/roles")
    public Long saveRole(@RequestBody RoleSaveCommand command) {
        RoleWriteResult result = operations.saveRole(command);
        return result == null ? null : result.getId();
    }

    /**
     * 更新角色。
     *
     * @param id      主键ID
     * @param command command参数
     * @return 受影响行数
     */
    @PostMapping("/roles/{id}")
    public Long updateRole(@PathVariable Long id, @RequestBody RoleUpdateCommand command) {
        bindPathId(id, command, RoleUpdateCommand::getId, RoleUpdateCommand::setId, "role update");
        RoleWriteResult result = operations.updateRole(command);
        return result == null ? null : result.getId();
    }

    /**
     * 删除角色（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @DeleteMapping("/roles/{id}")
    public Boolean deleteRoleById(@PathVariable Long id) {
        RoleActionResult result = operations.deleteRoleById(id);
        return result == null ? null : result.getSuccess();
    }
}
