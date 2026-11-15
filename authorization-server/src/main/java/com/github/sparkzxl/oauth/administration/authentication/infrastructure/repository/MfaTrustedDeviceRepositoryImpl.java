package com.github.sparkzxl.oauth.administration.authentication.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.MfaTrustedDeviceRepository;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.MfaTrustedDevice;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.mapper.MfaTrustedDeviceMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * MFA可信设备凭证 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:32:38
 */
@Repository
public class MfaTrustedDeviceRepositoryImpl extends ServiceImpl<MfaTrustedDeviceMapper, MfaTrustedDevice> implements MfaTrustedDeviceRepository {

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean revoke(Long id) {
        if (id == null) {
            return false;
        }
        return baseMapper.revoke(id) > 0;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int revokeByTenantAndUser(String tenantId, Long userId) {
        if (tenantId == null || userId == null) {
            return 0;
        }
        return baseMapper.revokeByTenantAndUser(tenantId, userId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public MfaTrustedDevice findByTuple(String tenantId, Long userId, String appId, String deviceHash) {
        if (tenantId == null || userId == null || appId == null || deviceHash == null) {
            return null;
        }
        return baseMapper.findByTuple(tenantId, userId, appId, deviceHash);
    }
}
