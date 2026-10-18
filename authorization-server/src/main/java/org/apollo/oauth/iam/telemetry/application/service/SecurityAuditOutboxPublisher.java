package org.apollo.oauth.iam.telemetry.application.service;

import com.alibaba.fastjson.JSON;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.github.sparkzxl.iam.core.audit.IamAuditAttribute;
import com.github.sparkzxl.iam.core.audit.IamAuditEvent;
import com.github.sparkzxl.iam.core.audit.IamAuditEventPublisher;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.Map;
import org.apollo.oauth.iam.telemetry.application.model.SecurityAuditOutboxStatus;
import org.apollo.oauth.iam.telemetry.domain.repository.SecurityAuditOutboxRepository;
import org.apollo.oauth.iam.telemetry.infrastructure.entity.SecurityAuditOutbox;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

/**
 * <p>
 * 将安全审计事件写入当前事务的 Outbox。
 * </p>
 *
 * <p>此处绝不使用 afterCommit 回调，也不吞掉持久化异常。调用方所在事务提交时，
 * Outbox 与业务变更一同提交；失败则由调用方按 fail-closed 语义处理。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-15
 */
@Service
@ConditionalOnProperty(prefix = "spark-iam.security-audit", name = "enabled", havingValue = "true")
public class SecurityAuditOutboxPublisher implements IamAuditEventPublisher {

    private static final ZoneId STORAGE_ZONE = ZoneId.systemDefault();

    private final SecurityAuditOutboxRepository outboxRepository;

    /**
     * SecurityAuditOutboxPublisher构造器。
     *
     * @param outboxRepository 发件箱Repository参数
     */
    public SecurityAuditOutboxPublisher(SecurityAuditOutboxRepository outboxRepository) {
        this.outboxRepository = outboxRepository;
    }

    /**
     * 在当前事务中写入事件；重复 eventId 视为已写入。
     *
     * @param event 已脱敏安全审计事件
     */
    @Override
    public void publish(IamAuditEvent event) {
        if (event == null) {
            throw new IllegalArgumentException("audit event must not be null");
        }
        if (alreadyPersisted(event.eventId())) {
            return;
        }
        SecurityAuditOutbox outbox = new SecurityAuditOutbox()
                .setEventId(event.eventId())
                .setSchemaVersion(event.schemaVersion())
                .setEventType(event.type().name())
                .setResult(event.result().name())
                .setPayloadJson(JSON.toJSONString(payload(event)))
                .setStatus(SecurityAuditOutboxStatus.PENDING.name())
                .setRetryCount(0)
                .setNextAttemptAt(LocalDateTime.now(STORAGE_ZONE))
                .setCreatedAt(LocalDateTime.now(STORAGE_ZONE));
        try {
            if (!outboxRepository.save(outbox)) {
                throw new IllegalStateException("security audit outbox insert failed");
            }
        } catch (DuplicateKeyException exception) {
            if (alreadyPersisted(event.eventId())) {
                return;
            }
            throw exception;
        }
    }

    private boolean alreadyPersisted(String eventId) {
        return outboxRepository.count(new QueryWrapper<SecurityAuditOutbox>()
                .eq("event_id", eventId)) > 0;
    }

    private Map<String, Object> payload(IamAuditEvent event) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("eventId", event.eventId());
        payload.put("schemaVersion", event.schemaVersion());
        payload.put("eventType", event.type().name());
        payload.put("result", event.result().name());
        payload.put("occurredAt", event.occurredAt().toString());
        payload.put("tenantId", event.tenantId() == null ? null : event.tenantId().value());
        payload.put("clientId", event.clientId());
        payload.put("actorRef", event.actorRef());
        payload.put("correlationId", event.correlationId());
        payload.put("causationId", event.causationId());
        Map<String, String> attributes = new LinkedHashMap<>();
        for (Map.Entry<IamAuditAttribute, String> entry : event.attributes().entrySet()) {
            attributes.put(entry.getKey().fieldName(), entry.getValue());
        }
        payload.put("attributes", attributes);
        return payload;
    }
}
