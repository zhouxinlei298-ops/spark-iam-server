package com.github.sparkzxl.integration.admin.dubbo;

import com.github.sparkzxl.integration.admin.api.principal.user.result.UserActionResult;
import com.github.sparkzxl.integration.admin.api.principal.user.result.UserWriteResult;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboReference;
import com.github.sparkzxl.integration.admin.api.principal.user.command.ChangePasswordCommand;
import com.github.sparkzxl.integration.admin.api.principal.user.command.ForgotPasswordCommand;
import com.github.sparkzxl.integration.admin.api.principal.user.UserAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.principal.user.query.UserPageQuery;
import com.github.sparkzxl.integration.admin.api.principal.user.query.UserQuery;
import com.github.sparkzxl.integration.admin.api.principal.user.result.UserResult;
import com.github.sparkzxl.integration.admin.api.principal.user.command.UserSaveCommand;
import com.github.sparkzxl.integration.admin.api.principal.user.command.UserUpdateCommand;
import com.github.sparkzxl.integration.admin.api.shared.paging.PageResult;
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
    public UserWriteResult saveUser(UserSaveCommand command) {
        return delegate.saveUser(command);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UserWriteResult updateUser(UserUpdateCommand command) {
        return delegate.updateUser(command);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UserActionResult changePassword(ChangePasswordCommand command) {
        return delegate.changePassword(command);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UserActionResult forgotPassword(ForgotPasswordCommand command) {
        return delegate.forgotPassword(command);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UserActionResult deleteUserById(Long id) {
        return delegate.deleteUserById(id);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UserActionResult deleteUserPhysicalById(Long id) {
        return delegate.deleteUserPhysicalById(id);
    }

}
