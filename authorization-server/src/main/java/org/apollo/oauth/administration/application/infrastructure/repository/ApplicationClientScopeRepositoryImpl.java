package org.apollo.oauth.administration.application.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.sparkzxl.cache.service.CacheService;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.apollo.oauth.administration.application.domain.repository.ApplicationClientScopeRepository;
import org.apollo.oauth.administration.application.infrastructure.entity.ApplicationClientScope;
import org.apollo.oauth.administration.application.infrastructure.mapper.ApplicationClientScopeMapper;
import org.apollo.oauth.administration.shared.infrastructure.cache.AuthCacheKey;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 客户端Scope关联表 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:32:38
 */
@Repository
@RequiredArgsConstructor
public class ApplicationClientScopeRepositoryImpl extends ServiceImpl<ApplicationClientScopeMapper, ApplicationClientScope> implements ApplicationClientScopeRepository {

    /**
     * 协议查询缓存：同意策略与客户端快照会读同一份关联，缓存后一次执行内只打库一次。
     */
    private final CacheService cacheService;

    /**
     * {@inheritDoc}
     */
    @Override
    public List<ApplicationClientScope> listByAppId(String appId) {
        if (appId == null || appId.trim().isEmpty()) {
            return Collections.emptyList();
        }
        return list(new LambdaQueryWrapper<ApplicationClientScope>()
                .eq(ApplicationClientScope::getAppId, appId));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<ApplicationClientScope> listByAppIdForProtocol(String appId) {
        if (appId == null || appId.trim().isEmpty()) {
            return Collections.emptyList();
        }
        String normalized = appId.trim();
        return cacheService.get(AuthCacheKey.applicationClientScopeProtocolKey(normalized),
                key -> baseMapper.listByAppIdForProtocol(normalized), false);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void replaceByAppId(String tenantId, String appId, Collection<String> scopeCodes) {
        removeByAppId(appId);
        if (scopeCodes == null || scopeCodes.isEmpty()) {
            evictProtocolCache(appId);
            return;
        }
        List<ApplicationClientScope> records = new ArrayList<>();
        for (String scopeCode : scopeCodes) {
            records.add(new ApplicationClientScope()
                    .setTenantId(tenantId)
                    .setAppId(appId)
                    .setScopeCode(scopeCode)
                    .setAutoApprove(Boolean.FALSE));
        }
        saveBatch(records);
        evictProtocolCache(appId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void removeByAppId(String appId) {
        if (appId == null || appId.trim().isEmpty()) {
            return;
        }
        remove(new LambdaQueryWrapper<ApplicationClientScope>().eq(ApplicationClientScope::getAppId, appId));
        evictProtocolCache(appId);
    }

    /**
     * 失效协议查询缓存。
     *
     * <p>关联关系是安全敏感配置（授权准入），写后必须立即失效；失效失败直接抛出，避免旧关联继续放行。</p>
     *
     * @param appId 应用标识
     */
    private void evictProtocolCache(String appId) {
        if (appId == null || appId.trim().isEmpty()) {
            return;
        }
        cacheService.del(AuthCacheKey.applicationClientScopeProtocolKey(appId.trim()));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Set<String> listDistinctScopeCodesByTenantId(String tenantId) {
        if (tenantId == null || tenantId.trim().isEmpty()) {
            return Collections.emptySet();
        }
        Set<String> codes = new LinkedHashSet<>();
        for (ApplicationClientScope row : list(new LambdaQueryWrapper<ApplicationClientScope>()
                .select(ApplicationClientScope::getScopeCode)
                .eq(ApplicationClientScope::getTenantId, tenantId))) {
            if (row.getScopeCode() != null && !row.getScopeCode().trim().isEmpty()) {
                codes.add(row.getScopeCode());
            }
        }
        return codes;
    }
}
