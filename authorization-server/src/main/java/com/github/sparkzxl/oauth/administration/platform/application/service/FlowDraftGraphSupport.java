package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.github.sparkzxl.core.util.ArgumentAssert;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowDraftGraphUpdateDTO;

/**
 * <p>
 * 平台与租户 Flow 草稿编排共用的纯函数辅助：图提交校验、执行排序、组成员解析与
 * 基础类型转换。不含实体、仓储、事务或租户上下文，平台/租户两侧语义一致。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-19
 */
public final class FlowDraftGraphSupport {

    private FlowDraftGraphSupport() {
    }

    public static void assertCompleteGraph(FlowDraftGraphUpdateDTO graph) {
        ArgumentAssert.notNull(graph, "草稿图不能为空");
        ArgumentAssert.notNull(graph.getExecutions(), "草稿图 executions 不能为空");
    }

    public static void assertStableFlowNodeKeys(List<Map<String, Object>> executions) {
        Set<String> keys = new HashSet<>();
        for (Map<String, Object> execution : executions) {
            String key = execution == null ? null : asString(execution.get("flowNodeKey"));
            ArgumentAssert.isTrue(!isBlank(key), "草稿图的每个 Execution 必须包含 flowNodeKey");
            ArgumentAssert.isTrue(keys.add(key), "草稿图 flowNodeKey 不能重复: " + key);
        }
    }

    public static List<Map<String, Object>> orderByCompiledDependencies(List<Map<String, Object>> executions,
                                                                 List<String> flowNodeKeys) {
        Map<String, Map<String, Object>> byKey = new LinkedHashMap<>();
        for (Map<String, Object> execution : executions) {
            byKey.put(asString(execution.get("flowNodeKey")), execution);
        }
        List<Map<String, Object>> result = new ArrayList<>(flowNodeKeys.size());
        for (String flowNodeKey : flowNodeKeys) {
            result.add(byKey.get(flowNodeKey));
        }
        return result;
    }

    public static Map<String, Object> removeByKey(List<Map<String, Object>> executions, String flowNodeKey) {
        for (int i = 0; i < executions.size(); i++) {
            if (flowNodeKey.equals(asString(executions.get(i).get("flowNodeKey")))) {
                return executions.remove(i);
            }
        }
        return null;
    }

    public static List<Map<String, Object>> edgeKeys(List<Map<String, Object>> edges,
                                              List<Map<String, Object>> executions) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> edge : edges) {
            Map<String, Object> value = new LinkedHashMap<>(edge);
            value.put("edgeKey", asString(edge.get("id")));
            value.put("sourceFlowNodeKey", asString(edge.get("sourceFlowNodeKey")));
            value.put("targetFlowNodeKey", asString(edge.get("targetFlowNodeKey")));
            result.add(value);
        }
        return result;
    }

    public static List<String> memberKeysOf(Map<String, Object> group) {
        Object members = group.get("memberFlowNodeKeys");
        List<String> result = new ArrayList<>();
        if (members instanceof List) {
            for (Object member : (List<?>) members) {
                if (member != null && !String.valueOf(member).trim().isEmpty()) {
                    result.add(String.valueOf(member).trim());
                }
            }
        }
        return result;
    }

    public static List<String> splitMemberKeys(String memberFlowNodeKeys) {
        List<String> result = new ArrayList<>();
        if (memberFlowNodeKeys == null) {
            return result;
        }
        for (String member : memberFlowNodeKeys.split(",")) {
            if (!member.trim().isEmpty()) {
                result.add(member.trim());
            }
        }
        return result;
    }

    public static Long toLong(Object o) {
        if (o == null) {
            return null;
        }
        if (o instanceof Number) {
            return ((Number) o).longValue();
        }
        try {
            return Long.valueOf(String.valueOf(o));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static int toInt(Object o) {
        if (o == null) {
            return 0;
        }
        if (o instanceof Number) {
            return ((Number) o).intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(o));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }

    public static String asString(Object o) {
        return o == null ? null : String.valueOf(o);
    }
}
