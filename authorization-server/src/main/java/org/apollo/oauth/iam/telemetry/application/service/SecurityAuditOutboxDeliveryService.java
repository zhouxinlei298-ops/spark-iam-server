package org.apollo.oauth.iam.telemetry.application.service;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Collections;
import java.util.Map;
import org.apollo.oauth.iam.telemetry.application.model.SecurityAuditOutboxStatus;
import org.apollo.oauth.iam.telemetry.domain.repository.SecurityAuditOutboxRepository;
import org.apollo.oauth.iam.telemetry.domain.repository.SecurityAuditRecordRepository;
import org.apollo.oauth.iam.telemetry.infrastructure.entity.SecurityAuditOutbox;
import org.apollo.oauth.iam.telemetry.infrastructure.entity.SecurityAuditRecord;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * <p>
 * 安全审计 Outbox 的幂等投递事务。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-15
 */
@Service
@ConditionalOnProperty(prefix = "spark-iam.security-audit", name = "enabled", havingValue = "true")
public class SecurityAuditOutboxDeliveryService {

    private static final ZoneId STORAGE_ZONE = ZoneId.systemDefault();

    private final SecurityAuditOutboxRepository outboxRepository;
    private final SecurityAuditRecordRepository recordRepository;

    /**
     * SecurityAuditOutboxDeliveryService构造器。
     *
     * @param outboxRepository 发件箱Repository参数
     * @param recordRepository 记录Repository参数
     */
    public SecurityAuditOutboxDeliveryService(SecurityAuditOutboxRepository outboxRepository,
                                              SecurityAuditRecordRepository recordRepository) {
        this.outboxRepository = outboxRepository;
        this.recordRepository = recordRepository;
    }

    /**
     * 以 eventId 为幂等键投递一条已认领事件。
     *
     * @param outbox 已认领的 Outbox 记录
     * @throws IllegalArgumentException outbox 不合法时抛出
     */
    @Transactional(rollbackFor = Exception.class)
    public void deliver(SecurityAuditOutbox outbox) {
        if (outbox == null || outbox.getId() == null || outbox.getEventId() == null) {
            throw new IllegalArgumentException("claimed security audit outbox must contain id and eventId");
        }
        if (!recordExists(outbox.getEventId())) {
            try {
                if (!recordRepository.save(toRecord(outbox))) {
                    throw new IllegalStateException("security audit record insert failed");
                }
            } catch (DuplicateKeyException exception) {
                if (!recordExists(outbox.getEventId())) {
                    throw exception;
                }
            }
        }
        if (!outboxRepository.update(new UpdateWrapper<SecurityAuditOutbox>()
                .eq("id", outbox.getId())
                .eq("status", SecurityAuditOutboxStatus.PROCESSING.name())
                .eq("claimed_at", outbox.getClaimedAt())
                .set("status", SecurityAuditOutboxStatus.SENT.name())
                .set("sent_at", LocalDateTime.now(STORAGE_ZONE)))) {
            throw new IllegalStateException("security audit outbox completion update failed");
        }
    }

    private boolean recordExists(String eventId) {
        return recordRepository.count(new QueryWrapper<SecurityAuditRecord>()
                .eq("event_id", eventId)) > 0;
    }

    @SuppressWarnings("unchecked")
    private SecurityAuditRecord toRecord(SecurityAuditOutbox outbox) {
        JSONObject payload = JSON.parseObject(outbox.getPayloadJson());
        Map<String, Object> attributes = payload == null
                ? Collections.emptyMap()
                : payload.getObject("attributes", Map.class);
        String occurredAt = payload == null ? null : payload.getString("occurredAt");
        if (payload == null || occurredAt == null) {
            throw new IllegalArgumentException("security audit outbox payload is invalid");
        }
        return new SecurityAuditRecord()
                .setEventId(outbox.getEventId())
                .setSchemaVersion(outbox.getSchemaVersion())
                .setEventType(outbox.getEventType())
                .setResult(outbox.getResult())
                .setOccurredAt(LocalDateTime.ofInstant(Instant.parse(occurredAt), STORAGE_ZONE))
                .setRecordedAt(LocalDateTime.now(STORAGE_ZONE))
                .setTenantId(payload.getString("tenantId"))
                .setClientId(payload.getString("clientId"))
                .setActorRef(payload.getString("actorRef"))
                .setCorrelationId(payload.getString("correlationId"))
                .setCausationId(payload.getString("causationId"))
                .setAttributesJson(attributes.isEmpty() ? null : JSON.toJSONString(attributes));
    }
}
