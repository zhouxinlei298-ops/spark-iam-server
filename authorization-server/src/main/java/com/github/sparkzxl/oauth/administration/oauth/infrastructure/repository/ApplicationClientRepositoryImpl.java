package com.github.sparkzxl.oauth.administration.oauth.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationClientRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClient;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper.ApplicationClientMapper;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.cache.AuthCacheKey;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.cache.ClientProtocolSnapshotCache;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/**
 * <p>
 * 应用客户端配置 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-04-26
 */
@Repository
public class ApplicationClientRepositoryImpl extends ServiceImpl<ApplicationClientMapper, ApplicationClient> implements ApplicationClientRepository {

    private static final Logger log = LoggerFactory.getLogger(ApplicationClientRepositoryImpl.class);

    private final ClientProtocolSnapshotCache protocolSnapshotCache;

    /**
     * 创建应用客户端仓储。
     *
     * @param protocolSnapshotCache 协议客户端快照行缓存
     */
    public ApplicationClientRepositoryImpl(ClientProtocolSnapshotCache protocolSnapshotCache) {
        this.protocolSnapshotCache = protocolSnapshotCache;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<ApplicationClient> listAvailableByTenantId(String tenantId) {
        if (StringUtils.isBlank(tenantId)) {
            return Collections.emptyList();
        }
        return list(new LambdaQueryWrapper<ApplicationClient>()
                .eq(ApplicationClient::getTenantId, tenantId)
                .eq(ApplicationClient::getAvailable, Boolean.TRUE));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<ApplicationClient> listNotDeletedByTenantId(String tenantId) {
        if (StringUtils.isBlank(tenantId)) {
            return Collections.emptyList();
        }
        return list(new LambdaQueryWrapper<ApplicationClient>()
                .eq(ApplicationClient::getTenantId, tenantId));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ApplicationClient getByAppId(String appId) {
        return baseMapper.getByAppId(appId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int updateRedirectUrisByAppId(String appId, String redirectUri, String logoutRedirectUri,
                                         LocalDateTime updatedAt, Long updatedBy) {
        int affected = baseMapper.updateRedirectUrisByAppId(appId, redirectUri, logoutRedirectUri,
                updatedAt, updatedBy);
        if (affected > 0) {
            protocolSnapshotCache.evict(appId);
        }
        return affected;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ApplicationClient getByAppIdForProtocol(String appId) {
        String normalized = StringUtils.trimToNull(appId);
        if (normalized == null) {
            return null;
        }
        return protocolSnapshotCache.read(AuthCacheKey.applicationClientProtocolKey(normalized),
                () -> baseMapper.getByAppId(normalized));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean save(ApplicationClient entity) {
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
    public boolean update(ApplicationClient entity, Wrapper<ApplicationClient> updateWrapper) {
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
    public boolean updateById(ApplicationClient entity) {
        boolean updated = super.updateById(entity);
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
        // 协议行按 appId 缓存，删除只带主键：先取回 appId 再删，避免残留陈旧客户端行。
        String appId = protocolSnapshotCache.enabled() ? appIdOf(id) : null;
        boolean removed = super.removeById(id);
        if (removed) {
            protocolSnapshotCache.evict(appId);
        }
        return removed;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void removeByAppId(String appId) {
        baseMapper.delete(new LambdaQueryWrapper<ApplicationClient>().eq(ApplicationClient::getAppId, appId));
        protocolSnapshotCache.evict(appId);
    }

    private String appIdOf(Serializable id) {
        ApplicationClient row = super.getById(id);
        if (row == null || StringUtils.isBlank(row.getAppId())) {
            log.warn("Client protocol cache may stay warm: cannot resolve appId for removed client id={}", id);
            return null;
        }
        return row.getAppId();
    }
}
