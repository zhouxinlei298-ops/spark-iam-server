package com.github.sparkzxl.oauth.administration.platform.application.service;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowDraftMutationPreview;
import com.github.sparkzxl.oauth.administration.platform.application.model.TaskCapabilities;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * <p>
 * 草稿删除与替换影响预检测试。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-05 10:00:00
 */
class FlowDraftImpactAnalyzerTest {

    private final FlowDraftImpactAnalyzer analyzer = new FlowDraftImpactAnalyzer(
            new HashSet<String>(Collections.singletonList("system-login")));

    @Test
    void refusesToAutoReconnectAffectedEdgesWhenExecutionIsRemoved() {
        Map<String, Object> first = new HashMap<String, Object>();
        first.put("flowNodeKey", "password");
        Map<String, Object> second = new HashMap<String, Object>();
        second.put("flowNodeKey", "mfa");
        Map<String, Object> edge = new HashMap<String, Object>();
        edge.put("edgeKey", "password-mfa");
        edge.put("sourceFlowNodeKey", "password");
        edge.put("targetFlowNodeKey", "mfa");

        FlowDraftMutationPreview preview = analyzer.preview(Arrays.asList(first, second),
                Collections.singletonList(edge), Collections.singletonList(first));

        assertFalse(preview.isSafeToPersist());
        assertTrue(preview.getAffectedIncomingEdgeKeys().contains("password-mfa"));
    }

    @Test
    void flagsOutcomeMismatchedEdgesWhenTaskIsReplaced() {
        Map<String, Object> existing = execution("auth", "password-task");
        Map<String, Object> proposed = execution("auth", "otp-task");
        Map<String, Object> edge = edge("auth", "consent", "VERIFIED");

        // otp-task 不再声明 VERIFIED。
        FlowDraftMutationPreview preview = analyzer.preview(
                Collections.singletonList(existing), Collections.emptyList(),
                Collections.singletonList(proposed), Collections.singletonList(edge),
                outcomes("otp-task", "SUCCESS", "CHALLENGED"));

        assertTrue(preview.getReplacedFlowNodeKeys().contains("auth"));
        assertFalse(preview.isSafeToPersist());
        assertEquals(1, preview.getOutcomeMismatchEdgeKeys().size());
        assertTrue(preview.getOutcomeMismatchEdgeKeys().get(0).contains("VERIFIED"));
    }

    @Test
    void allowsReplaceWhenNewTaskStillSupportsOutcome() {
        Map<String, Object> existing = execution("auth", "password-task");
        Map<String, Object> proposed = execution("auth", "otp-task");
        Map<String, Object> edge = edge("auth", "consent", "VERIFIED");

        FlowDraftMutationPreview preview = analyzer.preview(
                Collections.singletonList(existing), Collections.emptyList(),
                Collections.singletonList(proposed), Collections.singletonList(edge),
                outcomes("otp-task", "SUCCESS", "VERIFIED"));

        assertTrue(preview.getReplacedFlowNodeKeys().contains("auth"));
        assertTrue(preview.getOutcomeMismatchEdgeKeys().isEmpty());
        assertTrue(preview.isSafeToPersist());
    }

    @Test
    void conservativelyFlagsAllOutgoingEdgesWhenOutcomesUnknown() {
        Map<String, Object> existing = execution("auth", "password-task");
        Map<String, Object> proposed = execution("auth", "otp-task");
        Map<String, Object> edge = edge("auth", "consent", "SUCCESS");

        FlowDraftMutationPreview preview = analyzer.preview(
                Collections.singletonList(existing), Collections.emptyList(),
                Collections.singletonList(proposed), Collections.singletonList(edge),
                taskId -> null);

        assertFalse(preview.isSafeToPersist());
        assertEquals(1, preview.getOutcomeMismatchEdgeKeys().size());
    }

    private static Map<String, Object> execution(String flowNodeKey, String taskId) {
        Map<String, Object> value = new HashMap<String, Object>();
        value.put("flowNodeKey", flowNodeKey);
        value.put("taskId", taskId);
        return value;
    }

    private static Map<String, Object> edge(String source, String target, String outcome) {
        Map<String, Object> value = new HashMap<String, Object>();
        value.put("sourceFlowNodeKey", source);
        value.put("targetFlowNodeKey", target);
        value.put("outcome", outcome);
        return value;
    }

    private static java.util.function.Function<String, Set<String>> outcomes(String taskId, String... values) {
        final Set<String> set = new HashSet<String>(Arrays.asList(values));
        return id -> taskId.equals(id) ? set : null;
    }

    @Test
    void blocksDeletionOfSystemNecessaryTask() {
        Map<String, Object> login = execution("system-login", "login-task");

        FlowDraftMutationPreview preview = analyzer.preview(
                Collections.singletonList(login), Collections.emptyList(),
                Collections.emptyList());

        assertFalse(preview.isSafeToPersist());
        assertTrue(preview.getSystemNecessaryKeys().contains("system-login"));
    }

    @Test
    void flagsConditionGatewayImpactWhenDeletingConditionalNode() {
        Map<String, Object> mfa = execution("mfa", "mfa-task");
        mfa.put("conditionEvaluatorId", "mfa-risk");

        FlowDraftMutationPreview preview = analyzer.preview(
                Collections.singletonList(mfa), Collections.emptyList(),
                Collections.emptyList());

        assertTrue(preview.isHasConditionGatewayImpact());
    }

    @Test
    void flagsInteractionImpactWhenDeletingInteractionNode() {
        Map<String, Object> consent = execution("consent", "consent-task");
        consent.put("interactionType", "consent_required");

        FlowDraftMutationPreview preview = analyzer.preview(
                Collections.singletonList(consent), Collections.emptyList(),
                Collections.emptyList());

        assertTrue(preview.isHasInteractionImpact());
    }

    @Test
    void detectsLostInteractionsAndEvaluatorsOnReplace() {
        Map<String, Object> existing = execution("auth", "mfa-task");
        Map<String, Object> proposed = execution("auth", "simple-task");
        TaskCapabilities oldCaps = new TaskCapabilities(
                new HashSet<String>(Arrays.asList("SUCCESS", "CHALLENGED")),
                new HashSet<String>(Collections.singletonList("mfa_required")),
                new HashSet<String>(Collections.singletonList("mfa-risk")));
        TaskCapabilities newCaps = new TaskCapabilities(
                new HashSet<String>(Collections.singletonList("SUCCESS")),
                Collections.emptySet(),
                Collections.emptySet());

        FlowDraftMutationPreview preview = analyzer.previewCapabilities(
                Collections.singletonList(existing), Collections.emptyList(),
                Collections.singletonList(proposed), Collections.emptyList(),
                capsResolver("mfa-task", oldCaps, "simple-task", newCaps));

        assertTrue(preview.getLostInteractionTypes().contains("mfa_required"));
        assertTrue(preview.getLostEvaluatorIds().contains("mfa-risk"));
    }

    private static Function<String, TaskCapabilities> capsResolver(String id1, TaskCapabilities caps1,
                                                                   String id2, TaskCapabilities caps2) {
        final Map<String, TaskCapabilities> map = new HashMap<String, TaskCapabilities>();
        map.put(id1, caps1);
        map.put(id2, caps2);
        return new Function<String, TaskCapabilities>() {
            @Override
            public TaskCapabilities apply(String id) {
                return map.get(id);
            }
        };
    }
}
