package com.github.sparkzxl.oauth.administration.oauth.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.sparkzxl.cache.service.CacheService;
import com.github.sparkzxl.core.entity.cache.CacheKey;
import java.io.Serializable;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationMfaRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationMfa;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper.ApplicationMfaMapper;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.cache.ApplicationMfaAppSceneCacheKeyBuilder;
import com.github.sparkzxl.oauth.sharedkernel.mfa.MfaSceneEnum;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 应用多因素认证配置 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-04-26
 */
@Repository
@RequiredArgsConstructor
public class ApplicationMfaRepositoryImpl extends ServiceImpl<ApplicationMfaMapper, ApplicationMfa> implements ApplicationMfaRepository {

    private final CacheService cacheService;

    /**
     * {@inheritDoc}
     */
    @Override
    public ApplicationMfa getMfaByAppIdAndScene(String appId, String scene) {
        CacheKey cacheKey = buildMfaCacheKey(appId, scene);
        return cacheService.get(cacheKey, key -> baseMapper.getMfaByAppIdAndScene(appId, scene));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<ApplicationMfa> listMfaByAppId(String appId) {
        return baseMapper.listMfaByAppId(appId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void removeByAppId(String appId) {
        baseMapper.delete(new LambdaQueryWrapper<ApplicationMfa>().eq(ApplicationMfa::getAppId, appId));
        delMfaCacheByAppId(appId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean save(ApplicationMfa entity) {
        boolean saved = super.save(entity);
        if (saved) {
            delMfaCache(entity);
        }
        return saved;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean updateById(ApplicationMfa entity) {
        ApplicationMfa original = getById(entity.getId());
        boolean updated = super.updateById(entity);
        if (updated) {
            delMfaCache(original);
            delMfaCache(entity);
        }
        return updated;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean update(ApplicationMfa entity, Wrapper<ApplicationMfa> updateWrapper) {
        ApplicationMfa original = entity == null || entity.getId() == null ? null : getById(entity.getId());
        boolean updated = super.update(entity, updateWrapper);
        if (updated) {
            delMfaCache(original);
            delMfaCache(entity);
        }
        return updated;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean removeById(Serializable id) {
        ApplicationMfa applicationMfa = getById(id);
        boolean removed = super.removeById(id);
        if (removed) {
            delMfaCache(applicationMfa);
        }
        return removed;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean removeByIds(Collection<?> idList) {
        List<Serializable> ids = idList.stream()
                .map(id -> (Serializable) id)
                .collect(Collectors.toList());
        List<ApplicationMfa> applicationMfaList = baseMapper.selectBatchIds(ids);
        boolean removed = super.removeByIds(idList);
        if (removed && CollectionUtils.isNotEmpty(applicationMfaList)) {
            for (ApplicationMfa applicationMfa : applicationMfaList) {
                delMfaCache(applicationMfa);
            }
        }
        return removed;
    }

    private void delMfaCache(ApplicationMfa applicationMfa) {
        if (applicationMfa == null) {
            return;
        }
        delMfaCache(applicationMfa.getAppId(), applicationMfa.getScene());
    }

    private void delMfaCacheByAppId(String appId) {
        if (StringUtils.isBlank(appId)) {
            return;
        }
        for (MfaSceneEnum sceneEnum : MfaSceneEnum.values()) {
            delMfaCache(appId, sceneEnum.getCode());
        }
    }

    private void delMfaCache(String appId, String scene) {
        if (StringUtils.isAnyBlank(appId, scene)) {
            return;
        }
        cacheService.del(buildMfaCacheKey(appId, scene));
    }

    private CacheKey buildMfaCacheKey(String appId, String scene) {
        return new ApplicationMfaAppSceneCacheKeyBuilder().key(appId, scene);
    }
}
