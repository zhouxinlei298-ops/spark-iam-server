package com.github.sparkzxl.oauth.administration.platform.infrastructure.catalog;

import com.github.sparkzxl.core.json.JsonUtils;
import com.github.sparkzxl.iam.flow.ExecutionRequirement;
import com.github.sparkzxl.iam.flow.FlowDefinition;
import com.github.sparkzxl.iam.flow.FlowExecution;
import com.github.sparkzxl.iam.flow.FlowGroup;
import com.github.sparkzxl.iam.flow.FlowGroupType;
import com.github.sparkzxl.iam.flow.FlowSource;
import com.github.sparkzxl.iam.flow.FlowType;
import com.github.sparkzxl.iam.flow.binding.FlowResolutionResult;
import com.github.sparkzxl.iam.flow.graph.FlowEdge;
import com.github.sparkzxl.iam.flow.graph.FlowOutcome;
import com.github.sparkzxl.iam.flow.graph.FlowRouteDirective;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Redis Flow 缓存必须保留完整有向图。
 *
 * @author zhouxinlei
 * @since 2026-08-05
 */
class FlowResolutionCacheTest {

    @Test
    void preservesFlowNodeKeysAndEdgesAcrossCacheSerialization() {
        FlowDefinition definition = new FlowDefinition("browser-default", FlowType.BROWSER, null, null, true,
                Arrays.asList(
                        execution("password"),
                        execution("mfa")),
                Collections.singletonList(new FlowEdge("password-success", "password", FlowOutcome.SUCCESS,
                        "mfa", false, FlowRouteDirective.NEXT)));
        FlowResolutionResult.Resolved resolved = FlowResolutionResult.resolved(FlowSource.PLATFORM_DEFAULT,
                "browser-default", 1, "hash", definition);

        FlowResolutionResult restored = FlowResolutionCache.deserializeResolved(
                FlowResolutionCache.serializeResolved(resolved));

        assertTrue(restored.isResolved());
        FlowDefinition restoredDefinition = ((FlowResolutionResult.Resolved) restored).definition();
        assertFalse(restoredDefinition.edges().isEmpty());
        assertEquals("password", restoredDefinition.executions().get(0).flowNodeKey());
        assertEquals("mfa", restoredDefinition.edges().get(0).targetFlowNodeKey());
        assertEquals(FlowRouteDirective.NEXT, restoredDefinition.edges().get(0).routeDirective());
    }

    @Test
    void preservesTerminalRouteDirectiveAcrossCacheSerialization() {
        FlowDefinition definition = new FlowDefinition("browser-default", FlowType.BROWSER, null, null, true,
                Collections.singletonList(execution("mfa")),
                Collections.singletonList(new FlowEdge("mfa-error", "mfa", FlowOutcome.ERROR,
                        null, false, FlowRouteDirective.PROTOCOL_FAILURE)));
        FlowResolutionResult.Resolved resolved = FlowResolutionResult.resolved(FlowSource.PLATFORM_DEFAULT,
                "browser-default", 1, "hash", definition);

        FlowResolutionResult restored = FlowResolutionCache.deserializeResolved(
                FlowResolutionCache.serializeResolved(resolved));

        assertTrue(restored.isResolved());
        FlowEdge edge = ((FlowResolutionResult.Resolved) restored).definition().edges().get(0);
        assertNull(edge.targetFlowNodeKey());
        assertEquals(FlowRouteDirective.PROTOCOL_FAILURE, edge.routeDirective());
    }

    @Test
    void rejectsLegacyCachedDefinitionThatHasExecutionsButNoEdges() {
        Map<String, Object> legacy = new LinkedHashMap<>();
        legacy.put("source", FlowSource.PLATFORM_DEFAULT.name());
        legacy.put("flowKey", "browser-default");
        legacy.put("version", 1);
        legacy.put("definitionHash", "hash");
        Map<String, Object> definition = new LinkedHashMap<>();
        definition.put("flowKey", "browser-default");
        definition.put("flowType", FlowType.BROWSER.value());
        definition.put("enabled", true);
        Map<String, Object> execution = new LinkedHashMap<>();
        execution.put("taskId", "password");
        execution.put("requirement", ExecutionRequirement.REQUIRED.name());
        definition.put("executions", Collections.singletonList(execution));
        legacy.put("definition", definition);

        assertNull(FlowResolutionCache.deserializeResolved(
                JsonUtils.getJson().toJson(legacy)));
    }

    @Test
    void preservesExplicitGroupsAndMemberOrderAcrossCacheSerialization() {
        FlowDefinition definition = new FlowDefinition("browser-default", FlowType.BROWSER, null, null, true,
                Arrays.asList(execution("password"), execution("totp"), execution("webauthn")),
                Arrays.asList(
                        new FlowEdge("password-success", "password", FlowOutcome.SUCCESS, "totp", false,
                                FlowRouteDirective.NEXT),
                        new FlowEdge("totp-success", "totp", FlowOutcome.SUCCESS, null, false,
                                FlowRouteDirective.NEXT),
                        new FlowEdge("totp-error", "totp", FlowOutcome.ERROR, "webauthn", false,
                                FlowRouteDirective.NEXT)),
                Collections.singletonList(new FlowGroup("mfa-alternatives", FlowGroupType.GROUP,
                        ExecutionRequirement.ALTERNATIVE, Arrays.asList("totp", "webauthn"),
                        "verification-required-condition", null)));
        FlowResolutionResult.Resolved resolved = FlowResolutionResult.resolved(FlowSource.PLATFORM_DEFAULT,
                "browser-default", 1, "hash", definition);

        FlowResolutionResult restored = FlowResolutionCache.deserializeResolved(
                FlowResolutionCache.serializeResolved(resolved));

        assertTrue(restored.isResolved());
        FlowDefinition restoredDefinition = ((FlowResolutionResult.Resolved) restored).definition();
        assertEquals(1, restoredDefinition.groups().size());
        FlowGroup restoredGroup = restoredDefinition.groups().get(0);
        assertEquals("mfa-alternatives", restoredGroup.groupKey());
        assertEquals(FlowGroupType.GROUP, restoredGroup.type());
        assertEquals(ExecutionRequirement.ALTERNATIVE, restoredGroup.requirement());
        assertEquals(Arrays.asList("totp", "webauthn"), restoredGroup.memberFlowNodeKeys());
        assertEquals("verification-required-condition", restoredGroup.conditionEvaluatorId());
        assertNull(restoredGroup.parentGroupKey());
        assertEquals("mfa-alternatives", restoredDefinition.groupOf("webauthn").groupKey());
        assertEquals(Collections.singleton("webauthn"), restoredDefinition.impliedGroupMembers());
    }

    @Test
    void definitionWithoutGroupsRoundTripsToEmptyGroups() {
        FlowDefinition definition = new FlowDefinition("browser-default", FlowType.BROWSER, null, null, true,
                Collections.singletonList(execution("password")),
                Collections.singletonList(new FlowEdge("password-success", "password", FlowOutcome.SUCCESS,
                        null, false, FlowRouteDirective.NEXT)));
        FlowResolutionResult.Resolved resolved = FlowResolutionResult.resolved(FlowSource.PLATFORM_DEFAULT,
                "browser-default", 1, "hash", definition);

        FlowResolutionResult restored = FlowResolutionCache.deserializeResolved(
                FlowResolutionCache.serializeResolved(resolved));

        assertTrue(restored.isResolved());
        List<FlowGroup> groups = ((FlowResolutionResult.Resolved) restored).definition().groups();
        assertTrue(groups.isEmpty());
    }

    private static FlowExecution execution(String key) {
        return new FlowExecution(key, key, ExecutionRequirement.REQUIRED, 0, null,
                Collections.emptyMap());
    }
}
