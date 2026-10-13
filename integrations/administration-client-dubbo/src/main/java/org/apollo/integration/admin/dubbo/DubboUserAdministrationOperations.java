package org.apollo.integration.admin.dubbo;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboReference;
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
import org.springframework.stereotype.Component;

/**
 * Dubbo用户管理Operations。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Component
@RequiredArgsConstructor
public class DubboUserAdministrationOperations implements UserAdministrationOperations {

    @DubboReference
    private UserAdministrationOperations delegate;

    /**
     * {@inheritDoc}
     */
    @Override
    public PageResult<UserResult> pageUsers(UserPageQuery query) {
        return delegate.pageUsers(query);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<UserResult> listUsers(UserQuery query) {
        return delegate.listUsers(query);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UserResult getUserById(Long id) {
        return delegate.getUserById(id);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UserResult getUserByCode(String code) {
        return delegate.getUserByCode(code);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UserResult getUserByUsername(String username) {
        return delegate.getUserByUsername(username);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UserResult getUserByPhoneNumber(String phoneNumber) {
        return delegate.getUserByPhoneNumber(phoneNumber);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UserResult getUserByPhoneNumberAndOrganizationId(String phoneNumber, Long organizationId) {
        return delegate.getUserByPhoneNumberAndOrganizationId(phoneNumber, organizationId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Long saveUser(UserSaveCommand command) {
        return delegate.saveUser(command);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Long updateUser(UserUpdateCommand command) {
        return delegate.updateUser(command);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean changePassword(ChangePasswordCommand command) {
        return delegate.changePassword(command);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean forgotPassword(ForgotPasswordCommand command) {
        return delegate.forgotPassword(command);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean updateUserCustomData(UserUpdateCommand command) {
        return delegate.updateUserCustomData(command);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean deleteUserById(Long id) {
        return delegate.deleteUserById(id);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean deleteUserPhysicalById(Long id) {
        return delegate.deleteUserPhysicalById(id);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Long registerUser(UserRegistrationCommand command) {
        return delegate.registerUser(command);
    }
}
