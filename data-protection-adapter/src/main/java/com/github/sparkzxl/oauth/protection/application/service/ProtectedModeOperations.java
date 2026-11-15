package com.github.sparkzxl.oauth.protection.application.service;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionBatchSaveCommand;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionBusinessMutation;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionDeleteCommand;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionSaveCommand;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionUpdateCommand;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionWritePlan;
import com.github.sparkzxl.oauth.protection.application.model.UserCenterBatchWriteOutcome;
import com.github.sparkzxl.oauth.protection.application.model.UserCenterWriteOutcome;
import com.github.sparkzxl.oauth.protection.application.port.UserCenterProtectionOperations;
import com.github.sparkzxl.protection.sdk.write.ProtectedBatchSaveCommand;
import com.github.sparkzxl.protection.sdk.write.ProtectedBatchWriteOutcome;
import com.github.sparkzxl.protection.sdk.write.ProtectedDeleteCommand;
import com.github.sparkzxl.protection.sdk.write.ProtectedEntityWritePlan;
import com.github.sparkzxl.protection.sdk.write.ProtectedSaveCommand;
import com.github.sparkzxl.protection.sdk.write.ProtectedUpdateCommand;
import com.github.sparkzxl.protection.sdk.write.ProtectedWriteOutcome;
import com.github.sparkzxl.protection.sdk.write.ProtectionTransactionOperations;
import org.springframework.beans.factory.ObjectProvider;

/**
 * PROTECTED 模式操作，委托 SDK 事务编排。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
public class ProtectedModeOperations implements UserCenterProtectionOperations {

    private final ObjectProvider<ProtectionTransactionOperations> delegateProvider;

    /**
     * 创建 PROTECTED 模式操作。
     *
     * @param delegateProvider SDK 保护事务操作器，延迟解析
     */
    public ProtectedModeOperations(ObjectProvider<ProtectionTransactionOperations> delegateProvider) {
        if (delegateProvider == null) {
            throw new IllegalArgumentException("protection transaction operations provider is required");
        }
        this.delegateProvider = delegateProvider;
    }

    private ProtectionTransactionOperations delegate() {
        ProtectionTransactionOperations delegate = delegateProvider.getIfAvailable();
        if (delegate == null) {
            throw new IllegalStateException("PROTECTED mode requires embedded protection dependencies");
        }
        return delegate;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public <T> UserCenterWriteOutcome<T> save(Object entity, String tenantId, Long ownerId,
                                              ProtectionBusinessMutation<ProtectionSaveCommand, T> mutation) {
        ProtectedWriteOutcome<T> outcome = delegate().save(entity, tenantId, ownerId,
                command -> mutation.execute(new SaveCommand(command)));
        return new UserCenterWriteOutcome<>(outcome.getValue(), outcome.getMaskedValues());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public <T> UserCenterWriteOutcome<T> update(Object entity, String tenantId, Long ownerId,
                                                Collection<String> clearFieldCodes,
                                                ProtectionBusinessMutation<ProtectionUpdateCommand, T> mutation) {
        ProtectedWriteOutcome<T> outcome = delegate().update(entity, tenantId, ownerId, clearFieldCodes,
                command -> mutation.execute(new UpdateCommand(command)));
        return new UserCenterWriteOutcome<>(outcome.getValue(), outcome.getMaskedValues());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public <T> T delete(String tenantId, String ownerType, Long ownerId,
                        ProtectionBusinessMutation<ProtectionDeleteCommand, T> mutation) {
        return delegate().delete(tenantId, ownerType, ownerId,
                command -> mutation.execute(new DeleteCommand(command)));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public <T> UserCenterBatchWriteOutcome<T> saveBatch(List<?> entities, String tenantId,
                                                        ProtectionBusinessMutation<ProtectionBatchSaveCommand, T> mutation) {
        ProtectedBatchWriteOutcome<T> outcome = delegate().saveBatch(entities, tenantId,
                command -> mutation.execute(new BatchSaveCommand(command)));
        return new UserCenterBatchWriteOutcome<>(outcome.getValue());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void removeProtected(String tenantId, String ownerType, Long ownerId) {
        delegate().removeProtected(tenantId, ownerType, ownerId);
    }

    /**
     * PROTECTED 模式保存命令，桥接 SDK 保存命令给业务回调。
     *
     * @author zhouxinlei
     * @version 1.0
     * @since 2026-10-23
     */
    private static final class SaveCommand implements ProtectionSaveCommand {

        private final ProtectedSaveCommand delegate;

        private SaveCommand(ProtectedSaveCommand delegate) {
            this.delegate = delegate;
        }

        @Override
        public Object getEntity() {
            return delegate.getEntity();
        }

        @Override
        public String getTenantId() {
            return delegate.getTenantId();
        }

        @Override
        public String getOwnerType() {
            return delegate.getOwnerType();
        }

        @Override
        public Long getOwnerId() {
            return delegate.getOwnerId();
        }
    }

    /**
     * PROTECTED 模式更新命令，桥接 SDK 更新命令和写入计划给业务回调。
     *
     * @author zhouxinlei
     * @version 1.0
     * @since 2026-10-23
     */
    private static final class UpdateCommand implements ProtectionUpdateCommand {

        private final ProtectedUpdateCommand delegate;
        private final ProtectionWritePlan plan;

        private UpdateCommand(ProtectedUpdateCommand delegate) {
            this.delegate = delegate;
            this.plan = new SdkWritePlan(delegate.getWritePlan());
        }

        @Override
        public Object getEntity() {
            return delegate.getEntity();
        }

        @Override
        public String getTenantId() {
            return delegate.getTenantId();
        }

        @Override
        public String getOwnerType() {
            return delegate.getOwnerType();
        }

        @Override
        public Long getOwnerId() {
            return delegate.getOwnerId();
        }

        @Override
        public ProtectionWritePlan getWritePlan() {
            return plan;
        }
    }

    /**
     * PROTECTED 模式删除命令，桥接 SDK 删除定位信息给业务回调。
     *
     * @author zhouxinlei
     * @version 1.0
     * @since 2026-10-23
     */
    private static final class DeleteCommand implements ProtectionDeleteCommand {

        private final ProtectedDeleteCommand delegate;

        private DeleteCommand(ProtectedDeleteCommand delegate) {
            this.delegate = delegate;
        }

        @Override
        public String getTenantId() {
            return delegate.getTenantId();
        }

        @Override
        public String getOwnerType() {
            return delegate.getOwnerType();
        }

        @Override
        public Long getOwnerId() {
            return delegate.getOwnerId();
        }
    }

    /**
     * PROTECTED 模式批量保存命令，桥接 SDK 批量命令和逐实体写入计划给业务回调。
     *
     * @author zhouxinlei
     * @version 1.0
     * @since 2026-10-23
     */
    private static final class BatchSaveCommand implements ProtectionBatchSaveCommand {

        private final ProtectedBatchSaveCommand delegate;

        private BatchSaveCommand(ProtectedBatchSaveCommand delegate) {
            this.delegate = delegate;
        }

        @Override
        public List<?> getEntities() {
            return delegate.getEntities();
        }

        @Override
        public String getTenantId() {
            return delegate.getTenantId();
        }

        @Override
        public String getOwnerType() {
            return delegate.getOwnerType();
        }

        @Override
        public ProtectionWritePlan planFor(Object entity) {
            Map<Long, ProtectedEntityWritePlan> plans = delegate.getWritePlans();
            Long ownerId = DirectModeOperations.extractOwnerId(entity);
            ProtectedEntityWritePlan plan = plans == null ? null : plans.get(ownerId);
            return plan == null ? DirectModeOperations.emptyPlan() : new SdkWritePlan(plan);
        }
    }

    /**
     * PROTECTED 模式写入计划适配器，将 SDK 字段决策暴露给统一保护契约。
     *
     * @author zhouxinlei
     * @version 1.0
     * @since 2026-10-23
     */
    private static final class SdkWritePlan implements ProtectionWritePlan {

        private final ProtectedEntityWritePlan delegate;

        private SdkWritePlan(ProtectedEntityWritePlan delegate) {
            this.delegate = delegate;
        }

        @Override
        public boolean shouldWrite(String fieldCode) {
            return delegate != null && delegate.shouldWrite(fieldCode);
        }

        @Override
        public boolean shouldClear(String fieldCode) {
            return delegate != null && delegate.shouldClear(fieldCode);
        }

        @Override
        public boolean shouldPreserve(String fieldCode) {
            return delegate != null && delegate.shouldPreserve(fieldCode);
        }

        @Override
        public Map<String, String> maskedValues() {
            return delegate == null ? Collections.emptyMap() : delegate.maskedValues();
        }
    }
}
