package org.apollo.oauth.administration.sociallogin.interfaces.http;

import com.github.sparkzxl.web.annotation.ResponseResult;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.apollo.oauth.administration.api.shared.PageResult;
import org.apollo.oauth.administration.api.sociallogin.ThirdLoginUserAccountPageQuery;
import org.apollo.oauth.administration.api.sociallogin.ThirdLoginUserAccountResult;
import org.apollo.oauth.administration.api.sociallogin.ThirdLoginUserAdministrationOperations;
import org.apollo.oauth.administration.api.sociallogin.ThirdLoginUserPageQuery;
import org.apollo.oauth.administration.api.sociallogin.ThirdLoginUserQuery;
import org.apollo.oauth.administration.api.sociallogin.ThirdLoginUserResult;
import org.apollo.oauth.administration.api.sociallogin.ThirdLoginUserSaveCommand;
import org.apollo.oauth.administration.api.sociallogin.ThirdLoginUserUpdateCommand;
import org.apollo.oauth.administration.api.sociallogin.ThirdLoginUserValidQuery;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.apollo.oauth.administration.shared.interfaces.http.AdministrationPathIdGuard.bindPathId;

/**
 * 第三方登录用户管理操作 HTTP 接口。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@ResponseResult
@RestController
@RequestMapping("/admin/api/v1")
@RequiredArgsConstructor
public class ThirdLoginUserAdministrationOperationsHttpController {

    private final ThirdLoginUserAdministrationOperations operations;

    /**
     * 查询第三方登录用户列表。
     *
     * @param query 查询参数
     * @return 结果列表，无匹配记录时为空
     */
    @PostMapping("/third-login-users:list")
    public List<ThirdLoginUserResult> listThirdLoginUsers(@RequestBody ThirdLoginUserQuery query) {
        return operations.listThirdLoginUsers(query);
    }

    /**
     * 获取第三方登录用户参数。
     *
     * @param query 查询参数
     * @return 处理结果
     */
    @PostMapping("/third-login-users:by-param")
    public ThirdLoginUserResult getThirdLoginUserByParam(@RequestBody ThirdLoginUserQuery query) {
        return operations.getThirdLoginUserByParam(query);
    }

    /**
     * 分页第三方登录用户。
     *
     * @param query 查询参数
     * @return 分页结果
     */
    @PostMapping("/third-login-users:page")
    public PageResult<ThirdLoginUserResult> pageThirdLoginUsers(@RequestBody ThirdLoginUserPageQuery query) {
        return operations.pageThirdLoginUsers(query);
    }

    /**
     * 分页第三方登录用户账号。
     *
     * @param query 查询参数
     * @return 分页结果
     */
    @PostMapping("/third-login-user-accounts:page")
    public PageResult<ThirdLoginUserAccountResult> pageThirdLoginUserAccounts(
            @RequestBody ThirdLoginUserAccountPageQuery query) {
        return operations.pageThirdLoginUserAccounts(query);
    }

    /**
     * 获取第三方登录用户（按主键）。
     *
     * @param id 主键ID
     * @return 处理结果
     */
    @GetMapping("/third-login-users/{id}")
    public ThirdLoginUserResult getThirdLoginUserById(@PathVariable Long id) {
        return operations.getThirdLoginUserById(id);
    }

    /**
     * valid应用用户。
     *
     * @param query 查询参数
     * @return 处理结果
     */
    @PostMapping("/third-login-users:valid-app")
    public ThirdLoginUserResult validAppByUser(@RequestBody ThirdLoginUserValidQuery query) {
        return operations.validAppByUser(query);
    }

    /**
     * 保存第三方登录用户。
     *
     * @param command command参数
     * @return 受影响行数
     */
    @PostMapping("/third-login-users")
    public Long saveThirdLoginUser(@RequestBody ThirdLoginUserSaveCommand command) {
        return operations.saveThirdLoginUser(command);
    }

    /**
     * 更新第三方登录用户。
     *
     * @param id      主键ID
     * @param command command参数
     * @return 受影响行数
     */
    @PostMapping("/third-login-users/{id}")
    public Long updateThirdLoginUser(@PathVariable Long id,
                                     @RequestBody ThirdLoginUserUpdateCommand command) {
        bindPathId(id, command, ThirdLoginUserUpdateCommand::getId,
                ThirdLoginUserUpdateCommand::setId, "third-login-user update");
        return operations.updateThirdLoginUser(command);
    }

    /**
     * 删除第三方登录用户（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @DeleteMapping("/third-login-users/{id}")
    public Boolean deleteThirdLoginUserById(@PathVariable Long id) {
        return operations.deleteThirdLoginUserById(id);
    }
}
