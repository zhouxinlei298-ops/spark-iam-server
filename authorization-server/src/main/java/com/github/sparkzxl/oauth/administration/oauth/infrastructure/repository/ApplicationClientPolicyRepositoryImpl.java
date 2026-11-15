package com.github.sparkzxl.oauth.administration.oauth.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import java.io.Serializable;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationClientPolicyRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClientPolicy;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper.ApplicationClientPolicyMapper;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.cache.AuthCacheKey;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.cache.ClientProtocolSnapshotCache;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 应用客户端策略配置 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:32:38
 */
@Repository
public class ApplicationClientPolicyRepositoryImpl extends ServiceImpl<ApplicationClientPolicyMapper, ApplicationClientPolicy> implements ApplicationClientPolicyRepository {

    private static final Logger log = LoggerFactory.getLogger(ApplicationClientPolicyRepositoryImpl.class);

    private final ClientProtocolSnapshotCache protocolSnapshotCache;

    /**
     * 创建应用客户端策略仓储。
     *
     * @param protocolSnapshotCache 协议客户端快照行缓存
     */
    public ApplicationClientPolicyRepositoryImpl(ClientProtocolSnapshotCache protocolSnapshotCache) {
        this.protocolSnapshotCache = protocolSnapshotCache;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ApplicationClientPolicy getByAppIdForProtocol(String appId) {
        String normalized = StringUtils.trimToNull(appId);
        if (normalized == null) {
            return null;
        }
        return protocolSnapshotCache.read(AuthCacheKey.applicationClientPolicyProtocolKey(normalized),
                () -> baseMapper.getByAppIdForProtocol(normalized));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean save(ApplicationClientPolicy entity) {
        boolean saved = super.save(entity);
        if (saved) {
            protocolSnapshotCache.evict(entity == null ? null : entity.getAppId());
        }
        return saved;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean update(ApplicationClientPolicy entity, Wrapper<ApplicationClientPolicy> updateWrapper) {
        boolean updated = super.update(entity, updateWrapper);
        if (updated) {
            protocolSnapshotCache.evict(entity == null ? null : entity.getAppId());
        }
        return updated;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean removeById(Serializable id) {
        String appId = protocolSnapshotCache.enabled() ? appIdOf(id) : null;
        boolean removed = super.removeById(id);
        if (removed) {
            protocolSnapshotCache.evict(appId);
        }
        return removed;
    }

    private String appIdOf(Serializable id) {
        ApplicationClientPolicy row = super.getById(id);
        if (row == null || StringUtils.isBlank(row.getAppId())) {
            log.warn("Client protocol cache may stay warm: cannot resolve appId for removed policy id={}", id);
            return null;
        }
        return row.getAppId();
    }
}
