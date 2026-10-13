package org.apollo.oauth.administration.api.identity;

import java.util.List;
import org.apollo.oauth.administration.api.shared.PageResult;

/**
 * 用户管理Operations。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
public interface UserAdministrationOperations {

    /**
     * 分页用户。
     *
     * @param query 查询参数
     * @return 分页结果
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
     * 获取用户手机号编号。
     *
     * @param phoneNumber 手机号编号参数
     * @return 处理结果
     */
    UserResult getUserByPhoneNumber(String phoneNumber);

    /**
     * 获取用户手机号编号And组织ID。
     *
     * @param phoneNumber    手机号编号参数
     * @param organizationId 组织ID
     * @return 处理结果
     */
    UserResult getUserByPhoneNumberAndOrganizationId(String phoneNumber, Long organizationId);

    /**
     * 保存用户。
     *
     * @param command 命令参数
     * @return 受影响行数
     */
    Long saveUser(UserSaveCommand command);

    /**
     * 更新用户。
     *
     * @param command 命令参数
     * @return 受影响行数
     */
    Long updateUser(UserUpdateCommand command);

    /**
     * 变更密码。
     *
     * @param command 命令参数
     * @return 是否成功
     */
    Boolean changePassword(ChangePasswordCommand command);

    /**
     * forgot密码。
     *
     * @param command 命令参数
     * @return 是否成功
     */
    Boolean forgotPassword(ForgotPasswordCommand command);

    /**
     * 更新用户Custom数据。
     *
     * @param command 命令参数
     * @return 是否成功
     */
    Boolean updateUserCustomData(UserUpdateCommand command);

    /**
     * 删除用户（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    Boolean deleteUserById(Long id);

    /**
     * 删除用户物理（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    Boolean deleteUserPhysicalById(Long id);

    /**
     * 注册用户。
     *
     * @param command 命令参数
     * @return 受影响行数
     */
    Long registerUser(UserRegistrationCommand command);
}
