package org.apollo.oauth.administration.identity.interfaces.http;

import com.github.sparkzxl.web.annotation.ResponseResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apollo.oauth.administration.api.identity.UserRoleAdministrationOperations;
import org.apollo.oauth.administration.api.identity.UserRoleSaveCommand;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 用户角色管理操作 HTTP 接口。
 *
 * @author zhouxinlei
 * @since 2026-07-21
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/api/v1")
@RequiredArgsConstructor
public class UserRoleAdministrationOperationsHttpController {

    private final UserRoleAdministrationOperations operations;

    /**
     * clean企业角色AndReSave。
     *
     * @param command command参数
     * @return 是否成功
     */
    @PostMapping("/user-roles:reset-enterprise")
    public Boolean cleanEnterpriseRoleAndReSave(@RequestBody UserRoleSaveCommand command) {
        return operations.cleanEnterpriseRoleAndReSave(command);
    }
}
