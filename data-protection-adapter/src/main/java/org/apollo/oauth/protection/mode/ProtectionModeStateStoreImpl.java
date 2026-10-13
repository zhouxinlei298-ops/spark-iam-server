package org.apollo.oauth.protection.mode;

import java.time.LocalDateTime;
import org.apollo.oauth.protection.mode.entity.ProtectionModeState;
import org.apollo.oauth.protection.mode.repository.ProtectionModeStateRepository;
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

    /**
     * 创建运行模式状态存储。
     *
     * @param repository 状态仓储
     */
    public ProtectionModeStateStoreImpl(ProtectionModeStateRepository repository) {
        this.repository = repository;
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
            throw new IllegalStateException("protection mode state is not initialized");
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
}
