package com.github.sparkzxl.oauth.protection.application.service;

import java.util.Collection;
import java.util.List;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionBatchSaveCommand;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionBusinessMutation;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionDeleteCommand;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionSaveCommand;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionUpdateCommand;
import com.github.sparkzxl.oauth.protection.application.model.UserCenterBatchWriteOutcome;
import com.github.sparkzxl.oauth.protection.application.model.UserCenterWriteOutcome;
import com.github.sparkzxl.oauth.protection.application.port.ProtectionModeStateStore;
import com.github.sparkzxl.oauth.protection.application.port.UserCenterProtectionOperations;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectionModeSnapshot;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectionRuntimeMode;
import org.springframework.beans.factory.ObjectProvider;

/**
 * 按持久化模式快照选择 PROTECTED 或 DIRECT 运行实现。
 *
 * <p>模式表未初始化、进入 MIGRATION 或所需实现缺失时 fail-closed；不会降级为明文。</p>
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
public class ProtectionModeRouter implements UserCenterProtectionOperations {

    private final ProtectionModeStateStore stateStore;
    private final ObjectProvider<ProtectedModeOperations> protectedOperations;
    private final ObjectProvider<DirectModeOperations> directOperations;

    /**
     * 创建模式路由器。
     *
     * @param stateStore         持久化模式状态
     * @param protectedOperations PROTECTED 实现
     * @param directOperations    DIRECT 实现
     */
    public ProtectionModeRouter(ProtectionModeStateStore stateStore,
                                ObjectProvider<ProtectedModeOperations> protectedOperations,
                                ObjectProvider<DirectModeOperations> directOperations) {
        this.stateStore = stateStore;
        this.protectedOperations = protectedOperations;
        this.directOperations = directOperations;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public <T> UserCenterWriteOutcome<T> save(Object entity, String tenantId, Long ownerId,
                                              ProtectionBusinessMutation<ProtectionSaveCommand, T> mutation) {
        return delegate().save(entity, tenantId, ownerId, mutation);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public <T> UserCenterWriteOutcome<T> update(Object entity, String tenantId, Long ownerId,
                                                Collection<String> clearFieldCodes,
                                                ProtectionBusinessMutation<ProtectionUpdateCommand, T> mutation) {
        return delegate().update(entity, tenantId, ownerId, clearFieldCodes, mutation);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public <T> T delete(String tenantId, String ownerType, Long ownerId,
                        ProtectionBusinessMutation<ProtectionDeleteCommand, T> mutation) {
        return delegate().delete(tenantId, ownerType, ownerId, mutation);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public <T> UserCenterBatchWriteOutcome<T> saveBatch(List<?> entities, String tenantId,
                                                        ProtectionBusinessMutation<ProtectionBatchSaveCommand, T> mutation) {
        return delegate().saveBatch(entities, tenantId, mutation);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void removeProtected(String tenantId, String ownerType, Long ownerId) {
        delegate().removeProtected(tenantId, ownerType, ownerId);
    }

    /**
     * 读取当前模式快照。
     *
     * @return 当前快照
     */
    public ProtectionModeSnapshot snapshot() {
        return stateStore.requireSnapshot();
    }

    private UserCenterProtectionOperations delegate() {
        ProtectionModeSnapshot snapshot = snapshot();
        ProtectionRuntimeMode mode = snapshot.getRuntimeMode();
        if (mode == ProtectionRuntimeMode.PROTECTED) {
            ProtectedModeOperations operations = protectedOperations.getIfAvailable();
            if (operations == null) {
                throw new IllegalStateException("PROTECTED runtime mode requires embedded protection dependencies");
            }
            return operations;
        }
        if (mode == ProtectionRuntimeMode.DIRECT) {
            DirectModeOperations operations = directOperations.getIfAvailable();
            if (operations == null) {
                throw new IllegalStateException("DIRECT runtime mode implementation is missing");
            }
            return operations;
        }
        throw new IllegalStateException("MIGRATION runtime mode rejects ordinary business writes");
    }
}
