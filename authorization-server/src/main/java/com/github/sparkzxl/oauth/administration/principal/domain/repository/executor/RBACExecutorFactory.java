package com.github.sparkzxl.oauth.administration.principal.domain.repository.executor;

import com.github.sparkzxl.core.util.ArgumentAssert;
import com.google.common.collect.Maps;
import java.util.List;
import java.util.Map;
import org.apache.commons.collections4.CollectionUtils;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.RBACModelEnum;
import org.springframework.stereotype.Component;

/**
 * RBAC权限模型加载工厂
 *
 * @author zhouxinlei
 * @since 2022-03-05 14:50:16
 */
@Component
public class RBACExecutorFactory {

    private final Map<RBACModelEnum, IRBACExecutor> rbacExecutorMap = Maps.newHashMap();

    /**
     * RBACExecutorFactory构造器。
     *
     * @param workflowActionHandlers workflowAction处理器参数
     */
    public RBACExecutorFactory(final List<IRBACExecutor> workflowActionHandlers) {
        if (CollectionUtils.isNotEmpty(workflowActionHandlers)) {
            workflowActionHandlers.forEach(workflowActionHandler -> {
                rbacExecutorMap.put(workflowActionHandler.type(), workflowActionHandler);
            });
        }
    }

    /**
     * 获取Executor。
     *
     * @param modelEnum 模型枚举参数
     * @return 处理结果
     */
    public IRBACExecutor getExecutor(RBACModelEnum modelEnum) {
        IRBACExecutor workflowActionHandler = rbacExecutorMap.get(modelEnum);
        ArgumentAssert.notNull(workflowActionHandler, "未知权限模型");
        return workflowActionHandler;
    }
}
