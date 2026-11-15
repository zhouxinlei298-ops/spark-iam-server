package com.github.sparkzxl.oauth.administration.oauth.infrastructure.adapter;

import java.util.List;
import java.util.Collections;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationClientScopeRepository;
import com.github.sparkzxl.oauth.administration.shared.contract.scope.ClientScopePolicyQuery;
import com.github.sparkzxl.oauth.administration.shared.contract.scope.ClientScopePolicySnapshot;
import org.springframework.stereotype.Component;

/**
 * 由数据 owner 映射不可变快照，不吞掉异常、不改变授权策略。
 *
 * @author zhouxinlei
 * @since 2026-10-23
 */
@Component
@RequiredArgsConstructor
public class ClientScopePolicyQueryAdapter implements ClientScopePolicyQuery {
    private final ApplicationClientScopeRepository repository;

    @Override
    public List<ClientScopePolicySnapshot> listByAppIdForProtocol(String appId) {
        return Collections.unmodifiableList(repository.listByAppIdForProtocol(appId).stream().map(row -> ClientScopePolicySnapshot.builder()
                .scopeCode(row.getScopeCode())
                .autoApprove(row.getAutoApprove())
                .build()).collect(Collectors.toList()));
    }
}
