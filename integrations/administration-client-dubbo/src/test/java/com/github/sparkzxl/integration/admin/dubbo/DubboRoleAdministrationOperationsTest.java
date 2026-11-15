package com.github.sparkzxl.integration.admin.dubbo;

import com.github.sparkzxl.integration.admin.api.principal.access.RoleAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.principal.access.result.RoleResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Dubbo角色管理Operations测试。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@ExtendWith(MockitoExtension.class)
class DubboRoleAdministrationOperationsTest {

    @Mock
    private RoleAdministrationOperations delegate;

    private DubboRoleAdministrationOperations operations;

    @BeforeEach
    void setUp() {
        operations = new DubboRoleAdministrationOperations();
        org.springframework.test.util.ReflectionTestUtils.setField(operations, "delegate", delegate);
    }

    @Test
    void getRoleByIdDelegatesToServer() {
        RoleResult expected = RoleResult.builder().id(1L).name("管理员").build();
        when(delegate.getRoleById(1L)).thenReturn(expected);

        RoleResult result = operations.getRoleById(1L);

        assertThat(result).isSameAs(expected);
        verify(delegate).getRoleById(1L);
    }
}
