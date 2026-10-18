package org.apollo.oauth.administration.principal.interfaces.operations;

import org.apollo.integration.admin.api.principal.access.result.UserRoleActionResult;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;
import org.apollo.integration.admin.api.principal.access.UserRoleAdministrationOperations;
import org.apollo.integration.admin.api.principal.access.command.UserRoleSaveCommand;
import org.apollo.oauth.administration.principal.application.model.UserRoleSaveDTO;
import org.apollo.oauth.administration.principal.application.service.UserRoleService;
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
    public UserRoleActionResult cleanEnterpriseRoleAndReSave(UserRoleSaveCommand command) {
        UserRoleSaveDTO dto = new UserRoleSaveDTO();
        dto.setUserId(command.getUserId());
        dto.setSocialCreditCode(command.getSocialCreditCode());
        dto.setRoleCodes(command.getRoleCodes());
        return UserRoleActionResult.of(userRoleService.cleanEnterpriseRoleAndReSave(dto));
    }
}
