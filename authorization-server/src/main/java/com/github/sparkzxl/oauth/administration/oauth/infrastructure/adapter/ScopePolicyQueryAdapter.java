package com.github.sparkzxl.oauth.administration.oauth.infrastructure.adapter;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.OauthScopeRepository;
import com.github.sparkzxl.oauth.administration.shared.contract.scope.ScopePolicyQuery;
import com.github.sparkzxl.oauth.administration.shared.contract.scope.ScopePolicySnapshot;
import org.springframework.stereotype.Component;

/**
 * 由数据 owner 映射不可变快照，不吞掉异常、不改变授权策略。
 *
 * @author zhouxinlei
 * @since 2026-10-23
 */
@Component
@RequiredArgsConstructor
public class ScopePolicyQueryAdapter implements ScopePolicyQuery {
    private final OauthScopeRepository repository;

    @Override
    public List<ScopePolicySnapshot> listByScopeCodes(Collection<String> scopeCodes) {
        return Collections.unmodifiableList(repository.listByScopeCodes(scopeCodes).stream().map(row -> ScopePolicySnapshot.builder()
                .scopeCode(row.getScopeCode())
                .scopeName(row.getScopeName())
                .description(row.getDescription())
                .build()).collect(Collectors.toList()));
    }

    @Override
    public Set<String> listConsentRequiredScopeCodes() {
        return Collections.unmodifiableSet(new LinkedHashSet<>(repository.listConsentRequiredScopeCodes()));
    }

    @Override
    public Set<String> listDiscoveryEnabledScopeCodes() {
        return Collections.unmodifiableSet(new LinkedHashSet<>(repository.listDiscoveryEnabledScopeCodes()));
    }

    @Override
    public Set<String> listHiddenFromConsentScopeCodes() {
        return Collections.unmodifiableSet(new LinkedHashSet<>(repository.listHiddenFromConsentScopeCodes()));
    }
}
