package com.github.sparkzxl.oauth.administration.oauth.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.sparkzxl.cache.service.CacheService;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationClientScopeRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClientScope;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper.ApplicationClientScopeMapper;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.cache.AuthCacheKey;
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
        if (tenantId == null || tenantId.trim().isEmpty()) {
            throw new IllegalArgumentException("tenantId must not be blank");
        }
        if (appId == null || appId.trim().isEmpty()) {
            throw new IllegalArgumentException("appId must not be blank");
        }
        String normalizedTenantId = tenantId.trim();
        String normalizedAppId = appId.trim();
        if (scopeCodes == null || scopeCodes.isEmpty()) {
            removeByAppId(normalizedAppId);
            return;
        }
        // 客户端更新可增删 Scope，但不能整表重建：保留关联的 auto_approve 是 Scope 级同意策略的事实来源。
        List<ApplicationClientScope> existingRecords = list(new LambdaQueryWrapper<ApplicationClientScope>()
                .eq(ApplicationClientScope::getTenantId, normalizedTenantId)
                .eq(ApplicationClientScope::getAppId, normalizedAppId));
        Set<String> desiredScopeCodes = new LinkedHashSet<>();
        List<ApplicationClientScope> records = new ArrayList<>();
        for (String scopeCode : scopeCodes) {
            if (scopeCode == null || scopeCode.trim().isEmpty()) {
                continue;
            }
            String desiredScopeCode = scopeCode.trim();
            if (desiredScopeCodes.add(desiredScopeCode) && existingRecords.stream()
                    .noneMatch(existing -> desiredScopeCode.equals(existing.getScopeCode()))) {
                records.add(new ApplicationClientScope()
                        .setTenantId(normalizedTenantId)
                        .setAppId(normalizedAppId)
                        .setScopeCode(desiredScopeCode)
                        .setAutoApprove(Boolean.FALSE));
            }
        }
        List<Long> removedIds = existingRecords.stream()
                .filter(existing -> existing.getId() != null && !desiredScopeCodes.contains(existing.getScopeCode()))
                .map(ApplicationClientScope::getId)
                .collect(Collectors.toList());
        if (!removedIds.isEmpty()) {
            remove(new LambdaQueryWrapper<ApplicationClientScope>()
                    .eq(ApplicationClientScope::getTenantId, normalizedTenantId)
                    .eq(ApplicationClientScope::getAppId, normalizedAppId)
                    .in(ApplicationClientScope::getId, removedIds));
        }
        saveBatch(records);
        evictProtocolCacheByAppId(normalizedAppId);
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
        evictProtocolCacheByAppId(appId);
    }

    /**
     * 失效协议查询缓存。
     *
     * <p>关联关系是安全敏感配置（授权准入），写后必须立即失效；失效失败直接抛出，避免旧关联继续放行。</p>
     *
     * @param appId 应用标识
     */
    @Override
    public void evictProtocolCacheByAppId(String appId) {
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
