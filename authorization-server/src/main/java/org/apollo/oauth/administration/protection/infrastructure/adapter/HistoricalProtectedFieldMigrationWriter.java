package org.apollo.oauth.administration.protection.infrastructure.adapter;

import java.time.LocalDateTime;
import java.util.Collections;
import org.apollo.oauth.protection.migration.manualcorrection.repository.HistoricalProtectedFieldManualCorrectionRepository;
import org.apollo.oauth.protection.projection.repository.ProtectedFieldValueRepository;
import org.apollo.oauth.protection.migration.manualcorrection.entity.HistoricalProtectedFieldManualCorrection;
import org.apollo.oauth.protection.projection.entity.ProtectedFieldValue;
import org.apollo.protection.sdk.descriptor.ProtectionDescriptor;
import org.apollo.protection.sdk.operation.PreparedProtection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * <p>
 * 历史受保护字段迁移写入器
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-12 10:35:00
 */
@Service
public class HistoricalProtectedFieldMigrationWriter {

    private final JdbcTemplate jdbcTemplate;
    private final ProtectedFieldValueRepository protectedFieldValueRepository;
    private final HistoricalProtectedFieldManualCorrectionRepository manualCorrectionRepository;

    /**
     * 创建历史受保护字段迁移写入器
     *
     * @param jdbcTemplate                  JDBC 模板
     * @param protectedFieldValueRepository 受保护字段值仓储
     * @param manualCorrectionRepository    人工修正清单仓储
     */
    public HistoricalProtectedFieldMigrationWriter(JdbcTemplate jdbcTemplate,
                                                   ProtectedFieldValueRepository protectedFieldValueRepository,
                                                   HistoricalProtectedFieldManualCorrectionRepository manualCorrectionRepository) {
        this.jdbcTemplate = jdbcTemplate;
        this.protectedFieldValueRepository = protectedFieldValueRepository;
        this.manualCorrectionRepository = manualCorrectionRepository;
    }

    /**
     * 原子写入业务字段和受保护字段投影。
     *
     * <p>固有字段按记录 ID 和旧值 CAS；动态属性额外限定 EAV 物理字段编码，避免同组织多属性行错位。
     * 业务值更新成功后必须在同一 REQUIRES_NEW 事务内写入或更新投影，任一失败整体回滚。</p>
     *
     * @param location   字段业务表位置
     * @param descriptor 保护字段描述符
     * @param record     历史业务记录
     * @param prepared   已准备的保护数据
     * @return 是否写入成功
     * @throws IllegalStateException 受保护字段索引写入失败时抛出
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public boolean write(FieldLocation location, ProtectionDescriptor descriptor, LegacyRecord record,
                         PreparedProtection prepared) {
        String sql = "UPDATE " + location.getTable() + " SET " + location.getValueColumn() + " = ? WHERE id = ? AND "
                + location.getValueColumn() + " = ?"
                + (location.hasAttributeFieldCode() ? " AND field_code = ?" : "");
        Object[] args = location.hasAttributeFieldCode()
                ? new Object[]{prepared.getCiphertext(), record.getRecordId(), record.getLegacyValue(),
                location.getAttributeFieldCode()}
                : new Object[]{prepared.getCiphertext(), record.getRecordId(), record.getLegacyValue()};
        int updated = jdbcTemplate.update(sql, args);
        if (updated != 1) {
            return false;
        }
        ProtectedFieldValue projection = projection(descriptor, record, prepared);
        if (!protectedFieldValueRepository.replace(projection)) {
            throw new IllegalStateException("historical protected value projection was rejected");
        }
        return true;
    }

    /**
     * 清理未通过格式校验的历史明文并记录人工修正清单。
     *
     * <p>业务值使用旧值 CAS 更新为 {@code null}，并在同一事务内删除对应投影；并发修改时不覆盖新值，
     * 由调用方按并发跳过处理。动态属性额外限定 EAV 物理字段编码。</p>
     *
     * @param location   字段物理位置
     * @param descriptor 保护字段描述符
     * @param record     历史业务记录
     * @return 是否成功清理业务值
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public boolean clearInvalidValueAndRecordManualCorrection(FieldLocation location,
                                                              ProtectionDescriptor descriptor,
                                                              LegacyRecord record) {
        if (location == null || descriptor == null || record == null || record.getLegacyValue() == null) {
            throw new IllegalArgumentException("invalid historical value is required");
        }
        String sql = "UPDATE " + location.getTable() + " SET " + location.getValueColumn()
                + " = NULL WHERE id = ? AND " + location.getValueColumn() + " = ?"
                + (location.hasAttributeFieldCode() ? " AND field_code = ?" : "");
        Object[] args = location.hasAttributeFieldCode()
                ? new Object[]{record.getRecordId(), record.getLegacyValue(), location.getAttributeFieldCode()}
                : new Object[]{record.getRecordId(), record.getLegacyValue()};
        int updated = jdbcTemplate.update(sql, args);
        if (updated != 1) {
            return false;
        }
        protectedFieldValueRepository.delete(record.getTenantId(), descriptor.getOwnerType(), record.getOwnerId(),
                Collections.singleton(descriptor.getFieldCode()));
        manualCorrectionRepository.record(new HistoricalProtectedFieldManualCorrection()
                .setTenantId(record.getTenantId()).setOwnerType(descriptor.getOwnerType())
                .setFieldCode(descriptor.getFieldCode()).setRecordId(record.getRecordId()).setOwnerId(record.getOwnerId())
                .setReasonCode("VALUE_FORMAT_INVALID").setStatus("PENDING").setClearedAt(LocalDateTime.now()));
        return true;
    }

    /**
     * 将空字符串业务值归一为 NULL，并移除不再对应的保护投影。
     *
     * <p>空值不是历史保护迁移目标；更新使用旧值 CAS，避免覆盖并发写入的新值。</p>
     *
     * @param location   字段业务表位置
     * @param descriptor 保护字段描述符
     * @param record     历史业务记录
     * @return 是否完成空值归一
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public boolean clearBlankValue(FieldLocation location, ProtectionDescriptor descriptor, LegacyRecord record) {
        if (location == null || descriptor == null || record == null || record.getLegacyValue() == null
                || !record.getLegacyValue().trim().isEmpty()) {
            throw new IllegalArgumentException("blank historical value is required");
        }
        String sql = "UPDATE " + location.getTable() + " SET " + location.getValueColumn()
                + " = NULL WHERE id = ? AND " + location.getValueColumn() + " = ?"
                + (location.hasAttributeFieldCode() ? " AND field_code = ?" : "");
        Object[] args = location.hasAttributeFieldCode()
                ? new Object[]{record.getRecordId(), record.getLegacyValue(), location.getAttributeFieldCode()}
                : new Object[]{record.getRecordId(), record.getLegacyValue()};
        int updated = jdbcTemplate.update(sql, args);
        if (updated != 1) {
            return false;
        }
        protectedFieldValueRepository.delete(record.getTenantId(), descriptor.getOwnerType(), record.getOwnerId(),
                Collections.singleton(descriptor.getFieldCode()));
        return true;
    }

    private ProtectedFieldValue projection(ProtectionDescriptor descriptor, LegacyRecord record,
                                           PreparedProtection prepared) {
        return new ProtectedFieldValue().setTenantId(record.getTenantId())
                .setOwnerType(descriptor.getOwnerType()).setOwnerId(record.getOwnerId()).setFieldCode(descriptor.getFieldCode())
                .setProviderId(prepared.getProviderId()).setProviderVersion(prepared.getProviderVersion())
                .setKeyVersion(prepared.getKeyVersion()).setIndexKeyVersion(prepared.getIndexKeyVersion())
                .setProfileVersion(prepared.getProfileVersion())
                .setEqIdx(prepared.getExactIndex()).setMaskedValue(prepared.getMaskedValue());
    }
}
