package com.github.sparkzxl.oauth.protection.application.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.AbstractWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.time.LocalDateTime;
import java.util.Collections;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import com.github.sparkzxl.oauth.protection.application.model.ProtectedFieldRevealAuditPage;
import com.github.sparkzxl.oauth.protection.application.model.ProtectedFieldRevealAuditPageQuery;
import com.github.sparkzxl.oauth.protection.domain.repository.ProtectedFieldRevealAuditRepository;
import com.github.sparkzxl.oauth.protection.infrastructure.entity.ProtectedFieldRevealAudit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 受保护字段揭示审计适配器测试。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-14
 */
class ProtectedFieldRevealAuditServiceTest {

    private final ProtectedFieldRevealAuditRepository repository =
            mock(ProtectedFieldRevealAuditRepository.class);
    private final ProtectedFieldRevealAuditService adapter =
            new ProtectedFieldRevealAuditService(repository);

    @BeforeEach
    void setUp() {
        // LambdaQueryWrapper 需要表元数据；独立测试没有 MyBatis 启动阶段。
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                ProtectedFieldRevealAudit.class);
    }

    @Test
    @SuppressWarnings({"rawtypes", "unchecked"})
    void pagesRequestedTenantAndBuildsStableFiltersAndOrdering() {
        ProtectedFieldRevealAudit audit = new ProtectedFieldRevealAudit()
                .setId(9L)
                .setTenantId("tenant-a")
                .setGatewayCaller("apollo-auth-server")
                .setRequesterCaller("support-client")
                .setOwnerType("USER")
                .setOwnerCount(2)
                .setFieldCodes("PHONE,EMAIL")
                .setPurpose("SEND_NOTIFICATION")
                .setReasonHash("reason-hash")
                .setCorrelationId("correlation-1")
                .setResultCode("OK")
                .setStage("RESULT")
                .setCreatedAt(LocalDateTime.of(2026, 9, 27, 10, 20));
        Page<ProtectedFieldRevealAudit> entityPage = new Page<>(2, 20, 21);
        entityPage.setRecords(Collections.singletonList(audit));
        when(repository.page(any(Page.class), any(AbstractWrapper.class))).thenReturn(entityPage);

        ProtectedFieldRevealAuditPage result = adapter.page(new ProtectedFieldRevealAuditPageQuery(
                "tenant-a", 2L, 20L, "apollo-auth-server", "support-client", "USER", "PHONE",
                "SEND_NOTIFICATION", "OK", "RESULT", "correlation-1",
                LocalDateTime.of(2026, 9, 1, 0, 0), LocalDateTime.of(2026, 9, 30, 23, 59)));

        assertThat(result.getTotal()).isEqualTo(21L);
        assertThat(result.getRecords()).hasSize(1);
        assertThat(result.getRecords().get(0).getFieldCodes()).isEqualTo("PHONE,EMAIL");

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
}
