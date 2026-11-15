package com.github.sparkzxl.oauth.administration.oauth.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.sparkzxl.cache.service.CacheService;
import com.github.sparkzxl.core.util.ArgumentAssert;
import com.github.sparkzxl.core.entity.cache.CacheKey;
import java.io.Serializable;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.Application;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper.ApplicationMapper;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.cache.ApplicationAppIdCacheKeyBuilder;
import com.github.sparkzxl.oauth.administration.shared.domain.exception.CreationRequestConflictException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 应用信息 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-05-05
 */
@Repository
@RequiredArgsConstructor
public class ApplicationRepositoryImpl extends ServiceImpl<ApplicationMapper, Application> implements ApplicationRepository {

    private final CacheService cacheService;

    @Override
    public boolean existsByAppIdGlobally(String appId) {
        return baseMapper.countByAppIdGlobally(appId) > 0;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Application getByAppId(String appId) {
        CacheKey applicationCacheKey = buildAppIdCacheKey(appId);
        return cacheService.get(applicationCacheKey, key -> baseMapper.selectByAppId(appId));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<Application> listByAppIdList(List<String> appIdList) {
        if (CollectionUtils.isEmpty(appIdList)) {
            return Collections.emptyList();
        }
        return baseMapper.selectList(new LambdaQueryWrapper<Application>()
                .in(Application::getAppId, appIdList));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean removeById(Serializable id) {
        Application application = getById(id);
        boolean removed = super.removeById(id);
        if (removed && application != null) {
            delApplicationCache(application.getAppId());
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
        List<Application> applicationList = baseMapper.selectBatchIds(ids);
        boolean removed = super.removeByIds(idList);
        if (removed && CollectionUtils.isNotEmpty(applicationList)) {
            for (Application application : applicationList) {
                delApplicationCache(application.getAppId());
            }
        }
        return removed;
    }

    private void delApplicationCache(String appId) {
        if (StringUtils.isBlank(appId)) {
            return;
        }
        cacheService.del(buildAppIdCacheKey(appId));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean save(Application entity) {
        boolean saved;
        try {
            saved = super.save(entity);
        } catch (DuplicateKeyException exception) {
            Throwable cause = exception.getMostSpecificCause();
            if (cause.getMessage() != null && cause.getMessage().contains("uk_application_app_id")) {
                throw new CreationRequestConflictException("application", entity.getAppId(),
                        "应用标识已被使用，请更换");
            }
            throw exception;
        }
        if (saved) {
            delApplicationCache(entity.getAppId());
        }
        return saved;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean updateById(Application entity) {
        Application original = getById(entity.getId());
        boolean updated = super.updateById(entity);
        if (updated && original != null) {
            delApplicationCache(original.getAppId());
        }
        return updated;
    }

    private CacheKey buildAppIdCacheKey(String appId) {
        return new ApplicationAppIdCacheKeyBuilder().key(appId);
    }
}
