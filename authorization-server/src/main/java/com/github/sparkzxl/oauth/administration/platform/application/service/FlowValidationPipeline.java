package com.github.sparkzxl.oauth.administration.platform.application.service;

import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * <p>
 * Flow 保存/发布/校验共用的门禁编排：把“发布校验”和“编译/组拓扑诊断”分开返回，
 * 由各入口按既有契约格式化（保存/发布保留 {@code 校验失败} / {@code 组校验失败} 前缀，
 * 校验端点合并诊断），从而在共享同一逻辑的同时不改变可观察行为。
 * </p>
 *
 * <p>提交集入口总是编译一次并以编译结果边复跑发布校验；持久化入口在给定边上复跑发布校验，
 * 仅当存在组定义时才编译做组拓扑校验，避免无组场景多一次编译。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-19
 */
@Component
public class FlowValidationPipeline {

    private final FlowTopologyCompilationService compilationService;
    private final FlowPublishValidator publishValidator;

    /**
     * FlowValidationPipeline构造器。
     *
     * @param compilationService compilation服务参数
     * @param publishValidator   发布校验器参数
     */
    public FlowValidationPipeline(FlowTopologyCompilationService compilationService,
                                  FlowPublishValidator publishValidator) {
        this.compilationService = compilationService;
        this.publishValidator = publishValidator;
    }

    /**
     * 校验尚未持久化的提交集：编译一次（含组拓扑）并以编译结果边复跑发布校验。
     *
     * @param flowType   Flow 类型
     * @param executions 提交的执行节点
     * @param groups     显式组定义；null 或空表示不校验组规则
     * @return 分离后的发布校验与编译结果
     */
    public Result validateSubmitted(String flowType, List<Map<String, Object>> executions,
                                    List<Map<String, Object>> groups) {
        FlowTopologyCompilationService.CompileResult topology =
                compilationService.compile(flowType, executions, groups);
        FlowPublishValidator.ValidationResult validation =
                publishValidator.validate(flowType, executions, topology.edges());
        return new Result(validation, topology);
    }

    /**
     * 校验已持久化的执行/边：在给定边上复跑发布校验；仅当存在组定义时才编译做组拓扑校验。
     *
     * @param flowType   Flow 类型
     * @param executions 已持久化的执行节点
     * @param edges      已持久化的结果边
     * @param groups     显式组定义；null 或空表示不校验组规则（不编译）
     * @return 分离后的发布校验与可选编译结果
     */
    public Result validatePersisted(String flowType, List<Map<String, Object>> executions,
                                    List<Map<String, Object>> edges, List<Map<String, Object>> groups) {
        FlowPublishValidator.ValidationResult validation =
                publishValidator.validate(flowType, executions, edges);
        FlowTopologyCompilationService.CompileResult topology =
                (groups == null || groups.isEmpty())
                        ? null : compilationService.compile(flowType, executions, groups);
        return new Result(validation, topology);
    }

    /**
     * 单次门禁的分离结果。
     *
     * @author zhouxinlei
     * @since 2026-09-19
     */
    public static final class Result {
        private final FlowPublishValidator.ValidationResult validation;
        private final FlowTopologyCompilationService.CompileResult topology;

        private Result(FlowPublishValidator.ValidationResult validation,
                       FlowTopologyCompilationService.CompileResult topology) {
            this.validation = validation;
            this.topology = topology;
        }

        /**
         * 校验。
         *
         * @return 处理结果
         */
        public FlowPublishValidator.ValidationResult validation() {
            return validation;
        }

        /**
         * 组拓扑编译结果；无组、未编译时为 null。
         *
         * @return 处理结果
         */
        public FlowTopologyCompilationService.CompileResult topology() {
            return topology;
        }
    }
}
