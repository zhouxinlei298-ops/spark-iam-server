package com.github.sparkzxl.oauth.administration.platform.infrastructure.catalog;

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
import com.github.sparkzxl.oauth.administration.platform.application.service.FlowMetricsRecorder;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.FlowEventOutboxRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.FlowEventOutbox;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Flow 事件 outbox 轮询器。
 *
 * <p>本类只负责消费已持久化的 Flow 事件并失效 Flow 解析缓存：
 * 先筛选待处理事件，再通过数据库条件更新原子认领，最后按事件类型删除
 * Redis 中的发布指针和负缓存，让后续解析请求回源读取最新发布版本或租户选择。</p>
 *
 * <p>事件处理结果：
 * <ul>
 *   <li>缓存失效成功后标记 {@code SENT}</li>
 *   <li>处理失败时释放认领并累加重试次数，超过上限标记 {@code FAILED}</li>
 *   <li>认领超时的 {@code PROCESSING} 事件会被重新扫描，避免实例宕机造成事件长期滞留</li>
 * </ul>
 *
 * <p>边界说明：这里不是通用消息投递器，也不承担安全审计 outbox 的可靠性要求；
 * {@code ClientFlowSelectionChangedEvent} 不失效缓存，因为客户端绑定由解析器每次查询。</p>
 *
 * @author zhouxinlei
 * @see com.github.sparkzxl.oauth.administration.platform.application.service.FlowEventOutboxPublisher
 * @see FlowResolutionCache
 * @since 2026-08-02
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
@RequiredArgsConstructor
public class FlowEventOutboxPoller {

    /**
     * Flow 事件 outbox 仓储，负责查询事件并推进认领、成功、失败状态。
     */
    private final FlowEventOutboxRepository outboxRepository;
    /**
     * Flow 解析缓存，事件消费成功后删除对应发布指针和负缓存。
     */
    private final FlowResolutionCache cache;
    /**
     * 记录 outbox 达到最大重试次数的失败指标。
     */
    private final FlowMetricsRecorder metricsRecorder;

    /**
     * 单批事件数量上限。
     */
    private static final int BATCH_SIZE = 50;
    /**
     * 单条事件最大重试次数，达到后进入 FAILED 终态。
     */
    private static final int MAX_RETRIES = 10;
    /**
     * PROCESSING 认领超时时间；超时后可由当前或其它实例重新认领。
     */
    private static final int CLAIM_TIMEOUT_MINUTES = 5;

    /**
     * 每 5 秒轮询一次待处理事件。
     *
     * <p>调度入口吞掉整体异常并记录错误日志，避免单次数据库或运行时异常
     * 终止后续调度；单条事件的处理与重试在 {@link #processEvent} 内隔离。</p>
     */
    @Scheduled(fixedDelay = 5000, initialDelay = 10000)
    public void pollPendingEvents() {
        try {
            // PENDING 是正常待处理；PROCESSING 且认领时间超时，视为上个实例可能已宕机。
            LocalDateTime claimTimeout = LocalDateTime.now().minusMinutes(CLAIM_TIMEOUT_MINUTES);
            List<FlowEventOutbox> pending = outboxRepository.list(
                    new LambdaQueryWrapper<FlowEventOutbox>()
                            .and(query -> query.eq(FlowEventOutbox::getStatus, "PENDING")
                                    .or(processing -> processing.eq(FlowEventOutbox::getStatus, "PROCESSING")
                                            .lt(FlowEventOutbox::getClaimedAt, claimTimeout)))
                            .orderByAsc(FlowEventOutbox::getCreatedAt)
                            .last("LIMIT " + BATCH_SIZE));
            if (pending == null || pending.isEmpty()) {
                return;
            }
            for (FlowEventOutbox event : pending) {
                // 只有 CAS 认领成功的实例才允许处理，防止多实例重复失效并重复推进状态。
                if (claim(event)) {
                    processEvent(event);
                }
            }
        } catch (Exception e) {
            log.error("Outbox poll failed: {}", e.getMessage(), e);
        }
    }

    /**
     * 处理单条已认领事件。
     *
     * <p>成功路径先失效缓存再标记 SENT；失败路径释放认领并按重试次数回到 PENDING，
     * 达到最大次数后标记 FAILED 并记录指标。</p>
     *
     * @param event 已被当前实例成功认领的 outbox 事件
     */
    private void processEvent(FlowEventOutbox event) {
        try {
            invalidateForEvent(event);
            markSent(event);
        } catch (Exception e) {
            log.warn("Outbox event processing failed: id={}, type={}, error={}",
                    event.getId(), event.getEventType(), e.getMessage(), e);
            int retries = (event.getRetryCount() != null ? event.getRetryCount() : 0) + 1;
            if (retries >= MAX_RETRIES) {
                markFailed(event, retries);
            } else {
                incrementRetry(event, retries);
            }
        }
    }

    /**
     * 将事件类型和 JSON 负载映射为具体的缓存 key 失效动作。
     *
     * <p>平台事件按 flowType / flowKey 删除平台默认发布指针；
     * 租户事件先按 aggregateId 删除租户默认指针，再按负载中的自定义 flowKey 删除补充指针。</p>
     *
     * @param event outbox 事件
     */
    @SuppressWarnings("unchecked")
    private void invalidateForEvent(FlowEventOutbox event) {
        FlowEventType type;
        try {
            type = FlowEventType.fromValue(event.getEventType());
        } catch (IllegalArgumentException e) {
            log.debug("Unknown event type for cache invalidation: {}", event.getEventType());
            return;
        }
        String aggregateId = event.getAggregateId();

        // payload 中的字段用于补充更精确的缓存 key；缺失时只能执行 switch 内可推导的兜底失效。
        Map<String, Object> payload = null;
            if (event.getPayload() != null && !event.getPayload().isEmpty()) {
                try {
                    payload = JsonUtils.getJson().toMap(event.getPayload());
                } catch (Exception e) {
                    // 载荷损坏时退化为兜底失效；不记日志会让"缓存少删了 key"变成无迹可查的隐性错误。
                    log.warn("Outbox event payload parse failed: id={}, type={}",
                            event.getId(), event.getEventType(), e);
                    payload = new LinkedHashMap<>();
                }
            }
        if (payload == null) {
            payload = new LinkedHashMap<>();
        }

        switch (type) {
            // 发布会改变 flowType 对应的平台默认指针；flowKey 指针用于按 key 反查的解析路径。
            case PLATFORM_FLOW_PUBLISHED:
            case PLATFORM_FLOW_RETIRED: {
                String flowType = (String) payload.get("flowType");
                String flowKey = (String) payload.get("flowKey");
                if (flowType != null) {
                    cache.invalidatePointer(FlowResolutionCache.pointerKeyPlatformDefault(flowType));
                }
                if (flowKey != null) {
                    cache.invalidatePointer(FlowResolutionCache.pointerKeyPlatformDefaultByKey(flowKey));
                }
                log.debug("Invalidated platform flow cache: type={}, flowKey={}", flowType, flowKey);
                break;
            }
            // aggregateId 为 tenantId:flowType，是租户解析缓存的主 key。
            case TENANT_FLOW_PUBLISHED:
            case TENANT_FLOW_SELECTION_CHANGED: {
                String tenantId = (String) payload.get("tenantId");
                String flowType = (String) payload.get("flowType");
                String flowKey = (String) payload.get("customFlowKey");
                // aggregateId 的构造约定为 tenantId:flowType，可直接推导租户类型主缓存。
                cache.invalidatePointer("tenant:" + aggregateId);
                if (tenantId != null && flowKey != null) {
                    cache.invalidatePointer(FlowResolutionCache.pointerKeyTenantCustom(tenantId, flowKey));
                }
                log.debug("Invalidated tenant flow cache: tenant={}, flowType={}, flowKey={}",
                        tenantId, flowType, flowKey);
                break;
            }
            // 客户端绑定每次解析都会查询数据表，不存在可直接删除的客户端指针缓存。
            case CLIENT_FLOW_SELECTION_CHANGED: {
                log.debug("Client flow selection changed (no cache entry to invalidate): {}", aggregateId);
                break;
            }
            default:
                log.debug("Unhandled event type for cache invalidation: {}", type);
        }
    }

    /**
     * 将当前实例成功认领的事件标记为已消费，并记录发送时间。
     *
     * <p>必须继续校验本次认领时间，避免旧实例超时后覆盖新实例的认领状态。</p>
     *
     * @param event 当前实例持有的认领事件
     */
    private void markSent(FlowEventOutbox event) {
        outboxRepository.update(
                new LambdaUpdateWrapper<FlowEventOutbox>()
                        .eq(FlowEventOutbox::getId, event.getId())
                        .eq(FlowEventOutbox::getStatus, "PROCESSING")
                        .eq(FlowEventOutbox::getClaimedAt, event.getClaimedAt())
                        .set(FlowEventOutbox::getStatus, "SENT")
                        .set(FlowEventOutbox::getSentAt, LocalDateTime.now()));
    }

    /**
     * 达到最大重试次数后标记失败，并输出可观测指标。
     *
     * @param event   当前实例持有的认领事件
     * @param retries 累计重试次数
     */
    private void markFailed(FlowEventOutbox event, int retries) {
        outboxRepository.update(
                new LambdaUpdateWrapper<FlowEventOutbox>()
                        .eq(FlowEventOutbox::getId, event.getId())
                        .eq(FlowEventOutbox::getStatus, "PROCESSING")
                        .eq(FlowEventOutbox::getClaimedAt, event.getClaimedAt())
                        .set(FlowEventOutbox::getStatus, "FAILED")
                        .set(FlowEventOutbox::getRetryCount, retries)
                        .set(FlowEventOutbox::getClaimedAt, null));
        metricsRecorder.recordValidationFailure("outbox-max-retries-exceeded");
    }

    /**
     * 释放当前认领并回到 PENDING，等待下一轮调度重试。
     *
     * @param event   当前实例持有的认领事件
     * @param retries 累计重试次数
     */
    private void incrementRetry(FlowEventOutbox event, int retries) {
        outboxRepository.update(
                new LambdaUpdateWrapper<FlowEventOutbox>()
                        .eq(FlowEventOutbox::getId, event.getId())
                        .eq(FlowEventOutbox::getStatus, "PROCESSING")
                        .eq(FlowEventOutbox::getClaimedAt, event.getClaimedAt())
                        .set(FlowEventOutbox::getRetryCount, retries)
                        .set(FlowEventOutbox::getStatus, "PENDING")
                        .set(FlowEventOutbox::getClaimedAt, null));
    }

    /**
     * 以“原状态 + 原 claimedAt”为条件原子认领事件。
     *
     * @param event 轮询读取到的事件快照
     * @return 数据库更新成功表示当前实例认领成功；失败表示其它实例已抢先处理
     */
    private boolean claim(FlowEventOutbox event) {
        LocalDateTime claimedAt = LocalDateTime.now();
        LambdaUpdateWrapper<FlowEventOutbox> update = new LambdaUpdateWrapper<FlowEventOutbox>()
                .eq(FlowEventOutbox::getId, event.getId())
                .eq(FlowEventOutbox::getStatus, event.getStatus())
                .set(FlowEventOutbox::getStatus, "PROCESSING")
                .set(FlowEventOutbox::getClaimedAt, claimedAt);
        if (event.getClaimedAt() != null) {
            update.eq(FlowEventOutbox::getClaimedAt, event.getClaimedAt());
        } else {
            update.isNull(FlowEventOutbox::getClaimedAt);
        }
        boolean claimed = outboxRepository.update(update);
        if (claimed) {
            event.setStatus("PROCESSING");
            event.setClaimedAt(claimedAt);
        }
        return claimed;
    }
}
