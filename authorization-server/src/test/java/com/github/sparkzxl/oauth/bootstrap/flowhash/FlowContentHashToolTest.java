package com.github.sparkzxl.oauth.bootstrap.flowhash;

import com.github.sparkzxl.core.context.RequestLocalContextHolder;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowContentHashRecalculationResult;
import com.github.sparkzxl.oauth.administration.platform.application.service.FlowContentHashRecalculationService;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.TenantInfoRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.TenantInfo;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 一次性摘要重算工具的行为契约。
 *
 * <p>默认必须只读；apply 才落库；租户定义必须在目标租户上下文中处理；结果不确定时退出码非 0。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-19
 */
class FlowContentHashToolTest {

    private final FlowContentHashRecalculationService recalculationService =
            mock(FlowContentHashRecalculationService.class);
    private final TenantInfoRepository tenantInfoRepository = mock(TenantInfoRepository.class);
    private final ByteArrayOutputStream buffer = new ByteArrayOutputStream();
    private final List<Integer> exitCodes = new ArrayList<>();

    private final com.github.sparkzxl.cache.redis.RedisOps redisOps = mock(com.github.sparkzxl.cache.redis.RedisOps.class);

    private FlowContentHashTool tool() {
        return new FlowContentHashTool(recalculationService, tenantInfoRepository, redisOps,
                printStream(buffer), exitCodes::add);
    }

    private static PrintStream printStream(ByteArrayOutputStream buffer) {
        try {
            return new PrintStream(buffer, true, StandardCharsets.UTF_8.name());
        } catch (java.io.UnsupportedEncodingException exception) {
            throw new IllegalStateException("UTF-8 must be supported", exception);
        }
    }

    @AfterEach
    void clearTenantContext() {
        RequestLocalContextHolder.remove();
    }

    @Test
    void reportModeIsDryRunAndNeverWrites() {
        when(tenantInfoRepository.list()).thenReturn(Collections.singletonList(tenant("tenant-a")));
        when(recalculationService.recalculatePlatform(eq(false), any())).thenReturn(result(0, 0, 0, 0));
        when(recalculationService.recalculateTenant(eq(false), any(), any())).thenReturn(result(0, 0, 0, 0));

        int exitCode = tool().run(FlowContentHashTool.MODE_REPORT, Collections.emptyList());

        assertEquals(FlowContentHashTool.EXIT_OK, exitCode);
        assertEquals(Collections.singletonList(FlowContentHashTool.EXIT_OK), exitCodes);
        verify(recalculationService).recalculatePlatform(false, null);
        verify(recalculationService).recalculateTenant(false, "tenant-a", null);
        verify(recalculationService, never()).recalculatePlatform(eq(true), any());
        assertTrue(output().contains("mode=report"));
        assertTrue(output().contains("dry run"));
    }

    @Test
    void applyModeWritesAndReportsConvergence() {
        when(tenantInfoRepository.list()).thenReturn(Collections.singletonList(tenant("tenant-a")));
        when(recalculationService.recalculatePlatform(eq(true), any())).thenReturn(result(1, 1, 1, 0));
        when(recalculationService.recalculateTenant(eq(true), any(), any())).thenReturn(result(1, 1, 1, 0));

        int exitCode = tool().run(FlowContentHashTool.MODE_APPLY, Collections.emptyList());

        assertEquals(FlowContentHashTool.EXIT_OK, exitCode);
        verify(recalculationService).recalculatePlatform(true, null);
        verify(recalculationService).recalculateTenant(true, "tenant-a", null);
        assertTrue(output().contains("total: scanned=2, mismatched=2, updated=2, remaining=0"));
        assertFalse(output().contains("dry run"));
    }

    @Test
    void applyModeFailsWhenDefinitionsRemainUnconverged() {
        when(tenantInfoRepository.list()).thenReturn(Collections.emptyList());
        when(recalculationService.recalculatePlatform(eq(true), any())).thenReturn(result(1, 1, 0, 1));

        int exitCode = tool().run(FlowContentHashTool.MODE_APPLY, Collections.emptyList());

        assertEquals(FlowContentHashTool.EXIT_INCOMPLETE, exitCode);
        assertEquals(Collections.singletonList(FlowContentHashTool.EXIT_INCOMPLETE), exitCodes);
        assertTrue(output().contains("tenant_info has no tenant row"));
    }

    @Test
    void tenantDefinitionsAreRecalculatedInsideTheirOwnContext() {
        when(tenantInfoRepository.list()).thenReturn(Collections.emptyList());
        when(recalculationService.recalculatePlatform(eq(false), any())).thenReturn(result(0, 0, 0, 0));
        when(recalculationService.recalculateTenant(eq(false), eq("tenant-a"), any()))
                .thenAnswer(invocation -> {
                    assertEquals("tenant-a", RequestLocalContextHolder.getTenantId(),
                            "租户定义必须在目标租户上下文中重算");
                    return result(0, 0, 0, 0);
                });

        int exitCode = tool().run(FlowContentHashTool.MODE_REPORT, Arrays.asList(" tenant-a ", "tenant-a"));

        assertEquals(FlowContentHashTool.EXIT_OK, exitCode);
        verify(recalculationService).recalculateTenant(false, "tenant-a", null);
        String restored = RequestLocalContextHolder.getTenantId();
        assertTrue(restored == null || restored.trim().isEmpty(),
                "工具退出前必须清理租户上下文，实际=" + restored);
    }

    @Test
    void rejectsUnknownModeWithoutTouchingRepositoryOrService() {
        int exitCode = tool().run("publish", Collections.emptyList());

        assertEquals(FlowContentHashTool.EXIT_USAGE, exitCode);
        verify(recalculationService, never()).recalculatePlatform(any(Boolean.class), any());
        verify(tenantInfoRepository, never()).list();
        assertTrue(output().contains("usage:"));
    }

    private String output() {
        return new String(buffer.toByteArray(), StandardCharsets.UTF_8);
    }

    private static TenantInfo tenant(String tenantId) {
        return new TenantInfo().setTenantId(tenantId);
    }

    private static FlowContentHashRecalculationResult result(int scanned, int mismatched, int updated,
                                                             int remaining) {
        FlowContentHashRecalculationResult result = new FlowContentHashRecalculationResult();
        result.setScanned(scanned);
        result.setMismatched(mismatched);
        result.setUpdated(updated);
        result.setRemainingMismatched(remaining);
        return result;
    }
}
