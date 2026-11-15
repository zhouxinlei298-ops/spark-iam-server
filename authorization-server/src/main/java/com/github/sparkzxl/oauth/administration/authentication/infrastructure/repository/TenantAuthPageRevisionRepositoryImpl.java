package com.github.sparkzxl.oauth.administration.authentication.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import java.util.List;
import java.util.Optional;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantAuthPageRevisionRepository;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantAuthPageRevision;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.mapper.TenantAuthPageRevisionMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 租户认证页品牌版本 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-30 17:44:03
 */
@Repository
public class TenantAuthPageRevisionRepositoryImpl extends ServiceImpl<TenantAuthPageRevisionMapper, TenantAuthPageRevision> implements TenantAuthPageRevisionRepository {

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<TenantAuthPageRevision> findByTenantIdAndVersion(String tenantId, Integer version) {
        return Optional.ofNullable(baseMapper.selectByTenantIdAndVersion(tenantId, version));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<TenantAuthPageRevision> listByTenantId(String tenantId) {
        return baseMapper.listByTenantId(tenantId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int nextVersion(String tenantId) {
        return baseMapper.selectNextVersion(tenantId);
    }

}
