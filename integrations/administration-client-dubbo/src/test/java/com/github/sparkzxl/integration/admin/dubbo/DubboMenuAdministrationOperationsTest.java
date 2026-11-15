package com.github.sparkzxl.integration.admin.dubbo;

import java.util.Collections;
import java.util.List;
import com.github.sparkzxl.integration.admin.api.principal.access.MenuAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.principal.access.result.MenuInfoTreeResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Dubbo菜单管理Operations测试。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@ExtendWith(MockitoExtension.class)
class DubboMenuAdministrationOperationsTest {

    @Mock
    private MenuAdministrationOperations delegate;

    private DubboMenuAdministrationOperations operations;

    @BeforeEach
    void setUp() {
        operations = new DubboMenuAdministrationOperations();
        org.springframework.test.util.ReflectionTestUtils.setField(operations, "delegate", delegate);
    }

    @Test
    void routersDelegatesToServer() {
        List<MenuInfoTreeResult> expected = Collections.singletonList(
                MenuInfoTreeResult.builder().id(1L).code("dashboard").build());
        when(delegate.routers("app-1", Collections.singletonList(1L))).thenReturn(expected);

        List<MenuInfoTreeResult> result = operations.routers("app-1", Collections.singletonList(1L));

        assertThat(result).isSameAs(expected);
        verify(delegate).routers("app-1", Collections.singletonList(1L));
    }
}
