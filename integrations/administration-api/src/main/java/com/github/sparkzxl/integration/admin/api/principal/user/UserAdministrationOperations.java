package com.github.sparkzxl.integration.admin.api.principal.user;

import com.github.sparkzxl.integration.admin.api.principal.user.result.UserActionResult;
import com.github.sparkzxl.integration.admin.api.principal.user.result.UserWriteResult;
import com.github.sparkzxl.integration.admin.api.principal.user.command.ChangePasswordCommand;
import com.github.sparkzxl.integration.admin.api.principal.user.command.ForgotPasswordCommand;
import com.github.sparkzxl.integration.admin.api.principal.user.command.UserSaveCommand;
import com.github.sparkzxl.integration.admin.api.principal.user.command.UserUpdateCommand;
import com.github.sparkzxl.integration.admin.api.principal.user.query.UserPageQuery;
import com.github.sparkzxl.integration.admin.api.principal.user.query.UserQuery;
import com.github.sparkzxl.integration.admin.api.principal.user.result.UserResult;

import java.util.List;
import com.github.sparkzxl.integration.admin.api.shared.paging.PageResult;

/**
 * 用户管理Operations。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 * @see UserPageQuery
 * @see UserResult
 */
public interface UserAdministrationOperations {

    /**
     * RBAC用户分页；rbacDataQuery可选，传入时作为结构化过滤条件。
     * rbacDataEnabled只控制是否返回RBAC权限快照。
     *
     * @param query 用户分页查询参数
     * @return 用户分页结果
     */
    PageResult<UserResult> pageUsers(UserPageQuery query);

    /**
     * 查询用户列表。
     *
     * @param query 查询参数
     * @return 结果列表，无匹配记录时为空
     */
    List<UserResult> listUsers(UserQuery query);

    /**
     * 获取用户（按主键）。
     *
     * @param id 主键ID
     * @return 处理结果
     */
    UserResult getUserById(Long id);

    /**
     * 获取用户（按编码）。
     *
     * @param code 编码参数
     * @return 处理结果
     */
    UserResult getUserByCode(String code);

    /**
     * 获取用户用户名。
     *
     * @param username 用户名参数
     * @return 处理结果
     */
    UserResult getUserByUsername(String username);

    /**
     * 获取用户（按手机号）。
     *
     * @param phoneNumber 手机号码
     * @return 处理结果
     */
    UserResult getUserByPhoneNumber(String phoneNumber);

    /**
     * 保存用户。
     *
     * @param command 命令参数
     * @return 包含实体 ID的结果
     */
    UserWriteResult saveUser(UserSaveCommand command);

    /**
     * 更新用户。
     *
     * @param command 命令参数
     * @return 包含实体 ID的结果
     */
    UserWriteResult updateUser(UserUpdateCommand command);

    /**
     * 变更密码。
     *
     * @param command 命令参数
     * @return 是否成功
     */
    UserActionResult changePassword(ChangePasswordCommand command);

    /**
     * 找回密码。
     *
     * @param command 命令参数
     * @return 是否成功
     */
    UserActionResult forgotPassword(ForgotPasswordCommand command);

    /**
     * 删除用户（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    UserActionResult deleteUserById(Long id);

    /**
     * 删除用户物理（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    UserActionResult deleteUserPhysicalById(Long id);

}
