package com.github.sparkzxl.oauth.protection.infrastructure.repository;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.sparkzxl.oauth.protection.domain.repository.ProtectionModeStateRepository;
import com.github.sparkzxl.oauth.protection.infrastructure.entity.ProtectionModeState;
import com.github.sparkzxl.oauth.protection.infrastructure.mapper.ProtectionModeStateMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Repository;

/**
 * 运行模式状态仓储实现。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
@Repository
@InterceptorIgnore(tenantLine = "true")
public class ProtectionModeStateRepositoryImpl extends ServiceImpl<ProtectionModeStateMapper, ProtectionModeState>
        implements ProtectionModeStateRepository {

    /**
     * {@inheritDoc}
     */
    @Override
    public ProtectionModeState get(String scopeType, String scopeId) {
        return getOne(new LambdaQueryWrapper<ProtectionModeState>()
                .eq(ProtectionModeState::getScopeType, scopeType)
                .eq(ProtectionModeState::getScopeId, scopeId));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean insertIfAbsent(ProtectionModeState state) {
        try {
            return save(state);
        } catch (DuplicateKeyException ignored) {
            return false;
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean compareAndSwitch(long expectedVersion, ProtectionModeState state) {
        int affected = baseMapper.update(null, new LambdaUpdateWrapper<ProtectionModeState>()
                .eq(ProtectionModeState::getScopeType, state.getScopeType())
                .eq(ProtectionModeState::getScopeId, state.getScopeId())
                .eq(ProtectionModeState::getModeVersion, expectedVersion)
                .set(ProtectionModeState::getFeatureStatus, state.getFeatureStatus())
                .set(ProtectionModeState::getRuntimeMode, state.getRuntimeMode())
                .set(ProtectionModeState::getDataState, state.getDataState())
                .set(ProtectionModeState::getPreviousMode, state.getPreviousMode())
                .set(ProtectionModeState::getTargetMode, state.getTargetMode())
                .set(ProtectionModeState::getLastOperationType, state.getLastOperationType())
                .set(ProtectionModeState::getReasonCode, state.getReasonCode())
                .set(ProtectionModeState::getOperatorId, state.getOperatorId())
                .set(ProtectionModeState::getApprovedBy, state.getApprovedBy())
                .set(ProtectionModeState::getSwitchedAt, state.getSwitchedAt())
                .set(ProtectionModeState::getLastResultCode, state.getLastResultCode())
                .set(ProtectionModeState::getLastFailureReasonCode, state.getLastFailureReasonCode())
                .set(ProtectionModeState::getModeVersion, expectedVersion + 1));
        return affected == 1;
    }
}
