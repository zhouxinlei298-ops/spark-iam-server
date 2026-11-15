package com.github.sparkzxl.oauth.protection.application.service;

import java.time.LocalDateTime;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionModeInitializationCommand;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionModeTransitionCommand;
import com.github.sparkzxl.oauth.protection.application.port.ProtectionModeStateStore;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectionDataState;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectionFeatureStatus;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectionModeSnapshot;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectionRuntimeMode;
import com.github.sparkzxl.oauth.protection.domain.repository.ProtectionModeStateRepository;
import com.github.sparkzxl.oauth.protection.infrastructure.config.DataProtectionAdapterProperties;
import com.github.sparkzxl.oauth.protection.infrastructure.entity.ProtectionModeState;
import org.springframework.stereotype.Component;

/**
 * 运行模式状态存储实现。
 *
 * <p>阶段 3 不推断业务数据状态；调用方必须在阶段 5 宿主注册接口完成盘点后提交显式初始化命令。
 * 该实现只负责空表写入和非法矩阵拒绝，不对已有状态做覆盖。</p>
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
@Component
public class ProtectionModeStateStoreImpl implements ProtectionModeStateStore {

    private static final String GLOBAL_SCOPE_TYPE = "GLOBAL";
    private static final String GLOBAL_SCOPE_ID = "GLOBAL";
    private static final String LAST_RESULT_CODE = "INITIALIZED";

    private final ProtectionModeStateRepository repository;
    private final DataProtectionAdapterProperties properties;

    /**
     * 创建运行模式状态存储。
     *
     * @param repository 状态仓储
     * @param properties 适配配置
     */
    public ProtectionModeStateStoreImpl(ProtectionModeStateRepository repository,
                                        DataProtectionAdapterProperties properties) {
        this.repository = repository;
        this.properties = properties;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ProtectionModeSnapshot snapshotOrNull() {
        ProtectionModeState state = repository.get(GLOBAL_SCOPE_TYPE, GLOBAL_SCOPE_ID);
        return state == null ? null : snapshot(state);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ProtectionModeSnapshot requireSnapshot() {
        ProtectionModeSnapshot snapshot = snapshotOrNull();
        if (snapshot == null) {
            snapshot = initializeIfAbsent(initializationCommand());
        }
        return snapshot;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ProtectionModeSnapshot initializeIfAbsent(ProtectionModeInitializationCommand command) {
        if (command == null) {
            throw new IllegalArgumentException("protection mode initialization command is required");
        }
        ProtectionModeSnapshot existing = snapshotOrNull();
        if (existing != null) {
            return existing;
        }
        ProtectionModeState state = new ProtectionModeState()
                .setScopeType(GLOBAL_SCOPE_TYPE).setScopeId(GLOBAL_SCOPE_ID)
                .setFeatureStatus(command.getFeatureStatus().name())
                .setRuntimeMode(command.getRuntimeMode().name())
                .setDataState(command.getDataState().name())
                .setModeVersion(0L).setLastResultCode(LAST_RESULT_CODE)
                .setSwitchedAt(LocalDateTime.now());
        repository.insertIfAbsent(state);
        ProtectionModeSnapshot initialized = snapshotOrNull();
        if (initialized == null) {
            throw new IllegalStateException("protection mode state initialization failed");
        }
        return initialized;
    }

    private ProtectionModeSnapshot snapshot(ProtectionModeState state) {
        return new ProtectionModeSnapshot(state.getScopeType(), state.getScopeId(),
                ProtectionFeatureStatus.from(state.getFeatureStatus()),
                ProtectionRuntimeMode.from(state.getRuntimeMode()),
                ProtectionDataState.from(state.getDataState()),
                state.getModeVersion() == null ? 0L : state.getModeVersion());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ProtectionModeSnapshot compareAndSwitch(long expectedVersion,
                                                   ProtectionModeTransitionCommand command) {
        if (command == null || expectedVersion < 0L) {
            throw new IllegalArgumentException("protection mode transition is invalid");
        }
        ProtectionModeState current = repository.get(GLOBAL_SCOPE_TYPE, GLOBAL_SCOPE_ID);
        if (current == null || current.getModeVersion() == null
                || current.getModeVersion().longValue() != expectedVersion) {
            throw new IllegalStateException("protection mode version conflict");
        }
        ProtectionModeState change = new ProtectionModeState()
                .setScopeType(GLOBAL_SCOPE_TYPE).setScopeId(GLOBAL_SCOPE_ID)
                .setFeatureStatus(command.getFeatureStatus().name())
                .setRuntimeMode(command.getRuntimeMode().name())
                .setDataState(command.getDataState().name())
                .setPreviousMode(current.getRuntimeMode())
                .setTargetMode(command.getRuntimeMode().name())
                .setLastOperationType(command.getOperationType())
                .setReasonCode(command.getReasonCode())
                .setOperatorId(command.getOperatorId())
                .setApprovedBy(command.getApprovedBy())
                .setSwitchedAt(LocalDateTime.now())
                .setLastResultCode(command.getResultCode());
        if (!repository.compareAndSwitch(expectedVersion, change)) {
            throw new IllegalStateException("protection mode version conflict");
        }
        return requireSnapshot();
    }

    private ProtectionModeInitializationCommand initializationCommand() {
        DataProtectionAdapterProperties.Bootstrap bootstrap = properties.getBootstrap();
        if (!GLOBAL_SCOPE_ID.equalsIgnoreCase(bootstrap.getInitialScope())) {
            throw new IllegalStateException("stage-1 protection initialization only supports GLOBAL scope");
        }
        ProtectionRuntimeMode runtimeMode = ProtectionRuntimeMode.from(bootstrap.getInitialMode());
        if (runtimeMode == ProtectionRuntimeMode.MIGRATION) {
            throw new IllegalStateException("protection mode cannot initialize as MIGRATION");
        }
        if (runtimeMode == ProtectionRuntimeMode.DIRECT && !bootstrap.isAllowInitialDirect()) {
            throw new IllegalStateException("initial DIRECT mode requires allow-initial-direct");
        }
        ProtectionFeatureStatus featureStatus = runtimeMode == ProtectionRuntimeMode.DIRECT
                ? ProtectionFeatureStatus.DISABLED : ProtectionFeatureStatus.ENABLED;
        ProtectionDataState dataState = runtimeMode == ProtectionRuntimeMode.DIRECT
                ? ProtectionDataState.PLAIN : ProtectionDataState.PROTECTED;
        return new ProtectionModeInitializationCommand(featureStatus, runtimeMode, dataState);
    }
}
