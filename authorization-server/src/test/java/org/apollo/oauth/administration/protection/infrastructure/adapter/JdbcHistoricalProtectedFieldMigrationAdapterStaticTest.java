package org.apollo.oauth.administration.protection.infrastructure.adapter;

import java.util.Collections;
import org.apollo.oauth.administration.protection.application.model.HistoricalProtectedFieldMigrationBatchResult;
import org.apollo.oauth.administration.protection.application.port.LegacyProtectedValueDecryptor;
import org.apollo.oauth.administration.protection.domain.model.ProtectedFieldCode;
import org.apollo.oauth.administration.protection.domain.model.ProtectionOwnerType;
import org.apollo.oauth.protection.migration.checkpoint.repository.HistoricalProtectedFieldMigrationTaskCheckpointRepository;
import org.apollo.oauth.protection.migration.isolation.repository.HistoricalProtectedFieldMigrationIsolationRepository;
import org.apollo.oauth.protection.projection.repository.ProtectedFieldValueRepository;
import org.apollo.oauth.protection.migration.isolation.entity.HistoricalProtectedFieldMigrationIsolation;
import org.apollo.protection.sdk.descriptor.ProtectionDescriptor;
import org.apollo.protection.sdk.exception.DataProtectionClientException;
import org.apollo.protection.sdk.exception.ProtectionPreparationException;
import org.apollo.protection.sdk.operation.ProtectionWritePreparer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Jdbc历史保护字段迁移适配器Static测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@ExtendWith(MockitoExtension.class)
class JdbcHistoricalProtectedFieldMigrationAdapterStaticTest {

    @Mock
    private JdbcTemplate jdbcTemplate;
    @Mock
    private ProtectionWritePreparer writePreparer;
    @Mock
    private HistoricalProtectedFieldMigrationTaskCheckpointRepository checkpointRepository;
    @Mock
    private HistoricalProtectedFieldMigrationWriter writer;
    @Mock
    private HistoricalProtectedFieldMigrationIsolationRepository isolationRepository;
    @Mock
    private ProtectedFieldValueRepository projectionRepository;

    private JdbcHistoricalProtectedFieldMigrationAdapter adapter;

    @BeforeEach
    void setUp() {
        adapter = new JdbcHistoricalProtectedFieldMigrationAdapter(jdbcTemplate, writePreparer,
                checkpointRepository, writer, isolationRepository, projectionRepository, null);
    }

    @Test
    void supportsAllSampledFixedMigrationFields() {
        assertThat(adapter.supports(descriptor(ProtectionOwnerType.SOCIAL_USER.getCode(),
                ProtectedFieldCode.SOCIAL_USER_MOBILE))).isTrue();
        assertThat(adapter.supports(descriptor(ProtectionOwnerType.ENTERPRISE.getCode(),
                ProtectedFieldCode.ENTERPRISE_CONTACT_PHONE))).isTrue();
        assertThat(adapter.supports(descriptor(ProtectionOwnerType.ENTERPRISE_AUTH.getCode(),
                ProtectedFieldCode.ENTERPRISE_AUTH_APPLY_USER_PHONE))).isTrue();
        assertThat(adapter.supports(descriptor(ProtectionOwnerType.ENTERPRISE_SUBJECT.getCode(),
                ProtectedFieldCode.ENTERPRISE_SUBJECT_OPEN_BANK_ACCOUNT))).isTrue();
    }

    @Test
    void readsEnterpriseAuthAndSubjectFromTheirOwnPhysicalColumns() {
        assertReadLocation(ProtectionOwnerType.SOCIAL_USER.getCode(), ProtectedFieldCode.SOCIAL_USER_MOBILE,
                "sys_social_user", "mobile");
        assertReadLocation(ProtectionOwnerType.SOCIAL_USER.getCode(), ProtectedFieldCode.SOCIAL_USER_EMAIL,
                "sys_social_user", "email");
        assertReadLocation(ProtectionOwnerType.ENTERPRISE_AUTH.getCode(),
                ProtectedFieldCode.ENTERPRISE_AUTH_APPLY_USER_PHONE, "sys_enterprise_auth", "apply_user_phone");
        assertReadLocation(ProtectionOwnerType.ENTERPRISE_SUBJECT.getCode(),
                ProtectedFieldCode.ENTERPRISE_SUBJECT_OPEN_BANK_ACCOUNT, "sys_enterprise_subject", "open_bank_account");
    }

    @Test
    void includesCurrentAdpValuesOnlyForEnvelopeRecompute() {
        String ownerType = ProtectionOwnerType.ENTERPRISE.getCode();
        String fieldCode = ProtectedFieldCode.ENTERPRISE_CONTACT_PHONE;
        when(checkpointRepository.get("historical-protected-field-migration", ownerType, fieldCode)).thenReturn(null);
        when(jdbcTemplate.query(anyString(), any(RowMapper.class), eq(0L), eq(100)))
                .thenReturn(Collections.emptyList());

        adapter.migrateOneBatch(descriptor(ownerType, fieldCode), envelopeDecryptor(), 100);

        ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
        verify(jdbcTemplate).query(sql.capture(), any(RowMapper.class), eq(0L), eq(100));
        assertThat(sql.getValue()).contains("IS NOT NULL").doesNotContain("NOT LIKE 'adp:v1:%'");
    }

    @Test
    void isolatesFixedFieldWhenLegacyDecryptionFails() {
        String ownerType = ProtectionOwnerType.ENTERPRISE.getCode();
        String fieldCode = ProtectedFieldCode.ENTERPRISE_CONTACT_PHONE;
        when(checkpointRepository.get("historical-protected-field-migration", ownerType, fieldCode)).thenReturn(null);
        when(jdbcTemplate.query(anyString(), any(RowMapper.class), eq(0L), eq(100)))
                .thenReturn(Collections.singletonList(new LegacyRecord(11L, 22L, "tenant-a", "legacy")));

        HistoricalProtectedFieldMigrationBatchResult result = adapter.migrateOneBatch(
                descriptor(ownerType, fieldCode), failingDecryptor(), 100);

        assertThat(result.getScanned()).isEqualTo(1);
        assertThat(result.getMigrated()).isZero();
        assertThat(result.getIsolated()).isEqualTo(1);
    }

    @Test
    void normalizesFixedBlankValueWithoutCountingItAsMigrated() {
        String ownerType = ProtectionOwnerType.ENTERPRISE.getCode();
        String fieldCode = ProtectedFieldCode.ENTERPRISE_CONTACT_PHONE;
        when(checkpointRepository.get("historical-protected-field-migration", ownerType, fieldCode)).thenReturn(null);
        when(jdbcTemplate.query(anyString(), any(RowMapper.class), eq(0L), eq(100)))
                .thenReturn(Collections.singletonList(new LegacyRecord(11L, 22L, "tenant-a", "")));
        when(writer.clearBlankValue(any(FieldLocation.class), any(ProtectionDescriptor.class),
                any(LegacyRecord.class))).thenReturn(true);

        HistoricalProtectedFieldMigrationBatchResult result = adapter.migrateOneBatch(
                descriptor(ownerType, fieldCode), plaintextDecryptor(), 100);

        assertThat(result.getScanned()).isEqualTo(1);
        assertThat(result.getMigrated()).isZero();
        assertThat(result.getAlreadyHandled()).isEqualTo(1);
        assertThat(result.getAlreadyProtected()).isZero();
        assertThat(result.getBlankNormalized()).isEqualTo(1);
        assertThat(result.getNoMigrationRequired()).isZero();
        assertThat(result.getIsolated()).isZero();
        verify(writer).clearBlankValue(any(FieldLocation.class), any(ProtectionDescriptor.class),
                any(LegacyRecord.class));
        verify(isolationRepository, never()).record(any(HistoricalProtectedFieldMigrationIsolation.class));
        verify(checkpointRepository).advance("historical-protected-field-migration", ownerType, fieldCode, 11L, null, true);
    }

    @Test
    void clearsFixedFieldWhenAdpRejectsValueFormatAndAdvancesCheckpoint() {
        String ownerType = ProtectionOwnerType.ENTERPRISE.getCode();
        String fieldCode = ProtectedFieldCode.ENTERPRISE_CONTACT_PHONE;
        when(checkpointRepository.get("historical-protected-field-migration", ownerType, fieldCode)).thenReturn(null);
        when(jdbcTemplate.query(anyString(), any(RowMapper.class), eq(0L), eq(100)))
                .thenReturn(Collections.singletonList(new LegacyRecord(11L, 22L, "tenant-a", "legacy")));
        when(writePreparer.prepare(eq("22"), any(ProtectionDescriptor.class), eq("legacy")))
                .thenThrow(new ProtectionPreparationException("data protection rejected the write",
                        new DataProtectionClientException("HTTP", "PROTECT", "protection_value_422",
                                "protected value format is invalid", null)));
        when(writer.clearInvalidValueAndRecordManualCorrection(any(FieldLocation.class),
                any(ProtectionDescriptor.class), any(LegacyRecord.class))).thenReturn(true);

        HistoricalProtectedFieldMigrationBatchResult result = adapter.migrateOneBatch(
                descriptor(ownerType, fieldCode), plaintextDecryptor(), 100);

        assertThat(result.getScanned()).isEqualTo(1);
        assertThat(result.getMigrated()).isZero();
        assertThat(result.getIsolated()).isEqualTo(1);
        verify(writer).clearInvalidValueAndRecordManualCorrection(any(FieldLocation.class),
                any(ProtectionDescriptor.class), any(LegacyRecord.class));
        verify(isolationRepository).record(org.mockito.ArgumentMatchers.argThat(isolation ->
                "VALUE_FORMAT_INVALID_CLEARED".equals(isolation.getResultCode())));
        verify(checkpointRepository).advance("historical-protected-field-migration", ownerType, fieldCode, 11L, null, true);
    }

    @Test
    void skipsFixedFieldWhenInvalidValueWasConcurrentlyChanged() {
        String ownerType = ProtectionOwnerType.ENTERPRISE.getCode();
        String fieldCode = ProtectedFieldCode.ENTERPRISE_CONTACT_PHONE;
        when(checkpointRepository.get("historical-protected-field-migration", ownerType, fieldCode)).thenReturn(null);
        when(jdbcTemplate.query(anyString(), any(RowMapper.class), eq(0L), eq(100)))
                .thenReturn(Collections.singletonList(new LegacyRecord(11L, 22L, "tenant-a", "legacy")));
        when(writePreparer.prepare(eq("22"), any(ProtectionDescriptor.class), eq("legacy")))
                .thenThrow(new ProtectionPreparationException("data protection rejected the write",
                        new DataProtectionClientException("HTTP", "PROTECT", "protection_value_422",
                                "protected value format is invalid", null)));
        when(writer.clearInvalidValueAndRecordManualCorrection(any(FieldLocation.class),
                any(ProtectionDescriptor.class), any(LegacyRecord.class))).thenReturn(false);

        HistoricalProtectedFieldMigrationBatchResult result = adapter.migrateOneBatch(
                descriptor(ownerType, fieldCode), plaintextDecryptor(), 100);

        assertThat(result.getScanned()).isEqualTo(1);
        assertThat(result.getSkippedConcurrentChange()).isEqualTo(1);
        assertThat(result.getIsolated()).isZero();
        verify(isolationRepository, never()).record(any(HistoricalProtectedFieldMigrationIsolation.class));
        verify(checkpointRepository).advance("historical-protected-field-migration", ownerType, fieldCode, 11L, null, true);
    }

    private void assertReadLocation(String ownerType, String fieldCode, String table, String valueColumn) {
        clearInvocations(jdbcTemplate);
        ProtectionDescriptor descriptor = descriptor(ownerType, fieldCode);
        when(checkpointRepository.get("historical-protected-field-migration", ownerType, fieldCode)).thenReturn(null);
        when(jdbcTemplate.query(anyString(), any(RowMapper.class), eq(0L), eq(100)))
                .thenReturn(Collections.emptyList());

        adapter.migrateOneBatch(descriptor, plaintextDecryptor(), 100);

        ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
        verify(jdbcTemplate).query(sql.capture(), any(RowMapper.class), eq(0L), eq(100));
        assertThat(sql.getValue()).contains("FROM " + table).contains(valueColumn)
                .contains("WHERE id > ?").contains("IS NOT NULL").contains("NOT LIKE 'adp:v1:%'");
    }

    private LegacyProtectedValueDecryptor plaintextDecryptor() {
        return new LegacyProtectedValueDecryptor() {
            @Override
            public String ownerType() {
                return "TEST";
            }

            @Override
            public String fieldCode() {
                return "TEST";
            }

            @Override
            public String source() {
                return "PLAINTEXT";
            }

            @Override
            public String decrypt(String legacyCiphertext) {
                return legacyCiphertext;
            }
        };
    }

    private LegacyProtectedValueDecryptor envelopeDecryptor() {
        return new LegacyProtectedValueDecryptor() {
            @Override
            public String ownerType() {
                return "TEST";
            }

            @Override
            public String fieldCode() {
                return "TEST";
            }

            @Override
            public String source() {
                return "ENVELOPE";
            }

            @Override
            public String decrypt(String legacyCiphertext) {
                return "13800000000";
            }
        };
    }

    private LegacyProtectedValueDecryptor failingDecryptor() {
        return new LegacyProtectedValueDecryptor() {
            @Override
            public String ownerType() {
                return "TEST";
            }

            @Override
            public String fieldCode() {
                return "TEST";
            }

            @Override
            public String source() {
                return "UCSDB";
            }

            @Override
            public String decrypt(String legacyCiphertext) {
                throw new IllegalStateException("legacy value cannot be decrypted");
            }
        };
    }

    private ProtectionDescriptor descriptor(String ownerType, String fieldCode) {
        return new ProtectionDescriptor("entity", "field", ownerType, fieldCode,
                "PURPOSE", "TEXT", "TEXT", "EXACT");
    }
}
