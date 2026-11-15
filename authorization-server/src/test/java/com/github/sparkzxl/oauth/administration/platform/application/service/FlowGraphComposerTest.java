package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.github.sparkzxl.iam.flow.task.FlowTaskRegistry;
import java.util.Arrays;
import java.util.Collections;
import com.github.sparkzxl.oauth.administration.platform.application.blueprint.BrowserFlowBlueprintContributor;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowGraphViewMode;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * <p>
 * Blueprint 与实际执行定义组合测试。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-05 10:00:00
 */
class FlowGraphComposerTest {

    @Test
    void emitsGroupLifecycleEventsFromServerSideGroupDefinition() {
        FlowTypeBlueprintRegistry registry = new FlowTypeBlueprintRegistry(
                Collections.singletonList(new BrowserFlowBlueprintContributor(false)));
        FlowGraphComposer composer = new FlowGraphComposer(registry,
                new FlowTaskRegistry(Collections.emptyList(), Collections.emptyList()));

        com.github.sparkzxl.oauth.administration.platform.application.model.FlowGraphVO graph = composer.compose(
                "browser-default", "browser", 3, "PUBLISHED", "PLATFORM_VERSION",
                Arrays.asList(new FlowGraphComposer.ExecutionView("otp", "verification", "ALTERNATIVE", null),
                        new FlowGraphComposer.ExecutionView("after", "consent", "REQUIRED", null)),
                Arrays.asList(
                        new FlowGraphComposer.EdgeView("edge-otp", "otp", "after",
                                "SUCCESS", null, false),
                        new FlowGraphComposer.EdgeView("edge-after", "after", null,
                                "SUCCESS", null, false)),
                Collections.singletonList(new FlowGraphComposer.GroupView("second-factor", "GROUP",
                        "ALTERNATIVE", null, null, Collections.singletonList("otp"))));

        assertTrue(graph.getGroups().stream()
                        .anyMatch(group -> "second-factor".equals(group.getGroupKey())
                                && Collections.singletonList("otp").equals(group.getMemberFlowNodeKeys())),
                "图必须带回组定义");
    }

    @Test
    void keepsFixedNodesAndUsesActualExecutionEdges() {
        FlowTypeBlueprintRegistry registry = new FlowTypeBlueprintRegistry(
                Collections.singletonList(new BrowserFlowBlueprintContributor(false)));
        FlowGraphComposer composer = new FlowGraphComposer(registry,
                new FlowTaskRegistry(Collections.emptyList(), Collections.emptyList()));

        com.github.sparkzxl.oauth.administration.platform.application.model.FlowGraphVO graph = composer.compose(
                "browser-default", "browser", 2, "PUBLISHED", "PLATFORM_VERSION",
                Arrays.asList(new FlowGraphComposer.ExecutionView("e1", "password", "REQUIRED", null),
                        new FlowGraphComposer.ExecutionView("e2", "mfa", "CONDITIONAL", "mfa-risk")),
                Arrays.asList(
                        new FlowGraphComposer.EdgeView("edge-1", "e1", "e2",
                                "VERIFIED", null, false),
                        new FlowGraphComposer.EdgeView("edge-2", "e2", null,
                                "SUCCESS", null, false)));

        assertTrue(graph.getNodes().stream().anyMatch(node -> "protocol:browser:authorization-entry".equals(node.getId())
                && "授权端点".equals(node.getLabel()) && Boolean.FALSE.equals(node.getConfigurable())));
        assertTrue(graph.getNodes().stream().anyMatch(node -> "protocol:browser:user-agent-ingress".equals(node.getId())
                && "USER_AGENT".equals(node.getActorId())));
        assertTrue(graph.getEdges().stream().anyMatch(edge -> "protocol:browser:user-agent-ingress".equals(edge.getSourceId())
                && "protocol:browser:authorization-entry".equals(edge.getTargetId())));
        assertTrue(graph.getNodes().stream().anyMatch(node -> "execution:e1".equals(node.getId())
                && "e1".equals(node.getFlowNodeKey())
                && "AUTH_SERVER".equals(node.getActorId())));
        assertTrue(graph.getEdges().stream().anyMatch(edge -> "edge:edge-1".equals(edge.getId())
                && "VERIFIED".equals(edge.getOutcome())));
        assertTrue(graph.getNodes().stream().anyMatch(node -> "result:edge-2".equals(node.getId())
                && "TERMINAL".equals(node.getKind())
                && Boolean.FALSE.equals(node.getConfigurable())));
        assertFalse(graph.getEdges().isEmpty());
        assertEquals(Boolean.TRUE, graph.getValid());
    }

    @Test
    void keepsOnlyAuthorizationEndpointEntryWhenSsoIsEnabled() {
        FlowTypeBlueprintRegistry registry = new FlowTypeBlueprintRegistry(
                Collections.singletonList(new BrowserFlowBlueprintContributor(true)));
        FlowGraphComposer composer = new FlowGraphComposer(registry,
                new FlowTaskRegistry(Collections.emptyList(), Collections.emptyList()));

        com.github.sparkzxl.oauth.administration.platform.application.model.FlowGraphVO graph = composer.compose(
                "browser-default", "browser", 2, "PUBLISHED", "PLATFORM_VERSION",
                Collections.emptyList(), Collections.emptyList());

        assertFalse(graph.getNodes().stream().anyMatch(node -> "protocol:browser:session".equals(node.getId())));
        assertTrue(graph.getEdges().stream().anyMatch(edge -> "protocol:browser:authorization-entry:success".equals(edge.getId())));
    }

    @Test
    void unknownFlowTypeReturnsDiagnosticInsteadOfTemplateFallback() {
        FlowGraphComposer composer = new FlowGraphComposer(new FlowTypeBlueprintRegistry(Collections.emptyList()),
                new FlowTaskRegistry(Collections.emptyList(), Collections.emptyList()));

        com.github.sparkzxl.oauth.administration.platform.application.model.FlowGraphVO graph = composer.compose(
                "unknown", "unknown", 1, "DRAFT", "PLATFORM_DRAFT", Collections.emptyList(), Collections.emptyList());

        assertEquals(Boolean.FALSE, graph.getValid());
        assertTrue(graph.getDiagnostics().get(0).contains("未注册 FlowType Blueprint"));
    }

    @Test
    void executionNodeCarriesConditionEvaluatorAndRequirementMetadata() {
        FlowTypeBlueprintRegistry registry = new FlowTypeBlueprintRegistry(
                Collections.singletonList(new BrowserFlowBlueprintContributor(false)));
        FlowGraphComposer composer = new FlowGraphComposer(registry,
                new FlowTaskRegistry(Collections.emptyList(), Collections.emptyList()));

        com.github.sparkzxl.oauth.administration.platform.application.model.FlowGraphVO graph = composer.compose(
                "browser-default", "browser", 2, "PUBLISHED", "PLATFORM_VERSION",
                Arrays.asList(new FlowGraphComposer.ExecutionView("e1", "password", "REQUIRED", null),
                        new FlowGraphComposer.ExecutionView("e2", "mfa", "CONDITIONAL", "mfa-risk")),
                Arrays.asList(new FlowGraphComposer.EdgeView("edge-1", "e1", "e2",
                                "VERIFIED", null, false),
                        new FlowGraphComposer.EdgeView("edge-2", "e2", null,
                                "SUCCESS", null, false)));

        assertTrue(graph.getNodes().stream().anyMatch(node -> "execution:e2".equals(node.getId())
                && "CONDITIONAL".equals(node.getRequirement())
                && "mfa-risk".equals(node.getConditionEvaluatorId())));
        assertFalse(graph.getNodes().stream()
                .anyMatch(node -> node.getKind() != null && node.getKind().equals("CONDITION_GATEWAY")));
    }

    @Test
    void simplifiedViewKeepsRealBranchesAndCollapsesDeterministicTerminals() {
        FlowTypeBlueprintRegistry registry = new FlowTypeBlueprintRegistry(
                Collections.singletonList(new BrowserFlowBlueprintContributor(false)));
        FlowGraphComposer composer = new FlowGraphComposer(registry,
                new FlowTaskRegistry(Collections.emptyList(), Collections.emptyList()));

        com.github.sparkzxl.oauth.administration.platform.application.model.FlowGraphVO graph = composer.compose(
                "browser-default", "browser", 2, "PUBLISHED", "PLATFORM_VERSION",
                Arrays.asList(new FlowGraphComposer.ExecutionView("e1", "password", "REQUIRED", null),
                        new FlowGraphComposer.ExecutionView("e2", "mfa", "REQUIRED", null),
                        new FlowGraphComposer.ExecutionView("e3", "other", "REQUIRED", null)),
                Arrays.asList(new FlowGraphComposer.EdgeView("edge-success", "e1", "e2",
                                "SUCCESS", null, false, "NEXT"),
                        new FlowGraphComposer.EdgeView("edge-rejected", "e1", "e3",
                                "REJECTED", "拒绝", false, "NEXT"),
                        new FlowGraphComposer.EdgeView("edge-error", "e2", null,
                                "ERROR", null, false, "PROTOCOL_FAILURE"),
                        new FlowGraphComposer.EdgeView("edge-complete", "e2", null,
                                "SUCCESS", null, false, "TERMINATE")),
                Collections.emptyList(),
                FlowGraphViewMode.SIMPLIFIED);

        assertEquals(Integer.valueOf(6), graph.getRuntimeEdgeCount());
        assertEquals(FlowGraphViewMode.SIMPLIFIED, graph.getViewMode());
        assertTrue(graph.getEdges().stream().anyMatch(edge -> "edge:edge-success".equals(edge.getId())
                && "execution:e2".equals(edge.getTargetId())));
        assertTrue(graph.getEdges().stream().anyMatch(edge -> "edge:edge-rejected".equals(edge.getId())
                && "execution:e3".equals(edge.getTargetId())));
        assertTrue(graph.getEdges().stream().anyMatch(edge -> edge.getTargetId() != null
                && "terminal:protocol-failure".equals(edge.getTargetId())));
        assertTrue(graph.getEdges().stream().anyMatch(edge -> edge.getTargetId() != null
                && "terminal:complete".equals(edge.getTargetId())));
        assertFalse(graph.getEdges().stream().anyMatch(edge -> edge.getTargetId() != null
                && edge.getTargetId().startsWith("result:")));
        assertFalse(graph.getNodes().stream().anyMatch(node -> node.getId() != null
                && node.getId().startsWith("result:")));
    }

    @Test
    void simplifiedViewCollapsesMultipleTerminalEdgesToSingleCompleteEdge() {
        FlowTypeBlueprintRegistry registry = new FlowTypeBlueprintRegistry(
                Collections.singletonList(new BrowserFlowBlueprintContributor(false)));
        FlowGraphComposer composer = new FlowGraphComposer(registry,
                new FlowTaskRegistry(Collections.emptyList(), Collections.emptyList()));

        com.github.sparkzxl.oauth.administration.platform.application.model.FlowGraphVO graph = composer.compose(
                "browser-default", "browser", 1, "PUBLISHED", "PLATFORM_VERSION",
                Collections.singletonList(new FlowGraphComposer.ExecutionView("consent", "consent",
                        "CONDITIONAL", "consent-condition")),
                Arrays.asList(new FlowGraphComposer.EdgeView("c-success", "consent", null,
                                "SUCCESS", null, false, "NEXT"),
                        new FlowGraphComposer.EdgeView("c-skipped", "consent", null,
                                "SKIPPED", null, false, "NEXT"),
                        new FlowGraphComposer.EdgeView("c-error", "consent", null,
                                "ERROR", null, false, "PROTOCOL_FAILURE")),
                Collections.emptyList(),
                FlowGraphViewMode.SIMPLIFIED);

        // 同一源节点的 SUCCESS 与 SKIPPED 都终止，折叠后只能各保留一条 complete / protocol-failure 边，不允许重复 id。
        long completeCount = graph.getEdges().stream()
                .filter(edge -> "edge:simplified:complete:execution:consent".equals(edge.getId())).count();
        long failureCount = graph.getEdges().stream()
                .filter(edge -> "edge:simplified:protocol-failure:execution:consent".equals(edge.getId())).count();
        assertEquals(1L, completeCount, "终止 SUCCESS 与 SKIPPED 应折叠为单条 complete 边");
        assertEquals(1L, failureCount, "终止 ERROR 应折叠为单条 protocol-failure 边");
        assertTrue(graph.getValid());
        assertTrue(graph.getDiagnostics().isEmpty());
    }

    @Test
    void explicitRuntimeViewKeepsStoredTerminalNodes() {
        FlowTypeBlueprintRegistry registry = new FlowTypeBlueprintRegistry(
                Collections.singletonList(new BrowserFlowBlueprintContributor(false)));
        FlowGraphComposer composer = new FlowGraphComposer(registry,
                new FlowTaskRegistry(Collections.emptyList(), Collections.emptyList()));

        com.github.sparkzxl.oauth.administration.platform.application.model.FlowGraphVO graph = composer.compose(
                "browser-default", "browser", 2, "PUBLISHED", "PLATFORM_VERSION",
                Collections.singletonList(new FlowGraphComposer.ExecutionView("e1", "password", "REQUIRED", null)),
                Collections.singletonList(new FlowGraphComposer.EdgeView("edge-error", "e1", null,
                        "ERROR", null, false, "PROTOCOL_FAILURE")),
                Collections.emptyList(),
                FlowGraphViewMode.RUNTIME);

        assertEquals(FlowGraphViewMode.RUNTIME, graph.getViewMode());
        assertTrue(graph.getEdges().stream().anyMatch(edge -> "edge:edge-error".equals(edge.getId())
                && "result:edge-error".equals(edge.getTargetId())));
        assertTrue(graph.getNodes().stream().anyMatch(node -> "result:edge-error".equals(node.getId())));
    }

    @Test
    void projectsOnlyTokenEndpointEntryForDirectGrant() {
        FlowTypeBlueprintRegistry registry = new FlowTypeBlueprintRegistry(
                Collections.singletonList(new com.github.sparkzxl.oauth.administration.platform.application.blueprint.DirectGrantFlowBlueprintContributor()));
        FlowGraphComposer composer = new FlowGraphComposer(registry,
                new FlowTaskRegistry(Collections.emptyList(), Collections.emptyList()));

        com.github.sparkzxl.oauth.administration.platform.application.model.FlowGraphVO graph = composer.compose(
                "direct-grant-default", "direct-grant", 1, "PUBLISHED", "PLATFORM_VERSION",
                Collections.singletonList(new FlowGraphComposer.ExecutionView("password", "password", "REQUIRED", null)),
                Collections.emptyList());

        assertTrue(graph.getNodes().stream().anyMatch(node -> "protocol:direct-grant:token-entry".equals(node.getId())
                && "Token端点".equals(node.getLabel())));
        assertFalse(graph.getNodes().stream().anyMatch(node -> "protocol:direct-grant:client".equals(node.getId())
                || "protocol:direct-grant:token".equals(node.getId())));
    }
}
