package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.Arrays;
import java.util.Collections;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowResolutionAuditDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowResolutionAuditVO;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.FlowResolutionAuditRepository;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.PlatformFlowDefinitionRepository;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantFlowDefinitionRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.FlowResolutionAudit;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.PlatformFlowDefinition;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantFlowDefinition;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 流程解析审计服务实现测试。
 *
 * @author zhouxinlei
 * @since 2026-08-08
 */
@ExtendWith(MockitoExtension.class)
class FlowResolutionAuditServiceImplTest {

    @Mock
    private FlowResolutionAuditRepository auditRepository;
    @Mock
    private PlatformFlowDefinitionRepository platformDefinitionRepository;
    @Mock
    private TenantFlowDefinitionRepository tenantDefinitionRepository;

    @Test
    void pageReturnsDisplayNamesWithoutPerRecordDefinitionQueries() {
        Page<FlowResolutionAudit> auditPage = new Page<>(1, 10);
        auditPage.setRecords(Arrays.asList(
                audit("PLATFORM_DEFAULT", null, "browser-default", 1, "RESOLVED"),
                audit("TENANT_CUSTOM", "tenant-a", "tenant-browser", 2, "DISABLED"),
                audit("BUILT_IN", null, "browser-built-in", null, "NOT_FOUND")));
        when(auditRepository.page(any(Page.class), any(QueryWrapper.class))).thenReturn(auditPage);
        when(platformDefinitionRepository.list(any())).thenReturn(Collections.singletonList(
                new PlatformFlowDefinition().setFlowKey("browser-default").setVersion(1).setDisplayName("浏览器登录")));
        when(tenantDefinitionRepository.list(any())).thenReturn(Collections.singletonList(
                new TenantFlowDefinition().setTenantId("tenant-a").setFlowKey("tenant-browser")
                        .setVersion(2).setDisplayName("租户浏览器登录")));

        FlowResolutionAuditServiceImpl service = new FlowResolutionAuditServiceImpl(
                auditRepository, platformDefinitionRepository, tenantDefinitionRepository);
        Page<FlowResolutionAuditVO> result = service.page(new Page<>(1, 10), new FlowResolutionAuditDTO());

        assertEquals("平台默认", result.getRecords().get(0).getSourceName());
        assertEquals("浏览器登录", result.getRecords().get(0).getFlowName());
        assertEquals("解析成功", result.getRecords().get(0).getResultName());
        assertEquals("租户浏览器登录", result.getRecords().get(1).getFlowName());
        assertEquals("已禁用", result.getRecords().get(1).getResultName());
        assertEquals("browser-built-in", result.getRecords().get(2).getFlowName());
        assertEquals("未找到", result.getRecords().get(2).getResultName());
        verify(platformDefinitionRepository, times(1)).list(any());
        verify(tenantDefinitionRepository, times(1)).list(any());
    }

    @Test
    void sourceValueAndNameBothResolveToDisplayName() {
        Page<FlowResolutionAudit> auditPage = new Page<>(1, 10);
        auditPage.setRecords(Arrays.asList(
                audit("platform-default", null, null, null, "RESOLVED"),
                audit(" tenant-custom ", "tenant-a", null, null, "RESOLVED")));
        when(auditRepository.page(any(Page.class), any(QueryWrapper.class))).thenReturn(auditPage);

        FlowResolutionAuditServiceImpl service = new FlowResolutionAuditServiceImpl(
                auditRepository, platformDefinitionRepository, tenantDefinitionRepository);
        Page<FlowResolutionAuditVO> result = service.page(new Page<>(1, 10), new FlowResolutionAuditDTO());

        assertEquals("平台默认", result.getRecords().get(0).getSourceName());
        assertEquals("租户自定义", result.getRecords().get(1).getSourceName());
    }

    @Test
    void unknownSourceAndResultFallBackToStoredValues() {
        Page<FlowResolutionAudit> auditPage = new Page<>(1, 10);
        auditPage.setRecords(Collections.singletonList(audit("LEGACY_SOURCE", null, null, null, "LEGACY_RESULT")));
        when(auditRepository.page(any(Page.class), any(QueryWrapper.class))).thenReturn(auditPage);

        FlowResolutionAuditServiceImpl service = new FlowResolutionAuditServiceImpl(
                auditRepository, platformDefinitionRepository, tenantDefinitionRepository);
        FlowResolutionAuditVO result = service.page(new Page<>(1, 10), new FlowResolutionAuditDTO())
                .getRecords().get(0);

        assertEquals("LEGACY_SOURCE", result.getSourceName());
        assertEquals("LEGACY_RESULT", result.getResultName());
    }

    private FlowResolutionAudit audit(String source, String tenantId, String flowKey, Integer version, String result) {
        return new FlowResolutionAudit().setSource(source).setTenantId(tenantId).setFlowKey(flowKey)
                .setVersion(version).setResult(result).setFlowType("browser");
    }
}
