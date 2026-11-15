package com.github.sparkzxl.oauth.administration.principal.interfaces;

import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleAuthoritySaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleResourceVO;
import com.github.sparkzxl.oauth.administration.principal.application.service.RoleAuthorityService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 角色资源 前端控制器
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/role_authority")
@Api(tags = {"角色资源管理"})
@RequiredArgsConstructor
public class RoleAuthorityController {

    private final RoleAuthorityService roleAuthorityService;

    /**
     * 获取角色资源。
     *
     * @param roleId   角色ID
     * @param menuType 菜单类型参数
     * @return 结果对象
     */
    @ApiOperation(value = "查询角色资源", httpMethod = "GET", response = RoleResourceVO.class)
    @HttpRequestLog(value = "查询角色资源")
    @GetMapping("/resource")
    public RoleResourceVO getRoleResource(@RequestParam(value = "roleId") Long roleId,
                                          @RequestParam(value = "menuType", required = false) String menuType) {
        return roleAuthorityService.getRoleResource(roleId, menuType);
    }

    /**
     * 保存角色权限批量。
     *
     * @param roleAuthoritySaveDTO 角色权限保存请求参数
     * @return 是否成功
     */
    @ApiOperation(value = "批量保存角色资源", httpMethod = "POST", response = Boolean.class)
    @HttpRequestLog(value = "批量保存角色资源")
    @PostMapping("/batch")
    public Boolean saveRoleAuthorityBatch(@Validated @RequestBody RoleAuthoritySaveDTO roleAuthoritySaveDTO) {
        return roleAuthorityService.saveRoleAuthorityBatch(roleAuthoritySaveDTO);
    }


}
