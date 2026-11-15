package com.github.sparkzxl.oauth.administration.principal.interfaces.http;

import com.github.sparkzxl.integration.admin.api.principal.user.result.UserActionResult;
import com.github.sparkzxl.integration.admin.api.principal.user.result.UserWriteResult;
import com.github.sparkzxl.web.annotation.ResponseResult;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.integration.admin.api.principal.user.command.ChangePasswordCommand;
import com.github.sparkzxl.integration.admin.api.principal.user.command.ForgotPasswordCommand;
import com.github.sparkzxl.integration.admin.api.principal.user.UserAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.principal.user.query.UserPageQuery;
import com.github.sparkzxl.integration.admin.api.principal.user.query.UserQuery;
import com.github.sparkzxl.integration.admin.api.principal.user.result.UserResult;
import com.github.sparkzxl.integration.admin.api.principal.user.command.UserSaveCommand;
import com.github.sparkzxl.integration.admin.api.principal.user.command.UserUpdateCommand;
import com.github.sparkzxl.integration.admin.api.shared.paging.PageResult;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import static com.github.sparkzxl.oauth.administration.shared.interfaces.http.AdministrationPathIdGuard.bindPathId;

/**
 * 用户管理操作 HTTP 接口。
 *
 * @author zhouxinlei
 * @since 2026-07-21
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/internal/api/v1")
@RequiredArgsConstructor
public class UserAdministrationOperationsHttpController {

    private final UserAdministrationOperations operations;

    /**
     * 分页用户。
     *
     * @param query 查询参数
     * @return 分页结果
     */
    @PostMapping("/users:page")
    public PageResult<UserResult> pageUsers(@RequestBody UserPageQuery query) {
        return operations.pageUsers(query);
    }

    /**
     * 查询用户列表。
     *
     * @param query 查询参数
     * @return 结果列表，无匹配记录时为空
     */
    @PostMapping("/users:list")
    public List<UserResult> listUsers(@RequestBody UserQuery query) {
        return operations.listUsers(query);
    }

    /**
     * 获取用户（按主键）。
     *
     * @param id 主键ID
     * @return 处理结果
     */
    @GetMapping("/users/{id}")
    public UserResult getUserById(@PathVariable Long id) {
        return operations.getUserById(id);
    }

    /**
     * 获取用户（按编码）。
     *
     * @param code 编码参数
     * @return 处理结果
     */
    @GetMapping("/users:by-code")
    public UserResult getUserByCode(@RequestParam("code") String code) {
        return operations.getUserByCode(code);
    }

    /**
     * 获取用户用户名。
     *
     * @param username 用户名参数
     * @return 处理结果
     */
    @GetMapping("/users:by-username")
    public UserResult getUserByUsername(@RequestParam("username") String username) {
        return operations.getUserByUsername(username);
    }

    /**
     * 获取用户手机号编号。
     *
     * @param phoneNumber 手机号编号参数
     * @return 处理结果
     */
    @GetMapping("/users:by-phone")
    public UserResult getUserByPhoneNumber(@RequestParam("phoneNumber") String phoneNumber) {
        return operations.getUserByPhoneNumber(phoneNumber);
    }



    /**
     * 保存用户。
     *
     * @param command command参数
     * @return 受影响行数
     */
    @PostMapping("/users")
    public Long saveUser(@RequestBody UserSaveCommand command) {
        UserWriteResult result = operations.saveUser(command);
        return result == null ? null : result.getId();
    }

    /**
     * 更新用户。
     *
     * @param id      主键ID
     * @param command command参数
     * @return 受影响行数
     */
    @PostMapping("/users/{id}")
    public Long updateUser(@PathVariable Long id, @RequestBody UserUpdateCommand command) {
        bindPathId(id, command, UserUpdateCommand::getId, UserUpdateCommand::setId, "user update");
        UserWriteResult result = operations.updateUser(command);
        return result == null ? null : result.getId();
    }

    /**
     * 变更密码。
     *
     * @param id      主键ID
     * @param command command参数
     * @return 是否成功
     */
    @PostMapping("/users/{id}:change-password")
    public Boolean changePassword(@PathVariable Long id, @RequestBody ChangePasswordCommand command) {
        bindPathId(id, command, ChangePasswordCommand::getId, ChangePasswordCommand::setId, "user change-password");
        UserActionResult result = operations.changePassword(command);
        return result == null ? null : result.getSuccess();
    }

    /**
     * forgot密码。
     *
     * @param command command参数
     * @return 是否成功
     */
    @PostMapping("/users:forgot-password")
    public Boolean forgotPassword(@RequestBody ForgotPasswordCommand command) {
        UserActionResult result = operations.forgotPassword(command);
        return result == null ? null : result.getSuccess();
    }

    /**
     * 删除用户（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @DeleteMapping("/users/{id}")
    public Boolean deleteUserById(@PathVariable Long id) {
        UserActionResult result = operations.deleteUserById(id);
        return result == null ? null : result.getSuccess();
    }

    /**
     * 删除用户物理（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @DeleteMapping("/users/{id}:physical")
    public Boolean deleteUserPhysicalById(@PathVariable Long id) {
        UserActionResult result = operations.deleteUserPhysicalById(id);
        return result == null ? null : result.getSuccess();
    }

}
