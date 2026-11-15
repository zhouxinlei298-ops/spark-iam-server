package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.github.sparkzxl.core.context.RequestLocalContextHolder;
import java.util.Collections;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowContentHashRecalculationResult;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.PlatformFlowDefinitionRepository;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantFlowDefinitionRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.catalog.DatabaseVersionedFlowCatalog;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.PlatformFlowDefinition;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantFlowDefinition;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.security.RequestContextCurrentTenantProvider;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 一次性内容摘要重算入口的行为契约。
 *
 * <p>预演不得写库；落库必须把门禁算法算出的摘要写入，并在写入后复算确认收敛。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-19
 */
class FlowContentHashRecalculationServiceTest {

    @BeforeAll
    static void initializeMybatisPlusEntityMetadata() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, PlatformFlowDefinition.class);
        TableInfoHelper.initTableInfo(assistant, TenantFlowDefinition.class);
    }

    private final PlatformFlowDefinitionRepository platformDefinitions =
            mock(PlatformFlowDefinitionRepository.class);
    private final TenantFlowDefinitionRepository tenantDefinitions =
            mock(TenantFlowDefinitionRepository.class);
    private final DatabaseVersionedFlowCatalog catalog = mock(DatabaseVersionedFlowCatalog.class);
    private final FlowContentHashRecalculationService service =
            new FlowContentHashRecalculationService(platformDefinitions, tenantDefinitions, catalog,
                    new RequestContextCurrentTenantProvider());

    @Test
    void dryRunReportsMismatchWithoutWriting() {
        PlatformFlowDefinition definition = platformDefinition(10L, "browser-default", 1, "PUBLISHED", "stored-hash");
        when(platformDefinitions.list(any(Wrapper.class))).thenReturn(Collections.singletonList(definition));
        when(catalog.calculatePlatformContentHash(definition)).thenReturn("calculated-hash");

        FlowContentHashRecalculationResult result = service.recalculate(false, null, null);

        assertFalse(result.isApplied());
        assertEquals(1, result.getScanned());
        assertEquals(1, result.getMismatched());
        assertEquals(0, result.getUpdated());
        assertEquals(1, result.getRemainingMismatched());
        assertEquals(1, result.getEntries().size());
        assertEquals("PLATFORM_DEFAULT", result.getEntries().get(0).getSource());
        assertEquals("stored-hash", result.getEntries().get(0).getStoredHash());
        assertEquals("calculated-hash", result.getEntries().get(0).getCalculatedHash());
        assertFalse(result.getEntries().get(0).isUpdated());
        verify(platformDefinitions, never()).update(any(Wrapper.class));
    }

    @Test
    void applyWritesCalculatedHashAndConverges() {
        PlatformFlowDefinition stale = platformDefinition(10L, "browser-default", 1, "PUBLISHED", "stored-hash");
        PlatformFlowDefinition converged = platformDefinition(10L, "browser-default", 1, "PUBLISHED", "calculated-hash");
        when(platformDefinitions.list(any(Wrapper.class)))
                .thenReturn(Collections.singletonList(stale))
                .thenReturn(Collections.singletonList(converged));
        when(catalog.calculatePlatformContentHash(stale)).thenReturn("calculated-hash");
        when(catalog.calculatePlatformContentHash(converged)).thenReturn("calculated-hash");
        when(platformDefinitions.update(any(Wrapper.class))).thenReturn(true);

        FlowContentHashRecalculationResult result = service.recalculate(true, null, null);

        assertTrue(result.isApplied());
        assertEquals(1, result.getMismatched());
        assertEquals(1, result.getUpdated());
        assertEquals(0, result.getRemainingMismatched());
        assertTrue(result.getEntries().get(0).isUpdated());
        ArgumentCaptor<Wrapper> update = ArgumentCaptor.forClass(Wrapper.class);
        verify(platformDefinitions).update(update.capture());
        assertTrue(update.getValue() instanceof LambdaUpdateWrapper,
                "平台定义摘要必须通过条件更新写入");
        assertTrue(update.getValue().getSqlSet().contains("content_hash"),
                "更新语句必须写入 content_hash，实际: " + update.getValue().getSqlSet());
    }

    @Test
    void applyFailsClosedWhenConcurrentPublishChangedTheStoredHash() {
        PlatformFlowDefinition definition = platformDefinition(10L, "browser-default", 1, "PUBLISHED", "stored-hash");
        when(platformDefinitions.list(any(Wrapper.class))).thenReturn(Collections.singletonList(definition));
        when(catalog.calculatePlatformContentHash(definition)).thenReturn("calculated-hash");
        when(platformDefinitions.update(any(Wrapper.class))).thenReturn(false);

        try {
            service.recalculate(true, null, null);
            org.junit.jupiter.api.Assertions.fail("并发覆盖必须失败关闭");
        } catch (IllegalStateException expected) {
            assertTrue(expected.getMessage().contains("browser-default"), expected.getMessage());
        }
    }

    @Test
    void tenantScopeRecalculatesInsideMatchingTenantContext() {
        TenantFlowDefinition definition =
                tenantDefinition(20L, "tenant-a", "browser-default", 1, "PUBLISHED", "stored-hash");
        when(platformDefinitions.list(any(Wrapper.class))).thenReturn(Collections.emptyList());
        when(tenantDefinitions.list(any(Wrapper.class))).thenAnswer(invocation -> {
            assertEquals("tenant-a", RequestLocalContextHolder.getTenantId(),
                    "租户定义查询必须在目标租户上下文中执行");
            return Collections.singletonList(definition);
        });
        when(catalog.calculateTenantContentHash(definition)).thenReturn("calculated-hash");

        RequestLocalContextHolder.setTenantId("tenant-a");
        try {
            FlowContentHashRecalculationResult result = service.recalculate(false, " tenant-a ", null);

            assertEquals("tenant-a", result.getTenantId());
            assertEquals(1, result.getScanned());
            assertEquals(1, result.getMismatched());
            assertEquals("TENANT_CUSTOM", result.getEntries().get(0).getSource());
            assertEquals("tenant-a", result.getEntries().get(0).getTenantId());
        } finally {
            RequestLocalContextHolder.remove();
        }
    }

    @Test
    void tenantScopeRejectsCrossTenantCallBeforeAnyQuery() {
        RequestLocalContextHolder.setTenantId("tenant-b");
        try {
            IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                    () -> service.recalculate(true, "tenant-a", null));
            assertTrue(error.getMessage().contains("无权访问其他租户的 Flow"), error.getMessage());
            assertThrows(IllegalArgumentException.class, () -> service.recalculateTenant(true, "tenant-a", null));
            assertThrows(IllegalArgumentException.class, () -> service.recalculateTenant(true, "  ", null));
        } finally {
            RequestLocalContextHolder.remove();
        }

        verify(platformDefinitions, never()).list(any(Wrapper.class));
        verify(platformDefinitions, never()).update(any(Wrapper.class));
        verify(tenantDefinitions, never()).list(any(Wrapper.class));
        verify(tenantDefinitions, never()).update(any(Wrapper.class));
    }

    @Test
    void platformScopeDoesNotDependOnTenantContext() {
        PlatformFlowDefinition definition = platformDefinition(10L, "browser-default", 1, "PUBLISHED", "stored-hash");
        when(platformDefinitions.list(any(Wrapper.class))).thenReturn(Collections.singletonList(definition));
        when(catalog.calculatePlatformContentHash(definition)).thenReturn("calculated-hash");

        FlowContentHashRecalculationResult result = service.recalculatePlatform(false, null);

        assertEquals(1, result.getScanned());
        assertEquals(1, result.getMismatched());
        verify(tenantDefinitions, never()).list(any(Wrapper.class));
    }

    @Test
    void matchingHashesProduceNoEntries() {
        PlatformFlowDefinition definition =
                platformDefinition(10L, "browser-default", 1, "RETIRED", "calculated-hash");
        when(platformDefinitions.list(any(Wrapper.class))).thenReturn(Collections.singletonList(definition));
        when(catalog.calculatePlatformContentHash(definition)).thenReturn("calculated-hash");

        FlowContentHashRecalculationResult result = service.recalculate(false, null, null);

        assertEquals(1, result.getScanned());
        assertEquals(0, result.getMismatched());
        assertTrue(result.getEntries().isEmpty());
        verify(platformDefinitions, never()).update(any(Wrapper.class));
    }

    private static PlatformFlowDefinition platformDefinition(Long id, String flowKey, int version,
                                                             String status, String contentHash) {
        return new PlatformFlowDefinition().setId(id).setFlowKey(flowKey).setFlowType("browser")
                .setVersion(version).setStatus(status).setEnabled(true).setContentHash(contentHash);
    }

    private static TenantFlowDefinition tenantDefinition(Long id, String tenantId, String flowKey, int version,
                                                         String status, String contentHash) {
        return new TenantFlowDefinition().setId(id).setTenantId(tenantId).setFlowKey(flowKey)
                .setFlowType("browser").setVersion(version).setStatus(status).setEnabled(true)
                .setContentHash(contentHash);
    }
}
