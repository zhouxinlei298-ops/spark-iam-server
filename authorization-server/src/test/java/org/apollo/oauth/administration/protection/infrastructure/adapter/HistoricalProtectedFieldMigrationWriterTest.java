package org.apollo.oauth.administration.protection.infrastructure.adapter;

import java.util.Collections;
import org.apollo.oauth.protection.migration.manualcorrection.repository.HistoricalProtectedFieldManualCorrectionRepository;
import org.apollo.oauth.protection.projection.repository.ProtectedFieldValueRepository;
import org.apollo.oauth.protection.migration.manualcorrection.entity.HistoricalProtectedFieldManualCorrection;
import org.apollo.oauth.protection.projection.entity.ProtectedFieldValue;
import org.apollo.protection.sdk.descriptor.ProtectionDescriptor;
import org.apollo.protection.sdk.operation.PreparedProtection;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 历史保护字段迁移Writer测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@ExtendWith(MockitoExtension.class)
class HistoricalProtectedFieldMigrationWriterTest {

    @Mock
    private JdbcTemplate jdbcTemplate;
    @Mock
    private ProtectedFieldValueRepository projectionRepository;
    @Mock
    private HistoricalProtectedFieldManualCorrectionRepository manualCorrectionRepository;

    @Test
    void clearsFixedInvalidValueWithoutFieldCodePredicateAndRecordsCorrection() {
        ProtectionDescriptor descriptor = new ProtectionDescriptor("enterpriseSubject", "openBankAccount",
                "ENTERPRISE_SUBJECT", "OPEN_BANK_ACCOUNT", "SUBJECT_WRITE", "TEXT", "TEXT", "EXACT");
        LegacyRecord record = new LegacyRecord(20L, 20L, "tenant-a", "2");
        FieldLocation location = new FieldLocation("sys_enterprise_subject", "id", "open_bank_account");
        HistoricalProtectedFieldMigrationWriter writer =
                new HistoricalProtectedFieldMigrationWriter(jdbcTemplate, projectionRepository, manualCorrectionRepository);
        when(jdbcTemplate.update(contains("SET open_bank_account = NULL"), eq(20L), eq("2"))).thenReturn(1);

        boolean cleared = writer.clearInvalidValueAndRecordManualCorrection(location, descriptor, record);

        assertThat(cleared).isTrue();
        verify(jdbcTemplate).update(contains("SET open_bank_account = NULL"), eq(20L), eq("2"));
        verify(projectionRepository).delete("tenant-a", "ENTERPRISE_SUBJECT", 20L,
                Collections.singleton("OPEN_BANK_ACCOUNT"));
        ArgumentCaptor<HistoricalProtectedFieldManualCorrection> captor =
                ArgumentCaptor.forClass(HistoricalProtectedFieldManualCorrection.class);
        verify(manualCorrectionRepository).record(captor.capture());
        HistoricalProtectedFieldManualCorrection correction = captor.getValue();
        assertThat(correction.getReasonCode()).isEqualTo("VALUE_FORMAT_INVALID");
        assertThat(correction.getStatus()).isEqualTo("PENDING");
        assertThat(correction.getClearedAt()).isNotNull();
    }

    @Test
    void writesIndexKeyVersionWithProtectedProjection() {
        ProtectionDescriptor descriptor = new ProtectionDescriptor("enterpriseSubject", "openBankAccount",
                "ENTERPRISE_SUBJECT", "OPEN_BANK_ACCOUNT", "SUBJECT_WRITE", "TEXT", "TEXT", "EXACT");
        LegacyRecord record = new LegacyRecord(20L, 20L, "tenant-a", "adp:v1:old");
        FieldLocation location = new FieldLocation("sys_enterprise_subject", "id", "open_bank_account");
        HistoricalProtectedFieldMigrationWriter writer =
                new HistoricalProtectedFieldMigrationWriter(jdbcTemplate, projectionRepository, manualCorrectionRepository);
        PreparedProtection prepared = new PreparedProtection(descriptor, "adp:v1:new", "6222****1234",
                "new-index", "gm-sm4-envelope", "1", 1, 2, 1);
        when(jdbcTemplate.update(contains("SET open_bank_account = ?"), eq("adp:v1:new"), eq(20L), eq("adp:v1:old")))
                .thenReturn(1);
        when(projectionRepository.replace(any(ProtectedFieldValue.class))).thenReturn(true);

        boolean written = writer.write(location, descriptor, record, prepared);

        assertThat(written).isTrue();
        ArgumentCaptor<ProtectedFieldValue> captor = ArgumentCaptor.forClass(ProtectedFieldValue.class);
        verify(projectionRepository).replace(captor.capture());
        assertThat(captor.getValue().getKeyVersion()).isEqualTo(1);
        assertThat(captor.getValue().getIndexKeyVersion()).isEqualTo(2);
        assertThat(captor.getValue().getEqIdx()).isEqualTo("new-index");
    }
}
