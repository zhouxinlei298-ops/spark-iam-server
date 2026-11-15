package com.github.sparkzxl.oauth.protection.application.service;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionBulkBatchOutcome;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionBulkTaskLease;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionFieldTarget;
import com.github.sparkzxl.oauth.protection.application.port.ProtectionBulkBusinessGateway;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectedEntityCatalog;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectedEntityDescriptor;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectionBulkOperationType;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectionBulkTaskStatus;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectionDataState;
import com.github.sparkzxl.oauth.protection.domain.repository.ProtectedFieldBulkTaskFieldRepository;
import com.github.sparkzxl.oauth.protection.domain.repository.ProtectedFieldBulkTaskRepository;
import com.github.sparkzxl.oauth.protection.infrastructure.config.DataProtectionAdapterProperties;
import com.github.sparkzxl.oauth.protection.infrastructure.entity.ProtectedFieldBulkTask;
import com.github.sparkzxl.oauth.protection.infrastructure.entity.ProtectedFieldBulkTaskField;
import com.github.sparkzxl.protection.sdk.descriptor.ProtectionDescriptor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 批量治理任务调度执行器。
 *
 * <p>调度语义固定为“非阻塞数据库租约认领 + 批次边界协作式暂停/取消”：认领超时为 0，认领失败立即结束本轮，
 * 批处理期间不持有长事务和行锁，只依据任务行的执行实例与租约令牌续期。每批次的业务列变更、保护投影变更和
 * 任务字段游标在同一事务提交或回滚，游标与计数只以明细事实为准，任务汇总由明细重算修正。</p>
 *
 * <p>该执行器不叠加 {@code LockTemplate} 等分布式锁，也不依赖 Quartz/XXL-Job；入口轮询、租户上下文绑定和
 * 业务行访问由 authorization-server 提供。</p>
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-14
 */
@Component
public class ProtectionBulkTaskExecutionService {

    private static final Logger LOGGER = LoggerFactory.getLogger(ProtectionBulkTaskExecutionService.class);

    private static final String REASON_TARGET_UNSUPPORTED = "PROTECTION_TARGET_UNSUPPORTED";
    private static final String REASON_PROGRESS_CONFLICT = "PROTECTION_PROGRESS_CONFLICT";
    private static final String REASON_VERIFICATION_FAILED = "PROTECTION_VERIFICATION_FAILED";
    private static final String REASON_VERIFICATION_ERROR = "PROTECTION_VERIFICATION_ERROR";

    private final ProtectedFieldBulkTaskRepository taskRepository;
    private final ProtectedFieldBulkTaskFieldRepository fieldRepository;
    private final ProtectionBulkBusinessGateway businessGateway;
    private final ProtectionBulkFieldConverter fieldConverter;
    private final ProtectionDataStateScanner dataStateScanner;
    private final DataProtectionAdapterProperties properties;
    private final TransactionTemplate transactionTemplate;
    private final Map<String, ProtectionFieldTarget> fieldTargets;

    /**
     * 创建批量任务调度执行器。
     *
     * @param taskRepository            任务仓储
     * @param fieldRepository           字段进度仓储
     * @param catalog                   保护实体目录
     * @param businessGateway           宿主业务行访问端口
     * @param fieldConverter            单字段转换器
     * @param properties                适配配置
     * @param transactionManagerProvider 平台事务管理器，缺失时不开启编程式事务
     * @param dataStateScanner          批量转换后的真实数据状态扫描器
     */
    public ProtectionBulkTaskExecutionService(ProtectedFieldBulkTaskRepository taskRepository,
                                              ProtectedFieldBulkTaskFieldRepository fieldRepository,
                                              ProtectedEntityCatalog catalog,
                                              ProtectionBulkBusinessGateway businessGateway,
                                              ProtectionBulkFieldConverter fieldConverter,
                                              DataProtectionAdapterProperties properties,
                                              ObjectProvider<PlatformTransactionManager> transactionManagerProvider,
                                              ProtectionDataStateScanner dataStateScanner) {
        this.taskRepository = taskRepository;
        this.fieldRepository = fieldRepository;
        this.businessGateway = businessGateway;
        this.fieldConverter = fieldConverter;
        this.dataStateScanner = dataStateScanner;
        this.properties = properties;
        PlatformTransactionManager transactionManager = transactionManagerProvider == null
                ? null : transactionManagerProvider.getIfAvailable();
        this.transactionTemplate = transactionManager == null ? null : new TransactionTemplate(transactionManager);
        this.fieldTargets = indexTargets(catalog);
    }

    /**
     * 非阻塞认领一个可恢复任务。
     *
     * @param ownerInstance 当前执行实例
     * @return 认领成功时返回租约，本轮无可认领任务时返回 null
     */
    public ProtectionBulkTaskLease claimNext(String ownerInstance) {
        if (StringUtils.isBlank(ownerInstance)) {
            throw new IllegalArgumentException("protection bulk task owner instance is required");
        }
        DataProtectionAdapterProperties.BulkTask bulkTask = properties.getBulkTask();
        List<ProtectedFieldBulkTask> candidates =
                taskRepository.listRecoverable(LocalDateTime.now(), bulkTask.getRecoverableLimit());
        for (ProtectedFieldBulkTask candidate : candidates) {
            String lockToken = UUID.randomUUID().toString();
            LocalDateTime leaseUntil = LocalDateTime.now().plusNanos(bulkTask.getLeaseMillis() * 1_000_000L);
            if (taskRepository.claim(candidate.getTaskId(), ownerInstance, lockToken, leaseUntil)) {
                return new ProtectionBulkTaskLease(candidate.getTaskId(), candidate.getScopeId(),
                        ProtectionBulkOperationType.fromCode(candidate.getOperationType()), ownerInstance, lockToken);
            }
        }
        return null;
    }

    /**
     * 执行已认领任务，直到暂停、取消、失败、待切换或本轮批次预算耗尽。
     *
     * @param lease 任务租约
     * @return 本次调度结束后的任务状态；租约为空或任务不存在时返回 null
     */
    public ProtectionBulkTaskStatus executeClaimed(ProtectionBulkTaskLease lease) {
        if (lease == null) {
            return null;
        }
        DataProtectionAdapterProperties.BulkTask bulkTask = properties.getBulkTask();
        ProtectedFieldBulkTask task = taskRepository.findByTaskId(lease.getTaskId());
        if (task == null) {
            return null;
        }
        if (!isLeaseHolder(task, lease)) {
            return ProtectionBulkTaskStatus.fromCode(task.getStatus());
        }
        ProtectionBulkTaskStatus currentStatus = ProtectionBulkTaskStatus.fromCode(task.getStatus());
        List<ProtectedFieldBulkTaskField> fields = fieldRepository.listByTaskId(lease.getTaskId());
        boolean allFieldsCompleted = !fields.isEmpty() && fields.stream()
                .allMatch(field -> Boolean.TRUE.equals(field.getCompleted()));
        if (ProtectionBulkTaskStatus.VERIFYING == currentStatus
                || (ProtectionBulkTaskStatus.RUNNING == currentStatus && allFieldsCompleted)) {
            return verifyRun(lease);
        }
        int batches = 0;
        try {
            for (ProtectedFieldBulkTaskField field : fields) {
                if (Boolean.TRUE.equals(field.getCompleted())) {
                    continue;
                }
                FieldRunOutcome outcome = runField(lease, field, bulkTask, batches);
                batches = outcome.getBatches();
                if (outcome.isAborted()) {
                    // 租约已不属于当前实例：立即停止，不推进游标、不处理后续字段。
                    return ProtectionBulkTaskStatus.RUNNING;
                }
                if (outcome.getTerminalStatus() != null) {
                    return outcome.getTerminalStatus();
                }
                if (batches >= bulkTask.getMaxBatchesPerRun()) {
                    break;
                }
            }
            return finishRun(lease);
        } catch (RuntimeException exception) {
            LOGGER.error("protection bulk task execution failed: taskId={} reason={}",
                    lease.getTaskId(), exception.getMessage());
            terminate(lease, ProtectionBulkTaskStatus.FAILED.getCode());
            return ProtectionBulkTaskStatus.FAILED;
        }
    }

    private FieldRunOutcome runField(ProtectionBulkTaskLease lease, ProtectedFieldBulkTaskField field,
                                     DataProtectionAdapterProperties.BulkTask bulkTask, int batches) {
        String ownerType = field.getOwnerType();
        String fieldCode = field.getFieldCode();
        ProtectionFieldTarget target = fieldTargets.get(ProtectionFieldTarget.key(ownerType, fieldCode));
        if (target == null || !businessGateway.supports(ownerType)) {
            LOGGER.error("protection bulk task target is unsupported: taskId={} ownerType={} fieldCode={}",
                    lease.getTaskId(), ownerType, fieldCode);
            markFieldInvalid(lease, field);
            return new FieldRunOutcome(batches, terminate(lease, ProtectionBulkTaskStatus.FAILED.getCode()));
        }
        long cursor = field.getCursorRecordId() == null ? 0L : field.getCursorRecordId();
        int[] version = {field.getVersion() == null ? 0 : field.getVersion()};
        long processed = value(field.getProcessedCount());
        long success = value(field.getSuccessCount());
        long failure = value(field.getFailureCount());
        long isolation = value(field.getIsolationCount());
        String batchToken = field.getBatchToken();
        int executed = batches;
        String fieldKey = ProtectionFieldTarget.key(ownerType, fieldCode);
        while (true) {
            ProtectionBulkTaskStatus boundary = boundaryStatus(lease);
            if (boundary == null) {
                return new FieldRunOutcome(executed, ProtectionBulkTaskStatus.RUNNING, true);
            }
            if (boundary == ProtectionBulkTaskStatus.CANCELLED) {
                return new FieldRunOutcome(executed,
                        terminate(lease, ProtectionBulkTaskStatus.CANCELLED.getCode()));
            }
            if (boundary == ProtectionBulkTaskStatus.PAUSED) {
                taskRepository.releaseLease(lease.getTaskId(), lease.getOwnerInstance(), lease.getLockToken(),
                        ProtectionBulkTaskStatus.PAUSED.getCode());
                return new FieldRunOutcome(executed, ProtectionBulkTaskStatus.PAUSED);
            }
            if (!renewLease(lease, bulkTask)) {
                // 续期失败：批次事务尚未开始，旧实例不得继续开启新批次。
                return new FieldRunOutcome(executed, ProtectionBulkTaskStatus.RUNNING);
            }
            List<Long> ownerIds = businessGateway.nextOwnerIds(ownerType, cursor, bulkTask.getBatchSize());
            if (ownerIds == null || ownerIds.isEmpty()) {
                final String completedCursorToken = batchToken;
                final long completedCursor = cursor;
                final long completedProcessed = processed;
                final long completedSuccess = success;
                final long completedFailure = failure;
                final long completedIsolation = isolation;
                boolean completed = inTransaction(() -> fieldRepository.updateProgress(lease.getTaskId(), ownerType,
                        fieldCode, version[0], completedCursor, completedCursorToken, true, targetState(lease).name(),
                        completedProcessed, completedSuccess, completedFailure, completedIsolation));
                if (!completed) {
                    throw new IllegalStateException(REASON_PROGRESS_CONFLICT);
                }
                return new FieldRunOutcome(executed, null);
            }
            final long expectedCursor = cursor;
            final int expectedVersion = version[0];
            final long currentProcessed = processed;
            final long currentSuccess = success;
            final long currentFailure = failure;
            final long currentIsolation = isolation;
            final ProtectionBulkBatchOutcome[] outcomeHolder = new ProtectionBulkBatchOutcome[1];
            String nextBatchToken = UUID.randomUUID().toString();
            inTransaction(() -> {
                ProtectionBulkBatchOutcome outcome = fieldConverter.convertBatch(lease.getScopeId(),
                        lease.getOperationType(), target, ownerIds, businessGateway);
                ProtectionDataState state = outcome.blocking()
                        ? ProtectionDataState.INVALID : targetState(lease);
                boolean advanced = fieldRepository.updateProgress(lease.getTaskId(), ownerType, fieldCode,
                        expectedVersion, outcome.getNextCursorRecordId(), nextBatchToken, false, state.name(),
                        currentProcessed + outcome.getProcessed(), currentSuccess + outcome.getSuccess(),
                        currentFailure + outcome.getFailure(), currentIsolation + outcome.getIsolation());
                if (!advanced) {
                    throw new IllegalStateException(REASON_PROGRESS_CONFLICT);
                }
                outcomeHolder[0] = outcome;
                return null;
            });
            ProtectionBulkBatchOutcome outcome = outcomeHolder[0];
            executed++;
            version[0] = expectedVersion + 1;
            batchToken = nextBatchToken;
            processed = currentProcessed + outcome.getProcessed();
            success = currentSuccess + outcome.getSuccess();
            failure = currentFailure + outcome.getFailure();
            isolation = currentIsolation + outcome.getIsolation();
            cursor = outcome.getNextCursorRecordId();
            if (outcome.blocking()) {
                LOGGER.error("protection bulk batch stopped: taskId={} field={} owner={} reason={}",
                        lease.getTaskId(), fieldKey, cursor, outcome.getFailureReasonCode());
                return new FieldRunOutcome(executed,
                        terminate(lease, ProtectionBulkTaskStatus.FAILED.getCode()));
            }
            if (executed >= bulkTask.getMaxBatchesPerRun()) {
                return new FieldRunOutcome(executed, null);
            }
            if (outcome.getNextCursorRecordId() == expectedCursor) {
                // 批次没有推进游标：停止，避免同一游标空转。
                return new FieldRunOutcome(executed, null);
            }
        }
    }

    private ProtectionBulkTaskStatus finishRun(ProtectionBulkTaskLease lease) {
        List<ProtectedFieldBulkTaskField> fields = fieldRepository.listByTaskId(lease.getTaskId());
        long total = 0L;
        long success = 0L;
        long failure = 0L;
        long isolation = 0L;
        boolean allCompleted = true;
        for (ProtectedFieldBulkTaskField field : fields) {
            total += value(field.getProcessedCount());
            success += value(field.getSuccessCount());
            failure += value(field.getFailureCount());
            isolation += value(field.getIsolationCount());
            if (!Boolean.TRUE.equals(field.getCompleted())) {
                allCompleted = false;
            }
        }
        if (!allCompleted) {
            taskRepository.updateSummary(lease.getTaskId(), total, success, failure, isolation, null);
            taskRepository.releaseLease(lease.getTaskId(), lease.getOwnerInstance(), lease.getLockToken(),
                    ProtectionBulkTaskStatus.RUNNING.getCode());
            return ProtectionBulkTaskStatus.RUNNING;
        }
        taskRepository.updateSummary(lease.getTaskId(), total, success, failure, isolation, LocalDateTime.now());
        taskRepository.releaseLease(lease.getTaskId(), lease.getOwnerInstance(), lease.getLockToken(),
                ProtectionBulkTaskStatus.VERIFYING.getCode());
        return ProtectionBulkTaskStatus.VERIFYING;
    }

    private ProtectionBulkTaskStatus verifyRun(ProtectionBulkTaskLease lease) {
        List<ProtectedFieldBulkTaskField> fields = fieldRepository.listByTaskId(lease.getTaskId());
        for (ProtectedFieldBulkTaskField field : fields) {
            if (!Boolean.TRUE.equals(field.getCompleted())) {
                taskRepository.releaseLease(lease.getTaskId(), lease.getOwnerInstance(), lease.getLockToken(),
                        ProtectionBulkTaskStatus.RUNNING.getCode());
                return ProtectionBulkTaskStatus.RUNNING;
            }
            if (hasExecutionFailure(field)) {
                markVerificationFailure(lease, field, REASON_VERIFICATION_FAILED);
                return terminate(lease, ProtectionBulkTaskStatus.FAILED.getCode());
            }
            try {
                if (!dataStateScanner.isTargetState(lease.getScopeId(), field.getOwnerType(),
                        field.getFieldCode(), targetState(lease))) {
                    markVerificationFailure(lease, field, REASON_VERIFICATION_FAILED);
                    return terminate(lease, ProtectionBulkTaskStatus.FAILED.getCode());
                }
            } catch (RuntimeException exception) {
                LOGGER.warn("protection bulk task verification failed: taskId={} ownerType={} fieldCode={} reason={}",
                        lease.getTaskId(), field.getOwnerType(), field.getFieldCode(), exception.getMessage());
                markVerificationFailure(lease, field, REASON_VERIFICATION_ERROR);
                return terminate(lease, ProtectionBulkTaskStatus.FAILED.getCode());
            }
        }
        taskRepository.releaseLease(lease.getTaskId(), lease.getOwnerInstance(), lease.getLockToken(),
                ProtectionBulkTaskStatus.READY_TO_SWITCH.getCode());
        return ProtectionBulkTaskStatus.READY_TO_SWITCH;
    }

    private boolean hasExecutionFailure(ProtectedFieldBulkTaskField field) {
        return ProtectionDataState.INVALID == ProtectionDataState.from(field.getDataState())
                || value(field.getFailureCount()) > 0L || value(field.getIsolationCount()) > 0L;
    }

    private void markVerificationFailure(ProtectionBulkTaskLease lease, ProtectedFieldBulkTaskField field,
                                         String reasonCode) {
        if (!fieldRepository.markVerificationFailure(lease.getTaskId(), field.getOwnerType(),
                field.getFieldCode(), field.getVersion() == null ? 0 : field.getVersion(), reasonCode)) {
            throw new IllegalStateException(REASON_PROGRESS_CONFLICT);
        }
    }

    private void markFieldInvalid(ProtectionBulkTaskLease lease, ProtectedFieldBulkTaskField field) {
        inTransaction(() -> fieldRepository.updateProgress(lease.getTaskId(), field.getOwnerType(),
                field.getFieldCode(), field.getVersion() == null ? 0 : field.getVersion(),
                field.getCursorRecordId() == null ? 0L : field.getCursorRecordId(), field.getBatchToken(), false,
                ProtectionDataState.INVALID.name(), value(field.getProcessedCount()), value(field.getSuccessCount()),
                value(field.getFailureCount()), value(field.getIsolationCount()) + 1L));
        LOGGER.warn("protection bulk task field isolated: taskId={} ownerType={} fieldCode={} reason={}",
                lease.getTaskId(), field.getOwnerType(), field.getFieldCode(), REASON_TARGET_UNSUPPORTED);
    }

    private ProtectionBulkTaskStatus boundaryStatus(ProtectionBulkTaskLease lease) {
        ProtectedFieldBulkTask current = taskRepository.findByTaskId(lease.getTaskId());
        if (current == null || !isLeaseHolder(current, lease)) {
            return null;
        }
        return ProtectionBulkTaskStatus.fromCode(current.getStatus());
    }

    private boolean renewLease(ProtectionBulkTaskLease lease,
                               DataProtectionAdapterProperties.BulkTask bulkTask) {
        return taskRepository.renewLease(lease.getTaskId(), lease.getOwnerInstance(), lease.getLockToken(),
                LocalDateTime.now().plusNanos(bulkTask.getLeaseMillis() * 1_000_000L));
    }

    private ProtectionBulkTaskStatus terminate(ProtectionBulkTaskLease lease, String status) {
        taskRepository.terminate(lease.getTaskId(), lease.getOwnerInstance(), lease.getLockToken(), status,
                LocalDateTime.now());
        return ProtectionBulkTaskStatus.fromCode(status);
    }

    private boolean isLeaseHolder(ProtectedFieldBulkTask task, ProtectionBulkTaskLease lease) {
        return lease.getOwnerInstance().equals(task.getOwnerInstance())
                && lease.getLockToken().equals(task.getLockToken());
    }

    private ProtectionDataState targetState(ProtectionBulkTaskLease lease) {
        return lease.getOperationType() == ProtectionBulkOperationType.ENCRYPT
                ? ProtectionDataState.PROTECTED : ProtectionDataState.PLAIN;
    }

    private <T> T inTransaction(Supplier<T> action) {
        if (transactionTemplate == null) {
            return action.get();
        }
        return transactionTemplate.execute(status -> action.get());
    }

    private Map<String, ProtectionFieldTarget> indexTargets(ProtectedEntityCatalog catalog) {
        Map<String, ProtectionFieldTarget> index = new LinkedHashMap<>();
        if (catalog == null) {
            return index;
        }
        for (ProtectedEntityDescriptor entity : catalog.descriptors()) {
            for (ProtectionDescriptor descriptor : entity.getDescriptors()) {
                ProtectionFieldTarget target =
                        new ProtectionFieldTarget(entity.getEntityName(), entity.getOwnerType(), descriptor);
                index.put(ProtectionFieldTarget.key(target.getOwnerType(), descriptor.getFieldCode()), target);
            }
        }
        return index;
    }

    private long value(Long count) {
        return count == null ? 0L : count;
    }

    /**
     * 单字段推进结果。
      * @author zhouxinlei
      * @since 2026-10-23
     */
    private static final class FieldRunOutcome {

        private final int batches;
        private final ProtectionBulkTaskStatus terminalStatus;
        private final boolean aborted;

        private FieldRunOutcome(int batches, ProtectionBulkTaskStatus terminalStatus) {
            this(batches, terminalStatus, false);
        }

        private FieldRunOutcome(int batches, ProtectionBulkTaskStatus terminalStatus, boolean aborted) {
            this.batches = batches;
            this.terminalStatus = terminalStatus;
            this.aborted = aborted;
        }

        private int getBatches() {
            return batches;
        }

        private ProtectionBulkTaskStatus getTerminalStatus() {
            return terminalStatus;
        }

        private boolean isAborted() {
            return aborted;
        }
    }
}
