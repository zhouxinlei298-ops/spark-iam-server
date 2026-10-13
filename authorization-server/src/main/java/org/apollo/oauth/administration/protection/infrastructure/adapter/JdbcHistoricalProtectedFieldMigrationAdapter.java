package org.apollo.oauth.administration.protection.infrastructure.adapter;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.*;
import org.apache.commons.lang3.StringUtils;
import org.apollo.oauth.administration.protection.application.model.HistoricalProtectedFieldMigrationBatchResult;
import org.apollo.oauth.administration.protection.application.port.HistoricalProtectedFieldMigrationAdapter;
import org.apollo.oauth.administration.protection.application.port.LegacyProtectedValueDecryptor;
import org.apollo.oauth.administration.protection.domain.model.DynamicProtectedAttributeCatalog;
import org.apollo.oauth.administration.protection.domain.model.DynamicProtectedAttributeMapping;
import org.apollo.oauth.administration.protection.domain.model.HistoricalProtectedFieldMigrationResultCode;
import org.apollo.oauth.administration.protection.domain.model.ProtectedFieldCode;
import org.apollo.oauth.administration.protection.domain.model.ProtectionOwnerType;
import org.apollo.oauth.protection.migration.checkpoint.repository.HistoricalProtectedFieldMigrationTaskCheckpointRepository;
import org.apollo.oauth.protection.migration.isolation.repository.HistoricalProtectedFieldMigrationIsolationRepository;
import org.apollo.oauth.protection.projection.repository.ProtectedFieldValueRepository;
import org.apollo.oauth.protection.migration.checkpoint.entity.HistoricalProtectedFieldMigrationTaskCheckpoint;
import org.apollo.oauth.protection.migration.isolation.entity.HistoricalProtectedFieldMigrationIsolation;
import org.apollo.oauth.protection.projection.entity.ProtectedFieldValue;
import org.apollo.protection.sdk.descriptor.ProtectionDescriptor;
import org.apollo.protection.sdk.exception.DataProtectionClientException;
import org.apollo.protection.sdk.operation.PreparedProtection;
import org.apollo.protection.sdk.operation.ProtectionWritePreparer;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * JDBC 历史受保护字段迁移适配器。
 *
 * <p>固有字段使用固定表列位置；组织动态字段通过业务目录把保护字段编码映射为
 * {@code sys_organization_attribute.field_code}，读取条件始终参数化。历史值无法确认来源时只写入
 * 非敏感隔离元数据；同一组织存在多行待迁移时 fail closed，防止投影指向错误属性行。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-12 10:35:00
 */
@Component
public class JdbcHistoricalProtectedFieldMigrationAdapter implements HistoricalProtectedFieldMigrationAdapter {

    private static final String ADP_PREFIX = "adp:v1:";
    private static final String LEGACY_MIGRATION_TASK_ID = "historical-protected-field-migration";
    private static final String ENVELOPE_SOURCE = "ENVELOPE";
    private static final String KEY_UNWRAP_ERROR = "protection_key_500";
    private static final String PROVIDER_INVOKE_ERROR = "protection_provider_500";

    private static final Map<String, FieldLocation> LOCATIONS = locations();

    private final JdbcTemplate jdbcTemplate;
    private final ProtectionWritePreparer protectionWritePreparer;
    private final HistoricalProtectedFieldMigrationTaskCheckpointRepository checkpointRepository;
    private final HistoricalProtectedFieldMigrationWriter writer;
    private final HistoricalProtectedFieldMigrationIsolationRepository isolationRepository;
    private final ProtectedFieldValueRepository protectedFieldValueRepository;
    private final DynamicProtectedAttributeCatalog dynamicProtectedAttributeCatalog;

    /**
     * 创建 JDBC 历史受保护字段迁移适配器。
     *
     * @param jdbcTemplate                     JDBC 模板
     * @param protectionWritePreparer          保护数据预处理器
     * @param checkpointRepository             迁移检查点仓储
     * @param writer                           迁移写入器
     * @param isolationRepository              迁移隔离清单仓储
     * @param protectedFieldValueRepository    投影仓储，用于识别既有组织动态投影
     * @param dynamicProtectedAttributeCatalog 动态保护目录，只提供业务侧物理字段定位
     */
    public JdbcHistoricalProtectedFieldMigrationAdapter(JdbcTemplate jdbcTemplate,
                                                        ProtectionWritePreparer protectionWritePreparer,
                                                        HistoricalProtectedFieldMigrationTaskCheckpointRepository checkpointRepository,
                                                        HistoricalProtectedFieldMigrationWriter writer,
                                                        HistoricalProtectedFieldMigrationIsolationRepository isolationRepository,
                                                        ProtectedFieldValueRepository protectedFieldValueRepository,
                                                        DynamicProtectedAttributeCatalog dynamicProtectedAttributeCatalog) {
        this.jdbcTemplate = jdbcTemplate;
        this.protectionWritePreparer = protectionWritePreparer;
        this.checkpointRepository = checkpointRepository;
        this.writer = writer;
        this.isolationRepository = isolationRepository;
        this.protectedFieldValueRepository = protectedFieldValueRepository;
        this.dynamicProtectedAttributeCatalog = dynamicProtectedAttributeCatalog;
    }

    /**
     * 判断是否支持保护描述符
     *
     * @param descriptor 保护字段描述符
     * @return 是否支持迁移
     */
    @Override
    public boolean supports(ProtectionDescriptor descriptor) {
        return requireLocation(descriptor) != null;
    }

    /**
     * 迁移一个受限批次。
     *
     * <p>批次内由写入器保证业务值 CAS 更新与投影同事务；无法安全分类或修复的值隔离且不记录敏感内容。</p>
     *
     * @param descriptor 保护字段描述符
     * @param decryptor  历史值解密器
     * @param batchSize  单批处理数量
     * @return 迁移批次结果
     * @throws IllegalArgumentException 批处理数量不合法时抛出
     * @throws IllegalStateException    字段位置或历史值无法解析时抛出
     */
    @Override
    public HistoricalProtectedFieldMigrationBatchResult migrateOneBatch(ProtectionDescriptor descriptor,
                                                                        LegacyProtectedValueDecryptor decryptor,
                                                                        int batchSize) {
        if (batchSize < 1 || batchSize > 500) {
            throw new IllegalArgumentException("invalid historical migration batch size");
        }
        FieldLocation location = requireLocation(descriptor);
        HistoricalProtectedFieldMigrationTaskCheckpoint checkpoint = checkpointRepository.get(LEGACY_MIGRATION_TASK_ID, descriptor.getOwnerType(), descriptor.getFieldCode());
        if (checkpoint != null && Boolean.TRUE.equals(checkpoint.getCompleted())) {
            return new HistoricalProtectedFieldMigrationBatchResult(0, 0, 0, true);
        }
        long afterId = checkpoint == null || checkpoint.getLastRecordId() == null ? 0L : checkpoint.getLastRecordId();
        List<LegacyRecord> records = read(location, afterId, batchSize,
                ENVELOPE_SOURCE.equals(decryptor.source()));
        if (location.hasAttributeFieldCode()) {
            return migrateDynamicOneBatch(descriptor, decryptor, location, records, batchSize, afterId);
        }
        int migrated = 0;
        int skipped = 0;
        int alreadyProtected = 0;
        int blankNormalized = 0;
        int noMigrationRequired = 0;
        int isolated = 0;
        List<PreparableRecord> preparableRecords = new ArrayList<>();
        for (LegacyRecord record : records) {
            if (StringUtils.isBlank(record.getLegacyValue())) {
                if (writer.clearBlankValue(location, descriptor, record)) {
                    blankNormalized++;
                } else {
                    skipped++;
                }
                continue;
            }
            String plaintext;
            try {
                plaintext = decryptor.decrypt(record.getLegacyValue());
            } catch (RuntimeException ex) {
                // 固定字段与动态字段保持一致：单条历史密文无法解密时隔离该记录，不能阻塞同批其他记录。
                isolate(descriptor, decryptor, record, "UNKNOWN_LEGACY_FORMAT");
                isolated++;
                continue;
            }
            if (StringUtils.isBlank(plaintext)) {
                isolate(descriptor, decryptor, record, "BLANK_PLAINTEXT");
                isolated++;
                continue;
            }
            preparableRecords.add(new PreparableRecord(record, plaintext));
        }
        requireUniqueOwners(preparableRecords);
        for (PreparableRecord preparable : preparableRecords) {
            PreparedProtection prepared;
            try {
                prepared = protectionWritePreparer.prepare(String.valueOf(preparable.record.getOwnerId()), descriptor,
                        preparable.plaintext);
            } catch (RuntimeException ex) {
                if (!isValueFormatInvalid(ex)) {
                    throw ex;
                }
                if (writer.clearInvalidValueAndRecordManualCorrection(location, descriptor, preparable.record)) {
                    isolate(descriptor, decryptor.source(), preparable.record, "VALUE_FORMAT_INVALID_CLEARED");
                    isolated++;
                } else {
                    skipped++;
                }
                continue;
            }
            if (writer.write(location, descriptor, preparable.record, prepared)) {
                migrated++;
            } else {
                skipped++;
            }
        }
        long lastRecordId = records.isEmpty() ? afterId : records.get(records.size() - 1).getRecordId();
        boolean exhausted = records.size() < batchSize;
        checkpointRepository.advance(LEGACY_MIGRATION_TASK_ID, descriptor.getOwnerType(),
                descriptor.getFieldCode(), lastRecordId, null, exhausted);
        return new HistoricalProtectedFieldMigrationBatchResult(records.size(), migrated, skipped, alreadyProtected,
                blankNormalized, noMigrationRequired, isolated, exhausted);
    }

    List<LegacyRecord> read(FieldLocation location, long afterId, int batchSize, boolean includeCurrentAdp) {
        if (location.hasAttributeFieldCode()) {
            String sql = "SELECT id, " + location.getOwnerIdColumn() + ", tenant_id, " + location.getValueColumn()
                    + " FROM " + location.getTable()
                    + " WHERE id > ? AND field_code = ? ORDER BY id ASC LIMIT ?";
            return jdbcTemplate.query(sql, (resultSet, rowNum) -> row(resultSet), afterId,
                    location.getAttributeFieldCode(), batchSize);
        }
        String currentAdpCondition = includeCurrentAdp ? "" : " AND " + location.getValueColumn()
                                                              + " NOT LIKE 'adp:v1:%'";
        String sql = "SELECT id, " + location.getOwnerIdColumn() + ", tenant_id, " + location.getValueColumn()
                + " FROM " + location.getTable() + " WHERE id > ? AND " + location.getValueColumn()
                + " IS NOT NULL" + currentAdpCondition + " ORDER BY id ASC LIMIT ?";
        return jdbcTemplate.query(sql, (resultSet, rowNum) -> row(resultSet), afterId, batchSize);
    }

    private LegacyRecord row(ResultSet resultSet) throws SQLException {
        return new LegacyRecord(resultSet.getLong(1), resultSet.getLong(2), resultSet.getString(3), resultSet.getString(4));
    }

    private FieldLocation requireLocation(ProtectionDescriptor descriptor) {
        if (descriptor == null) {
            return null;
        }
        FieldLocation location = LOCATIONS.get(key(descriptor.getOwnerType(), descriptor.getFieldCode()));
        if (location == null) {
            DynamicProtectedAttributeMapping mapping = dynamicProtectedAttributeCatalog == null ? null
                    : dynamicProtectedAttributeCatalog.findByProtectionCode(descriptor.getOwnerType(),
                    descriptor.getFieldCode());
            if (mapping == null) {
                return null;
            }
            location = new FieldLocation("sys_organization_attribute", "organization_id", "field_value",
                    mapping.getPhysicalFieldCode());
        }
        return location;
    }

    private HistoricalProtectedFieldMigrationBatchResult migrateDynamicOneBatch(ProtectionDescriptor descriptor,
                                                                                LegacyProtectedValueDecryptor decryptor, FieldLocation location, List<LegacyRecord> records,
                                                                                int batchSize, long afterId) {
        int migrated = 0;
        int skipped = 0;
        int alreadyProtected = 0;
        int blankNormalized = 0;
        int noMigrationRequired = 0;
        int isolated = 0;
        List<PreparableRecord> preparableRecords = new ArrayList<>();
        for (LegacyRecord record : records) {
            if (StringUtils.isBlank(record.getLegacyValue())) {
                if (record.getLegacyValue() == null) {
                    noMigrationRequired++;
                } else if (writer.clearBlankValue(location, descriptor, record)) {
                    blankNormalized++;
                } else {
                    skipped++;
                }
                continue;
            }
            if (StringUtils.startsWith(record.getLegacyValue(), ADP_PREFIX)) {
                // WS7 一次性重算：ENVELOPE 来源可解密现行 ADP 数据并重建索引；
                // 非 ENVELOPE 来源仍不得重复保护现行信封。
                if (!ENVELOPE_SOURCE.equals(decryptor.source())) {
                    ProtectedFieldValue projection = protectedFieldValueRepository.get(record.getTenantId(),
                            descriptor.getOwnerType(), record.getOwnerId(), descriptor.getFieldCode());
                    if (projection != null && StringUtils.isNotBlank(projection.getMaskedValue())
                            && StringUtils.isNotBlank(projection.getEqIdx())) {
                        alreadyProtected++;
                        continue;
                    }
                    isolate(descriptor, "CURRENT_ADP", record,
                            HistoricalProtectedFieldMigrationResultCode.CURRENT_ADP_PROJECTION_MISSING.name());
                    isolated++;
                    continue;
                }
                try {
                    preparableRecords.add(new PreparableRecord(record, decryptor.decrypt(record.getLegacyValue())));
                } catch (RuntimeException ex) {
                    isolate(descriptor, decryptor.source(), record, currentAdpResultCode(ex));
                    isolated++;
                }
                continue;
            }
            OrganizationAttributeLegacyValueResolver.Kind kind = OrganizationAttributeLegacyValueResolver
                    .classify(descriptor.getFieldCode(), record.getLegacyValue(), decryptor.source());
            if (kind == OrganizationAttributeLegacyValueResolver.Kind.PLAINTEXT) {
                preparableRecords.add(new PreparableRecord(record, record.getLegacyValue()));
            } else if (kind == OrganizationAttributeLegacyValueResolver.Kind.UCSDB) {
                try {
                    preparableRecords.add(new PreparableRecord(record, decryptor.decrypt(record.getLegacyValue())));
                } catch (RuntimeException ex) {
                    isolate(descriptor, decryptor.source(), record, legacyFormatResultCode(ex));
                    isolated++;
                }
            } else {
                if (StringUtils.contains(record.getLegacyValue(), '*')) {
                    isolate(descriptor, decryptor.source(), record,
                            HistoricalProtectedFieldMigrationResultCode.UNKNOWN_HISTORICAL_FORMAT.name());
                    isolated++;
                } else if (writer.clearInvalidValueAndRecordManualCorrection(location, descriptor, record)) {
                    isolate(descriptor, decryptor.source(), record,
                            HistoricalProtectedFieldMigrationResultCode.INVALID_FORMAT_CLEARED.name());
                    isolated++;
                } else {
                    skipped++;
                }
            }
        }
        requireUniqueOwners(preparableRecords);
        for (PreparableRecord preparable : preparableRecords) {
            PreparedProtection prepared;
            try {
                prepared = protectionWritePreparer.prepare(
                        String.valueOf(preparable.record.getOwnerId()), descriptor, preparable.plaintext);
            } catch (RuntimeException ex) {
                if (!isValueFormatInvalid(ex)) {
                    throw ex;
                }
                if (writer.clearInvalidValueAndRecordManualCorrection(location, descriptor, preparable.record)) {
                    isolate(descriptor, decryptor.source(), preparable.record,
                            HistoricalProtectedFieldMigrationResultCode.VALUE_FORMAT_INVALID_CLEARED.name());
                    isolated++;
                } else {
                    skipped++;
                }
                continue;
            }
            if (writer.write(location, descriptor, preparable.record, prepared)) {
                migrated++;
            } else {
                skipped++;
            }
        }
        boolean exhausted = records.size() < batchSize;
        checkpointRepository.advance(LEGACY_MIGRATION_TASK_ID, descriptor.getOwnerType(),
                descriptor.getFieldCode(), lastRecordId(records, afterId), null, exhausted);
        return new HistoricalProtectedFieldMigrationBatchResult(records.size(), migrated, skipped, alreadyProtected,
                blankNormalized, noMigrationRequired, isolated, exhausted);
    }

    /**
     * 同一组织同一保护字段出现多行时无法确定唯一投影，必须停止批次并保持检查点不变，
     * 由运维清理业务数据后重试；异常与日志均不携带历史值。
     */
    private void requireUniqueOwners(List<PreparableRecord> preparableRecords) {
        Set<Long> ownerIds = new HashSet<>(preparableRecords.size());
        for (PreparableRecord preparable : preparableRecords) {
            if (!ownerIds.add(preparable.record.getOwnerId())) {
                throw new IllegalStateException("historical migration owner id is duplicated");
            }
        }
    }

    private void isolate(ProtectionDescriptor descriptor, LegacyProtectedValueDecryptor decryptor,
                         LegacyRecord record, String resultCode) {
        if (isolationRepository == null) {
            throw new IllegalStateException("historical migration isolation repository is missing");
        }
        isolationRepository.record(new HistoricalProtectedFieldMigrationIsolation()
                .setTenantId(record.getTenantId()).setOwnerType(descriptor.getOwnerType())
                .setFieldCode(descriptor.getFieldCode()).setRecordId(record.getRecordId())
                .setOwnerId(record.getOwnerId()).setSource(decryptor.source()).setResultCode(resultCode));
    }

    private static Map<String, FieldLocation> locations() {
        Map<String, FieldLocation> values = new LinkedHashMap<>();
        add(values, ProtectionOwnerType.USER.getCode(), ProtectedFieldCode.USER_PHONE, "sys_users", "id", "phone_number");
        add(values, ProtectionOwnerType.USER.getCode(), ProtectedFieldCode.USER_EMAIL, "sys_users", "id", "email");
        add(values, ProtectionOwnerType.SOCIAL_USER.getCode(), ProtectedFieldCode.SOCIAL_USER_MOBILE,
                "sys_social_user", "id", "mobile");
        add(values, ProtectionOwnerType.SOCIAL_USER.getCode(), ProtectedFieldCode.SOCIAL_USER_EMAIL,
                "sys_social_user", "id", "email");
        add(values, ProtectionOwnerType.ENTERPRISE.getCode(), ProtectedFieldCode.ENTERPRISE_LEGAL_PERSON_ID_NUMBER, "sys_enterprise", "id", "legal_person_id_number");
        add(values, ProtectionOwnerType.ENTERPRISE.getCode(), ProtectedFieldCode.ENTERPRISE_LEGAL_PERSON_PHONE, "sys_enterprise", "id", "legal_person_phone");
        add(values, ProtectionOwnerType.ENTERPRISE.getCode(), ProtectedFieldCode.ENTERPRISE_CONTACT_PHONE, "sys_enterprise", "id", "contact_phone");
        add(values, ProtectionOwnerType.ENTERPRISE.getCode(), ProtectedFieldCode.ENTERPRISE_CONTACT_EMAIL, "sys_enterprise", "id", "contact_email");
        add(values, ProtectionOwnerType.ENTERPRISE_AUTH.getCode(), ProtectedFieldCode.ENTERPRISE_AUTH_APPLY_USER_PHONE,
                "sys_enterprise_auth", "id", "apply_user_phone");
        add(values, ProtectionOwnerType.ENTERPRISE_SUBJECT.getCode(), ProtectedFieldCode.ENTERPRISE_SUBJECT_OPEN_BANK_ACCOUNT,
                "sys_enterprise_subject", "id", "open_bank_account");
        return Collections.unmodifiableMap(values);
    }

    private static void add(Map<String, FieldLocation> values, String ownerType, String fieldCode, String table,
                            String ownerIdColumn, String valueColumn) {
        values.put(key(ownerType, fieldCode), new FieldLocation(table, ownerIdColumn, valueColumn));
    }

    private static String key(String ownerType, String fieldCode) {
        return ownerType + ':' + fieldCode;
    }

    private void isolate(ProtectionDescriptor descriptor, String source, LegacyRecord record, String resultCode) {
        requireIsolationRepository().record(new HistoricalProtectedFieldMigrationIsolation()
                .setTenantId(record.getTenantId()).setOwnerType(descriptor.getOwnerType())
                .setFieldCode(descriptor.getFieldCode()).setRecordId(record.getRecordId())
                .setOwnerId(record.getOwnerId()).setSource(source).setResultCode(resultCode));
    }

    private HistoricalProtectedFieldMigrationIsolationRepository requireIsolationRepository() {
        if (isolationRepository == null) {
            throw new IllegalStateException("historical migration isolation repository is missing");
        }
        return isolationRepository;
    }

    private long lastRecordId(List<LegacyRecord> records, long afterId) {
        if (!records.isEmpty()) {
            return records.get(records.size() - 1).getRecordId();
        }
        return afterId;
    }

    /**
     * 识别 ADP 对字段值格式的业务拒绝；SDK 可能直接抛远程异常，也可能套一层预处理异常。
     *
     * @param throwable 当前异常
     * @return 是否为值格式校验失败
     */
    private boolean isValueFormatInvalid(Throwable throwable) {
        Throwable current = throwable;
        int depth = 0;
        while (current != null && depth++ < 16) {
            if (current instanceof DataProtectionClientException) {
                String errorCode = ((DataProtectionClientException) current).getErrorCode();
                return "protection_value_422".equals(errorCode) || "VALUE_FORMAT_INVALID".equals(errorCode);
            }
            current = current.getCause();
        }
        return false;
    }

    /**
     * 区分密钥物料不可恢复与普通解密失败：前者是 ADR-015 定义的终态，不得继续自动重试。
     */
    private String currentAdpResultCode(RuntimeException exception) {
        // 当前 ADP 信封只有在包装的 DEK 无法认证已存密文时才判定提供方调用失败，这就是 ADR-015 描述的历史密钥丢失终态分支。非 ENVELOPE 遗留来源仍保持提供方失败可重试，因为它们可能是瞬时设备/提供方错误。
        if (hasProtectionErrorCode(exception, KEY_UNWRAP_ERROR, PROVIDER_INVOKE_ERROR)) {
            return HistoricalProtectedFieldMigrationResultCode.KEY_MATERIAL_UNAVAILABLE.name();
        }
        return HistoricalProtectedFieldMigrationResultCode.CURRENT_ADP_DECRYPT_FAILED.name();
    }

    /**
     * 历史密文解密时先识别密钥物料缺口，再按未知历史格式隔离。
     */
    private String legacyFormatResultCode(RuntimeException exception) {
        if (hasProtectionErrorCode(exception, KEY_UNWRAP_ERROR)) {
            return HistoricalProtectedFieldMigrationResultCode.KEY_MATERIAL_UNAVAILABLE.name();
        }
        return HistoricalProtectedFieldMigrationResultCode.UNKNOWN_LEGACY_FORMAT.name();
    }

    private boolean hasProtectionErrorCode(Throwable throwable, String... errorCodes) {
        Throwable current = throwable;
        int depth = 0;
        while (current != null && depth++ < 16) {
            if (current instanceof DataProtectionClientException) {
                String errorCode = ((DataProtectionClientException) current).getErrorCode();
                for (String expected : errorCodes) {
                    if (expected.equals(errorCode)) {
                        return true;
                    }
                }
            }
            current = current.getCause();
        }
        return false;
    }

    /**
     * Preparable记录。
     *
     * @author zhouxinlei
     * @since 2026-10-08
     */
    private static final class PreparableRecord {
        private final LegacyRecord record;
        private final String plaintext;

        private PreparableRecord(LegacyRecord record, String plaintext) {
            this.record = record;
            this.plaintext = plaintext;
        }
    }
}
