package com.github.sparkzxl.oauth.administration.oauth.infrastructure.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper.ApplicationClientFlowBindingMapper;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClientFlowBinding;
import com.github.sparkzxl.oauth.administration.shared.contract.flow.ClientFlowBindingQuery;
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
public class ClientFlowBindingQueryAdapter implements ClientFlowBindingQuery {
    private final ApplicationClientFlowBindingMapper repository;

    @Override
    public FlowSelectionSnapshot findClientBinding(String clientId, String flowType) {
        ApplicationClientFlowBinding row = repository.selectOne(new LambdaQueryWrapper<ApplicationClientFlowBinding>()
                .eq(ApplicationClientFlowBinding::getClientId, clientId)
                .eq(ApplicationClientFlowBinding::getFlowType, flowType));
        return row == null ? null : new FlowSelectionSnapshot(row.getSelectionMode(), row.getCustomFlowKey());
    }
}
