package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.github.sparkzxl.core.json.JsonUtils;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowEventType;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.FlowEventOutboxRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.FlowEventOutbox;
import org.springframework.stereotype.Service;

/**
 * Flow 领域事件 outbox 写入器。
 *
 * <p>在发布/恢复事务内写入事件，保证与状态变更原子性。
 * 区别于生成的 CRUD {@code FlowEventOutboxService}，
 * 本类提供事件语义写入和 outbox 重试支持。</p>
 *
 * @author zhouxinlei
 * @since 2026-08-02
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FlowEventOutboxPublisher {

    private final FlowEventOutboxRepository outboxRepository;

    /**
     * 写入一条 outbox 事件。
     *
     * @param eventType    事件类型枚举
     * @param tenantId     租户 ID，平台事件传 null
     * @param aggregateId  聚合ID
     * @param payloadParts 事件负载键值对
     */
    public void publish(FlowEventType eventType, String tenantId, String aggregateId,
                        Map<String, Object> payloadParts) {
        FlowEventOutbox outbox = new FlowEventOutbox()
                .setEventType(eventType.value())
                .setTenantId(tenantId)
                .setAggregateId(aggregateId)
                .setPayload(payloadParts != null ? JsonUtils.getJson().toJson(payloadParts) : null)
                .setStatus("PENDING")
                .setRetryCount(0)
                .setCreatedAt(LocalDateTime.now());

        outboxRepository.save(outbox);
    }

    /**
     * 查询未发送事件（供 outbox 重试调度器使用）。
     *
     * @param limit limit参数
     * @return 结果列表，无匹配记录时为空
     */
    public List<FlowEventOutbox> findPending(int limit) {
        return outboxRepository.list(
                new LambdaQueryWrapper<FlowEventOutbox>()
                        .eq(FlowEventOutbox::getStatus, "PENDING")
                        .orderByAsc(FlowEventOutbox::getCreatedAt)
                        .last("LIMIT " + Math.max(1, limit)));
    }

    /**
     * 标记事件已发送。
     *
     * @param id 主键ID
     */
    public void markSent(Long id) {
        outboxRepository.update(
                new LambdaUpdateWrapper<FlowEventOutbox>()
                        .eq(FlowEventOutbox::getId, id)
                        .set(FlowEventOutbox::getStatus, "SENT")
                        .set(FlowEventOutbox::getSentAt, LocalDateTime.now()));
    }

    /**
     * 创建简单的负载 Map。
     *
     * @param kv kv参数
     * @return 键值对结果
     */
    public static Map<String, Object> payload(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) {
            m.put(String.valueOf(kv[i]), kv[i + 1]);
        }
        return m;
    }

}
