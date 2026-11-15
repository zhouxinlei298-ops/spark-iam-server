package com.github.sparkzxl.oauth.administration.oauth.infrastructure.adapter;

import java.util.Collection;
import java.util.List;
import java.util.Collections;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ScopeClaimMapperRepository;
import com.github.sparkzxl.oauth.administration.shared.contract.scope.ClaimMapperQuery;
import com.github.sparkzxl.oauth.administration.shared.contract.scope.ClaimMapperSnapshot;
import org.springframework.stereotype.Component;

/**
 * 由数据 owner 映射不可变快照，不吞掉异常、不改变授权策略。
 *
 * @author zhouxinlei
 * @since 2026-10-23
 */
@Component
@RequiredArgsConstructor
public class ClaimMapperQueryAdapter implements ClaimMapperQuery {
    private final ScopeClaimMapperRepository repository;

    @Override
    public List<ClaimMapperSnapshot> listEnabledByScopeCodes(Collection<String> scopeCodes) {
        return Collections.unmodifiableList(repository.listEnabledByScopeCodes(scopeCodes).stream().map(row -> ClaimMapperSnapshot.builder()
                .id(row.getId())
                .scopeCode(row.getScopeCode())
                .claimName(row.getClaimName())
                .sourceType(row.getSourceType())
                .sourceExpr(row.getSourceExpr())
                .tokenTargets(row.getTokenTargets())
                .consentRequired(row.getConsentRequired())
                .sortOrder(row.getSortOrder())
                .enabled(row.getEnabled())
                .build()).collect(Collectors.toList()));
    }
}
