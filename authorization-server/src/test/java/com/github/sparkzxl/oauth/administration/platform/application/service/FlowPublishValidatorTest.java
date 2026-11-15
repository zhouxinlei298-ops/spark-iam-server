package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.github.sparkzxl.iam.flow.FlowContext;
import com.github.sparkzxl.iam.flow.FlowType;
import com.github.sparkzxl.iam.flow.blueprint.FixedFlowStep;
import com.github.sparkzxl.iam.flow.blueprint.FlowSlot;
import com.github.sparkzxl.iam.flow.blueprint.FlowTypeBlueprint;
import com.github.sparkzxl.iam.flow.blueprint.FlowTypeBlueprintContributor;
import com.github.sparkzxl.iam.flow.graph.FlowEdge;
import com.github.sparkzxl.iam.flow.graph.FlowGatewayType;
import com.github.sparkzxl.iam.flow.graph.FlowOutcome;
import com.github.sparkzxl.iam.flow.graph.FlowTaskDescriptor;
import com.github.sparkzxl.iam.flow.graph.FlowTaskMetaData;
import com.github.sparkzxl.iam.flow.task.ConditionEvaluator;
import com.github.sparkzxl.iam.flow.task.FlowTask;
import com.github.sparkzxl.iam.flow.task.FlowTaskContract;
import com.github.sparkzxl.iam.flow.task.FlowTaskRegistry;
import com.github.sparkzxl.iam.flow.task.FlowTaskResult;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * 流程发布校验器测试。
 *
 * @author zhouxinlei
 * @since 2026-08-03
 */
class FlowPublishValidatorTest {

    @Test
    void rejectsBrowserFlowMissingIdentityVerificationTask() throws Exception {
        FlowPublishValidator validator = new FlowPublishValidator(new FlowTaskRegistry(
                Collections.singletonList(requiredTask("identity-verification", FlowType.BROWSER)), Collections.emptyList()), null);
        List<Map<String, Object>> executions = Collections.singletonList(execution("other-required-task", "REQUIRED", 10));

        Method validateByFlowType;
        try {
            validateByFlowType = FlowPublishValidator.class.getMethod("validate", String.class, List.class);
        } catch (NoSuchMethodException e) {
            fail("发布校验必须按 Flow 类型校验系统必要任务");
            return;
        }

        FlowPublishValidator.ValidationResult result = (FlowPublishValidator.ValidationResult)
                validateByFlowType.invoke(validator, "browser", executions);

        assertFalse(result.isValid());
        assertTrue(result.getErrors().stream()
                .anyMatch(error -> error.contains("identity-verification")));
    }

    @Test
    void rejectsConditionEvaluatorThatDoesNotSupportTheFlowType() {
        ConditionEvaluator directGrantEvaluator = new ConditionEvaluator() {
            @Override
            public String id() {
                return "direct-grant-condition";
            }

            @Override
            public FlowTaskContract contract() {
                return FlowTaskContract.supported(Collections.singleton(FlowType.DIRECT_GRANT));
            }

            @Override
            public boolean evaluate(FlowContext context) {
                return true;
            }
        };
        FlowPublishValidator validator = new FlowPublishValidator(new FlowTaskRegistry(
                Collections.singletonList(task("auth")), Collections.singletonList(directGrantEvaluator)), null);
        Map<String, Object> execution = execution("auth", "CONDITIONAL", 10);
        execution.put("conditionEvaluatorId", "direct-grant-condition");

        FlowPublishValidator.ValidationResult result = validator.validate("browser",
                Collections.singletonList(execution));

        assertFalse(result.isValid());
        assertTrue(result.getErrors().stream()
                .anyMatch(error -> error.contains("direct-grant-condition") && error.contains("browser")));
    }

    @Test
    void rejectsConditionalExecutionWithoutAnEvaluator() {
        FlowTask task = taskWithDescriptor("mfa", Collections.singleton(FlowOutcome.SUCCESS),
                Collections.singleton("risk"));
        FlowPublishValidator validator = new FlowPublishValidator(new FlowTaskRegistry(
                Collections.singletonList(task), Collections.emptyList()), null);

        FlowPublishValidator.ValidationResult result = validator.validate("browser",
                Collections.singletonList(execution("mfa", "CONDITIONAL", 10)));

        assertFalse(result.isValid());
        assertTrue(result.getErrors().stream()
                .anyMatch(error -> error.contains("CONDITIONAL") && error.contains("conditionEvaluatorId")));
    }

    @Test
    void rejectsTaskThatDoesNotSupportTheFlowType() {
        FlowTask directGrantTask = requiredTask("token-credential", FlowType.DIRECT_GRANT);
        FlowPublishValidator validator = new FlowPublishValidator(new FlowTaskRegistry(
                Collections.singletonList(directGrantTask), Collections.emptyList()), null);

        FlowPublishValidator.ValidationResult result = validator.validate("browser",
                Collections.singletonList(execution("token-credential", "REQUIRED", 10)));

        assertFalse(result.isValid());
        assertTrue(result.getErrors().stream()
                .anyMatch(error -> error.contains("token-credential") && error.contains("browser")));
    }

    @Test
    void allowsOnlyDescriptorDeclaredSemanticOutcomesForGraphEdges() {
        FlowTask semanticTask = taskWithDescriptor("mfa", Collections.singleton(FlowOutcome.of("DENIED")),
                Collections.emptySet());
        FlowPublishValidator validator = new FlowPublishValidator(new FlowTaskRegistry(
                Collections.singletonList(semanticTask), Collections.emptyList()), null);
        Map<String, Object> execution = execution("mfa", "REQUIRED", 10);
        Map<String, Object> allowedEdge = edge("mfa", null, "DENIED");
        Map<String, Object> forbiddenEdge = edge("mfa", null, "RETRY");

        assertTrue(validator.validate("browser", Collections.singletonList(execution),
                Collections.singletonList(allowedEdge)).isValid());
        assertFalse(validator.validate("browser", Collections.singletonList(execution),
                Collections.singletonList(forbiddenEdge)).isValid());
    }

    /**
     * "结果边目标是否存在"的判定改由 {@code route_directive} 驱动（原实现按已退役的 action 派生列驱动）。
     *
     * <p>NEXT 表示还有下一跳，目标必须存在；TERMINATE 系列允许终止在不存在目标上；历史行缺少
     * route_directive 时按"不要求目标"处理，与旧实现在无 action 取值时的等价分支一致。</p>
     */
    @Test
    void requiresExistingTargetOnlyForNextDirectiveEdges() {
        FlowTask task = taskWithDescriptor("password", Collections.singleton(FlowOutcome.SUCCESS),
                Collections.emptySet());
        FlowPublishValidator validator = new FlowPublishValidator(new FlowTaskRegistry(
                Collections.singletonList(task), Collections.emptyList()), null);
        List<Map<String, Object>> executions = Collections.singletonList(execution("password", "REQUIRED", 10));

        assertTrue(reportsMissingEdgeTarget(validator, executions,
                edgeWithDirective("password", "missing", "SUCCESS", "NEXT")));
        assertFalse(reportsMissingEdgeTarget(validator, executions,
                edgeWithDirective("password", "missing", "SUCCESS", "TERMINATE")));
        assertFalse(reportsMissingEdgeTarget(validator, executions,
                edge("password", "missing", "SUCCESS")));
    }

    private static boolean reportsMissingEdgeTarget(FlowPublishValidator validator,
                                                    List<Map<String, Object>> executions,
                                                    Map<String, Object> edge) {
        return validator.validate("browser", executions, Collections.singletonList(edge)).getErrors().stream()
                .anyMatch(error -> error.contains("结果边目标不存在"));
    }

    @Test
    void rejectsGraphConditionEvaluatorNotDeclaredByTaskDescriptor() {
        ConditionEvaluator evaluator = new ConditionEvaluator() {
            @Override
            public String id() {
                return "risk";
            }

            @Override
            public FlowTaskContract contract() {
                return FlowTaskContract.supported(Collections.singleton(FlowType.BROWSER));
            }

            @Override
            public boolean evaluate(FlowContext context) {
                return true;
            }
        };
        FlowTask task = taskWithDescriptor("password", Collections.singleton(FlowOutcome.SUCCESS),
                Collections.emptySet());
        FlowPublishValidator validator = new FlowPublishValidator(new FlowTaskRegistry(
                Collections.singletonList(task), Collections.singletonList(evaluator)), null);
        Map<String, Object> execution = execution("password", "CONDITIONAL", 10);
        execution.put("conditionEvaluatorId", "risk");

        FlowPublishValidator.ValidationResult result = validator.validate("browser",
                Collections.singletonList(execution), Collections.singletonList(edge("password", null, "SUCCESS")));

        assertFalse(result.isValid());
        assertTrue(result.getErrors().stream().anyMatch(error -> error.contains("显式允许")));
    }

    @Test
    void rejectsExplicitGraphWithAnUnreachableOrDanglingExecution() {
        FlowTask first = taskWithDescriptor("first", Collections.singleton(FlowOutcome.SUCCESS), Collections.emptySet());
        FlowTask second = taskWithDescriptor("second", Collections.singleton(FlowOutcome.SUCCESS), Collections.emptySet());
        FlowTask orphan = taskWithDescriptor("orphan", Collections.singleton(FlowOutcome.SUCCESS), Collections.emptySet());
        FlowPublishValidator validator = new FlowPublishValidator(new FlowTaskRegistry(
                java.util.Arrays.asList(first, second, orphan), Collections.emptyList()), null);

        Map<String, Object> firstExecution = execution("first", "REQUIRED", 10);
        Map<String, Object> secondExecution = execution("second", "REQUIRED", 20);
        Map<String, Object> orphanExecution = execution("orphan", "OPTIONAL", 30);
        FlowPublishValidator.ValidationResult result = validator.validate("browser",
                java.util.Arrays.asList(firstExecution, secondExecution, orphanExecution), java.util.Arrays.asList(
                        edge("first", "second", "SUCCESS"), edge("second", null, "SUCCESS")));

        assertFalse(result.isValid());
        assertTrue(result.getErrors().stream().anyMatch(error -> error.contains("节点 orphan 缺少结果边")));
        assertTrue(result.getErrors().stream().anyMatch(error -> error.contains("入口")));
    }


    @Test
    void rejectsExplicitGraphMissingSuccessOutcomeEdge() {
        FlowTask task = taskWithDescriptor("password",
                new java.util.LinkedHashSet<>(java.util.Arrays.asList(FlowOutcome.SUCCESS, FlowOutcome.ERROR)),
                Collections.emptySet());
        FlowPublishValidator validator = new FlowPublishValidator(new FlowTaskRegistry(
                Collections.singletonList(task), Collections.emptyList()), null);
        Map<String, Object> execution = execution("password", "REQUIRED", 10);

        // 仅 ERROR 边——SUCCESS 无边且无默认边
        FlowPublishValidator.ValidationResult result = validator.validate("browser",
                Collections.singletonList(execution),
                Collections.singletonList(edge("password", null, "ERROR")));

        assertFalse(result.isValid());
        assertTrue(result.getErrors().stream().anyMatch(error -> error.contains("SUCCESS")));
    }

    @Test
    void acceptsExplicitGraphWhenSuccessHasEdge() {
        FlowTask task = taskWithDescriptor("password",
                new java.util.LinkedHashSet<>(java.util.Arrays.asList(FlowOutcome.SUCCESS, FlowOutcome.ERROR)),
                Collections.emptySet());
        FlowPublishValidator validator = new FlowPublishValidator(new FlowTaskRegistry(
                Collections.singletonList(task), Collections.emptyList()), null);
        Map<String, Object> execution = execution("password", "REQUIRED", 10);

        FlowPublishValidator.ValidationResult result = validator.validate("browser",
                Collections.singletonList(execution), java.util.Arrays.asList(
                        edge("password", null, "SUCCESS"),
                        edge("password", null, "ERROR")));

        assertTrue(result.isValid());
    }

    @Test
    void acceptsSystemManagedNextEdgesFromTheEndpointEntry() {
        FlowTask task = taskWithDescriptor("password",
                new java.util.LinkedHashSet<>(java.util.Arrays.asList(FlowOutcome.SUCCESS, FlowOutcome.ERROR)),
                Collections.emptySet());
        FlowPublishValidator validator = new FlowPublishValidator(new FlowTaskRegistry(
                Collections.singletonList(task), Collections.emptyList()), null);
        Map<String, Object> endpointSuccess = edge("direct-grant-endpoint", "password", "SUCCESS");
        endpointSuccess.put("systemManaged", true);
        Map<String, Object> passwordSuccess = edge("password", null, "SUCCESS");
        passwordSuccess.put("systemManaged", true);
        Map<String, Object> passwordFailure = edge("password", null, "ERROR");
        passwordFailure.put("systemManaged", true);

        FlowPublishValidator.ValidationResult result = validator.validate("browser",
                Collections.singletonList(execution("password", "REQUIRED", 10)),
                java.util.Arrays.asList(endpointSuccess, passwordSuccess, passwordFailure));

        assertTrue(result.isValid(), result.getErrors().toString());
    }

    @Test
    void warnsWhenConditionalTaskSkippedOutcomeHasNoEdge() {
        FlowTask task = taskWithDescriptor("mfa",
                new java.util.LinkedHashSet<>(java.util.Arrays.asList(
                        FlowOutcome.SUCCESS, FlowOutcome.SKIPPED, FlowOutcome.ERROR)),
                Collections.emptySet());
        FlowPublishValidator validator = new FlowPublishValidator(new FlowTaskRegistry(
                Collections.singletonList(task), Collections.emptyList()), null);
        Map<String, Object> execution = execution("mfa", "OPTIONAL", 20);

        FlowPublishValidator.ValidationResult result = validator.validate("browser",
                Collections.singletonList(execution), java.util.Arrays.asList(
                        edge("mfa", null, "SUCCESS"),
                        edge("mfa", null, "ERROR")));

        // 不是错误（SKIPPED 只是警告），但应存在该警告
        assertTrue(result.isValid());
        assertTrue(result.getWarnings().stream().anyMatch(w -> w.contains("SKIPPED")));
    }

    @Test
    void rejectsPublishWhenFlowTypeHasNoRegisteredBlueprint() {
        FlowTask task = taskWithDescriptor("password",
                new java.util.LinkedHashSet<>(java.util.Arrays.asList(FlowOutcome.SUCCESS, FlowOutcome.ERROR)),
                Collections.emptySet());
        FlowTypeBlueprintRegistry emptyRegistry = new FlowTypeBlueprintRegistry(Collections.emptyList());
        FlowPublishValidator validator = new FlowPublishValidator(
                new FlowTaskRegistry(Collections.singletonList(task), Collections.emptyList()), emptyRegistry);
        Map<String, Object> execution = execution("password", "REQUIRED", 10);

        FlowPublishValidator.ValidationResult result = validator.validate("browser",
                Collections.singletonList(execution),
                Collections.singletonList(edge("password", null, "SUCCESS")));

        assertFalse(result.isValid());
        assertTrue(result.getErrors().stream().anyMatch(error -> error.contains("没有注册的 Blueprint")));
    }

    @Test
    void acceptsPublishWhenBlueprintIsRegistered() {
        FlowTask task = taskWithDescriptor("password",
                new java.util.LinkedHashSet<>(java.util.Arrays.asList(FlowOutcome.SUCCESS, FlowOutcome.ERROR)),
                Collections.emptySet());
        FlowTypeBlueprintContributor browserContributor = new FlowTypeBlueprintContributor() {
            @Override
            public FlowType flowType() {
                return FlowType.BROWSER;
            }

            @Override
            public FlowTypeBlueprint contribute() {
                return new FlowTypeBlueprint(FlowType.BROWSER, java.util.Collections.<FixedFlowStep>emptyList(),
                        java.util.Collections.emptyList(), java.util.Collections.emptyList());
            }
        };
        FlowTypeBlueprintRegistry registry = new FlowTypeBlueprintRegistry(Collections.singletonList(browserContributor));
        FlowPublishValidator validator = new FlowPublishValidator(
                new FlowTaskRegistry(Collections.singletonList(task), Collections.emptyList()), registry);
        Map<String, Object> execution = execution("password", "REQUIRED", 10);

        FlowPublishValidator.ValidationResult result = validator.validate("browser",
                Collections.singletonList(execution), java.util.Arrays.asList(
                        edge("password", null, "SUCCESS"),
                        edge("password", null, "ERROR")));

        assertTrue(result.isValid());
    }

    private static FlowTask task(String id) {
        return new FlowTask() {
            @Override
            public String id() {
                return id;
            }

            @Override
            public FlowTaskResult execute(FlowContext context) {
                return new FlowTaskResult.Continue();
            }
        };
    }

    private static FlowTask requiredTask(String id, FlowType flowType) {
        return new FlowTask() {
            @Override
            public String id() {
                return id;
            }

            @Override
            public FlowTaskContract contract() {
                return FlowTaskContract.of(Collections.singleton(flowType), Collections.singleton(flowType));
            }

            @Override
            public FlowTaskResult execute(FlowContext context) {
                return new FlowTaskResult.Continue();
            }
        };
    }

    private static Map<String, Object> execution(String taskId, String requirement, int ignoredLegacyOrder) {
        Map<String, Object> execution = new LinkedHashMap<>();
        execution.put("flowNodeKey", taskId);
        execution.put("taskId", taskId);
        execution.put("requirement", requirement);
        return execution;
    }

    private static Map<String, Object> edge(String source, String target, String outcome) {
        Map<String, Object> edge = new LinkedHashMap<>();
        edge.put("sourceFlowNodeKey", source);
        edge.put("targetFlowNodeKey", target);
        edge.put("outcome", outcome);
        return edge;
    }

    private static Map<String, Object> edgeWithDirective(String source, String target, String outcome,
                                                         String routeDirective) {
        Map<String, Object> edge = edge(source, target, outcome);
        edge.put("routeDirective", routeDirective);
        return edge;
    }

    private static FlowTask taskWithDescriptor(final String id, final java.util.Set<FlowOutcome> outcomes,
                                               final java.util.Set<String> evaluatorIds) {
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
            public FlowTaskDescriptor descriptor() {
                return new FlowTaskDescriptor(id, new FlowTaskMetaData(id, null, null),
                        contract().supported(), outcomes, evaluatorIds,
                        Collections.singleton(FlowGatewayType.ACTIVATION));
            }

            @Override
            public FlowTaskResult execute(FlowContext context) {
                return new FlowTaskResult.Continue();
            }
        };
    }
}
