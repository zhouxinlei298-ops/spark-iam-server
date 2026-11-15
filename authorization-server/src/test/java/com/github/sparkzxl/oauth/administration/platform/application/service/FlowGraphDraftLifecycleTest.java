package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.github.sparkzxl.iam.flow.FlowContext;
import com.github.sparkzxl.iam.flow.FlowType;
import com.github.sparkzxl.iam.flow.task.FlowTask;
import com.github.sparkzxl.iam.flow.task.FlowTaskContract;
import com.github.sparkzxl.iam.flow.task.FlowTaskRegistry;
import com.github.sparkzxl.iam.flow.task.FlowTaskResult;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * 结果边是草稿内容的一部分：校验和内容摘要都必须感知它。
 *
 * @author zhouxinlei
 * @since 2026-08-04
 */
class FlowGraphDraftLifecycleTest {

    @Test
    void rejectsEdgeWhoseTargetFlowNodeKeyDoesNotExist() {
        FlowPublishValidator validator = new FlowPublishValidator(new FlowTaskRegistry(
                Collections.singletonList(task("identity-verification")), Collections.emptyList()), null);

        FlowPublishValidator.ValidationResult result = validator.validate("browser",
                Collections.singletonList(execution("id-1", "identity-verification", "REQUIRED")),
                Collections.singletonList(edge("id-1", "missing", "SUCCESS")));

        assertFalse(result.isValid());
        org.junit.jupiter.api.Assertions.assertTrue(result.getErrors().stream()
                .anyMatch(error -> error.contains("结果边目标不存在")));
    }

    @Test
    void allowsShowPageWithoutFlowNodeKeyTarget() {
        FlowPublishValidator validator = new FlowPublishValidator(new FlowTaskRegistry(
                Collections.singletonList(task("identity-verification")), Collections.emptyList()), null);

        FlowPublishValidator.ValidationResult result = validator.validate("browser",
                Collections.singletonList(execution("id-1", "identity-verification", "REQUIRED")),
                java.util.Arrays.asList(
                        edge("id-1", null, "SUCCESS"),
                        edge("id-1", null, "ERROR")));

        org.junit.jupiter.api.Assertions.assertTrue(result.isValid());
    }

    @Test
    void includesCanonicalEdgesInContentHash() {
        FlowContentHashCalculator calculator = new FlowContentHashCalculator();
        List<Map<String, Object>> executions = Collections.singletonList(
                execution("id-1", "identity-verification", "REQUIRED"));

        String continueHash = calculator.calculate("browser", "浏览器登录", "", executions,
                Collections.singletonList(edge("id-1", "id-1", "SUCCESS")));
        String terminateHash = calculator.calculate("browser", "浏览器登录", "", executions,
                Collections.singletonList(edge("id-1", "id-1", "ERROR")));

        assertNotEquals(continueHash, terminateHash);
    }

    private static FlowTask task(String id) {
        return new FlowTask() {
            @Override
            public String id() {
                return id;
            }

            @Override
            public FlowTaskContract contract() {
                return FlowTaskContract.supported(Collections.singleton(FlowType.BROWSER));
            }

            @Override
            public FlowTaskResult execute(FlowContext context) {
                return new FlowTaskResult.Continue();
            }
        };
    }

    private static Map<String, Object> execution(String flowNodeKey, String taskId, String requirement) {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("flowNodeKey", flowNodeKey);
        value.put("taskId", taskId);
        value.put("requirement", requirement);
        return value;
    }

    /**
     * 结果边夹具：与编译产物一致，用 {@code route_directive} 表达"是否还有下一跳"，
     * {@code action} 镜像列已退役，不再出现在图中。
     */
    private static Map<String, Object> edge(String source, String target, String outcome) {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("sourceFlowNodeKey", source);
        value.put("targetFlowNodeKey", target);
        value.put("routeDirective", target == null ? "TERMINATE" : "NEXT");
        value.put("outcome", outcome);
        return value;
    }
}
