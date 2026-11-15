package com.github.sparkzxl.oauth.administration.platform.application.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 租户数据Deletion服务测试。
 *
 * @author zhouxinlei
 * @since 2026-08-16
 */
@ExtendWith(MockitoExtension.class)
class TenantDataDeletionServiceTest {

    @Mock
    private JdbcTemplate jdbcTemplate;
    @Mock
    private TenantCacheEvictionService tenantCacheEvictionService;
    @Mock
    private TenantOssDeletionProvisioner tenantOssDeletionProvisioner;

    @Test
    void evictsTenantCachesThenDeletesTenantDataByTenantIdInRegistryOrder() {
        TenantScopedTableRegistry registry = new TenantScopedTableRegistry();
        TenantDataDeletionService service = new TenantDataDeletionService(jdbcTemplate, registry,
                tenantCacheEvictionService, tenantOssDeletionProvisioner);
        when(jdbcTemplate.update(anyString(), eq("tenant-a"))).thenReturn(0, 1);

        assertTrue(service.deleteByTenantId("tenant-a"));

        InOrder order = inOrder(tenantCacheEvictionService, jdbcTemplate);
        order.verify(tenantCacheEvictionService).evictTenantCaches("tenant-a");
        for (String table : registry.getTenantDataTables()) {
            order.verify(jdbcTemplate).update("DELETE FROM " + table + " WHERE tenant_id = ?", "tenant-a");
        }

        order.verify(jdbcTemplate).update("DELETE FROM tenant_info WHERE tenant_id = ?", "tenant-a");
        verify(jdbcTemplate, times(registry.getTenantDataTables().size() + 1))
                .update(anyString(), eq("tenant-a"));
    }
}
