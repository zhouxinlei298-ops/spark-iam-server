package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.github.sparkzxl.iam.flow.FlowContext;
import com.github.sparkzxl.iam.flow.FlowType;
import com.github.sparkzxl.iam.flow.graph.FlowRouteDirective;
import com.github.sparkzxl.iam.flow.task.FlowTask;
import com.github.sparkzxl.iam.flow.task.FlowTaskContract;
import com.github.sparkzxl.iam.flow.task.FlowTaskDefaultPolicy;
import com.github.sparkzxl.iam.flow.task.FlowTaskRegistry;
import com.github.sparkzxl.iam.flow.task.FlowTaskResult;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import com.github.sparkzxl.oauth.administration.platform.application.blueprint.BrowserFlowBlueprintContributor;
import com.github.sparkzxl.oauth.administration.platform.application.blueprint.DirectGrantFlowBlueprintContributor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * <p>
 * 验证 {@link FlowTopologyCompilationService} 将 Blueprint 入口与业务任务编译为系统管理边。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-06 14:00:00
 */
class FlowTopologyCompilationServiceTest {

    private FlowTopologyCompilationService service;

    @BeforeEach
    void setUp() {
        FlowTypeBlueprintRegistry blueprintRegistry = new FlowTypeBlueprintRegistry(Arrays.asList(
                new BrowserFlowBlueprintContributor(false),
                new DirectGrantFlowBlueprintContributor()));
        FlowTaskRegistry taskRegistry = new FlowTaskRegistry(Arrays.asList(
                new TestTask("password"), new TestTask("mfa", "password")), Collections.emptyList());
        service = new FlowTopologyCompilationService(blueprintRegistry, taskRegistry);
    }

    @Test
    void compilesEndpointEntryEdgesForDirectGrant() {
        List<Map<String, Object>> executions = Collections.emptyList();
        FlowTopologyCompilationService.CompileResult result =
                service.compile(FlowType.DIRECT_GRANT.value(), executions);

        assertTrue(result.valid(), "Should compile without diagnostics: " + result.diagnostics());
        assertFalse(result.edges().isEmpty(), "Endpoint entry alone should produce edges");
        boolean hasProtocolFailure = false;
        boolean hasNext = false;
        for (Map<String, Object> edge : result.edges()) {
            if ("PROTOCOL_FAILURE".equals(edge.get("routeDirective"))) {
                hasProtocolFailure = true;
                assertNull(edge.get("targetFlowNodeKey"), "Protocol failure should have null target");
            }
            if ("NEXT".equals(edge.get("routeDirective"))) {
                hasNext = true;
                assertNull(edge.get("targetFlowNodeKey"), "No next task, so target should be null");
            }
        }
        assertTrue(hasProtocolFailure, "Endpoint entry ERROR should map to PROTOCOL_FAILURE");
        assertTrue(hasNext || result.edges().size() == 2, "Should have at least 2 edges for entry SUCCESS and ERROR");
    }

    @Test
    void rejectsExecutionsWithUnregisteredTask() {
        Map<String, Object> exec = new LinkedHashMap<>();
        exec.put("taskId", "nonexistent-task");
        exec.put("flowNodeKey", "node-1");
        exec.put("requirement", "REQUIRED");

        FlowTopologyCompilationService.CompileResult result =
                service.compile(FlowType.DIRECT_GRANT.value(), Collections.singletonList(exec));

        assertFalse(result.valid(), "Should fail for unregistered task");
        assertTrue(result.diagnostics().stream()
                        .anyMatch(d -> d.contains("TASK_DESCRIPTOR_NOT_FOUND") || d.contains("未注册")),
                "Should report missing descriptor");
    }

    @Test
    void emptyDirectGrantTopologyCompilesCleanly() {
        FlowTopologyCompilationService.CompileResult result =
                service.compile(FlowType.DIRECT_GRANT.value(), Collections.emptyList());

        assertTrue(result.valid());
        assertEquals(2, result.edges().size(),
                "Endpoint entry with SUCCESS→NEXT and ERROR→PROTOCOL_FAILURE should produce 2 edges");
    }

    @Test
    void allCompiledEdgesAreSystemManaged() {
        FlowTopologyCompilationService.CompileResult result =
                service.compile(FlowType.DIRECT_GRANT.value(), Collections.emptyList());

        for (Map<String, Object> edge : result.edges()) {
            assertEquals(Boolean.TRUE, edge.get("systemManaged"),
                    "All compiled edges must be system-managed");
        }
    }

    @Test
    void browserEndpointEntryCompiles() {
        FlowTopologyCompilationService.CompileResult result =
                service.compile(FlowType.BROWSER.value(), Collections.emptyList());

        assertTrue(result.valid(), "Browser should compile: " + result.diagnostics());
        assertEquals(2, result.edges().size(), "Browser entry SUCCESS→NEXT and ERROR→PROTOCOL_FAILURE");
    }

    @Test
    void ordersExecutionsByDeclaredTaskDependenciesInsteadOfInputOrder() {
        Map<String, Object> mfa = execution("mfa", "mfa-node");
        Map<String, Object> password = execution("password", "password-node");

        FlowTopologyCompilationService.CompileResult result = service.compile(FlowType.DIRECT_GRANT.value(),
                Arrays.asList(mfa, password));

        assertTrue(result.valid(), "Should compile fixed task dependencies: " + result.diagnostics());
        assertEquals(Arrays.asList("password-node", "mfa-node"), result.orderedFlowNodeKeys());
    }

    @Test
    void rejectsExecutionWhoseDeclaredPredecessorIsMissing() {
        FlowTopologyCompilationService.CompileResult result = service.compile(FlowType.DIRECT_GRANT.value(),
                Collections.singletonList(execution("mfa", "mfa-node")));

        assertFalse(result.valid());
        assertTrue(result.diagnostics().stream().anyMatch(message -> message.contains("缺少固定前置任务")));
    }

    @Test
    void allowsSameTaskTwiceWithDistinctFlowNodeKeys() {
        FlowTopologyCompilationService.CompileResult result = service.compile(
                FlowType.DIRECT_GRANT.value(), Arrays.asList(
                        execution("mfa", "mfa-node-1"),
                        execution("mfa", "mfa-node-2"),
                        execution("password", "password-node")));

        assertTrue(result.valid(), "Should compile multi-instance task: " + result.diagnostics());
        assertEquals(Arrays.asList("password-node", "mfa-node-1", "mfa-node-2"),
                result.orderedFlowNodeKeys());
    }

    /**
     * T1-1：与框架 {@code DefaultFlowCompiler} 统一 tie-break——按稳定 {@code taskId}
     * 排序，而非按管理端新节点的 UUID {@code flowNodeKey}。这里故意让两个独立任务的
     * flowNodeKey 与 taskId 顺序相反，验证结果只受 taskId 决定。
     */
    @Test
    void ordersIndependentTasksByStableTaskIdInsteadOfFlowNodeKey() {
        FlowTypeBlueprintRegistry blueprintRegistry = new FlowTypeBlueprintRegistry(
                Collections.singletonList(new DirectGrantFlowBlueprintContributor()));
        FlowTaskRegistry taskRegistry = new FlowTaskRegistry(Arrays.asList(
                new TestTask("b-task"), new TestTask("a-task")), Collections.emptyList());
        FlowTopologyCompilationService customService =
                new FlowTopologyCompilationService(blueprintRegistry, taskRegistry);

        FlowTopologyCompilationService.CompileResult result = customService.compile(
                FlowType.DIRECT_GRANT.value(), Arrays.asList(
                        execution("b-task", "a-node"),
                        execution("a-task", "z-node")));

        assertTrue(result.valid(), "Should compile independent tasks: " + result.diagnostics());
        assertEquals(Arrays.asList("z-node", "a-node"), result.orderedFlowNodeKeys(),
                "Independent tasks must be ordered by stable taskId, not UUID flowNodeKey");
    }

    @Test
    void rejectsDuplicateFlowNodeKey() {
        FlowTopologyCompilationService.CompileResult result = service.compile(
                FlowType.DIRECT_GRANT.value(), Arrays.asList(
                        execution("password", "duplicate-node"),
                        execution("mfa", "duplicate-node")));

        assertFalse(result.valid(), "Duplicate flowNodeKey must be rejected");
        assertTrue(result.diagnostics().stream()
                        .anyMatch(message -> message.contains("执行节点键重复")),
                "Should report duplicate flow node key: " + result.diagnostics());
    }

    private static Map<String, Object> execution(String taskId, String flowNodeKey) {
        Map<String, Object> execution = new LinkedHashMap<>();
        execution.put("taskId", taskId);
        execution.put("flowNodeKey", flowNodeKey);
        execution.put("requirement", "REQUIRED");
        return execution;
    }

    @Test
    void acceptsAlternativeGroupAndKeepsCompiledEdges() {
        Map<String, Object> password = execution("password", "password-node");
        password.put("requirement", "ALTERNATIVE");
        Map<String, Object> mfa = execution("mfa", "mfa-node");
        mfa.put("requirement", "ALTERNATIVE");

        FlowTopologyCompilationService.CompileResult result = service.compile(FlowType.DIRECT_GRANT.value(),
                Arrays.asList(password, mfa), Collections.singletonList(
                        group("second-factor", "ALTERNATIVE", Arrays.asList("password-node", "mfa-node"))));

        assertTrue(result.valid(), "Valid ALTERNATIVE group must compile: " + result.diagnostics());
        assertFalse(result.edges().isEmpty());
    }

    /**
     * 发布期必须复用框架组规则：模板允许的独立任务一旦被放进组，混用执行要求要被拦截。
     */
    @Test
    void rejectsGroupMembersWithMixedRequirements() {
        Map<String, Object> password = execution("password", "password-node");
        password.put("requirement", "ALTERNATIVE");
        Map<String, Object> mfa = execution("mfa", "mfa-node");

        FlowTopologyCompilationService.CompileResult result = service.compile(FlowType.DIRECT_GRANT.value(),
                Arrays.asList(password, mfa), Collections.singletonList(
                        group("second-factor", "ALTERNATIVE", Arrays.asList("password-node", "mfa-node"))));

        assertFalse(result.valid(), "Mixed member requirements must be rejected");
        assertTrue(result.diagnostics().stream()
                        .anyMatch(message -> message.contains("组内不得混用 REQUIRED 与 ALTERNATIVE")),
                "Should report mixed group requirements: " + result.diagnostics());
    }

    @Test
    void rejectsSameMemberBelongingToTwoGroups() {
        Map<String, Object> first = execution("password", "password-node-1");
        first.put("requirement", "ALTERNATIVE");
        Map<String, Object> second = execution("password", "password-node-2");
        second.put("requirement", "ALTERNATIVE");
        Map<String, Object> mfa = execution("mfa", "mfa-node");
        mfa.put("requirement", "ALTERNATIVE");

        FlowTopologyCompilationService.CompileResult result = service.compile(FlowType.DIRECT_GRANT.value(),
                Arrays.asList(first, second, mfa), Arrays.asList(
                        group("group-a", "ALTERNATIVE", Arrays.asList("password-node-1", "mfa-node")),
                        group("group-b", "ALTERNATIVE", Arrays.asList("password-node-2", "mfa-node"))));

        assertFalse(result.valid(), "A member owned by two groups must be rejected");
        assertTrue(result.diagnostics().stream()
                        .anyMatch(message -> message.contains("执行节点同时属于多个组")),
                "Should report multi-group membership: " + result.diagnostics());
    }

    private static Map<String, Object> group(String groupKey, String requirement, List<String> members) {
        Map<String, Object> group = new LinkedHashMap<>();
        group.put("groupKey", groupKey);
        group.put("type", "GROUP");
        group.put("requirement", requirement);
        group.put("memberFlowNodeKeys", members);
        return group;
    }

    /**
     * Test任务。
     *
     * @author zhouxinlei
     * @since 2026-08-06
     */
    private static final class TestTask implements FlowTask {
        private final String id;
        private final String[] runsAfter;

        private TestTask(String id, String... runsAfter) {
            this.id = id;
            this.runsAfter = runsAfter;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public String id() {
            return id;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public String displayName() {
            return id;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public FlowTaskContract contract() {
            return FlowTaskContract.supported(Collections.singleton(FlowType.DIRECT_GRANT));
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public FlowTaskDefaultPolicy defaultPolicy(FlowType flowType) {
            return flowType == FlowType.DIRECT_GRANT ? FlowTaskDefaultPolicy.required(runsAfter) : null;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public FlowTaskResult execute(FlowContext context) {
            return FlowTaskResult.Skip.INSTANCE;
        }
    }
}
