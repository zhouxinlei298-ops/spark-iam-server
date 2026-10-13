package org.apollo.oauth.administration.protection.interfaces.operations;

import java.util.Collections;
import org.apollo.oauth.administration.api.protection.ProtectedFieldRevealAuditAdministrationOperations;
import org.apollo.oauth.administration.api.protection.ProtectedFieldRevealAuditQuery;
import org.apollo.oauth.administration.api.protection.ProtectedFieldRevealAuditResult;
import org.apollo.oauth.administration.api.shared.PageResult;
import org.apollo.oauth.administration.protection.application.service.ProtectedFieldRevealAuditQueryService;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 保护字段揭示审计管理OperationsDubbo实现测试。
 *
 * @author zhouxinlei
 * @since 2026-09-27
 */
class ProtectedFieldRevealAuditAdministrationOperationsDubboImplTest {

    @Test
    void delegatesReadOnlyPageToQueryService() {
        ProtectedFieldRevealAuditQueryService queryService = mock(ProtectedFieldRevealAuditQueryService.class);
        ProtectedFieldRevealAuditAdministrationOperationsDubboImpl operations =
                new ProtectedFieldRevealAuditAdministrationOperationsDubboImpl(queryService);
        PageResult<ProtectedFieldRevealAuditResult> expected = PageResult.of(Collections.emptyList(), 0L, 1L, 20L);
        when(queryService.page(any(ProtectedFieldRevealAuditQuery.class))).thenReturn(expected);

        PageResult<ProtectedFieldRevealAuditResult> actual = operations.page(
                ProtectedFieldRevealAuditQuery.builder().current(1).size(20).build());

        assertThat(actual).isSameAs(expected);
        verify(queryService).page(any(ProtectedFieldRevealAuditQuery.class));
    }
}
