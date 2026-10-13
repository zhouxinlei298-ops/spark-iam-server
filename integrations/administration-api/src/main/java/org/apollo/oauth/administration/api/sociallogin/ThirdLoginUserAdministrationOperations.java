package org.apollo.oauth.administration.api.sociallogin;

import java.util.List;
import org.apollo.oauth.administration.api.shared.PageResult;

/**
 * 第三方登录用户管理Operations。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
public interface ThirdLoginUserAdministrationOperations {

    /**
     * 查询第三方登录用户列表。
     *
     * @param query 查询参数
     * @return 结果列表，无匹配记录时为空
     */
    List<ThirdLoginUserResult> listThirdLoginUsers(ThirdLoginUserQuery query);

    /**
     * 获取第三方登录用户参数。
     *
     * @param query 查询参数
     * @return 处理结果
     */
    ThirdLoginUserResult getThirdLoginUserByParam(ThirdLoginUserQuery query);

    /**
     * 分页第三方登录用户。
     *
     * @param query 查询参数
     * @return 分页结果
     */
    PageResult<ThirdLoginUserResult> pageThirdLoginUsers(ThirdLoginUserPageQuery query);

    /**
     * 分页第三方登录用户账号。
     *
     * @param query 查询参数
     * @return 分页结果
     */
    PageResult<ThirdLoginUserAccountResult> pageThirdLoginUserAccounts(ThirdLoginUserAccountPageQuery query);

    /**
     * 获取第三方登录用户（按主键）。
     *
     * @param id 主键ID
     * @return 处理结果
     */
    ThirdLoginUserResult getThirdLoginUserById(Long id);

    /**
     * valid应用用户。
     *
     * @param query 查询参数
     * @return 处理结果
     */
    ThirdLoginUserResult validAppByUser(ThirdLoginUserValidQuery query);

    /**
     * 保存第三方登录用户。
     *
     * @param command 命令参数
     * @return 受影响行数
     */
    Long saveThirdLoginUser(ThirdLoginUserSaveCommand command);

    /**
     * 更新第三方登录用户。
     *
     * @param command 命令参数
     * @return 受影响行数
     */
    Long updateThirdLoginUser(ThirdLoginUserUpdateCommand command);

    /**
     * 删除第三方登录用户（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    Boolean deleteThirdLoginUserById(Long id);
}
