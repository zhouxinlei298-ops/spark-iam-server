package com.github.sparkzxl.oauth.protection.application.service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionBulkBatchOutcome;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionFieldTarget;
import com.github.sparkzxl.oauth.protection.application.port.ProtectionBulkBusinessGateway;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectionBulkOperationType;
import com.github.sparkzxl.protection.api.model.DecryptResult;
import com.github.sparkzxl.protection.sdk.descriptor.ProtectionDescriptor;
import com.github.sparkzxl.protection.sdk.exception.DataProtectionClientException;
import com.github.sparkzxl.protection.sdk.operation.PreparedProtection;
import com.github.sparkzxl.protection.sdk.operation.ProtectionOperationCommand;
import com.github.sparkzxl.protection.sdk.operation.ProtectionOperationGateway;
import com.github.sparkzxl.protection.sdk.operation.ProtectionWritePreparer;
import com.github.sparkzxl.protection.sdk.projection.ProtectedFieldProjection;
import com.github.sparkzxl.protection.sdk.projection.ProtectedFieldValueStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 批量字段转换器语义测试。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-14
 */
class ProtectionBulkFieldConverterTest {

    private static final String TENANT_ID = "tenant-a";
    private static final String OWNER_TYPE = "USER";
    private static final String FIELD_CODE = "PHONE";

    private final ProtectionDescriptor descriptor = new ProtectionDescriptor("user", "phoneNumber", OWNER_TYPE,
            FIELD_CODE, "USER_PROFILE_WRITE", "PHONE", "PHONE", "EXACT");
    private final ProtectionFieldTarget target =
            new ProtectionFieldTarget("user", OWNER_TYPE, descriptor);

    private FakeGateway businessGateway;
    private FakeProjectionStore projectionStore;
    private ObjectProvider<ProtectionWritePreparer> writePreparerProvider;
    private ObjectProvider<ProtectionOperationGateway> operationGatewayProvider;
    private ProtectionBulkFieldConverter converter;

    @SuppressWarnings("unchecked")
    @BeforeEach
    void setUp() {
        businessGateway = new FakeGateway();
        projectionStore = new FakeProjectionStore();
        writePreparerProvider = mock(ObjectProvider.class);
        operationGatewayProvider = mock(ObjectProvider.class);
        converter = new ProtectionBulkFieldConverter(writePreparerProvider, operationGatewayProvider, projectionStore);
    }

    @Test
    void encryptWritesCiphertextAndProjection() {
        businessGateway.values.put(1L, "13800000000");
        ProtectionWritePreparer preparer = mock(ProtectionWritePreparer.class);
        when(writePreparerProvider.getIfAvailable()).thenReturn(preparer);
        when(preparer.prepare(anyString(), org.mockito.ArgumentMatchers.eq(descriptor),
                org.mockito.ArgumentMatchers.eq("13800000000")))
                .thenReturn(prepared("adp:v1:cipher", "138****0000"));

        ProtectionBulkBatchOutcome outcome = converter.convertBatch(TENANT_ID, ProtectionBulkOperationType.ENCRYPT,
                target, Collections.singletonList(1L), businessGateway);

        assertThat(outcome.getSuccess()).isEqualTo(1);
        assertThat(outcome.blocking()).isFalse();
        assertThat(outcome.getNextCursorRecordId()).isEqualTo(1L);
        assertThat(businessGateway.values.get(1L)).isEqualTo("adp:v1:cipher");
        assertThat(projectionStore.replaced).containsExactly("1:" + FIELD_CODE);
        assertThat(projectionStore.deleted).isEmpty();
    }

    @Test
    void encryptSkipsAlreadyProtectedAndBlankValuesIdempotently() {
        businessGateway.values.put(1L, "adp:v1:existing");
        businessGateway.values.put(2L, "   ");

        ProtectionBulkBatchOutcome outcome = converter.convertBatch(TENANT_ID, ProtectionBulkOperationType.ENCRYPT,
                target, Arrays.asList(1L, 2L), businessGateway);

        assertThat(outcome.getSuccess()).isEqualTo(2);
        assertThat(outcome.blocking()).isFalse();
        assertThat(outcome.getNextCursorRecordId()).isEqualTo(2L);
        assertThat(businessGateway.written).isEmpty();
        assertThat(projectionStore.replaced).isEmpty();
    }

    @Test
    void encryptFailsClosedWhenEmbeddedDependencyIsMissing() {
        businessGateway.values.put(1L, "13800000000");
        when(writePreparerProvider.getIfAvailable()).thenReturn(null);

        ProtectionBulkBatchOutcome outcome = converter.convertBatch(TENANT_ID, ProtectionBulkOperationType.ENCRYPT,
                target, Arrays.asList(1L, 2L), businessGateway);

        assertThat(outcome.getFailure()).isEqualTo(1);
        assertThat(outcome.getFailureReasonCode()).isEqualTo("PROTECTION_PREPARE_REJECTED");
        assertThat(outcome.getNextCursorRecordId()).isZero();
        assertThat(businessGateway.written).isEmpty();
    }

    @Test
    void encryptStopsAtFirstRejectedRecord() {
        businessGateway.values.put(1L, "13800000000");
        businessGateway.values.put(2L, "13900000000");
        ProtectionWritePreparer preparer = mock(ProtectionWritePreparer.class);
        when(writePreparerProvider.getIfAvailable()).thenReturn(preparer);
        when(preparer.prepare(anyString(), org.mockito.ArgumentMatchers.eq(descriptor), anyString()))
                .thenThrow(new DataProtectionClientException("REMOTE", "PROTECT", "E500", "rejected", null));

        ProtectionBulkBatchOutcome outcome = converter.convertBatch(TENANT_ID, ProtectionBulkOperationType.ENCRYPT,
                target, Arrays.asList(1L, 2L), businessGateway);

        assertThat(outcome.getFailure()).isEqualTo(1);
        assertThat(outcome.getFailureReasonCode()).isEqualTo("PROTECTION_REJECTED");
        assertThat(outcome.getNextCursorRecordId()).isZero();
    }

    @Test
    void decryptWritesPlaintextAndDeletesProjection() {
        businessGateway.values.put(1L, "adp:v1:cipher");
        projectionStore.projections.add(projection(1L, "adp:v1:cipher"));
        ProtectionOperationGateway operationGateway = decryptResultGateway();
        when(operationGatewayProvider.getIfAvailable()).thenReturn(operationGateway);

        ProtectionBulkBatchOutcome outcome = converter.convertBatch(TENANT_ID, ProtectionBulkOperationType.DECRYPT,
                target, Collections.singletonList(1L), businessGateway);

        assertThat(outcome.getSuccess()).isEqualTo(1);
        assertThat(businessGateway.values.get(1L)).isEqualTo("13800000000");
        assertThat(projectionStore.deleted).containsExactly("1:" + FIELD_CODE);
    }

    @Test
    void decryptSkipsPlaintextWithoutProjection() {
        businessGateway.values.put(1L, "13800000000");

        ProtectionBulkBatchOutcome outcome = converter.convertBatch(TENANT_ID, ProtectionBulkOperationType.DECRYPT,
                target, Collections.singletonList(1L), businessGateway);

        assertThat(outcome.getSuccess()).isEqualTo(1);
        assertThat(outcome.blocking()).isFalse();
        assertThat(projectionStore.deleted).isEmpty();
    }

    @Test
    void decryptIsolatesOrphanCiphertextAndMissingCiphertext() {
        businessGateway.values.put(1L, "adp:v1:orphan");
        businessGateway.values.put(2L, "");
        projectionStore.projections.add(projection(2L, "adp:v1:cipher"));

        ProtectionBulkBatchOutcome orphan = converter.convertBatch(TENANT_ID, ProtectionBulkOperationType.DECRYPT,
                target, Collections.singletonList(1L), businessGateway);
        assertThat(orphan.getIsolation()).isEqualTo(1);
        assertThat(orphan.getFailureReasonCode()).isEqualTo("PROTECTION_ORPHAN_CIPHERTEXT");

        ProtectionBulkBatchOutcome missing = converter.convertBatch(TENANT_ID, ProtectionBulkOperationType.DECRYPT,
                target, Collections.singletonList(2L), businessGateway);
        assertThat(missing.getIsolation()).isEqualTo(1);
        assertThat(missing.getFailureReasonCode()).isEqualTo("PROTECTION_CIPHERTEXT_MISSING");
    }

    @Test
    void decryptFailureDoesNotWritePlaintext() {
        businessGateway.values.put(1L, "adp:v1:cipher");
        projectionStore.projections.add(projection(1L, "adp:v1:cipher"));
        ProtectionOperationGateway operationGateway = failingDecryptGateway();
        when(operationGatewayProvider.getIfAvailable()).thenReturn(operationGateway);

        ProtectionBulkBatchOutcome outcome = converter.convertBatch(TENANT_ID, ProtectionBulkOperationType.DECRYPT,
                target, Collections.singletonList(1L), businessGateway);

        assertThat(outcome.getFailure()).isEqualTo(1);
        assertThat(outcome.getFailureReasonCode()).isEqualTo("PROTECTION_DECRYPT_REJECTED");
        assertThat(businessGateway.values.get(1L)).isEqualTo("adp:v1:cipher");
        assertThat(projectionStore.deleted).isEmpty();
    }

    private PreparedProtection prepared(String ciphertext, String maskedValue) {
        return new PreparedProtection(descriptor, ciphertext, maskedValue, "eq-1", "p1", "v1", 3, 1, 1);
    }

    private ProtectionOperationGateway decryptResultGateway() {
        return new ProtectionOperationGateway() {
            @Override
            @SuppressWarnings("unchecked")
            public <R> R execute(ProtectionOperationCommand<R> command) {
                return (R) new DecryptResult("13800000000", "p1", "v1", 3);
            }
        };
    }

    private ProtectionOperationGateway failingDecryptGateway() {
        return new ProtectionOperationGateway() {
            @Override
            public <R> R execute(ProtectionOperationCommand<R> command) {
                throw new DataProtectionClientException("REMOTE", "DECRYPT", "E500", "rejected", null);
            }
        };
    }

    private ProtectedFieldProjection projection(Long ownerId, String maskedValue) {
        return new ProtectedFieldProjection(ownerId, FIELD_CODE, maskedValue, "eq-1", "p1", "v1", 3, 1, 1);
    }

    /**
     * 记录字段读写的最小业务行端口替身。
     */
    private static final class FakeGateway implements ProtectionBulkBusinessGateway {

        private final Map<Long, String> values = new LinkedHashMap<>();
        private final List<String> written = new ArrayList<>();

        @Override
        public boolean supports(String ownerType) {
            return OWNER_TYPE.equals(ownerType);
        }

        @Override
        public List<Long> nextOwnerIds(String ownerType, long cursorRecordId, int limit) {
            List<Long> ids = new ArrayList<>();
            for (Long id : values.keySet()) {
                if (id > cursorRecordId && ids.size() < limit) {
                    ids.add(id);
                }
            }
            return ids;
        }

        @Override
        public String readFieldValue(String ownerType, Long ownerId, String fieldCode) {
            return values.get(ownerId);
        }

        @Override
        public void writeFieldValue(String ownerType, Long ownerId, String fieldCode, String value) {
            values.put(ownerId, value);
            written.add(ownerId + ":" + fieldCode);
        }

        @Override
        public long countOwners(String ownerType) {
            return values.size();
        }

        @Override
        public long countProtectedFieldOwners(String ownerType, String fieldCode, String envelopePrefix) {
            return values.values().stream().filter(value -> value != null && value.startsWith(envelopePrefix)).count();
        }

        @Override
        public long countPlainFieldOwners(String ownerType, String fieldCode, String envelopePrefix) {
            return values.values().stream()
                    .filter(value -> value != null && !value.isEmpty() && !value.startsWith(envelopePrefix)).count();
        }
    }

    /**
     * 只记录投影替换与删除的最小投影存储替身。
     */
    private static final class FakeProjectionStore implements ProtectedFieldValueStore {

        private final List<ProtectedFieldProjection> projections = new ArrayList<>();
        private final List<String> replaced = new ArrayList<>();
        private final List<String> deleted = new ArrayList<>();

        @Override
        public List<ProtectedFieldProjection> find(String tenantId, String ownerType, Long ownerId) {
            List<ProtectedFieldProjection> matches = new ArrayList<>();
            for (ProtectedFieldProjection projection : projections) {
                if (ownerId.equals(projection.getOwnerId())) {
                    matches.add(projection);
                }
            }
            return matches;
        }

        @Override
        public List<ProtectedFieldProjection> find(String tenantId, String ownerType, java.util.Collection<Long> ownerIds) {
            return Collections.emptyList();
        }

        @Override
        public void replace(String tenantId, String ownerType, Long ownerId, PreparedProtection prepared) {
            replaced.add(ownerId + ":" + prepared.getDescriptor().getFieldCode());
        }

        @Override
        public void delete(String tenantId, String ownerType, Long ownerId, Set<String> fieldCodes) {
            deleted.add(ownerId + ":" + String.join(",", fieldCodes));
        }
    }
}
