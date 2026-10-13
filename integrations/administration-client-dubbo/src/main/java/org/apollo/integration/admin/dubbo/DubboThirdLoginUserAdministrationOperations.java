package org.apollo.integration.admin.dubbo;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboReference;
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
import org.springframework.stereotype.Component;

/**
 * Dubbo第三方登录用户管理Operations。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Component
@RequiredArgsConstructor
public class DubboThirdLoginUserAdministrationOperations implements ThirdLoginUserAdministrationOperations {

    @DubboReference
    private ThirdLoginUserAdministrationOperations delegate;

    /**
     * {@inheritDoc}
     */
    @Override
    public List<ThirdLoginUserResult> listThirdLoginUsers(ThirdLoginUserQuery query) {
        return delegate.listThirdLoginUsers(query);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ThirdLoginUserResult getThirdLoginUserByParam(ThirdLoginUserQuery query) {
        return delegate.getThirdLoginUserByParam(query);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public PageResult<ThirdLoginUserResult> pageThirdLoginUsers(ThirdLoginUserPageQuery query) {
        return delegate.pageThirdLoginUsers(query);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public PageResult<ThirdLoginUserAccountResult> pageThirdLoginUserAccounts(
            ThirdLoginUserAccountPageQuery query) {
        return delegate.pageThirdLoginUserAccounts(query);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ThirdLoginUserResult getThirdLoginUserById(Long id) {
        return delegate.getThirdLoginUserById(id);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ThirdLoginUserResult validAppByUser(ThirdLoginUserValidQuery query) {
        return delegate.validAppByUser(query);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Long saveThirdLoginUser(ThirdLoginUserSaveCommand command) {
        return delegate.saveThirdLoginUser(command);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Long updateThirdLoginUser(ThirdLoginUserUpdateCommand command) {
        return delegate.updateThirdLoginUser(command);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean deleteThirdLoginUserById(Long id) {
        return delegate.deleteThirdLoginUserById(id);
    }
}
