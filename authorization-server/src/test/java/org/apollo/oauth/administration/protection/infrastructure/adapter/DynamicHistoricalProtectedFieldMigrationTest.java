package org.apollo.oauth.administration.protection.infrastructure.adapter;

import java.util.Collections;
import org.apollo.oauth.administration.protection.application.model.HistoricalProtectedFieldMigrationBatchResult;
import org.apollo.oauth.administration.protection.application.port.LegacyProtectedValueDecryptor;
import org.apollo.oauth.administration.protection.domain.model.DynamicProtectedAttributeCatalog;
import org.apollo.oauth.administration.protection.domain.model.TestDynamicProtectedAttributeMappings;
import org.apollo.oauth.protection.migration.manualcorrection.repository.HistoricalProtectedFieldManualCorrectionRepository;
import org.apollo.oauth.protection.migration.checkpoint.repository.HistoricalProtectedFieldMigrationTaskCheckpointRepository;
import org.apollo.oauth.protection.migration.isolation.repository.HistoricalProtectedFieldMigrationIsolationRepository;
import org.apollo.oauth.protection.projection.repository.ProtectedFieldValueRepository;
import org.apollo.oauth.protection.migration.manualcorrection.entity.HistoricalProtectedFieldManualCorrection;
import org.apollo.oauth.protection.migration.isolation.entity.HistoricalProtectedFieldMigrationIsolation;
import org.apollo.oauth.protection.projection.entity.ProtectedFieldValue;
import org.apollo.protection.sdk.descriptor.ProtectionDescriptor;
import org.apollo.protection.sdk.exception.DataProtectionClientException;
import org.apollo.protection.sdk.exception.ProtectionPreparationException;
import org.apollo.protection.sdk.operation.PreparedProtection;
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
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Dynamic历史保护字段迁移测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@ExtendWith(MockitoExtension.class)
class DynamicHistoricalProtectedFieldMigrationTest {

    private static final ProtectionDescriptor DESCRIPTOR = new ProtectionDescriptor(
            "organization", "contactPhone", "ORGANIZATION", "ORGANIZATION_CONTACT_PHONE",
            "ORGANIZATION_PROFILE_WRITE", "PHONE", "PHONE", "EXACT");
    private static final String PLAINTEXT = "13800000000";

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
    private HistoricalProtectedFieldManualCorrectionRepository manualCorrectionRepository;
    @Mock
    private ProtectedFieldValueRepository projectionRepository;
    @Mock
    private DynamicProtectedAttributeCatalog catalog;
    @Mock
    private LegacyProtectedValueDecryptor decryptor;

    private JdbcHistoricalProtectedFieldMigrationAdapter adapter;

    @BeforeEach
    void setUp() {
        adapter = new JdbcHistoricalProtectedFieldMigrationAdapter(jdbcTemplate, writePreparer,
                checkpointRepository, writer, isolationRepository, projectionRepository, catalog);
    }

    @Test
    void readsDynamicRowsWithParameterizedFieldCode() {
        FieldLocation location = new FieldLocation("sys_organization_attribute", "organization_id",
                "field_value", "contactPhone");

        adapter.read(location, 10L, 100, false);

        ArgumentCaptor<String> sqlCaptor = ArgumentCaptor.forClass(String.class);
        verify(jdbcTemplate).query(sqlCaptor.capture(), any(RowMapper.class), eq(10L), eq("contactPhone"), eq(100));
        assertThat(sqlCaptor.getValue())
                .contains("field_code = ?")
                .doesNotContain("field_value IS NOT NULL")
                .doesNotContain("field_value <> ''");
    }

    @Test
    void migratesHistoricalPlaintext() {
        mockRows(row(PLAINTEXT));
        when(decryptor.source()).thenReturn("PLAINTEXT");
        PreparedProtection prepared = prepared("adp:v1:new");
        when(writePreparer.prepare(eq("1001"), eq(DESCRIPTOR), eq(PLAINTEXT))).thenReturn(prepared);
        when(writer.write(any(FieldLocation.class), eq(DESCRIPTOR), any(LegacyRecord.class), eq(prepared)))
                .thenReturn(true);

        HistoricalProtectedFieldMigrationBatchResult result = adapter.migrateOneBatch(DESCRIPTOR, decryptor, 10);

        assertThat(result.getMigrated()).isEqualTo(1);
        verify(checkpointRepository).advance("historical-protected-field-migration", "ORGANIZATION", "ORGANIZATION_CONTACT_PHONE", 20L, null, true);
    }

    @Test
    void migratesLegacyCiphertextAfterControlledDecryption() {
        mockRows(row("legacy"));
        when(decryptor.source()).thenReturn("UCSDB");
        when(decryptor.decrypt("legacy")).thenReturn(PLAINTEXT);
        PreparedProtection prepared = prepared("adp:v1:new");
        when(writePreparer.prepare(eq("1001"), eq(DESCRIPTOR), eq(PLAINTEXT))).thenReturn(prepared);
        when(writer.write(any(FieldLocation.class), eq(DESCRIPTOR), any(LegacyRecord.class), eq(prepared)))
                .thenReturn(true);

        HistoricalProtectedFieldMigrationBatchResult result = adapter.migrateOneBatch(DESCRIPTOR, decryptor, 10);

        assertThat(result.getMigrated()).isEqualTo(1);
    }

    @Test
    void isolatesUnknownPlaintextFormatWithoutSensitiveMetadata() {
        mockRows(row("138****0000"));
        when(decryptor.source()).thenReturn("PLAINTEXT");

        HistoricalProtectedFieldMigrationBatchResult result = adapter.migrateOneBatch(DESCRIPTOR, decryptor, 10);

        assertThat(result.getIsolated()).isEqualTo(1);
        ArgumentCaptor<HistoricalProtectedFieldMigrationIsolation> captor =
                ArgumentCaptor.forClass(HistoricalProtectedFieldMigrationIsolation.class);
        verify(isolationRepository).record(captor.capture());
        assertThat(captor.getValue().getSource()).isEqualTo("PLAINTEXT");
        assertThat(captor.getValue().getResultCode()).isEqualTo("UNKNOWN_HISTORICAL_FORMAT");
        verify(writePreparer, never()).prepare(anyString(), any(), anyString());
    }

    @Test
    void clearsInvalidPlaintextValueWithCompareAndSet() {
        mockRows(row("invalid"));
        when(decryptor.source()).thenReturn("PLAINTEXT");
        when(writer.clearInvalidValueAndRecordManualCorrection(any(FieldLocation.class), eq(DESCRIPTOR), any(LegacyRecord.class)))
                .thenReturn(true);

        HistoricalProtectedFieldMigrationBatchResult result = adapter.migrateOneBatch(DESCRIPTOR, decryptor, 10);

        assertThat(result.getMigrated()).isZero();
        assertThat(result.getIsolated()).isEqualTo(1);
        verify(writer).clearInvalidValueAndRecordManualCorrection(any(FieldLocation.class), eq(DESCRIPTOR), any(LegacyRecord.class));
        verify(isolationRepository).record(any(HistoricalProtectedFieldMigrationIsolation.class));
        verify(writePreparer, never()).prepare(anyString(), any(), anyString());
    }

    @Test
    void normalizesBlankDynamicValueWithoutCountingItAsMigrated() {
        mockRows(row(""));
        when(writer.clearBlankValue(any(FieldLocation.class), eq(DESCRIPTOR), any(LegacyRecord.class)))
                .thenReturn(true);

        HistoricalProtectedFieldMigrationBatchResult result = adapter.migrateOneBatch(DESCRIPTOR, decryptor, 10);

        assertThat(result.getMigrated()).isZero();
        assertThat(result.getAlreadyHandled()).isEqualTo(1);
        assertThat(result.getAlreadyProtected()).isZero();
        assertThat(result.getBlankNormalized()).isEqualTo(1);
        assertThat(result.getNoMigrationRequired()).isZero();
        assertThat(result.getIsolated()).isZero();
        verify(writer).clearBlankValue(any(FieldLocation.class), eq(DESCRIPTOR), any(LegacyRecord.class));
        verify(projectionRepository, never()).get(anyString(), anyString(), any(Long.class), anyString());
        verify(isolationRepository, never()).record(any(HistoricalProtectedFieldMigrationIsolation.class));
    }

    @Test
    void countsNullDynamicValueAsNoMigrationRequired() {
        mockRows(row(null));

        HistoricalProtectedFieldMigrationBatchResult result = adapter.migrateOneBatch(DESCRIPTOR, decryptor, 10);

        assertThat(result.getAlreadyHandled()).isEqualTo(1);
        assertThat(result.getAlreadyProtected()).isZero();
        assertThat(result.getBlankNormalized()).isZero();
        assertThat(result.getNoMigrationRequired()).isEqualTo(1);
        verify(writer, never()).clearBlankValue(any(FieldLocation.class), eq(DESCRIPTOR), any(LegacyRecord.class));
        verify(isolationRepository, never()).record(any(HistoricalProtectedFieldMigrationIsolation.class));
    }

    @Test
    void duplicateOwnerRowsFailClosedWithoutAdvancingCheckpoint() {
        when(catalog.findByProtectionCode("ORGANIZATION", "ORGANIZATION_CONTACT_PHONE"))
                .thenReturn(TestDynamicProtectedAttributeMappings.contactPhone());
        when(checkpointRepository.get("historical-protected-field-migration", "ORGANIZATION", "ORGANIZATION_CONTACT_PHONE")).thenReturn(null);
        when(jdbcTemplate.query(anyString(), any(RowMapper.class), eq(0L), eq("contactPhone"), eq(10)))
                .thenReturn(java.util.Arrays.asList(row("13800000000"), row("13900000000")));
        when(decryptor.source()).thenReturn("PLAINTEXT");

        assertThatThrownBy(() -> adapter.migrateOneBatch(DESCRIPTOR, decryptor, 10))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("historical migration owner id is duplicated");
        verify(writePreparer, never()).prepare(anyString(), any(), anyString());
        verify(checkpointRepository, never()).advance(anyString(), anyString(), anyString(), any(Long.class), any(), any(Boolean.class));
    }

    @Test
    void dynamicWriterUsesFieldCodeCasAndOrganizationOwnerProjection() {
        HistoricalProtectedFieldMigrationWriter migrationWriter =
                new HistoricalProtectedFieldMigrationWriter(jdbcTemplate, projectionRepository, manualCorrectionRepository);
        FieldLocation location = new FieldLocation("sys_organization_attribute", "organization_id",
                "field_value", "contactPhone");
        when(jdbcTemplate.update(org.mockito.ArgumentMatchers.contains("AND field_code = ?"),
                eq("adp:v1:new"), eq(20L), eq("plain"), eq("contactPhone"))).thenReturn(1);
        when(projectionRepository.replace(any(ProtectedFieldValue.class))).thenReturn(true);

        boolean written = migrationWriter.write(location, DESCRIPTOR, row("plain"), prepared("adp:v1:new"));

        assertThat(written).isTrue();
        verify(jdbcTemplate).update(org.mockito.ArgumentMatchers.contains("AND field_code = ?"),
                eq("adp:v1:new"), eq(20L), eq("plain"), eq("contactPhone"));
        ArgumentCaptor<ProtectedFieldValue> captor = ArgumentCaptor.forClass(ProtectedFieldValue.class);
        verify(projectionRepository).replace(captor.capture());
        assertThat(captor.getValue().getOwnerId()).isEqualTo(1001L);
        assertThat(captor.getValue().getFieldCode()).isEqualTo("ORGANIZATION_CONTACT_PHONE");
    }

    @Test
    void dynamicWriterClearsInvalidValueAndDeletesProjection() {
        HistoricalProtectedFieldMigrationWriter migrationWriter =
                new HistoricalProtectedFieldMigrationWriter(jdbcTemplate, projectionRepository, manualCorrectionRepository);
        FieldLocation location = new FieldLocation("sys_organization_attribute", "organization_id",
                "field_value", "contactPhone");
        when(jdbcTemplate.update(org.mockito.ArgumentMatchers.contains("SET field_value = NULL"),
                eq(20L), eq("invalid"), eq("contactPhone"))).thenReturn(1);

        boolean cleared = migrationWriter.clearInvalidValueAndRecordManualCorrection(location, DESCRIPTOR, row("invalid"));

        assertThat(cleared).isTrue();
        verify(jdbcTemplate).update(org.mockito.ArgumentMatchers.contains("SET field_value = NULL"),
                eq(20L), eq("invalid"), eq("contactPhone"));
        verify(projectionRepository).delete("tenant-a", "ORGANIZATION", 1001L,
                java.util.Collections.singleton("ORGANIZATION_CONTACT_PHONE"));
        verify(manualCorrectionRepository).record(org.mockito.ArgumentMatchers.argThat(correction ->
                "VALUE_FORMAT_INVALID".equals(correction.getReasonCode()) && "PENDING".equals(correction.getStatus())
                        && correction.getRecordId().equals(20L)));
    }

    @Test
    void writerNormalizesBlankValueAndDeletesProjectionWithoutManualCorrection() {
        HistoricalProtectedFieldMigrationWriter migrationWriter =
                new HistoricalProtectedFieldMigrationWriter(jdbcTemplate, projectionRepository, manualCorrectionRepository);
        FieldLocation location = new FieldLocation("sys_organization_attribute", "organization_id",
                "field_value", "contactPhone");
        when(jdbcTemplate.update(org.mockito.ArgumentMatchers.contains("SET field_value = NULL"),
                eq(20L), eq(""), eq("contactPhone"))).thenReturn(1);

        boolean normalized = migrationWriter.clearBlankValue(location, DESCRIPTOR, row(""));

        assertThat(normalized).isTrue();
        verify(jdbcTemplate).update(org.mockito.ArgumentMatchers.contains("SET field_value = NULL"),
                eq(20L), eq(""), eq("contactPhone"));
        verify(projectionRepository).delete("tenant-a", "ORGANIZATION", 1001L,
                java.util.Collections.singleton("ORGANIZATION_CONTACT_PHONE"));
        verify(manualCorrectionRepository, never()).record(any(HistoricalProtectedFieldManualCorrection.class));
    }

    @Test
    void isolatesUnknownLegacyValueWithoutSensitiveMetadata() {
        mockRows(row("legacy"));
        when(decryptor.source()).thenReturn("UCSDB");
        when(decryptor.decrypt("legacy")).thenThrow(new IllegalStateException("legacy decryption failed"));

        HistoricalProtectedFieldMigrationBatchResult result = adapter.migrateOneBatch(DESCRIPTOR, decryptor, 10);

        assertThat(result.getIsolated()).isEqualTo(1);
        ArgumentCaptor<HistoricalProtectedFieldMigrationIsolation> captor =
                ArgumentCaptor.forClass(HistoricalProtectedFieldMigrationIsolation.class);
        verify(isolationRepository).record(captor.capture());
        HistoricalProtectedFieldMigrationIsolation isolated = captor.getValue();
        assertThat(isolated.getResultCode()).isEqualTo("UNKNOWN_LEGACY_FORMAT");
        assertThat(isolated.getRecordId()).isEqualTo(20L);
        assertThat(isolated.getOwnerId()).isEqualTo(1001L);
        verify(writer, never()).write(any(FieldLocation.class), any(), any(), any());
    }

    @Test
    void skipsCompleteCurrentEnvelope() {
        mockRows(row("adp:v1:current"));
        when(projectionRepository.get("tenant-a", "ORGANIZATION", 1001L,
                "ORGANIZATION_CONTACT_PHONE")).thenReturn(new ProtectedFieldValue()
                .setMaskedValue("138****0000").setEqIdx("index"));

        HistoricalProtectedFieldMigrationBatchResult result = adapter.migrateOneBatch(DESCRIPTOR, decryptor, 10);

        assertThat(result.getSkippedConcurrentChange()).isZero();
        assertThat(result.getAlreadyHandled()).isEqualTo(1);
        assertThat(result.getAlreadyProtected()).isEqualTo(1);
        assertThat(result.getBlankNormalized()).isZero();
        assertThat(result.getNoMigrationRequired()).isZero();
        verify(writer, never()).write(any(FieldLocation.class), any(), any(), any());
    }

    @Test
    void isolatesCurrentEnvelopeWhenProjectionIsMissingWithoutReprotecting() {
        mockRows(row("adp:v1:current"));
        when(projectionRepository.get("tenant-a", "ORGANIZATION", 1001L,
                "ORGANIZATION_CONTACT_PHONE")).thenReturn(null);
        HistoricalProtectedFieldMigrationBatchResult result = adapter.migrateOneBatch(DESCRIPTOR, decryptor, 10);

        assertThat(result.getMigrated()).isZero();
        assertThat(result.getIsolated()).isEqualTo(1);
        verify(writePreparer, never()).prepare(anyString(), any(), anyString());
    }

    @Test
    void recomputesCurrentEnvelopeWhenEnvelopeSourceIsConfigured() {
        mockRows(row("adp:v1:current"));
        when(decryptor.source()).thenReturn("ENVELOPE");
        when(decryptor.decrypt("adp:v1:current")).thenReturn(PLAINTEXT);
        PreparedProtection prepared = new PreparedProtection(DESCRIPTOR, "adp:v1:recomputed",
                "138****0000", "index", "provider", "1", 1, 2, 2);
        when(writePreparer.prepare(eq("1001"), eq(DESCRIPTOR), eq(PLAINTEXT))).thenReturn(prepared);
        when(writer.write(any(FieldLocation.class), eq(DESCRIPTOR), any(LegacyRecord.class), eq(prepared)))
                .thenReturn(true);

        HistoricalProtectedFieldMigrationBatchResult result = adapter.migrateOneBatch(DESCRIPTOR, decryptor, 10);

        assertThat(result.getMigrated()).isEqualTo(1);
        verify(writer).write(any(FieldLocation.class), eq(DESCRIPTOR), any(LegacyRecord.class), eq(prepared));
        verify(isolationRepository, never()).record(any());
    }

    @Test
    void isolatesCurrentEnvelopeWhenEnvelopeRecomputeDecryptionFails() {
        mockRows(row("adp:v1:current"));
        when(decryptor.source()).thenReturn("ENVELOPE");
        when(decryptor.decrypt("adp:v1:current")).thenThrow(new IllegalStateException("decryption failed"));

        HistoricalProtectedFieldMigrationBatchResult result = adapter.migrateOneBatch(DESCRIPTOR, decryptor, 10);

        assertThat(result.getMigrated()).isZero();
        assertThat(result.getIsolated()).isEqualTo(1);
        verify(writePreparer, never()).prepare(anyString(), any(), anyString());
        ArgumentCaptor<HistoricalProtectedFieldMigrationIsolation> captor =
                ArgumentCaptor.forClass(HistoricalProtectedFieldMigrationIsolation.class);
        verify(isolationRepository).record(captor.capture());
        assertThat(captor.getValue().getResultCode()).isEqualTo("CURRENT_ADP_DECRYPT_FAILED");
    }

    @Test
    void isolatesCurrentEnvelopeAsTerminalWhenKeyMaterialIsUnavailable() {
        mockRows(row("adp:v1:current"));
        when(decryptor.source()).thenReturn("ENVELOPE");
        when(decryptor.decrypt("adp:v1:current")).thenThrow(
                new DataProtectionClientException("EMBEDDED", "LEGACY_DECRYPT", "protection_key_500",
                        "key unwrap failed", null));

        HistoricalProtectedFieldMigrationBatchResult result = adapter.migrateOneBatch(DESCRIPTOR, decryptor, 10);

        assertThat(result.getMigrated()).isZero();
        assertThat(result.getIsolated()).isEqualTo(1);
        verify(writePreparer, never()).prepare(anyString(), any(), anyString());
        verify(isolationRepository).record(org.mockito.ArgumentMatchers.argThat(isolation ->
                "KEY_MATERIAL_UNAVAILABLE".equals(isolation.getResultCode())));
    }

    @Test
    void isolatesCurrentEnvelopeAsTerminalWhenProviderDecryptCannotAuthenticate() {
        mockRows(row("adp:v1:current"));
        when(decryptor.source()).thenReturn("ENVELOPE");
        // 历史 DEK 错误会表现为 SM4-GCM 认证失败，保护契约将其上报为 provider_500，而不是 key_500。
        when(decryptor.decrypt("adp:v1:current")).thenThrow(
                new DataProtectionClientException("EMBEDDED", "LEGACY_DECRYPT", "protection_provider_500",
                        "provider operation failed", null));

        HistoricalProtectedFieldMigrationBatchResult result = adapter.migrateOneBatch(DESCRIPTOR, decryptor, 10);

        assertThat(result.getMigrated()).isZero();
        assertThat(result.getIsolated()).isEqualTo(1);
        verify(isolationRepository).record(org.mockito.ArgumentMatchers.argThat(isolation ->
                "KEY_MATERIAL_UNAVAILABLE".equals(isolation.getResultCode())));
    }

    @Test
    void keepsProviderFailureRetryableForNonEnvelopeLegacyCiphertext() {
        mockRows(row("legacy"));
        when(decryptor.source()).thenReturn("UCSDB");
        when(decryptor.decrypt("legacy")).thenThrow(
                new DataProtectionClientException("EMBEDDED", "LEGACY_DECRYPT", "protection_provider_500",
                        "provider operation failed", null));

        HistoricalProtectedFieldMigrationBatchResult result = adapter.migrateOneBatch(DESCRIPTOR, decryptor, 10);

        assertThat(result.getIsolated()).isEqualTo(1);
        verify(isolationRepository).record(org.mockito.ArgumentMatchers.argThat(isolation ->
                "UNKNOWN_LEGACY_FORMAT".equals(isolation.getResultCode())));
    }

    @Test
    void clearsAndRecordsManualCorrectionWhenAdpRejectsValueFormat() {
        mockRows(row(PLAINTEXT));
        when(decryptor.source()).thenReturn("PLAINTEXT");
        when(writePreparer.prepare(eq("1001"), eq(DESCRIPTOR), eq(PLAINTEXT)))
                .thenThrow(new ProtectionPreparationException("data protection rejected the write",
                        new DataProtectionClientException("HTTP", "PROTECT", "protection_value_422",
                                "protected value format is invalid", null)));
        when(writer.clearInvalidValueAndRecordManualCorrection(any(FieldLocation.class), eq(DESCRIPTOR),
                any(LegacyRecord.class))).thenReturn(true);

        HistoricalProtectedFieldMigrationBatchResult result = adapter.migrateOneBatch(DESCRIPTOR, decryptor, 10);

        assertThat(result.getMigrated()).isZero();
        assertThat(result.getIsolated()).isEqualTo(1);
        verify(writer).clearInvalidValueAndRecordManualCorrection(any(FieldLocation.class), eq(DESCRIPTOR),
                any(LegacyRecord.class));
        ArgumentCaptor<HistoricalProtectedFieldMigrationIsolation> captor =
                ArgumentCaptor.forClass(HistoricalProtectedFieldMigrationIsolation.class);
        verify(isolationRepository).record(captor.capture());
        assertThat(captor.getValue().getResultCode()).isEqualTo("VALUE_FORMAT_INVALID_CLEARED");
    }

    private void mockRows(LegacyRecord record) {
        when(catalog.findByProtectionCode("ORGANIZATION", "ORGANIZATION_CONTACT_PHONE"))
                .thenReturn(TestDynamicProtectedAttributeMappings.contactPhone());
        when(checkpointRepository.get("historical-protected-field-migration", "ORGANIZATION", "ORGANIZATION_CONTACT_PHONE")).thenReturn(null);
        when(jdbcTemplate.query(anyString(), any(RowMapper.class), eq(0L), eq("contactPhone"), eq(10)))
                .thenReturn(Collections.singletonList(record));
    }

    private LegacyRecord row(String value) {
        return new LegacyRecord(20L, 1001L, "tenant-a", value);
    }

    private PreparedProtection prepared(String ciphertext) {
        return new PreparedProtection(DESCRIPTOR, ciphertext, "138****0000", "index", "provider", "1", 1, 1);
    }
}
