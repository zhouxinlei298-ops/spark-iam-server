package com.github.sparkzxl.oauth.protection.application.service;

import java.util.Collections;
import java.util.List;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionBulkBatchOutcome;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionFieldTarget;
import com.github.sparkzxl.oauth.protection.application.port.ProtectionBulkBusinessGateway;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectionBulkOperationType;
import com.github.sparkzxl.protection.api.model.DecryptResult;
import com.github.sparkzxl.protection.sdk.descriptor.ProtectionDescriptor;
import com.github.sparkzxl.protection.sdk.exception.DataProtectionClientException;
import com.github.sparkzxl.protection.sdk.exception.ProtectionPreparationException;
import com.github.sparkzxl.protection.sdk.operation.PreparedProtection;
import com.github.sparkzxl.protection.sdk.operation.ProtectionOperationGateway;
import com.github.sparkzxl.protection.sdk.operation.ProtectionOperations;
import com.github.sparkzxl.protection.sdk.operation.ProtectionWritePreparer;
import com.github.sparkzxl.protection.sdk.projection.ProtectedFieldProjection;
import com.github.sparkzxl.protection.sdk.projection.ProtectedFieldValueStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/**
 * 批量治理任务的单字段转换器。
 *
 * <p>转换在调用方事务内逐条执行：一键加密读取业务明文、调用 Embedded 保护、写回业务密文并替换保护投影；
 * 一键解密读取投影元数据和业务密文、受控解密、写回业务明文并删除对应投影。业务写入、投影变更与任务字段游标
 * 由调用方在同一事务提交或回滚。</p>
 *
 * <p>记录形态判断以保护投影为准：存在投影即视为受保护形态，缺失投影即视为明文形态。形态与投影不一致时按
 * 隔离事实记录并停止批次；不写入异常堆栈，也不保存明文、密文或掩码到任务事实。</p>
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-14
 */
@Component
public class ProtectionBulkFieldConverter {

    private static final Logger LOGGER = LoggerFactory.getLogger(ProtectionBulkFieldConverter.class);

    /** Embedded 保护信封前缀，用于识别业务列中的受保护形态。 */
    public static final String ADP_ENVELOPE_PREFIX = "adp:v1:";

    private static final String PROTECTION_BULK_DECRYPT = "PROTECTION_BULK_DECRYPT";
    private static final String REASON_PROTECTION_REJECTED = "PROTECTION_REJECTED";
    private static final String REASON_PREPARE_REJECTED = "PROTECTION_PREPARE_REJECTED";
    private static final String REASON_DECRYPT_REJECTED = "PROTECTION_DECRYPT_REJECTED";
    private static final String REASON_CONVERSION_FAILED = "PROTECTION_CONVERSION_FAILED";
    private static final String REASON_CIPHERTEXT_MISSING = "PROTECTION_CIPHERTEXT_MISSING";
    private static final String REASON_ORPHAN_CIPHERTEXT = "PROTECTION_ORPHAN_CIPHERTEXT";

    private final ObjectProvider<ProtectionWritePreparer> writePreparerProvider;
    private final ObjectProvider<ProtectionOperationGateway> operationGatewayProvider;
    private final ProtectedFieldValueStore projectionStore;

    /**
     * 创建批量字段转换器。
     *
     * @param writePreparerProvider     SDK 保护准备器，DIRECT 部署下可能缺失
     * @param operationGatewayProvider  SDK 组合操作网关，DIRECT 部署下可能缺失
     * @param projectionStore          保护投影存储
     */
    public ProtectionBulkFieldConverter(ObjectProvider<ProtectionWritePreparer> writePreparerProvider,
                                        ObjectProvider<ProtectionOperationGateway> operationGatewayProvider,
                                        ProtectedFieldValueStore projectionStore) {
        this.writePreparerProvider = writePreparerProvider;
        this.operationGatewayProvider = operationGatewayProvider;
        this.projectionStore = projectionStore;
    }

    /**
     * 转换一个批次。
     *
     * @param tenantId      任务所属租户
     * @param operationType 加密或解密
     * @param target        字段执行目标
     * @param ownerIds      本批主体 ID，按升序排列
     * @param gateway       宿主业务行访问端口
     * @return 批次转换结果，出现阻塞事实时游标停在上一条成功记录
     */
    public ProtectionBulkBatchOutcome convertBatch(String tenantId, ProtectionBulkOperationType operationType,
                                                   ProtectionFieldTarget target, List<Long> ownerIds,
                                                   ProtectionBulkBusinessGateway gateway) {
        int processed = 0;
        int success = 0;
        long cursor = 0L;
        for (Long ownerId : ownerIds) {
            if (ownerId == null) {
                return outcome(processed, success, 1, 0, cursor, REASON_CONVERSION_FAILED);
            }
            processed++;
            String failureReason;
            try {
                failureReason = operationType == ProtectionBulkOperationType.ENCRYPT
                        ? encryptRecord(tenantId, target, ownerId, gateway)
                        : decryptRecord(tenantId, target, ownerId, gateway);
            } catch (DataProtectionClientException exception) {
                failureReason = operationType == ProtectionBulkOperationType.ENCRYPT
                        ? REASON_PROTECTION_REJECTED : REASON_DECRYPT_REJECTED;
            } catch (ProtectionPreparationException exception) {
                failureReason = REASON_PREPARE_REJECTED;
            } catch (RuntimeException exception) {
                failureReason = REASON_CONVERSION_FAILED;
            }
            if (failureReason != null) {
                LOGGER.warn("protection bulk conversion stopped: task field={} owner={} reason={}",
                        ProtectionFieldTarget.key(target.getOwnerType(), target.getDescriptor().getFieldCode()),
                        ownerId, failureReason);
                boolean isolated = REASON_CIPHERTEXT_MISSING.equals(failureReason)
                        || REASON_ORPHAN_CIPHERTEXT.equals(failureReason);
                return outcome(processed, success, isolated ? 0 : 1, isolated ? 1 : 0, cursor, failureReason);
            }
            success++;
            cursor = ownerId;
        }
        return outcome(processed, success, 0, 0, cursor, null);
    }

    private String encryptRecord(String tenantId, ProtectionFieldTarget target, Long ownerId,
                                 ProtectionBulkBusinessGateway gateway) {
        String current = gateway.readFieldValue(target.getOwnerType(), ownerId, target.getDescriptor().getFieldCode());
        if (StringUtils.isBlank(current)) {
            return null;
        }
        if (current.startsWith(ADP_ENVELOPE_PREFIX)) {
            // 业务列与投影同事务写入，密文形态即为已完成形态；重跑幂等跳过。
            return null;
        }
        ProtectionWritePreparer writePreparer = writePreparerProvider.getIfAvailable();
        if (writePreparer == null) {
            throw new ProtectionPreparationException("embedded protection dependency is missing");
        }
        PreparedProtection prepared = writePreparer.prepare(String.valueOf(ownerId), target.getDescriptor(), current);
        gateway.writeFieldValue(target.getOwnerType(), ownerId, target.getDescriptor().getFieldCode(),
                prepared.getCiphertext());
        projectionStore.replace(tenantId, target.getOwnerType(), ownerId, prepared);
        return null;
    }

    private String decryptRecord(String tenantId, ProtectionFieldTarget target, Long ownerId,
                                 ProtectionBulkBusinessGateway gateway) {
        ProtectedFieldProjection projection = findProjection(tenantId, target, ownerId);
        String current = gateway.readFieldValue(target.getOwnerType(), ownerId, target.getDescriptor().getFieldCode());
        if (projection == null) {
            if (!StringUtils.isBlank(current) && current.startsWith(ADP_ENVELOPE_PREFIX)) {
                return REASON_ORPHAN_CIPHERTEXT;
            }
            // 业务列已是明文且没有投影：解密目标形态，重跑幂等跳过。
            return null;
        }
        if (StringUtils.isBlank(current)) {
            return REASON_CIPHERTEXT_MISSING;
        }
        ProtectionOperationGateway operationGateway = operationGatewayProvider.getIfAvailable();
        if (operationGateway == null) {
            throw new ProtectionPreparationException("embedded protection dependency is missing");
        }
        DecryptResult result = operationGateway.execute(ProtectionOperations.decrypt(bulkDecryptDescriptor(target), current,
                projection.getProviderId(), projection.getProviderVersion(), projection.getKeyVersion(),
                PROTECTION_BULK_DECRYPT));
        if (result == null || result.getPlaintext() == null) {
            return REASON_DECRYPT_REJECTED;
        }
        gateway.writeFieldValue(target.getOwnerType(), ownerId, target.getDescriptor().getFieldCode(),
                result.getPlaintext());
        projectionStore.delete(tenantId, target.getOwnerType(), ownerId,
                Collections.singleton(target.getDescriptor().getFieldCode()));
        return null;
    }

    private ProtectionDescriptor bulkDecryptDescriptor(ProtectionFieldTarget target) {
        ProtectionDescriptor descriptor = target.getDescriptor();
        return new ProtectionDescriptor(descriptor.getEntityName(), descriptor.getFieldName(),
                descriptor.getOwnerType(), descriptor.getFieldCode(), PROTECTION_BULK_DECRYPT,
                descriptor.getNormalizer(), descriptor.getMaskRule(), descriptor.getIndexType());
    }

    private ProtectedFieldProjection findProjection(String tenantId, ProtectionFieldTarget target, Long ownerId) {
        List<ProtectedFieldProjection> projections = projectionStore.find(tenantId, target.getOwnerType(), ownerId);
        if (projections == null) {
            return null;
        }
        for (ProtectedFieldProjection projection : projections) {
            if (projection != null && target.getDescriptor().getFieldCode().equals(projection.getFieldCode())) {
                return projection;
            }
        }
        return null;
    }

    private ProtectionBulkBatchOutcome outcome(int processed, int success, int failure, int isolation,
                                               long cursor, String reasonCode) {
        return new ProtectionBulkBatchOutcome(processed, success, failure, isolation, cursor, reasonCode);
    }
}
