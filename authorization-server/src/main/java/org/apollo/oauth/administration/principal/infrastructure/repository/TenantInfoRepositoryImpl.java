package org.apollo.oauth.administration.principal.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import java.util.List;
import org.apollo.oauth.administration.principal.domain.repository.TenantInfoRepository;
import org.apollo.oauth.administration.principal.infrastructure.entity.TenantInfo;
import org.apollo.oauth.administration.principal.infrastructure.mapper.TenantInfoMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 租户信息 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-04-25
 */
@Repository
public class TenantInfoRepositoryImpl extends ServiceImpl<TenantInfoMapper, TenantInfo> implements TenantInfoRepository {

    /**
     * {@inheritDoc}
     */
    @Override
    public TenantInfo getByTenantId(String tenantId) {
        LambdaQueryWrapper<TenantInfo> lambdaQueryWrapper = new LambdaQueryWrapper<>();
        lambdaQueryWrapper.eq(TenantInfo::getTenantId, tenantId);
        return baseMapper.selectOne(lambdaQueryWrapper);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<String> claimUploadInitialization(String tenantId) {
        if (!org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive()
                || org.springframework.transaction.support.TransactionSynchronizationManager.isCurrentTransactionReadOnly()) {
            throw new IllegalStateException("upload initialization claim requires a writable transaction");
        }
        Long version = baseMapper.findUploadInitializationVersion(tenantId);
        if (version == null) { return java.util.Collections.emptyList(); }
        if (baseMapper.advanceUploadInitializationVersion(tenantId, version) != 1) {
            throw new IllegalStateException("上传初始化并发冲突，请重试");
        }
        return java.util.Collections.singletonList(tenantId);
    }
}
