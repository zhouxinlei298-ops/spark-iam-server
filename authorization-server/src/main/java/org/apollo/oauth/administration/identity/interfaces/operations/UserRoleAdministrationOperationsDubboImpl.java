package org.apollo.oauth.administration.identity.interfaces.operations;

import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;
import org.apollo.oauth.administration.api.identity.UserRoleAdministrationOperations;
import org.apollo.oauth.administration.api.identity.UserRoleSaveCommand;
import org.apollo.oauth.administration.identity.application.model.UserRoleSaveDTO;
import org.apollo.oauth.administration.identity.application.service.UserRoleService;
import org.springframework.stereotype.Service;

/**
 * 用户角色管理操作 Dubbo 实现。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Service
@DubboService
@RequiredArgsConstructor
public class UserRoleAdministrationOperationsDubboImpl implements UserRoleAdministrationOperations {

    private final UserRoleService userRoleService;

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean cleanEnterpriseRoleAndReSave(UserRoleSaveCommand command) {
        UserRoleSaveDTO dto = new UserRoleSaveDTO();
        dto.setUserId(command.getUserId());
        dto.setSocialCreditCode(command.getSocialCreditCode());
        dto.setRoleCodes(command.getRoleCodes());
        return userRoleService.cleanEnterpriseRoleAndReSave(dto);
    }
}
