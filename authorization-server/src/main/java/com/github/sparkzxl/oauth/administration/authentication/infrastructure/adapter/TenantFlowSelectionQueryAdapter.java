package com.github.sparkzxl.oauth.administration.authentication.infrastructure.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantFlowSelectionRepository;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantFlowSelection;
import com.github.sparkzxl.oauth.administration.shared.contract.flow.TenantFlowSelectionQuery;
import com.github.sparkzxl.oauth.administration.shared.contract.flow.FlowSelectionSnapshot;
import org.springframework.stereotype.Component;

/**
 * 保持原查询条件及租户拦截规则，只有数据 owner 可访问持久化模型。
 *
 * @author zhouxinlei
 * @since 2026-10-23
 */
@Component
@RequiredArgsConstructor
public class TenantFlowSelectionQueryAdapter implements TenantFlowSelectionQuery {
    private final TenantFlowSelectionRepository repository;

    @Override
    public FlowSelectionSnapshot findTenantSelection(String tenantId, String flowType) {
        TenantFlowSelection row = repository.getOne(new LambdaQueryWrapper<TenantFlowSelection>()
                .eq(TenantFlowSelection::getTenantId, tenantId)
                .eq(TenantFlowSelection::getFlowType, flowType));
        return row == null ? null : new FlowSelectionSnapshot(row.getSelectionMode(), row.getCustomFlowKey());
    }
}
