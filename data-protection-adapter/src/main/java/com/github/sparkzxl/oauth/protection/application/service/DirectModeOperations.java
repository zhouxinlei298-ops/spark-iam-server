package com.github.sparkzxl.oauth.protection.application.service;

import java.lang.reflect.Method;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionBatchSaveCommand;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionBusinessMutation;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionDeleteCommand;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionSaveCommand;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionUpdateCommand;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionWritePlan;
import com.github.sparkzxl.oauth.protection.application.model.UserCenterBatchWriteOutcome;
import com.github.sparkzxl.oauth.protection.application.model.UserCenterWriteOutcome;
import com.github.sparkzxl.oauth.protection.application.port.UserCenterProtectionOperations;
import com.github.sparkzxl.protection.sdk.mapping.ProtectedEntityScanner;
import com.github.sparkzxl.protection.sdk.write.ProtectedFieldInput;
import org.springframework.beans.factory.ObjectProvider;

/**
 * DIRECT 模式操作，不调用 Embedded Client，也不生成投影。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
public class DirectModeOperations implements UserCenterProtectionOperations {

    private final ObjectProvider<ProtectedEntityScanner> scannerProvider;

    /**
     * 创建 DIRECT 模式操作。
     *
     * @param scannerProvider 本地实体扫描器，延迟解析
     */
    public DirectModeOperations(ObjectProvider<ProtectedEntityScanner> scannerProvider) {
        this.scannerProvider = scannerProvider;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public <T> UserCenterWriteOutcome<T> save(Object entity, String tenantId, Long ownerId,
                                              ProtectionBusinessMutation<ProtectionSaveCommand, T> mutation) {
        String ownerType = scanner().resolveOwnerType(entity.getClass());
        T value = mutation.execute(new SaveCommand(entity, tenantId, ownerType, ownerId));
        return new UserCenterWriteOutcome<>(value, Collections.emptyMap());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public <T> UserCenterWriteOutcome<T> update(Object entity, String tenantId, Long ownerId,
                                                Collection<String> clearFieldCodes,
                                                ProtectionBusinessMutation<ProtectionUpdateCommand, T> mutation) {
        String ownerType = scanner().resolveOwnerType(entity.getClass());
        List<ProtectedFieldInput> inputs = scanner().collectInputs(entity, clearFieldCodes);
        ProtectionWritePlan plan = plan(inputs);
        T value = mutation.execute(new UpdateCommand(entity, tenantId, ownerType, ownerId, plan));
        return new UserCenterWriteOutcome<>(value, Collections.emptyMap());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public <T> T delete(String tenantId, String ownerType, Long ownerId,
                        ProtectionBusinessMutation<ProtectionDeleteCommand, T> mutation) {
        return mutation.execute(new DeleteCommand(tenantId, ownerType, ownerId));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public <T> UserCenterBatchWriteOutcome<T> saveBatch(List<?> entities, String tenantId,
                                                        ProtectionBusinessMutation<ProtectionBatchSaveCommand, T> mutation) {
        if (entities == null || entities.isEmpty()) {
            T value = mutation.execute(new BatchSaveCommand(Collections.emptyList(), tenantId, "BATCH",
                    Collections.emptyMap()));
            return new UserCenterBatchWriteOutcome<>(value);
        }
        Class<?> entityClass = entities.get(0).getClass();
        String ownerType = scanner().resolveOwnerType(entityClass);
        Map<Long, ProtectionWritePlan> plans = new LinkedHashMap<>();
        for (Object entity : entities) {
            if (entity == null || !entityClass.equals(entity.getClass())) {
                throw new IllegalArgumentException("batch direct entities must share one registered type");
            }
            Long ownerId = extractOwnerId(entity);
            if (ownerId == null) {
                throw new IllegalArgumentException("batch direct entity is missing owner id");
            }
            plans.put(ownerId, plan(scanner().collectInputs(entity)));
        }
        T value = mutation.execute(new BatchSaveCommand(entities, tenantId, ownerType, plans));
        return new UserCenterBatchWriteOutcome<>(value);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void removeProtected(String tenantId, String ownerType, Long ownerId) {
        // DIRECT 模式不维护保护投影，物理删除后无需额外清理。
    }

    private ProtectedEntityScanner scanner() {
        ProtectedEntityScanner scanner = scannerProvider.getIfAvailable();
        if (scanner == null) {
            throw new IllegalStateException("protected entity scanner is unavailable in DIRECT mode");
        }
        return scanner;
    }

    private ProtectionWritePlan plan(Collection<ProtectedFieldInput> inputs) {
        Set<String> writes = new LinkedHashSet<>();
        Set<String> clears = new LinkedHashSet<>();
        if (inputs != null) {
            for (ProtectedFieldInput input : inputs) {
                if (input == null || input.getFieldCode() == null) {
                    continue;
                }
                if (input.isClearRequested()) {
                    clears.add(input.getFieldCode());
                } else if (input.getPlaintext() != null) {
                    writes.add(input.getFieldCode());
                }
            }
        }
        return new DirectWritePlan(writes, clears);
    }

    static ProtectionWritePlan emptyPlan() {
        return new DirectWritePlan(Collections.emptySet(), Collections.emptySet());
    }

    static Long extractOwnerId(Object entity) {
        try {
            Method method = entity.getClass().getMethod("getId");
            Object value = method.invoke(entity);
            return value instanceof Long ? (Long) value : null;
        } catch (Exception ex) {
            return null;
        }
    }

    /**
     * DIRECT 模式下由字段输入推导出的写入/清除计划。
     *
     * @author zhouxinlei
     * @version 1.0
     * @since 2026-10-23
     */
    private static final class DirectWritePlan implements ProtectionWritePlan {

        private final Set<String> writes;
        private final Set<String> clears;

        private DirectWritePlan(Set<String> writes, Set<String> clears) {
            this.writes = writes;
            this.clears = clears;
        }

        @Override
        public boolean shouldWrite(String fieldCode) {
            return writes.contains(fieldCode);
        }

        @Override
        public boolean shouldClear(String fieldCode) {
            return clears.contains(fieldCode);
        }

        @Override
        public boolean shouldPreserve(String fieldCode) {
            return false;
        }

        @Override
        public Map<String, String> maskedValues() {
            return Collections.emptyMap();
        }
    }

    /**
     * DIRECT 模式保存业务实体时传给业务回调的命令。
     *
     * @author zhouxinlei
     * @version 1.0
     * @since 2026-10-23
     */
    private static final class SaveCommand implements ProtectionSaveCommand {

        private final Object entity;
        private final String tenantId;
        private final String ownerType;
        private final Long ownerId;

        private SaveCommand(Object entity, String tenantId, String ownerType, Long ownerId) {
            this.entity = entity;
            this.tenantId = tenantId;
            this.ownerType = ownerType;
            this.ownerId = ownerId;
        }

        @Override
        public Object getEntity() {
            return entity;
        }

        @Override
        public String getTenantId() {
            return tenantId;
        }

        @Override
        public String getOwnerType() {
            return ownerType;
        }

        @Override
        public Long getOwnerId() {
            return ownerId;
        }
    }

    /**
     * DIRECT 模式更新业务实体时传给业务回调的命令和写入计划。
     *
     * @author zhouxinlei
     * @version 1.0
     * @since 2026-10-23
     */
    private static final class UpdateCommand implements ProtectionUpdateCommand {

        private final Object entity;
        private final String tenantId;
        private final String ownerType;
        private final Long ownerId;
        private final ProtectionWritePlan plan;

        private UpdateCommand(Object entity, String tenantId, String ownerType, Long ownerId,
                              ProtectionWritePlan plan) {
            this.entity = entity;
            this.tenantId = tenantId;
            this.ownerType = ownerType;
            this.ownerId = ownerId;
            this.plan = plan;
        }

        @Override
        public Object getEntity() {
            return entity;
        }

        @Override
        public String getTenantId() {
            return tenantId;
        }

        @Override
        public String getOwnerType() {
            return ownerType;
        }

        @Override
        public Long getOwnerId() {
            return ownerId;
        }

        @Override
        public ProtectionWritePlan getWritePlan() {
            return plan;
        }
    }

    /**
     * DIRECT 模式删除业务实体时传给业务回调的定位命令。
     *
     * @author zhouxinlei
     * @version 1.0
     * @since 2026-10-23
     */
    private static final class DeleteCommand implements ProtectionDeleteCommand {

        private final String tenantId;
        private final String ownerType;
        private final Long ownerId;

        private DeleteCommand(String tenantId, String ownerType, Long ownerId) {
            this.tenantId = tenantId;
            this.ownerType = ownerType;
            this.ownerId = ownerId;
        }

        @Override
        public String getTenantId() {
            return tenantId;
        }

        @Override
        public String getOwnerType() {
            return ownerType;
        }

        @Override
        public Long getOwnerId() {
            return ownerId;
        }
    }

    /**
     * DIRECT 模式批量保存实体时传给业务回调的命令和逐实体写入计划。
     *
     * @author zhouxinlei
     * @version 1.0
     * @since 2026-10-23
     */
    private static final class BatchSaveCommand implements ProtectionBatchSaveCommand {

        private final List<?> entities;
        private final String tenantId;
        private final String ownerType;
        private final Map<Long, ProtectionWritePlan> plans;

        private BatchSaveCommand(List<?> entities, String tenantId, String ownerType,
                                 Map<Long, ProtectionWritePlan> plans) {
            this.entities = entities;
            this.tenantId = tenantId;
            this.ownerType = ownerType;
            this.plans = plans;
        }

        @Override
        public List<?> getEntities() {
            return entities;
        }

        @Override
        public String getTenantId() {
            return tenantId;
        }

        @Override
        public String getOwnerType() {
            return ownerType;
        }

        @Override
        public ProtectionWritePlan planFor(Object entity) {
            Long ownerId = extractOwnerId(entity);
            ProtectionWritePlan plan = ownerId == null ? null : plans.get(ownerId);
            return plan == null ? emptyPlan() : plan;
        }
    }
}
