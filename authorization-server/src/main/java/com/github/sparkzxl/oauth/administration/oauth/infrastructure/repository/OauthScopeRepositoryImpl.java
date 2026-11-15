package com.github.sparkzxl.oauth.administration.oauth.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.sparkzxl.cache.service.CacheService;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.OauthScopeRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.OauthScope;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper.OauthScopeMapper;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.cache.AuthCacheKey;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 全局Scope目录 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 09:58:26
 */
@Repository
@RequiredArgsConstructor
public class OauthScopeRepositoryImpl extends ServiceImpl<OauthScopeMapper, OauthScope> implements OauthScopeRepository {

    private static final String FLAG_CONSENT_REQUIRED = "consent_required";
    private static final String FLAG_HIDDEN_FROM_CONSENT = "hidden_from_consent";
    private static final String FLAG_DISCOVERY_ENABLED = "discovery_enabled";

    /**
     * 全局 Scope 标志目录缓存。
     *
     * <p>同意判定（{@code consent_required}、{@code display_on_consent}）在一次授权交互里会被框架求值
     * 多次，此前每次都打库；目录由管理端维护、变更极少，因此按标志缓存并在 Scope 写路径立即失效。</p>
     */
    private final CacheService cacheService;

    /**
     * {@inheritDoc}
     */
    @Override
    public List<OauthScope> listByScopeCodes(Collection<String> scopeCodes) {
        if (scopeCodes == null || scopeCodes.isEmpty()) {
            return Collections.emptyList();
        }
        // 同意页渲染、最小 ACR 查询与 scope 校验读同一份全局目录：整目录缓存一次，之后按编码过滤。
        Set<String> wanted = new LinkedHashSet<>();
        for (String code : scopeCodes) {
            if (code != null && !code.trim().isEmpty()) {
                wanted.add(code.trim());
            }
        }
        if (wanted.isEmpty()) {
            return Collections.emptyList();
        }
        List<OauthScope> matched = new ArrayList<>();
        for (OauthScope scope : directory()) {
            if (scope != null && wanted.contains(scope.getScopeCode())) {
                matched.add(scope);
            }
        }
        return matched;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Set<String> listConsentRequiredScopeCodes() {
        return flagCached(FLAG_CONSENT_REQUIRED, this::loadConsentRequiredScopeCodes);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Set<String> listDiscoveryEnabledScopeCodes() {
        return flagCached(FLAG_DISCOVERY_ENABLED, this::loadDiscoveryEnabledScopeCodes);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Set<String> listHiddenFromConsentScopeCodes() {
        return flagCached(FLAG_HIDDEN_FROM_CONSENT, this::loadHiddenFromConsentScopeCodes);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean save(OauthScope entity) {
        boolean saved = super.save(entity);
        if (saved) {
            evictDirectoryCaches();
        }
        return saved;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean update(OauthScope entity, Wrapper<OauthScope> updateWrapper) {
        boolean updated = super.update(entity, updateWrapper);
        if (updated) {
            evictDirectoryCaches();
        }
        return updated;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean removeById(Serializable id) {
        boolean removed = super.removeById(id);
        if (removed) {
            evictDirectoryCaches();
        }
        return removed;
    }

    private Set<String> flagCached(String flag, Supplier<Set<String>> loader) {
        Set<String> cached = cacheService.get(AuthCacheKey.oauthScopeFlagKey(flag), key -> loader.get(), false);
        // 调用方可能继续加工集合，返回防御性副本，避免污染缓存内容。
        return cached == null ? Collections.emptySet() : new LinkedHashSet<>(cached);
    }

    /**
     * 读取全局 Scope 目录（带 12h 兜底 TTL）。
     *
     * @return 目录行（防御性副本，避免调用方污染缓存内容）
     */
    private List<OauthScope> directory() {
        List<OauthScope> cached = cacheService.get(AuthCacheKey.oauthScopeDirectoryKey(),
                key -> list(new LambdaQueryWrapper<OauthScope>()), false);
        return cached == null ? Collections.emptyList() : new ArrayList<>(cached);
    }

    private void evictDirectoryCaches() {
        cacheService.del(AuthCacheKey.oauthScopeFlagKey(FLAG_CONSENT_REQUIRED),
                AuthCacheKey.oauthScopeFlagKey(FLAG_HIDDEN_FROM_CONSENT),
                AuthCacheKey.oauthScopeFlagKey(FLAG_DISCOVERY_ENABLED),
                AuthCacheKey.oauthScopeDirectoryKey());
    }

    private Set<String> loadConsentRequiredScopeCodes() {
        Set<String> codes = new LinkedHashSet<>();
        for (OauthScope scope : list(new LambdaQueryWrapper<OauthScope>()
                .select(OauthScope::getScopeCode)
                .eq(OauthScope::getConsentRequired, Boolean.TRUE)
                .eq(OauthScope::getStatus, Boolean.TRUE))) {
            if (scope.getScopeCode() != null) {
                codes.add(scope.getScopeCode());
            }
        }
        return codes;
    }

    private Set<String> loadDiscoveryEnabledScopeCodes() {
        Set<String> codes = new LinkedHashSet<>();
        for (OauthScope scope : list(new LambdaQueryWrapper<OauthScope>()
                .select(OauthScope::getScopeCode)
                .eq(OauthScope::getDiscoveryEnabled, Boolean.TRUE)
                .eq(OauthScope::getStatus, Boolean.TRUE))) {
            if (scope.getScopeCode() != null) {
                codes.add(scope.getScopeCode());
            }
        }
        return codes;
    }

    private Set<String> loadHiddenFromConsentScopeCodes() {
        Set<String> codes = new LinkedHashSet<>();
        for (OauthScope scope : list(new LambdaQueryWrapper<OauthScope>()
                .select(OauthScope::getScopeCode)
                .eq(OauthScope::getDisplayOnConsent, Boolean.FALSE)
                .eq(OauthScope::getStatus, Boolean.TRUE))) {
            if (scope.getScopeCode() != null) {
                codes.add(scope.getScopeCode());
            }
        }
        return codes;
    }
}
