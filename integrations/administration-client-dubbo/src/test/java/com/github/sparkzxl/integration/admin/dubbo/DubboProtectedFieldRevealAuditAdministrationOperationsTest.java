package com.github.sparkzxl.integration.admin.dubbo;

import java.util.Collections;
import com.github.sparkzxl.integration.admin.api.platform.protection.ProtectedFieldRevealAuditAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.platform.protection.query.ProtectedFieldRevealAuditQuery;
import com.github.sparkzxl.integration.admin.api.platform.protection.result.ProtectedFieldRevealAuditResult;
import com.github.sparkzxl.integration.admin.api.shared.paging.PageResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DubboProtectedFieldRevealAuditAdministrationOperationsTest {
    @Mock
    private ProtectedFieldRevealAuditAdministrationOperations delegate;

    private DubboProtectedFieldRevealAuditAdministrationOperations operations;

    @BeforeEach
    void setUp() {
        operations = new DubboProtectedFieldRevealAuditAdministrationOperations();
        org.springframework.test.util.ReflectionTestUtils.setField(operations, "delegate", delegate);
    }

    @Test
    void pageDelegatesToServerWithoutChangingResult() {
        PageResult<ProtectedFieldRevealAuditResult> expected = PageResult.of(
                Collections.emptyList(), 0L, 1L, 20L);
        ProtectedFieldRevealAuditQuery query = ProtectedFieldRevealAuditQuery.builder().current(1).size(20).build();
        when(delegate.page(query)).thenReturn(expected);

        PageResult<ProtectedFieldRevealAuditResult> actual = operations.page(query);

        assertThat(actual).isSameAs(expected);
        verify(delegate).page(any(ProtectedFieldRevealAuditQuery.class));
    }
}
