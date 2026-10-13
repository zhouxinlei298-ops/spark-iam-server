package org.apollo.oauth.protection.migration.manualcorrection.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.github.sparkzxl.mybatis.base.mapper.SuperMapper;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.apollo.oauth.protection.migration.manualcorrection.entity.HistoricalProtectedFieldManualCorrection;

/**
 * 历史受保护字段迁移人工修正清单 Mapper。
 *
 * @author zhouxinlei
 * @since 2026-08-20
 */
@Mapper
@InterceptorIgnore(tenantLine = "true")
public interface HistoricalProtectedFieldManualCorrectionMapper
        extends SuperMapper<HistoricalProtectedFieldManualCorrection> {

    /**
     * 查询待修正清单并按主体类型实时补充名称，避免将可能变化的名称冗余写入清单表。
     *
     * @return 带主体名称的待修正清单
     */
    @Select("SELECT x.*, CASE WHEN x.owner_type = 'USER' THEN u.username "
            + "WHEN x.owner_type = 'ORGANIZATION' THEN o.label "
            + "WHEN x.owner_type = 'ENTERPRISE' THEN e.enterprise_name "
            + "WHEN x.owner_type = 'ENTERPRISE_AUTH' THEN ea.enterprise_name "
            + "WHEN x.owner_type = 'ENTERPRISE_SUBJECT' THEN es.enterprise_name ELSE NULL END AS owner_name "
            + "FROM (SELECT c.id, c.tenant_id, c.owner_type, c.field_code, c.record_id, c.owner_id, "
            + "c.reason_code, c.status, c.cleared_at, c.created_at, c.updated_at "
            + "FROM sys_protected_field_manual_correction c WHERE c.status = 'PENDING' "
            + "UNION ALL "
            + "SELECT i.id, i.tenant_id, i.owner_type, i.field_code, i.record_id, i.owner_id, "
            + "i.result_code, 'PENDING', NULL, i.created_at, i.updated_at "
            + "FROM sys_protected_field_migration_isolation i "
            + "WHERE NOT EXISTS (SELECT 1 FROM sys_protected_field_manual_correction c "
            + "WHERE c.tenant_id = i.tenant_id AND c.owner_type = i.owner_type AND c.field_code = i.field_code "
            + "AND c.record_id = i.record_id)) x "
            + "LEFT JOIN sys_users u ON u.id = x.owner_id AND u.tenant_id = x.tenant_id "
            + "LEFT JOIN sys_organization o ON o.id = x.owner_id AND o.tenant_id = x.tenant_id "
            + "LEFT JOIN sys_enterprise e ON e.id = x.owner_id AND e.tenant_id = x.tenant_id "
            + "LEFT JOIN sys_enterprise_auth ea ON ea.id = x.owner_id AND ea.tenant_id = x.tenant_id "
            + "LEFT JOIN sys_enterprise_subject es ON es.id = x.owner_id AND es.tenant_id = x.tenant_id "
            + "ORDER BY x.cleared_at ASC, x.id ASC")
    List<HistoricalProtectedFieldManualCorrection> selectPendingWithOwnerName();
}
