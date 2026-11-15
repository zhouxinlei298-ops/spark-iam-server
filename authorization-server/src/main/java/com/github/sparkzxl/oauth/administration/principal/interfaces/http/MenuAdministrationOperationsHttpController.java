package com.github.sparkzxl.oauth.administration.principal.interfaces.http;

import com.github.sparkzxl.web.annotation.ResponseResult;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.principal.application.model.MenuRoutersDTO;
import com.github.sparkzxl.integration.admin.api.principal.access.MenuAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.principal.access.result.MenuInfoTreeResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 菜单管理操作 HTTP 接口。
 *
 * @author zhouxinlei
 * @since 2026-07-21
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/internal/api/v1")
@RequiredArgsConstructor
public class MenuAdministrationOperationsHttpController {

    private final MenuAdministrationOperations operations;

    /**
     * 查询用户可见菜单路由
     *
     * @param request 菜单路由查询请求
     * @return 菜单树
     */
    @PostMapping("/menus:routers")
    public List<MenuInfoTreeResult> routers(@RequestBody MenuRoutersDTO request) {
        if (request == null || request.hasUnexpectedFields()) {
            throw new IllegalArgumentException("菜单路由请求字段无效");
        }
        return operations.routers(request.getAppId(), request.getRoleIdList());
    }

    /**
     * 查询菜单树列表。
     *
     * @param type  类型参数
     * @param code  编码参数
     * @param label label参数
     * @return 结果列表，无匹配记录时为空
     */
    @GetMapping("/menus:tree")
    public List<MenuInfoTreeResult> findMenuTreeList(@RequestParam(value = "type", required = false) String type,
                                                     @RequestParam(value = "code", required = false) String code,
                                                     @RequestParam(value = "label", required = false) String label) {
        return operations.findMenuTreeList(type, code, label);
    }
}
