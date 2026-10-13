package org.apollo.integration.admin.http;

import com.fasterxml.jackson.core.type.TypeReference;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.apollo.integration.admin.http.internal.AdministrationPaths;
import org.apollo.integration.admin.http.internal.HttpInvocationExecutor;
import org.apollo.oauth.administration.api.identity.ChangePasswordCommand;
import org.apollo.oauth.administration.api.identity.ForgotPasswordCommand;
import org.apollo.oauth.administration.api.identity.UserAdministrationOperations;
import org.apollo.oauth.administration.api.identity.UserPageQuery;
import org.apollo.oauth.administration.api.identity.UserQuery;
import org.apollo.oauth.administration.api.identity.UserRegistrationCommand;
import org.apollo.oauth.administration.api.identity.UserResult;
import org.apollo.oauth.administration.api.identity.UserSaveCommand;
import org.apollo.oauth.administration.api.identity.UserUpdateCommand;
import org.apollo.oauth.administration.api.shared.PageResult;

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
    public UserResult getUserByPhoneNumberAndOrganizationId(String phoneNumber, Long organizationId) {
        Map<String, Object> params = new HashMap<>();
        params.put("phoneNumber", phoneNumber);
        params.put("organizationId", organizationId);
        return executor.getForObject(AdministrationPaths.USERS_BY_PHONE_AND_ORG, UserResult.class, params);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Long saveUser(UserSaveCommand command) {
        return executor.postForObject(AdministrationPaths.USERS_SAVE, command, Long.class);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Long updateUser(UserUpdateCommand command) {
        return executor.postForObject(
                AdministrationPaths.expand(AdministrationPaths.USERS_UPDATE, "id", idOf(command)),
                command, Long.class);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean changePassword(ChangePasswordCommand command) {
        return executor.postForObject(
                AdministrationPaths.expand(AdministrationPaths.USERS_CHANGE_PASSWORD, "id", idOf(command)),
                command, Boolean.class);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean forgotPassword(ForgotPasswordCommand command) {
        return executor.postForObject(AdministrationPaths.USERS_FORGOT_PASSWORD, command, Boolean.class);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean updateUserCustomData(UserUpdateCommand command) {
        return executor.postForObject(
                AdministrationPaths.expand(AdministrationPaths.USERS_CUSTOM_DATA, "id", idOf(command)),
                command, Boolean.class);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean deleteUserById(Long id) {
        return executor.deleteForObject(
                AdministrationPaths.expand(AdministrationPaths.USERS_DELETE, "id", id),
                Boolean.class, null);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean deleteUserPhysicalById(Long id) {
        return executor.deleteForObject(
                AdministrationPaths.expand(AdministrationPaths.USERS_DELETE_PHYSICAL, "id", id),
                Boolean.class, null);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Long registerUser(UserRegistrationCommand command) {
        return executor.postForObject(AdministrationPaths.USERS_REGISTER, command, Long.class);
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
