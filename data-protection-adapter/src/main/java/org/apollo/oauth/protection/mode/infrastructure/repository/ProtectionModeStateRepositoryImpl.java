package org.apollo.oauth.protection.mode.infrastructure.repository;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.apollo.oauth.protection.mode.domain.repository.ProtectionModeStateRepository;
import org.apollo.oauth.protection.mode.infrastructure.entity.ProtectionModeState;
import org.apollo.oauth.protection.mode.infrastructure.mapper.ProtectionModeStateMapper;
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
}
