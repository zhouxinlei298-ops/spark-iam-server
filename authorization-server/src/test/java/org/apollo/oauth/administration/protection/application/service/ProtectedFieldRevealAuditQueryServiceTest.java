package org.apollo.oauth.administration.protection.application.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.AbstractWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apollo.oauth.administration.api.protection.ProtectedFieldRevealAuditQuery;
import org.apollo.oauth.administration.api.protection.ProtectedFieldRevealAuditResult;
import org.apollo.oauth.administration.api.shared.PageResult;
import org.apollo.oauth.protection.audit.domain.repository.ProtectedFieldRevealAuditRepository;
import org.apollo.oauth.protection.audit.infrastructure.entity.ProtectedFieldRevealAudit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 保护字段揭示审计查询服务测试。
 *
 * @author zhouxinlei
 * @since 2026-09-27
 */
class ProtectedFieldRevealAuditQueryServiceTest {

    private final ProtectedFieldRevealAuditRepository repository = mock(ProtectedFieldRevealAuditRepository.class);
    private final ProtectedFieldRevealAuditQueryService service = new ProtectedFieldRevealAuditQueryService(
            repository, () -> "tenant-a");

    @BeforeEach
    void setUp() {
        // LambdaQueryWrapper 需要表元数据；独立测试没有 MyBatis 启动阶段。
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                ProtectedFieldRevealAudit.class);
    }

    @Test
    @SuppressWarnings({"rawtypes", "unchecked"})
    void pagesCurrentTenantOnlyAndReturnsTrimmedSafeMetadata() {
        ProtectedFieldRevealAudit audit = new ProtectedFieldRevealAudit()
                .setId(9L)
                .setTenantId("tenant-a")
                .setGatewayCaller("apollo-auth-server")
                .setRequesterCaller("support-client")
                .setOwnerType("USER")
                .setOwnerCount(2)
                .setFieldCodes(" PHONE , EMAIL ,")
                .setPurpose("SEND_NOTIFICATION")
                .setReasonHash("reason-hash")
                .setCorrelationId("correlation-1")
                .setResultCode("OK")
                .setStage("RESULT")
                .setCreatedAt(LocalDateTime.of(2026, 9, 27, 10, 20));
        Page<ProtectedFieldRevealAudit> entityPage = new Page<>(2, 20, 21);
        entityPage.setRecords(Collections.singletonList(audit));
        when(repository.page(any(Page.class), any(AbstractWrapper.class))).thenReturn(entityPage);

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

        ArgumentCaptor<Page> pageCaptor = ArgumentCaptor.forClass(Page.class);
        ArgumentCaptor<AbstractWrapper> wrapperCaptor = ArgumentCaptor.forClass(AbstractWrapper.class);
        verify(repository).page(pageCaptor.capture(), wrapperCaptor.capture());
        assertThat(pageCaptor.getValue().getCurrent()).isEqualTo(2L);
        assertThat(pageCaptor.getValue().getSize()).isEqualTo(20L);
        assertThat(wrapperCaptor.getValue().getSqlSegment())
                .contains("tenant_id =")
                .contains("gateway_caller =")
                .contains("requester_caller =")
                .contains("owner_type =")
                .contains("field_codes LIKE")
                .contains("purpose =")
                .contains("result_code =")
                .contains("stage =")
                .contains("correlation_id =")
                .contains("created_at >=")
                .contains("created_at <=")
                .contains("created_at DESC")
                .contains("id DESC");
        assertThat(wrapperCaptor.getValue().getParamNameValuePairs().values())
                .containsExactlyInAnyOrder("tenant-a", "apollo-auth-server", "support-client", "USER",
                        "%PHONE%", "SEND_NOTIFICATION", "OK", "RESULT", "correlation-1",
                        LocalDateTime.of(2026, 9, 1, 0, 0), LocalDateTime.of(2026, 9, 30, 23, 59));
    }

    @Test
    void rejectsQueryWhenTenantContextIsMissing() {
        ProtectedFieldRevealAuditQueryService missingTenantService = new ProtectedFieldRevealAuditQueryService(
                repository, () -> null);

        assertThatThrownBy(() -> missingTenantService.page(ProtectedFieldRevealAuditQuery.builder()
                .current(1).size(20).tenantId("tenant-b").build()))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("租户上下文不能为空");

        verify(repository, never()).page(any(Page.class), any(AbstractWrapper.class));
    }

    @Test
    void rejectsOversizedPageBeforeRepositoryAccess() {
        assertThatThrownBy(() -> service.page(ProtectedFieldRevealAuditQuery.builder()
                .current(1).size(101).build()))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("每页数量不能超过100");

        verify(repository, never()).page(any(Page.class), any(AbstractWrapper.class));
    }
}
