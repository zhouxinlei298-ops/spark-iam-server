package org.apollo.oauth.administration.protection.application.service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.apollo.oauth.administration.protection.application.model.HistoricalProtectedFieldMigrationBatchResult;
import org.apollo.oauth.administration.protection.application.model.HistoricalProtectedFieldMigrationCycleResult;
import org.apollo.oauth.administration.protection.application.port.HistoricalProtectedFieldMigrationAdapter;
import org.apollo.oauth.administration.protection.application.port.LegacyProtectedValueDecryptor;
import org.apollo.oauth.administration.protection.application.port.LegacyProtectedValueDecryptorResolver;
import org.apollo.oauth.protection.migration.failure.repository.HistoricalProtectedFieldMigrationFailureRepository;
import org.apollo.oauth.protection.migration.lock.repository.HistoricalProtectedFieldMigrationLockRepository;
import org.apollo.oauth.administration.protection.infrastructure.config.HistoricalProtectedFieldMigrationProperties;
import org.apollo.protection.sdk.descriptor.ProtectionDescriptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * <p>
 * 历史受保护字段迁移协调器
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-12 10:35:00
 */
@Service
public class HistoricalProtectedFieldMigrationCoordinator {

    private static final String LOCK_NAME = "spark-iam-server:historical-protected-field-migration";

    private final HistoricalProtectedFieldMigrationProperties properties;
    private final ProtectionDescriptorRegistry descriptorRegistry;
    private final LegacyProtectedValueDecryptorResolver decryptorResolver;
    private final List<HistoricalProtectedFieldMigrationAdapter> adapters;
    private final HistoricalProtectedFieldMigrationLockRepository lockRepository;
    private final HistoricalProtectedFieldMigrationFailureRepository failureRepository;
    private final String lockOwner;

    /**
     * 创建历史受保护字段迁移协调器
     *
     * @param properties         迁移配置
     * @param descriptorRegistry 保护字段描述符注册表
     * @param decryptorResolver  历史值解密器解析端口
     * @param adapters           历史字段迁移适配器
     * @param lockRepository     lockRepository参数
     * @param failureRepository  失败Repository参数
     */
    @Autowired
    public HistoricalProtectedFieldMigrationCoordinator(HistoricalProtectedFieldMigrationProperties properties,
                                                        ProtectionDescriptorRegistry descriptorRegistry,
                                                        LegacyProtectedValueDecryptorResolver decryptorResolver,
                                                        List<HistoricalProtectedFieldMigrationAdapter> adapters,
                                                        HistoricalProtectedFieldMigrationLockRepository lockRepository,
                                                        HistoricalProtectedFieldMigrationFailureRepository failureRepository) {
        this.properties = properties;
        this.descriptorRegistry = descriptorRegistry;
        this.decryptorResolver = decryptorResolver;
        this.adapters = adapters;
        this.lockRepository = lockRepository;
        this.failureRepository = failureRepository;
        this.lockOwner = UUID.randomUUID().toString();
    }

    /**
     * 执行一次历史字段迁移
     *
     * @return 处理结果
     * @throws IllegalStateException 迁移配置或适配器不完整时抛出
     */
    public HistoricalProtectedFieldMigrationCycleResult executeCycle() {
        validateConfiguration();
        if (!lockRepository.tryAcquire(LOCK_NAME, lockOwner, properties.getLockLeaseMillis())) {
            return HistoricalProtectedFieldMigrationCycleResult.lockBusy();
        }
        try {
            List<HistoricalProtectedFieldMigrationCycleResult.FieldResult> results = new ArrayList<>();
            long deadlineNanos = System.nanoTime()
                    + TimeUnit.MILLISECONDS.toNanos(properties.getCycleTimeBudgetMillis());
            for (ProtectionDescriptor descriptor : orderedDescriptors()) {
                if (System.nanoTime() >= deadlineNanos) {
                    break;
                }
                results.add(migrateField(descriptor, deadlineNanos));
            }
            return new HistoricalProtectedFieldMigrationCycleResult(true, results);
        } finally {
            lockRepository.release(LOCK_NAME, lockOwner);
        }
    }

    private List<ProtectionDescriptor> orderedDescriptors() {
        List<ProtectionDescriptor> ordered = new ArrayList<>(descriptorRegistry.all());
        ordered.sort(Comparator.comparing(ProtectionDescriptor::getOwnerType)
                .thenComparing(ProtectionDescriptor::getFieldCode));
        return ordered;
    }

    private HistoricalProtectedFieldMigrationCycleResult.FieldResult migrateField(ProtectionDescriptor descriptor,
                                                                                  long deadlineNanos) {
        int batches = 0;
        int scanned = 0;
        int migrated = 0;
        int skipped = 0;
        int alreadyHandled = 0;
        int alreadyProtected = 0;
        int blankNormalized = 0;
        int noMigrationRequired = 0;
        int isolated = 0;
        boolean exhausted = false;
        try {
            LegacyProtectedValueDecryptor decryptor = decryptorResolver.require(descriptor);
            HistoricalProtectedFieldMigrationAdapter adapter = requireAdapter(descriptor);
            for (int index = 0; index < properties.getMaxBatchesPerFieldPerCycle(); index++) {
                if (System.nanoTime() >= deadlineNanos) {
                    break;
                }
                HistoricalProtectedFieldMigrationBatchResult result =
                        adapter.migrateOneBatch(descriptor, decryptor, properties.getBatchSize());
                batches++;
                scanned += result.getScanned();
                migrated += result.getMigrated();
                skipped += result.getSkippedConcurrentChange();
                alreadyHandled += result.getAlreadyHandled();
                alreadyProtected += result.getAlreadyProtected();
                blankNormalized += result.getBlankNormalized();
                noMigrationRequired += result.getNoMigrationRequired();
                isolated += result.getIsolated();
                exhausted = result.isExhausted();
                if (exhausted) {
                    break;
                }
            }
            failureRepository.resolve(descriptor.getOwnerType(), descriptor.getFieldCode());
            return fieldResult(descriptor, batches, scanned, migrated, skipped, alreadyHandled, alreadyProtected,
                    blankNormalized, noMigrationRequired, isolated, exhausted, false);
        } catch (RuntimeException ignored) {
            failureRepository.recordFailure(descriptor.getOwnerType(), descriptor.getFieldCode());
            return fieldResult(descriptor, batches, scanned, migrated, skipped, alreadyHandled, alreadyProtected,
                    blankNormalized, noMigrationRequired, isolated, exhausted, true);
        }
    }

    private HistoricalProtectedFieldMigrationCycleResult.FieldResult fieldResult(ProtectionDescriptor descriptor,
                                                                                 int batches, int scanned, int migrated, int skipped, int alreadyHandled, int alreadyProtected,
                                                                                 int blankNormalized, int noMigrationRequired, int isolated, boolean exhausted, boolean failed) {
        return new HistoricalProtectedFieldMigrationCycleResult.FieldResult(descriptor.getOwnerType(),
                descriptor.getFieldCode(), batches, scanned, migrated, skipped, alreadyHandled, alreadyProtected,
                blankNormalized, noMigrationRequired, isolated, exhausted, failed);
    }

    private HistoricalProtectedFieldMigrationAdapter requireAdapter(ProtectionDescriptor descriptor) {
        HistoricalProtectedFieldMigrationAdapter found = null;
        for (HistoricalProtectedFieldMigrationAdapter adapter : adapters) {
            if (adapter != null && adapter.supports(descriptor)) {
                if (found != null) {
                    throw new IllegalStateException("multiple historical migration adapters match a protected field");
                }
                found = adapter;
            }
        }
        if (found == null) {
            throw new IllegalStateException("historical migration adapter is missing for a protected field");
        }
        return found;
    }

    private void validateConfiguration() {
        if (properties.getBatchSize() < 1 || properties.getBatchSize() > 500) {
            throw new IllegalStateException("historical migration batch size must be between 1 and 500");
        }
        if (properties.getMaxBatchesPerFieldPerCycle() < 1) {
            throw new IllegalStateException("historical migration batch count must be positive");
        }
        if (properties.getCycleTimeBudgetMillis() < 1) {
            throw new IllegalStateException("historical migration cycle budget must be positive");
        }
        if (properties.getLockLeaseMillis() <= properties.getCycleTimeBudgetMillis()) {
            throw new IllegalStateException("historical migration lock lease must exceed cycle budget");
        }
    }
}
