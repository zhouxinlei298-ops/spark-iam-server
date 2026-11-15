package com.github.sparkzxl.oauth.administration.platform.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.Collections;
import com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedFieldRevealAuditQuery;
import com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedFieldRevealAuditResult;
import com.github.sparkzxl.oauth.administration.platform.application.model.PageResult;
import com.github.sparkzxl.oauth.protection.application.port.ProtectedFieldRevealAuditOperations;
import com.github.sparkzxl.oauth.protection.application.model.ProtectedFieldRevealAuditPage;
import com.github.sparkzxl.oauth.protection.application.model.ProtectedFieldRevealAuditPageQuery;
import com.github.sparkzxl.oauth.protection.application.model.ProtectedFieldRevealAuditRecordView;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/**
 * 保护字段揭示审计查询服务测试。
 *
 * @author zhouxinlei
 * @since 2026-09-27
 */
class ProtectedFieldRevealAuditQueryServiceTest {

    private final ProtectedFieldRevealAuditOperations auditOperations =
            mock(ProtectedFieldRevealAuditOperations.class);
    private final ProtectedFieldRevealAuditQueryService service = new ProtectedFieldRevealAuditQueryService(
            auditOperations, () -> "tenant-a");

    @Test
    void pagesCurrentTenantOnlyAndReturnsTrimmedSafeMetadata() {
        ProtectedFieldRevealAuditRecordView audit = new ProtectedFieldRevealAuditRecordView(9L, "tenant-a",
                "apollo-auth-server", "support-client", "USER", 2, " PHONE , EMAIL ,",
                "SEND_NOTIFICATION", "reason-hash", "correlation-1", "OK", "RESULT",
                LocalDateTime.of(2026, 9, 27, 10, 20));
        when(auditOperations.page(any(ProtectedFieldRevealAuditPageQuery.class)))
                .thenReturn(new ProtectedFieldRevealAuditPage(Collections.singletonList(audit), 21L, 2L, 20L));

        ProtectedFieldRevealAuditQuery query = ProtectedFieldRevealAuditQuery.builder()
                .current(2)
                .size(20)
                .tenantId("tenant-b")
                .gatewayCaller("apollo-auth-server")
                .requesterCaller("support-client")
                .ownerType("USER")
                .fieldCode("PHONE")
                .purpose("SEND_NOTIFICATION")
                .resultCode("OK")
                .stage("RESULT")
                .correlationId("correlation-1")
                .startTime(LocalDateTime.of(2026, 9, 1, 0, 0))
                .endTime(LocalDateTime.of(2026, 9, 30, 23, 59))
                .build();
        PageResult<ProtectedFieldRevealAuditResult> result = service.page(query);

        assertThat(result.getTotal()).isEqualTo(21L);
        assertThat(result.getCurrent()).isEqualTo(2L);
        assertThat(result.getSize()).isEqualTo(20L);
        assertThat(result.getRecords()).hasSize(1);
        ProtectedFieldRevealAuditResult record = result.getRecords().get(0);
        assertThat(record.getTenantId()).isEqualTo("tenant-a");
        assertThat(record.getFieldCodes()).containsExactly("PHONE", "EMAIL");
        assertThat(record.getReasonHash()).isEqualTo("reason-hash");
        assertThat(record.getOwnerCount()).isEqualTo(2);
        assertThat(record.getStage()).isEqualTo("RESULT");

        ArgumentCaptor<ProtectedFieldRevealAuditPageQuery> queryCaptor =
                ArgumentCaptor.forClass(ProtectedFieldRevealAuditPageQuery.class);
        verify(auditOperations).page(queryCaptor.capture());
        assertThat(queryCaptor.getValue().getTenantId()).isEqualTo("tenant-a");
        assertThat(queryCaptor.getValue().getCurrent()).isEqualTo(2L);
        assertThat(queryCaptor.getValue().getSize()).isEqualTo(20L);
    }

    @Test
    void rejectsQueryWhenTenantContextIsMissing() {
        ProtectedFieldRevealAuditQueryService missingTenantService = new ProtectedFieldRevealAuditQueryService(
                auditOperations, () -> null);

        assertThatThrownBy(() -> missingTenantService.page(ProtectedFieldRevealAuditQuery.builder()
                .current(1).size(20).tenantId("tenant-b").build()))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("租户上下文不能为空");

        verify(auditOperations, never()).page(any(ProtectedFieldRevealAuditPageQuery.class));
    }

    @Test
    void rejectsOversizedPageBeforePortAccess() {
        assertThatThrownBy(() -> service.page(ProtectedFieldRevealAuditQuery.builder()
                .current(1).size(101).build()))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("每页数量不能超过100");

        verify(auditOperations, never()).page(any(ProtectedFieldRevealAuditPageQuery.class));
    }
}
