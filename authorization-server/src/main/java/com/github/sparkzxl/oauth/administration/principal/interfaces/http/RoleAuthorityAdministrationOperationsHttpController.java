package com.github.sparkzxl.oauth.administration.principal.interfaces.http;

import com.github.sparkzxl.integration.admin.api.principal.access.result.RoleAuthorityActionResult;
import com.github.sparkzxl.web.annotation.ResponseResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.integration.admin.api.principal.access.RoleAuthorityAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.principal.access.command.RoleAuthoritySaveCommand;
import com.github.sparkzxl.integration.admin.api.principal.access.result.RoleResourceResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 角色权限管理操作 HTTP 接口。
 *
 * @author zhouxinlei
 * @since 2026-07-21
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/internal/api/v1")
@RequiredArgsConstructor
public class RoleAuthorityAdministrationOperationsHttpController {

    private final RoleAuthorityAdministrationOperations operations;

    /**
     * 查询角色资源列表。
     *
     * @param roleId   角色ID
     * @param menuType 菜单类型参数
     * @return 处理结果
     */
    @GetMapping("/role-authorities:by-role")
    public RoleResourceResult roleResourceList(@RequestParam("roleId") Long roleId,
                                               @RequestParam(value = "menuType", required = false) String menuType) {
        return operations.roleResourceList(roleId, menuType);
    }

    /**
     * 保存角色权限批量。
     *
     * @param command command参数
     * @return 是否成功
     */
    @PostMapping("/role-authorities:batch-save")
    public Boolean saveRoleAuthorityBatch(@RequestBody RoleAuthoritySaveCommand command) {
        RoleAuthorityActionResult result = operations.saveRoleAuthorityBatch(command);
        return result == null ? null : result.getSuccess();
    }
}
