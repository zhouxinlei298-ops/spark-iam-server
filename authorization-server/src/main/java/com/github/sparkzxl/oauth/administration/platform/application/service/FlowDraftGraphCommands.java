package com.github.sparkzxl.oauth.administration.platform.application.service;

import java.util.List;
import java.util.Map;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowDraftGraphUpdateDTO;

/**
 * <p>
 * 平台/租户共用的「整图保存」编排：校验完整图、先落组定义、再保存图，最后按框架组规则校验。
 * 只共享已证明等价的顺序与校验；定义类型、仓储、租户上下文、组投影与组落库由 {@link UpdateScope} 适配。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-19
 */
public final class FlowDraftGraphCommands {

    private FlowDraftGraphCommands() {
    }

    /**
     * 整图保存的作用域适配。
     *
     * @author zhouxinlei
     * @since 2026-09-19
     */
    public interface UpdateScope {
        /**
         * 组定义先落库（保存图后的内容摘要才能覆盖本次提交的组结构）。
         *
         * @param draftId    草稿ID
         * @param groups     组参数
         * @param executions 执行参数
         */
        void saveGroups(Long draftId, List<Map<String, Object>> groups,
                        List<Map<String, Object>> executions);

        /**
         * 原子保存图并更新元数据/锁版本。
         *
         * @param draftId     草稿ID
         * @param executions  执行参数
         * @param lockVersion lock版本参数
         * @param displayName display名称参数
         * @param description description参数
         * @return 是否成功
         */
        boolean saveGraph(Long draftId, List<Map<String, Object>> executions, Integer lockVersion,
                          String displayName, String description);

        /**
         * 读取定义当前 Flow 类型。
         *
         * @param draftId 草稿ID
         * @return 字符串结果
         */
        String flowType(Long draftId);

        /**
         * 读取已持久化的执行节点。
         *
         * @param draftId  草稿ID
         * @param flowType 流程类型参数
         * @return 结果列表，无匹配记录时为空
         */
        List<Map<String, Object>> loadExecutions(Long draftId, String flowType);

        /**
         * 读取已持久化的组定义投影。
         *
         * @param draftId 草稿ID
         * @return 结果列表，无匹配记录时为空
         */
        List<Map<String, Object>> groupMaps(Long draftId);

        /**
         * 按框架组规则校验；诊断非空即失败。
         *
         * @param flowType   流程类型参数
         * @param executions 执行参数
         * @param groups     组参数
         */
        void assertGroupTopology(String flowType, List<Map<String, Object>> executions,
                                 List<Map<String, Object>> groups);
    }

    public static boolean updateGraph(UpdateScope scope, Long draftId, FlowDraftGraphUpdateDTO graph) {
        FlowDraftGraphSupport.assertCompleteGraph(graph);
        FlowDraftGraphSupport.assertStableFlowNodeKeys(graph.getExecutions());
        // 组定义先落库，保存图时计算的内容摘要才能覆盖本次提交的组结构；二者同属一个事务。
        scope.saveGroups(draftId, graph.getGroups(), graph.getExecutions());
        boolean saved = scope.saveGraph(draftId, graph.getExecutions(), graph.getLockVersion(),
                graph.getDisplayName(), graph.getDescription());
        String flowType = scope.flowType(draftId);
        scope.assertGroupTopology(flowType, scope.loadExecutions(draftId, flowType),
                scope.groupMaps(draftId));
        return saved;
    }
}
