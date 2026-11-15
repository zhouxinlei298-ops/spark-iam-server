package com.github.sparkzxl.oauth.administration.platform.application.service;

import java.util.List;
import java.util.Map;

/**
 * <p>
 * 平台/租户共用的草稿详情读取编排：加载定义 → 版本信息投影 → 挂载执行节点与结果边。
 * 只共享已证明等价的结构；定义实体/仓储、错误文案与版本信息形状由 {@link Scope} 适配。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-19
 */
public final class FlowDraftReadCommands {

    private FlowDraftReadCommands() {
    }

    /**
     * 草稿详情读取的作用域适配。
     *
     * @author zhouxinlei
     * @since 2026-09-19
     */
    public interface Scope<D> {
        /**
         * 读取定义；不存在时按作用域文案失败。
         *
         * @param draftId 草稿ID
         * @return 处理结果
         */
        D requireDraft(Long draftId);

        /**
         * 流程类型。
         *
         * @param draft 草稿参数
         * @return 字符串结果
         */
        String flowType(D draft);

        /**
         * 定义元数据的版本信息投影。
         *
         * @param draft 草稿参数
         * @return 键值对结果
         */
        Map<String, Object> versionInfo(D draft);

        /**
         * 加载执行。
         *
         * @param draftId  草稿ID
         * @param flowType 流程类型参数
         * @return 结果列表，无匹配记录时为空
         */
        List<Map<String, Object>> loadExecutions(Long draftId, String flowType);

        /**
         * 加载连线。
         *
         * @param draftId 草稿ID
         * @return 结果列表，无匹配记录时为空
         */
        List<Map<String, Object>> loadEdges(Long draftId);
    }

    public static <D> Map<String, Object> draft(Scope<D> scope, Long draftId) {
        D draft = scope.requireDraft(draftId);
        Map<String, Object> result = scope.versionInfo(draft);
        result.put("executions", scope.loadExecutions(draftId, scope.flowType(draft)));
        result.put("edges", scope.loadEdges(draftId));
        return result;
    }
}
