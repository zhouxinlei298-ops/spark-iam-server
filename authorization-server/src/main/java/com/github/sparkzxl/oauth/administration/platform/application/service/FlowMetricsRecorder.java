package com.github.sparkzxl.oauth.administration.platform.application.service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jmx.export.annotation.ManagedAttribute;
import org.springframework.jmx.export.annotation.ManagedResource;
import org.springframework.stereotype.Component;

/**
 * 轻量级 Flow 指标记录器。
 *
 * <p>使用 ConcurrentHashMap + AtomicLong 实现无依赖指标计数。
 * 暴露为 JMX MBean，同时可通过 {@link #snapshot()} 获取快照供 API 查询。</p>
 *
 * @author zhouxinlei
 * @since 2026-08-02
 */
@Slf4j
@Component
@ManagedResource(objectName = "com.github.sparkzxl.oauth:type=FlowMetrics,name=FlowMetricsRecorder",
        description = "Flow 解析与管理指标")
public class FlowMetricsRecorder {

    private final ConcurrentHashMap<String, AtomicLong> counters = new ConcurrentHashMap<>();

    /**
     * 记录解析。
     *
     * @param source   来源参数
     * @param flowType 流程类型参数
     * @param result   结果参数
     */
    public void recordResolution(String source, String flowType, String result) {
        increment("flow.resolution.total", "source", source, "flowType", flowType, "result", result);
    }

    /**
     * 记录BuiltinFallback。
     *
     * @param flowType 流程类型参数
     * @param reason   reason参数
     */
    public void recordBuiltinFallback(String flowType, String reason) {
        increment("flow.builtin.fallback.total", "flowType", flowType, "reason", reason);
    }

    /**
     * 记录发布。
     *
     * @param scope    作用域参数
     * @param flowType 流程类型参数
     * @param result   结果参数
     */
    public void recordPublish(String scope, String flowType, String result) {
        increment("flow.publish.total", "scope", scope, "flowType", flowType, "result", result);
    }

    /**
     * 记录会话恢复。
     *
     * @param source 来源参数
     * @param result 结果参数
     */
    public void recordSessionResume(String source, String result) {
        increment("flow.session.resume.total", "source", source, "result", result);
    }

    /**
     * 记录校验失败。
     *
     * @param rule rule参数
     */
    public void recordValidationFailure(String rule) {
        increment("flow.validation.failure.total", "rule", rule);
    }

    private void increment(String metric, String... tags) {
        String key = buildKey(metric, tags);
        counters.computeIfAbsent(key, k -> new AtomicLong()).incrementAndGet();
    }

    private static String buildKey(String metric, String... tags) {
        StringBuilder sb = new StringBuilder(metric);
        for (int i = 0; i + 1 < tags.length; i += 2) {
            sb.append('{').append(tags[i]).append('=').append(tags[i + 1]).append('}');
        }
        return sb.toString();
    }

    /**
     * 快照。
     *
     * @return 键值对结果
     */
    public Map<String, Long> snapshot() {
        Map<String, Long> result = new ConcurrentHashMap<>();
        for (Map.Entry<String, AtomicLong> entry : counters.entrySet()) {
            result.put(entry.getKey(), entry.getValue().get());
        }
        return result;
    }

    /**
     * 获取Counters。
     *
     * @return 键值对结果
     */
    @ManagedAttribute(description = "Flow 指标快照")
    public Map<String, Long> getCounters() {
        return snapshot();
    }
}
