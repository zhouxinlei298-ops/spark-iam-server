package com.github.sparkzxl.oauth.administration.platform.infrastructure.catalog;

import com.github.sparkzxl.cache.redis.RedisOps;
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
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 流程解析缓存。
 *
 * @author zhouxinlei
 * @since 2026-08-02
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class FlowResolutionCache {

    private static final String VERSION_PREFIX = "spark-iam:flow:version:";
    private static final String POINTER_PREFIX = "spark-iam:flow:pointer:";
    private static final String NEGATIVE_PREFIX = "spark-iam:flow:neg:";
    /**
     * 缓存载荷版本。
     *
     * <p>v3 起序列化显式组定义（{@code FlowDefinition#groups()}）。v2 载荷缺少组字段，
     * 命中后会让引擎看不到组定义，因此升级版本号让旧条目自然失效并按需回源重载。</p>
     */
    private static final int CACHE_SCHEMA_VERSION = 3;

    static final Duration VERSION_TTL = Duration.ofMinutes(30);
    static final Duration POINTER_TTL = Duration.ofSeconds(30);
    static final Duration NEGATIVE_TTL = Duration.ofSeconds(15);

    private final RedisOps redisOps;

    /**
     * FlowResolutionCache构造器。
     *
     * @param redisOps redisOps参数
     */
    public FlowResolutionCache(RedisOps redisOps) {
        this.redisOps = redisOps;
    }

    // ---- 不可变版本缓存 ----

    FlowResolutionResult getCachedVersion(FlowSource source, String flowKey, int version) {
        return getCached(versionKey(source, flowKey, version));
    }

    void putCachedVersion(FlowResolutionResult.Resolved resolved) {
        putCached(versionKey(resolved.source(), resolved.flowKey(), resolved.version()),
                resolved, VERSION_TTL);
    }

    // ---- 发布指针缓存（保存已解析定义） ----

    FlowResolutionResult getCachedPointer(String pointerKey) {
        return getCached(POINTER_PREFIX + pointerKey);
    }

    void putCachedPointer(String pointerKey, FlowResolutionResult.Resolved resolved) {
        putCached(POINTER_PREFIX + pointerKey, resolved, POINTER_TTL);
    }

    void putNegativePointer(String pointerKey, FlowResolutionResult.NotFound notFound) {
        redisOps.getStringRedisTemplate().opsForValue().set(
                NEGATIVE_PREFIX + pointerKey, "NOT_FOUND", NEGATIVE_TTL);
    }

    boolean hasNegativePointer(String pointerKey) {
        return redisOps.getStringRedisTemplate().hasKey(NEGATIVE_PREFIX + pointerKey);
    }

    // ---- 失效处理 ----

    void invalidatePointer(String pointerKey) {
        redisOps.del(POINTER_PREFIX + pointerKey);
        redisOps.del(NEGATIVE_PREFIX + pointerKey);
    }

    void invalidateFlowKey(String flowKey) {
        // 尽力按模式删除该 flowKey 关联的版本缓存项
        try {
            redisOps.getStringRedisTemplate().delete(
                    redisOps.getStringRedisTemplate().keys(
                            VERSION_PREFIX + "*" + flowKey + "*"));
        } catch (Exception e) {
            log.debug("Pattern delete failed for flowKey={}, acceptable for version cache", flowKey);
        }
    }

    // ---- 内部实现 ----

    private FlowResolutionResult getCached(String redisKey) {
        try {
            String json = redisOps.getStringRedisTemplate().opsForValue().get(redisKey);
            if (json == null || json.isEmpty()) {
                return null;
            }
            return deserializeResolved(json);
        } catch (Exception e) {
            log.warn("Cache read failed for key={}: {}", redisKey, e.getMessage());
            return null;
        }
    }

    private void putCached(String redisKey, FlowResolutionResult.Resolved resolved, Duration ttl) {
        try {
            String json = serializeResolved(resolved);
            redisOps.getStringRedisTemplate().opsForValue().set(redisKey, json, ttl);
        } catch (Exception e) {
            log.warn("Cache write failed for key={}: {}", redisKey, e.getMessage());
        }
    }

    static String versionKey(FlowSource source, String flowKey, int version) {
        return VERSION_PREFIX + source.name() + ":" + flowKey + ":" + version;
    }

    static String pointerKeyPlatformDefault(String flowType) {
        return "platform:" + flowType;
    }

    static String pointerKeyPlatformDefaultByKey(String flowKey) {
        return "platform-key:" + flowKey;
    }

    static String pointerKeyTenantCustom(String tenantId, String flowKey) {
        return "tenant:" + tenantId + ":" + flowKey;
    }

    static String serializeResolved(FlowResolutionResult.Resolved r) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("schemaVersion", CACHE_SCHEMA_VERSION);
        map.put("source", r.source().name());
        map.put("flowKey", r.flowKey());
        map.put("version", r.version());
        map.put("definitionHash", r.definitionHash());
        map.put("definition", definitionToMap(r.definition()));
        return JsonUtils.getJson().toJson(map);
    }

    @SuppressWarnings("unchecked")
    static FlowResolutionResult deserializeResolved(String json) {
        try {
            Map<String, Object> map = JsonUtils.getJson().toMap(json);
            Object schemaVersion = map.get("schemaVersion");
            if (!(schemaVersion instanceof Number)
                    || ((Number) schemaVersion).intValue() != CACHE_SCHEMA_VERSION) {
                return null;
            }
            FlowSource source = FlowSource.valueOf((String) map.get("source"));
            String flowKey = (String) map.get("flowKey");
            int version = ((Number) map.get("version")).intValue();
            String hash = (String) map.get("definitionHash");
            FlowDefinition def = mapToDefinition((Map<String, Object>) map.get("definition"));
            return FlowResolutionResult.resolved(source, flowKey, version, hash, def);
        } catch (Exception e) {
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> definitionToMap(FlowDefinition def) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("flowKey", def.flowKey());
        map.put("flowType", def.flowType().value());
        map.put("description", def.description());
        map.put("displayName", def.displayName());
        map.put("enabled", def.enabled());
        List<Map<String, Object>> execs = new ArrayList<>();
        for (FlowExecution exec : def.executions()) {
            Map<String, Object> e = new LinkedHashMap<>();
            e.put("flowNodeKey", exec.flowNodeKey());
            e.put("taskId", exec.taskId());
            e.put("requirement", exec.requirement().name());
            e.put("conditionEvaluatorId", exec.conditionEvaluatorId());
            e.put("config", exec.config());
            execs.add(e);
        }
        map.put("executions", execs);
        List<Map<String, Object>> edges = new ArrayList<>();
        for (FlowEdge edge : def.edges()) {
            Map<String, Object> e = new LinkedHashMap<>();
            e.put("edgeKey", edge.edgeKey());
            e.put("sourceFlowNodeKey", edge.sourceFlowNodeKey());
            e.put("outcome", edge.outcome() == null ? null : edge.outcome().value());
            e.put("targetFlowNodeKey", edge.targetFlowNodeKey());
            e.put("defaultEdge", edge.defaultEdge());
            e.put("routeDirective", edge.routeDirective() == null ? null : edge.routeDirective().name());
            edges.add(e);
        }
        map.put("edges", edges);
        map.put("groups", groupsToMap(def));
        return map;
    }

    private static List<Map<String, Object>> groupsToMap(FlowDefinition def) {
        List<Map<String, Object>> groups = new ArrayList<>();
        for (FlowGroup group : def.groups()) {
            Map<String, Object> g = new LinkedHashMap<>();
            g.put("groupKey", group.groupKey());
            g.put("type", group.type() == null ? null : group.type().name());
            g.put("requirement", group.requirement().name());
            // 成员顺序即执行顺序，必须原样保留。
            g.put("memberFlowNodeKeys", new ArrayList<>(group.memberFlowNodeKeys()));
            g.put("conditionEvaluatorId", group.conditionEvaluatorId());
            g.put("parentGroupKey", group.parentGroupKey());
            groups.add(g);
        }
        return groups;
    }

    private static FlowDefinition mapToDefinition(Map<String, Object> map) {
        if (map == null) {
            return null;
        }
        String flowKey = (String) map.get("flowKey");
        FlowType flowType = FlowType.fromValue((String) map.get("flowType"));
        String description = (String) map.get("description");
        String displayName = (String) map.get("displayName");
        boolean enabled = Boolean.TRUE.equals(map.get("enabled"));
        List<FlowExecution> execs = new ArrayList<>();
        Object rawExecs = map.get("executions");
        if (rawExecs instanceof List) {
            for (Object item : (List<?>) rawExecs) {
                if (item instanceof Map) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> e = (Map<String, Object>) item;
                    String taskId = (String) e.get("taskId");
                    String flowNodeKey = (String) e.get("flowNodeKey");
                    ExecutionRequirement req = ExecutionRequirement.valueOf((String) e.get("requirement"));
                    String condEval = (String) e.get("conditionEvaluatorId");
                    @SuppressWarnings("unchecked")
                    Map<String, Object> config = (Map<String, Object>) e.get("config");
                    execs.add(new FlowExecution(flowNodeKey, taskId, req, 0, condEval, config));
                }
            }
        }
        if (!execs.isEmpty() && (!(map.get("edges") instanceof List)
                || ((List<?>) map.get("edges")).isEmpty())) {
            throw new IllegalArgumentException("Cached Flow definition lacks explicit graph edges");
        }
        List<FlowEdge> edges = new ArrayList<>();
        Object rawEdges = map.get("edges");
        if (rawEdges instanceof List) {
            for (Object item : (List<?>) rawEdges) {
                if (item instanceof Map) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> e = (Map<String, Object>) item;
                    String outcome = (String) e.get("outcome");
                    boolean defaultEdge = Boolean.TRUE.equals(e.get("defaultEdge"));
                    String directive = (String) e.get("routeDirective");
                    edges.add(new FlowEdge((String) e.get("edgeKey"),
                            (String) e.get("sourceFlowNodeKey"),
                            outcome == null ? null : FlowOutcome.of(outcome),
                            (String) e.get("targetFlowNodeKey"), defaultEdge, routeDirective(directive)));
                }
            }
        }
        return new FlowDefinition(flowKey, flowType, description, displayName, enabled, execs, edges,
                toGroups(map.get("groups"), execs));
    }

    @SuppressWarnings("unchecked")
    private static List<FlowGroup> toGroups(Object rawGroups, List<FlowExecution> executions) {
        List<FlowGroup> groups = new ArrayList<>();
        if (!(rawGroups instanceof List)) {
            return groups;
        }
        for (Object item : (List<?>) rawGroups) {
            if (!(item instanceof Map)) {
                continue;
            }
            Map<String, Object> g = (Map<String, Object>) item;
            List<String> members = new ArrayList<>();
            Object rawMembers = g.get("memberFlowNodeKeys");
            if (rawMembers instanceof List) {
                for (Object member : (List<?>) rawMembers) {
                    if (member != null) {
                        members.add(String.valueOf(member));
                    }
                }
            }
            String type = (String) g.get("type");
            FlowGroup group = new FlowGroup((String) g.get("groupKey"),
                    type == null ? null : FlowGroupType.valueOf(type.trim().toUpperCase(java.util.Locale.ROOT)),
                    ExecutionRequirement.valueOf((String) g.get("requirement")),
                    members, (String) g.get("conditionEvaluatorId"), (String) g.get("parentGroupKey"));
            assertMembersAreExecutions(group, executions);
            groups.add(group);
        }
        return groups;
    }

    private static void assertMembersAreExecutions(FlowGroup group, List<FlowExecution> executions) {
        for (String member : group.memberFlowNodeKeys()) {
            boolean known = false;
            for (FlowExecution execution : executions) {
                if (member.equals(execution.flowNodeKey())) {
                    known = true;
                    break;
                }
            }
            if (!known) {
                throw new IllegalArgumentException("Cached Flow group '" + group.groupKey()
                        + "' references unknown execution '" + member + "'");
            }
        }
    }

    private static FlowRouteDirective routeDirective(String value) {
        return value == null || value.trim().isEmpty()
                ? null : FlowRouteDirective.valueOf(value.trim().toUpperCase(java.util.Locale.ROOT));
    }
}
