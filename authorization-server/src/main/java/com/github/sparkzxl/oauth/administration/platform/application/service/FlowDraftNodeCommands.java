package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.github.sparkzxl.core.util.ArgumentAssert;
import com.github.sparkzxl.iam.flow.task.FlowTask;
import com.github.sparkzxl.iam.flow.task.FlowTaskRegistry;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowDraftNodeInsertDTO;

/**
 * <p>
 * 平台/租户共用的草稿节点变更编排（插入、删除、改条件）。只共享已证明等价的编排；
 * 定义类型、仓储、租户上下文与持久化由 {@link Scope} 适配，事务边界仍由各 Service 方法持有。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-19
 */
public final class FlowDraftNodeCommands {

    private FlowDraftNodeCommands() {
    }

    /**
     * 作用域适配：把平台/租户差异（定义、仓储、租户上下文、持久化）收敛到少量回调。
     *
     * @author zhouxinlei
     * @since 2026-09-19
     */
    public interface Scope {
        /**
         * 校验草稿存在且为 DRAFT，返回 flowType 与展示字段。
         *
         * @param draftId 草稿ID
         * @return 处理结果
         */
        DraftMeta requireDraft(Long draftId);

        /**
         * 读取执行节点。
         *
         * @param draftId  草稿ID
         * @param flowType 流程类型参数
         * @return 结果列表，无匹配记录时为空
         */
        List<Map<String, Object>> loadExecutions(Long draftId, String flowType);

        /**
         * 持久化整图（含边重编译）。
         *
         * @param draftId     草稿ID
         * @param flowType    流程类型参数
         * @param executions  执行参数
         * @param lockVersion lock版本参数
         * @param displayName display名称参数
         * @param description description参数
         */
        void persist(Long draftId, String flowType, List<Map<String, Object>> executions,
                     Integer lockVersion, String displayName, String description);
    }

    /**
     * 草稿定义的最小投影。
     *
     * @author zhouxinlei
     * @since 2026-09-19
     */
    public static final class DraftMeta {
        private final String flowType;
        private final String displayName;
        private final String description;

        public DraftMeta(String flowType, String displayName, String description) {
            this.flowType = flowType;
            this.displayName = displayName;
            this.description = description;
        }

        public String flowType() {
            return flowType;
        }

        public String displayName() {
            return displayName;
        }

        public String description() {
            return description;
        }
    }

    public static void insert(FlowTaskRegistry taskRegistry, Scope scope, Long draftId,
                       FlowDraftNodeInsertDTO command) {
        DraftMeta meta = scope.requireDraft(draftId);
        ArgumentAssert.isTrue(!FlowDraftGraphSupport.isBlank(command.getTaskId()), "taskId 不能为空");
        FlowTask task = taskRegistry.find(command.getTaskId());
        ArgumentAssert.notNull(task, "未注册的任务: " + command.getTaskId());

        List<Map<String, Object>> executions = scope.loadExecutions(draftId, meta.flowType());
        Map<String, Object> newNode = new LinkedHashMap<>();
        newNode.put("taskId", command.getTaskId());
        newNode.put("flowNodeKey", UUID.randomUUID().toString().replace("-", ""));
        newNode.put("requirement",
                FlowDraftGraphSupport.isBlank(command.getRequirement()) ? "REQUIRED" : command.getRequirement());
        newNode.put("conditionEvaluatorId", command.getConditionEvaluatorId());
        executions.add(newNode);
        scope.persist(draftId, meta.flowType(), executions, command.getLockVersion(),
                meta.displayName(), meta.description());
    }

    public static void remove(Scope scope, Long draftId, String flowNodeKey, Integer lockVersion) {
        DraftMeta meta = scope.requireDraft(draftId);
        ArgumentAssert.isTrue(!FlowDraftGraphSupport.isBlank(flowNodeKey), "flowNodeKey 不能为空");
        List<Map<String, Object>> executions = scope.loadExecutions(draftId, meta.flowType());
        Map<String, Object> removed = FlowDraftGraphSupport.removeByKey(executions, flowNodeKey);
        ArgumentAssert.notNull(removed, "草稿中不存在该 flowNodeKey: " + flowNodeKey);
        scope.persist(draftId, meta.flowType(), executions, lockVersion,
                meta.displayName(), meta.description());
    }

    public static void updateCondition(Scope scope, Long draftId, String flowNodeKey,
                                String conditionEvaluatorId, Integer lockVersion) {
        DraftMeta meta = scope.requireDraft(draftId);
        ArgumentAssert.isTrue(!FlowDraftGraphSupport.isBlank(flowNodeKey), "flowNodeKey 不能为空");
        List<Map<String, Object>> executions = scope.loadExecutions(draftId, meta.flowType());
        for (Map<String, Object> exec : executions) {
            if (flowNodeKey.equals(FlowDraftGraphSupport.asString(exec.get("flowNodeKey")))) {
                exec.put("conditionEvaluatorId",
                        FlowDraftGraphSupport.isBlank(conditionEvaluatorId) ? null : conditionEvaluatorId);
                break;
            }
        }
        scope.persist(draftId, meta.flowType(), executions, lockVersion,
                meta.displayName(), meta.description());
    }
}
