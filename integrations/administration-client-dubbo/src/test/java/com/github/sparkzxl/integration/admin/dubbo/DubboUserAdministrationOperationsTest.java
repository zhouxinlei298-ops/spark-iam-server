package com.github.sparkzxl.integration.admin.dubbo;

import java.util.Collections;
import com.github.sparkzxl.integration.admin.api.principal.user.UserAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.principal.user.query.UserPageQuery;
import com.github.sparkzxl.integration.admin.api.principal.user.result.UserResult;
import com.github.sparkzxl.integration.admin.api.shared.paging.PageResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Dubbo用户管理Operations测试。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@ExtendWith(MockitoExtension.class)
class DubboUserAdministrationOperationsTest {

    @Mock
    private UserAdministrationOperations delegate;

    private DubboUserAdministrationOperations operations;

    @BeforeEach
    void setUp() {
        operations = new DubboUserAdministrationOperations();
        org.springframework.test.util.ReflectionTestUtils.setField(operations, "delegate", delegate);
    }

    @Test
    void pageUsersDelegatesToServer() {
        UserPageQuery query = UserPageQuery.builder().current(1).size(10).build();
        PageResult<UserResult> expected = PageResult.of(Collections.emptyList(), 0, 1, 10);
        when(delegate.pageUsers(query)).thenReturn(expected);

        PageResult<UserResult> result = operations.pageUsers(query);

        assertThat(result).isSameAs(expected);
        verify(delegate).pageUsers(query);
    }

    @Test
    void getUserByIdDelegatesToServer() {
        UserResult expected = UserResult.builder().id(1L).username("admin").build();
        when(delegate.getUserById(1L)).thenReturn(expected);

        UserResult result = operations.getUserById(1L);

        assertThat(result).isSameAs(expected);
        verify(delegate).getUserById(1L);
    }
}
