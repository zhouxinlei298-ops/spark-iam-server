package org.apollo.integration.admin.http;

import com.fasterxml.jackson.core.type.TypeReference;
import java.util.List;
import org.apollo.integration.admin.http.internal.AdministrationPaths;
import org.apollo.integration.admin.http.internal.HttpInvocationExecutor;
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

/**
 * HTTP第三方登录用户管理Operations。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
public class HttpThirdLoginUserAdministrationOperations implements ThirdLoginUserAdministrationOperations {

    private static final TypeReference<List<ThirdLoginUserResult>> LIST =
            new TypeReference<List<ThirdLoginUserResult>>() {
            };
    private static final TypeReference<PageResult<ThirdLoginUserResult>> PAGE =
            new TypeReference<PageResult<ThirdLoginUserResult>>() {
            };
    private static final TypeReference<PageResult<ThirdLoginUserAccountResult>> ACCOUNT_PAGE =
            new TypeReference<PageResult<ThirdLoginUserAccountResult>>() {
            };

    private final HttpInvocationExecutor executor;

    /**
     * HttpThirdLoginUserAdministrationOperations构造器。
     *
     * @param executor executor参数
     */
    public HttpThirdLoginUserAdministrationOperations(HttpInvocationExecutor executor) {
        this.executor = executor;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<ThirdLoginUserResult> listThirdLoginUsers(ThirdLoginUserQuery query) {
        return executor.postForObject(AdministrationPaths.THIRD_LOGIN_USERS_LIST, query, LIST);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ThirdLoginUserResult getThirdLoginUserByParam(ThirdLoginUserQuery query) {
        return executor.postForObject(AdministrationPaths.THIRD_LOGIN_USERS_BY_PARAM, query, ThirdLoginUserResult.class);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public PageResult<ThirdLoginUserResult> pageThirdLoginUsers(ThirdLoginUserPageQuery query) {
        return executor.postForObject(AdministrationPaths.THIRD_LOGIN_USERS_PAGE, query, PAGE);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public PageResult<ThirdLoginUserAccountResult> pageThirdLoginUserAccounts(
            ThirdLoginUserAccountPageQuery query) {
        return executor.postForObject(AdministrationPaths.THIRD_LOGIN_USER_ACCOUNTS_PAGE, query, ACCOUNT_PAGE);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ThirdLoginUserResult getThirdLoginUserById(Long id) {
        return executor.getForObject(
                AdministrationPaths.expand(AdministrationPaths.THIRD_LOGIN_USERS_BY_ID, "id", id),
                ThirdLoginUserResult.class);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ThirdLoginUserResult validAppByUser(ThirdLoginUserValidQuery query) {
        return executor.postForObject(AdministrationPaths.THIRD_LOGIN_USERS_VALID_APP, query, ThirdLoginUserResult.class);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Long saveThirdLoginUser(ThirdLoginUserSaveCommand command) {
        return executor.postForObject(AdministrationPaths.THIRD_LOGIN_USERS_SAVE, command, Long.class);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Long updateThirdLoginUser(ThirdLoginUserUpdateCommand command) {
        long id = idOf(command);
        return executor.postForObject(
                AdministrationPaths.expand(AdministrationPaths.THIRD_LOGIN_USERS_UPDATE, "id", id),
                command, Long.class);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean deleteThirdLoginUserById(Long id) {
        return executor.deleteForObject(
                AdministrationPaths.expand(AdministrationPaths.THIRD_LOGIN_USERS_DELETE, "id", id),
                Boolean.class, null);
    }

    private static long idOf(ThirdLoginUserUpdateCommand command) {
        if (command == null || command.getId() == null) {
            throw new IllegalArgumentException("third-login-user update requires an id");
        }
        return command.getId();
    }
}
