package org.apollo.integration.admin.dubbo;

import org.apollo.integration.admin.api.principal.access.result.UserRoleActionResult;
import org.apollo.integration.admin.api.principal.access.UserRoleAdministrationOperations;
import org.apollo.integration.admin.api.principal.access.command.UserRoleSaveCommand;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Dubbo用户角色管理Operations测试。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@ExtendWith(MockitoExtension.class)
class DubboUserRoleAdministrationOperationsTest {

    @Mock
    private UserRoleAdministrationOperations delegate;

    private DubboUserRoleAdministrationOperations operations;

    @BeforeEach
    void setUp() {
        operations = new DubboUserRoleAdministrationOperations();
        org.springframework.test.util.ReflectionTestUtils.setField(operations, "delegate", delegate);
    }

    @Test
    void cleanEnterpriseRoleAndReSaveDelegatesToServer() {
        UserRoleSaveCommand command = UserRoleSaveCommand.builder().userId(1L).build();
        when(delegate.cleanEnterpriseRoleAndReSave(command)).thenReturn(UserRoleActionResult.of(true));

        Boolean result = operations.cleanEnterpriseRoleAndReSave(command).getSuccess();

        assertThat(result).isTrue();
        verify(delegate).cleanEnterpriseRoleAndReSave(command);
    }
}
