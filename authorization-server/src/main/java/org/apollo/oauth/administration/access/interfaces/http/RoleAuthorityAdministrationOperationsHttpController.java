package org.apollo.oauth.administration.access.interfaces.http;

import com.github.sparkzxl.web.annotation.ResponseResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apollo.oauth.administration.api.access.RoleAuthorityAdministrationOperations;
import org.apollo.oauth.administration.api.access.RoleAuthoritySaveCommand;
import org.apollo.oauth.administration.api.access.RoleResourceResult;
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
@RequestMapping("/admin/api/v1")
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
        return operations.saveRoleAuthorityBatch(command);
    }
}
