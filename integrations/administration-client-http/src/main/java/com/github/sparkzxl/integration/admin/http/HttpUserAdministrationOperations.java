package com.github.sparkzxl.integration.admin.http;

import com.github.sparkzxl.integration.admin.api.principal.user.result.UserActionResult;
import com.github.sparkzxl.integration.admin.api.principal.user.result.UserWriteResult;
import com.fasterxml.jackson.core.type.TypeReference;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import com.github.sparkzxl.integration.admin.http.internal.AdministrationPaths;
import com.github.sparkzxl.integration.admin.http.internal.HttpInvocationExecutor;
import com.github.sparkzxl.integration.admin.api.principal.user.command.ChangePasswordCommand;
import com.github.sparkzxl.integration.admin.api.principal.user.command.ForgotPasswordCommand;
import com.github.sparkzxl.integration.admin.api.principal.user.UserAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.principal.user.query.UserPageQuery;
import com.github.sparkzxl.integration.admin.api.principal.user.query.UserQuery;
import com.github.sparkzxl.integration.admin.api.principal.user.result.UserResult;
import com.github.sparkzxl.integration.admin.api.principal.user.command.UserSaveCommand;
import com.github.sparkzxl.integration.admin.api.principal.user.command.UserUpdateCommand;
import com.github.sparkzxl.integration.admin.api.shared.paging.PageResult;

/**
 * HTTP用户管理Operations。
 *
 * @author zhouxinlei
 * @since 2026-07-21
 */
public class HttpUserAdministrationOperations implements UserAdministrationOperations {

    private static final TypeReference<PageResult<UserResult>> USER_PAGE =
            new TypeReference<PageResult<UserResult>>() {
            };
    private static final TypeReference<List<UserResult>> USER_LIST =
            new TypeReference<List<UserResult>>() {
            };

    private final HttpInvocationExecutor executor;

    /**
     * HttpUserAdministrationOperations构造器。
     *
     * @param executor executor参数
     */
    public HttpUserAdministrationOperations(HttpInvocationExecutor executor) {
        this.executor = executor;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public PageResult<UserResult> pageUsers(UserPageQuery query) {
        return executor.postForObject(AdministrationPaths.USERS_PAGE, query, USER_PAGE);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<UserResult> listUsers(UserQuery query) {
        return executor.postForObject(AdministrationPaths.USERS_LIST, query, USER_LIST);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UserResult getUserById(Long id) {
        return executor.getForObject(
                AdministrationPaths.expand(AdministrationPaths.USERS_BY_ID, "id", id),
                UserResult.class);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UserResult getUserByCode(String code) {
        Map<String, Object> params = new HashMap<>();
        params.put("code", code);
        return executor.getForObject(AdministrationPaths.USERS_BY_CODE, UserResult.class, params);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UserResult getUserByUsername(String username) {
        Map<String, Object> params = new HashMap<>();
        params.put("username", username);
        return executor.getForObject(AdministrationPaths.USERS_BY_USERNAME, UserResult.class, params);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UserResult getUserByPhoneNumber(String phoneNumber) {
        Map<String, Object> params = new HashMap<>();
        params.put("phoneNumber", phoneNumber);
        return executor.getForObject(AdministrationPaths.USERS_BY_PHONE, UserResult.class, params);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UserWriteResult saveUser(UserSaveCommand command) {
        return UserWriteResult.of(executor.postForObject(AdministrationPaths.USERS_SAVE, command, Long.class));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UserWriteResult updateUser(UserUpdateCommand command) {
        return UserWriteResult.of(executor.postForObject(
                AdministrationPaths.expand(AdministrationPaths.USERS_UPDATE, "id", idOf(command)),
                command, Long.class));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UserActionResult changePassword(ChangePasswordCommand command) {
        return UserActionResult.of(executor.postForObject(
                AdministrationPaths.expand(AdministrationPaths.USERS_CHANGE_PASSWORD, "id", idOf(command)),
                command, Boolean.class));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UserActionResult forgotPassword(ForgotPasswordCommand command) {
        return UserActionResult.of(executor.postForObject(AdministrationPaths.USERS_FORGOT_PASSWORD, command, Boolean.class));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UserActionResult deleteUserById(Long id) {
        return UserActionResult.of(executor.deleteForObject(
                AdministrationPaths.expand(AdministrationPaths.USERS_DELETE, "id", id),
                Boolean.class, null));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UserActionResult deleteUserPhysicalById(Long id) {
        return UserActionResult.of(executor.deleteForObject(
                AdministrationPaths.expand(AdministrationPaths.USERS_DELETE_PHYSICAL, "id", id),
                Boolean.class, null));
    }

    private static long idOf(UserUpdateCommand command) {
        if (command == null || command.getId() == null) {
            throw new IllegalArgumentException("user update requires an id");
        }
        return command.getId();
    }

    private static long idOf(ChangePasswordCommand command) {
        if (command == null || command.getId() == null) {
            throw new IllegalArgumentException("changePassword requires an id");
        }
        return command.getId();
    }
}
