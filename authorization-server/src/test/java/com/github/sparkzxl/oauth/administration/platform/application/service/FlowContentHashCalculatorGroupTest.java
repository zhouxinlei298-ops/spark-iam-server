package com.github.sparkzxl.oauth.administration.platform.application.service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * 内容摘要的显式组语义测试。
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-13
 */
class FlowContentHashCalculatorGroupTest {

    private final FlowContentHashCalculator calculator = new FlowContentHashCalculator();

    @Test
    void groupFreeDefinitionKeepsLegacyHash() {
        List<Map<String, Object>> executions = executions();
        List<Map<String, Object>> edges = edges();

        String legacy = calculator.calculate("browser", "浏览器登录", "desc", executions, edges);
        String withNullGroups = calculator.calculate("browser", "浏览器登录", "desc", executions, edges, null);
        String withEmptyGroups =
                calculator.calculate("browser", "浏览器登录", "desc", executions, edges,
                        new ArrayList<Map<String, Object>>());

        // 不含组的图必须与历史摘要逐字节一致，否则已发布版本会被判定为哈希不匹配
        assertEquals(legacy, withNullGroups);
        assertEquals(legacy, withEmptyGroups);
    }

    @Test
    void groupDefinitionChangesHashAndMemberOrderMatters() {
        List<Map<String, Object>> executions = executions();
        List<Map<String, Object>> edges = edges();
        String withoutGroup = calculator.calculate("browser", "浏览器登录", "desc", executions, edges);
        String withGroup = calculator.calculate("browser", "浏览器登录", "desc", executions, edges,
                java.util.Collections.singletonList(group("second-factor", "ALTERNATIVE",
                        Arrays.asList("otp", "sms"), null)));

        assertNotEquals(withoutGroup, withGroup);
        // 成员顺序即执行顺序，必须参与摘要
        assertNotEquals(withGroup, calculator.calculate("browser", "浏览器登录", "desc", executions, edges,
                java.util.Collections.singletonList(group("second-factor", "ALTERNATIVE",
                        Arrays.asList("sms", "otp"), null))));
        // 组级要求与条件变更必须参与摘要
        assertNotEquals(withGroup, calculator.calculate("browser", "浏览器登录", "desc", executions, edges,
                java.util.Collections.singletonList(group("second-factor", "REQUIRED",
                        Arrays.asList("otp", "sms"), null))));
        assertNotEquals(withGroup, calculator.calculate("browser", "浏览器登录", "desc", executions, edges,
                java.util.Collections.singletonList(group("second-factor", "ALTERNATIVE",
                        Arrays.asList("otp", "sms"), "verification-required-condition"))));
    }

    @Test
    void groupContainerOrderDoesNotChangeHash() {
        List<Map<String, Object>> executions = executions();
        List<Map<String, Object>> edges = edges();
        Map<String, Object> first = group("a-group", "REQUIRED", Arrays.asList("otp", "sms"), null);
        Map<String, Object> second = group("b-group", "ALTERNATIVE", Arrays.asList("otp", "sms"), null);

        String left = calculator.calculate("browser", "浏览器登录", "desc", executions, edges,
                Arrays.asList(first, second));
        String right = calculator.calculate("browser", "浏览器登录", "desc", executions, edges,
                Arrays.asList(second, first));

        assertEquals(left, right);
    }

    private static List<Map<String, Object>> executions() {
        List<Map<String, Object>> result = new ArrayList<Map<String, Object>>();
        result.add(execution("password", "REQUIRED"));
        result.add(execution("otp", "ALTERNATIVE"));
        result.add(execution("sms", "ALTERNATIVE"));
        return result;
    }

    private static Map<String, Object> execution(String taskId, String requirement) {
        Map<String, Object> value = new LinkedHashMap<String, Object>();
        value.put("taskId", taskId);
        value.put("requirement", requirement);
        value.put("conditionEvaluatorId", null);
        value.put("config", null);
        return value;
    }

    private static List<Map<String, Object>> edges() {
        Map<String, Object> edge = new LinkedHashMap<String, Object>();
        edge.put("sourceFlowNodeKey", "password");
        edge.put("targetFlowNodeKey", "otp");
        edge.put("routeDirective", "NEXT");
        edge.put("outcome", "SUCCESS");
        edge.put("label", "默认成功路径");
        edge.put("sortNo", 10);
        return java.util.Collections.singletonList(edge);
    }

    private static Map<String, Object> group(String groupKey, String requirement,
                                             List<String> members, String conditionEvaluatorId) {
        Map<String, Object> value = new LinkedHashMap<String, Object>();
        value.put("groupKey", groupKey);
        value.put("type", "GROUP");
        value.put("requirement", requirement);
        value.put("conditionEvaluatorId", conditionEvaluatorId);
        value.put("parentGroupKey", null);
        value.put("memberFlowNodeKeys", members);
        return value;
    }
}
