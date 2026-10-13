package org.apollo.oauth.protection.migration.manualcorrection.mapper;

import java.lang.reflect.Method;
import org.apollo.oauth.protection.migration.manualcorrection.mapper.HistoricalProtectedFieldManualCorrectionMapper;
import org.apache.ibatis.annotations.Select;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 历史保护字段人工修正Mapper测试。
 *
 * @author zhouxinlei
 * @since 2026-09-03
 */
class HistoricalProtectedFieldManualCorrectionMapperTest {

    @Test
    void pendingExportMergesIsolationRowsAndDeduplicatesCorrections() throws Exception {
        Method method = HistoricalProtectedFieldManualCorrectionMapper.class
                .getDeclaredMethod("selectPendingWithOwnerName");
        String sql = method.getAnnotation(Select.class).value()[0];

        assertThat(sql)
                .contains("FROM sys_protected_field_manual_correction c WHERE c.status = 'PENDING'")
                .contains("UNION ALL")
                .contains("FROM sys_protected_field_migration_isolation i")
                .contains("NOT EXISTS")
                .contains("c.tenant_id = i.tenant_id")
                .contains("c.owner_type = i.owner_type")
                .contains("c.field_code = i.field_code")
                .contains("c.record_id = i.record_id")
                .contains("LEFT JOIN sys_enterprise_subject es")
                .contains("WHEN x.owner_type = 'ENTERPRISE_SUBJECT' THEN es.enterprise_name")
                .contains("ORDER BY x.cleared_at ASC, x.id ASC");
    }
}
