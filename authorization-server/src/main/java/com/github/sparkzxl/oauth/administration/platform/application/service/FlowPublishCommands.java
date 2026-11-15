package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.github.sparkzxl.core.util.ArgumentAssert;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * <p>
 * 平台/租户共用的「发布草稿」编排：加载草稿 → 发布校验（含组拓扑）→ 计算 content_hash →
 * 退役旧版本 → 发布新版本 → 副作用（outbox / 审计 / metrics / selection）→ 返回版本信息。
 * </p>
 *
 * <p>只共享已证明等价的顺序与校验；定义实体/仓储、租户上下文、事件 payload 与 metrics 标签
 * 由 {@link Scope} 适配，{@code @Transactional} 仍留在各 Service 方法上。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-19
 */
public final class FlowPublishCommands {

    private FlowPublishCommands() {
    }

    /**
     * 发布编排的作用域适配。
     *
     * @author zhouxinlei
     * @since 2026-09-19
     */
    public interface Scope<D> {
        /**
         * 校验草稿存在、处于 DRAFT 且锁版本匹配，返回定义实体。
         *
         * @param draftId     草稿ID
         * @param lockVersion lock版本参数
         * @return 处理结果
         */
        D requireDraft(Long draftId, Integer lockVersion);

        /**
         * 流程类型。
         *
         * @param draft 草稿参数
         * @return 字符串结果
         */
        String flowType(D draft);

        /**
         * display名称。
         *
         * @param draft 草稿参数
         * @return 字符串结果
         */
        String displayName(D draft);

        /**
         * 描述。
         *
         * @param draft 草稿参数
         * @return 字符串结果
         */
        String description(D draft);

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

        /**
         * 组映射。
         *
         * @param draftId 草稿ID
         * @return 结果列表，无匹配记录时为空
         */
        List<Map<String, Object>> groupMaps(Long draftId);

        /**
         * 退役同类型的旧发布版本；返回旧版本号，无旧版本时返回 null。
         *
         * @param draft 草稿参数
         * @return 受影响行数
         */
        Integer retireOld(D draft);

        /**
         * 乐观锁更新为已发布版本，并把实体字段同步为发布态。
         *
         * @param draft       草稿参数
         * @param lockVersion lock版本参数
         * @param contentHash 内容Hash参数
         * @param now         now参数
         */
        void publishNew(D draft, Integer lockVersion, String contentHash, LocalDateTime now);

        /**
         * 发布副作用：outbox 事件、安全审计、metrics（租户额外处理 selection）。
         *
         * @param draft       草稿参数
         * @param contentHash 内容Hash参数
         * @param oldVersion  old版本参数
         * @param now         now参数
         */
        void afterPublish(D draft, String contentHash, Integer oldVersion, LocalDateTime now);

        /**
         * 版本信息。
         *
         * @param draft       草稿参数
         * @param contentHash 内容Hash参数
         * @param now         now参数
         * @return 键值对结果
         */
        Map<String, Object> versionInfo(D draft, String contentHash, LocalDateTime now);
    }

    public static <D> Map<String, Object> publish(Scope<D> scope, FlowValidationPipeline pipeline,
                                           FlowContentHashCalculator hashCalculator,
                                           Long draftId, Integer lockVersion) {
        D draft = scope.requireDraft(draftId, lockVersion);
        String flowType = scope.flowType(draft);

        List<Map<String, Object>> executions = scope.loadExecutions(draftId, flowType);
        List<Map<String, Object>> edges = scope.loadEdges(draftId);
        List<Map<String, Object>> groups = scope.groupMaps(draftId);

        FlowValidationPipeline.Result validation =
                pipeline.validatePersisted(flowType, executions, edges, groups);
        ArgumentAssert.isTrue(validation.validation().isValid(),
                "校验失败: " + String.join("; ", validation.validation().getErrors()));
        if (validation.topology() != null) {
            ArgumentAssert.isTrue(validation.topology().valid(),
                    "组校验失败: " + String.join("; ", validation.topology().diagnostics()));
        }

        String contentHash = hashCalculator.calculate(flowType, scope.displayName(draft),
                scope.description(draft), executions, edges, groups);

        Integer oldVersion = scope.retireOld(draft);
        LocalDateTime now = LocalDateTime.now();
        scope.publishNew(draft, lockVersion, contentHash, now);
        scope.afterPublish(draft, contentHash, oldVersion, now);
        return scope.versionInfo(draft, contentHash, now);
    }
}
