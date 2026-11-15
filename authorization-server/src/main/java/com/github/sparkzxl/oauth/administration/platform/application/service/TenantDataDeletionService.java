package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.github.sparkzxl.core.util.ArgumentAssert;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Deletes all tenant-owned rows with explicit SQL in the caller's transaction.
 *
 * <p>租户注销必须整体成败一致：全部删除都在调用方事务内执行，任何一张表失败都会抛出带表名和
 * 租户的诊断信息并回滚，不保留"删了一半"的租户。表名一律来自
 * {@link TenantScopedTableRegistry} 白名单，不接收外部输入。</p>
 *
 * @author zhouxinlei
 * @since 2026-08-16
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TenantDataDeletionService {

    private static final String DELETE_BY_TENANT_SQL = "DELETE FROM %s WHERE tenant_id = ?";

    private final JdbcTemplate jdbcTemplate;
    private final TenantScopedTableRegistry tenantScopedTableRegistry;
    private final TenantCacheEvictionService tenantCacheEvictionService;
    private final TenantOssDeletionProvisioner tenantOssDeletionProvisioner;

    /**
     * 删除（按租户ID）。
     *
     * @param tenantId 租户ID
     * @return 是否成功
     */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public boolean deleteByTenantId(String tenantId) {
        ArgumentAssert.notEmpty(tenantId, "租户ID不能为空");

        // 先清缓存再删数据：不带租户段的缓存需要本租户当前持有的业务标识
        tenantCacheEvictionService.evictTenantCaches(tenantId);
        tenantOssDeletionProvisioner.delete(tenantId);
        int deletedRows = 0;
        for (String table : tenantScopedTableRegistry.getTenantDataTables()) {
            deletedRows += deleteTenantRows(table, tenantId);
        }
        int deletedTenantRows = deleteTenantRows(tenantScopedTableRegistry.getTenantInfoTable(), tenantId);
        log.info("tenant data deleted: tenantId={}, tables={}, rows={}", tenantId,
                tenantScopedTableRegistry.getTenantDataTables().size() + 1, deletedRows + deletedTenantRows);
        return deletedTenantRows > 0;
    }

    private int deleteTenantRows(String table, String tenantId) {
        try {
            return jdbcTemplate.update(String.format(DELETE_BY_TENANT_SQL, table), tenantId);
        } catch (RuntimeException exception) {
            throw new IllegalStateException("failed to delete tenant data: tenantId=" + tenantId
                    + ", table=" + table, exception);
        }
    }
}
