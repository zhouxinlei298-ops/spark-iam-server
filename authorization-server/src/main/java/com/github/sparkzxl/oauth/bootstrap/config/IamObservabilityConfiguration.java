package com.github.sparkzxl.oauth.bootstrap.config;

import com.github.sparkzxl.core.json.JsonUtils;
import com.github.sparkzxl.iam.core.observability.IamEventCategory;
import com.github.sparkzxl.iam.core.observability.IamObservabilityEvent;
import com.github.sparkzxl.iam.core.observability.IamObservationDimension;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.Application;
import com.github.sparkzxl.oauth.iam.telemetry.domain.repository.IamObservabilityEventRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * <p>
 * IAM 统一可观测性事件持久化配置
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-04 09:30:43
 */
@Slf4j
@Configuration
public class IamObservabilityConfiguration {

    private static final String PLATFORM_TENANT_ID = "master";
    private static final String UNKNOWN_CLIENT_ID = "unknown";
    private static final ZoneId STORAGE_ZONE = ZoneId.systemDefault();

    /**
     * 事件信封模式版本。列类型为 SMALLINT，必须写入具体版本号而不是布尔标记，
     * 否则版本语义会退化为 0/1。
     */
    private static final int IAM_EVENT_SCHEMA_VERSION = 1;

    private final IamObservabilityEventRepository eventRepository;
    private final ApplicationRepository applicationRepository;
    private final Counter persistenceFailureCounter;
    private final MeterRegistry meterRegistry;

    /**
     * 创建生产配置。
     *
     * @param eventRepository       已生成的事件仓储
     * @param applicationRepository 应用仓储
     * @param meterRegistry         指标注册器
     */
    public IamObservabilityConfiguration(IamObservabilityEventRepository eventRepository,
                                         ApplicationRepository applicationRepository,
                                         MeterRegistry meterRegistry) {
        this.eventRepository = eventRepository;
        this.applicationRepository = applicationRepository;
        this.persistenceFailureCounter = Counter.builder("apollo.iam_observability.persistence_failed")
                .register(meterRegistry);
        this.meterRegistry = meterRegistry;
    }

    /**
     * 注册全部维度共用的 best-effort 消费者。这是审计事件唯一的应用内写入入口，
     * 管理 HTTP 接口仅允许分页查询与按标识读取。
     *
     * @return IamObservabilityEvent 消费者
     */
    @Bean
    public Consumer<IamObservabilityEvent> iamObservabilityEventConsumer() {
        return event -> {
            if (event == null) {
                return;
            }
            incrementWebFailureMetric(event);
            try {
                eventRepository.save(toRecord(event));
            } catch (RuntimeException exception) {
                persistenceFailureCounter.increment();
                log.warn("IAM observability persistence failed: dimension={}, eventType={}, eventId={}",
                        event.dimension(), event.eventType(), event.eventId(), exception);
            }
        };
    }

    private com.github.sparkzxl.oauth.iam.telemetry.infrastructure.entity.IamObservabilityEvent toRecord(
            IamObservabilityEvent event) {
        String clientId = event.attributes().get("clientId");
        Application application = resolveApplication(clientId);
        Map<String, String> attributes = approvedAttributes(event, application);
        return new com.github.sparkzxl.oauth.iam.telemetry.infrastructure.entity.IamObservabilityEvent()
                .setEventId(event.eventId())
                .setDimension(event.dimension().name())
                .setEventType(event.eventType())
                .setSchemaVersion(IAM_EVENT_SCHEMA_VERSION)
                .setResult(event.result().name())
                .setErrorCode(event.errorCode())
                .setOccurredAt(LocalDateTime.ofInstant(event.occurredAt(), STORAGE_ZONE))
                .setRecordedAt(LocalDateTime.now(STORAGE_ZONE))
                .setCorrelationId(event.correlationId())
                .setCausationId(event.causationId())
                .setFlowExecutionId(event.flowExecutionId())
                .setTenantId(application == null ? PLATFORM_TENANT_ID : application.getTenantId())
                .setAppId(application == null ? null : application.getAppId())
                .setGrantType(attributes.get("grantType"))
                .setFlowKey(attributes.get("flowKey"))
                .setTaskId(attributes.get("taskId"))
                .setAttributesJson(attributes.isEmpty() ? null : JsonUtils.getJson().toJson(attributes));
    }

    private Application resolveApplication(String clientId) {
        if (StringUtils.isBlank(clientId) || UNKNOWN_CLIENT_ID.equals(clientId)) {
            return null;
        }
        try {
            return applicationRepository.getByAppId(clientId);
        } catch (RuntimeException exception) {
            log.debug("IAM observability application lookup failed", exception);
            return null;
        }
    }

    private Map<String, String> approvedAttributes(IamObservabilityEvent event, Application application) {
        Map<String, String> source = event.attributes();
        Map<String, String> approved = new LinkedHashMap<>();
        if (event.dimension() == IamObservationDimension.FLOW) {
            copy(source, approved, "flowKey");
            copy(source, approved, "taskId");
        } else if (event.dimension() == IamObservationDimension.AUTHORIZATION_SERVER) {
            copy(source, approved, "grantType");
        } else if (event.category() == IamEventCategory.ENDPOINT_ERROR) {
            copy(source, approved, "contract");
            copy(source, approved, "operation");
            copy(source, approved, "method");
            copy(source, approved, "route");
            copy(source, approved, "httpStatus");
            copy(source, approved, "failureCategory");
        } else {
            copy(source, approved, "method");
            copy(source, approved, "path");
            copy(source, approved, "reason");
        }
        if (application != null) {
            approved.put("clientId", application.getAppId());
        }
        return approved;
    }

    private static void copy(Map<String, String> source, Map<String, String> target, String key) {
        String value = source.get(key);
        if (StringUtils.isNotBlank(value)) {
            target.put(key, value);
        }
    }

    /**
     * 对失败边界事件递增低基数指标，标签只使用 contract/operation/code/status。
     * 指标异常不得影响协议与 MVC 响应。
     *
     * @param event 可观测性事件
     */
    private void incrementWebFailureMetric(IamObservabilityEvent event) {
        if (event.category() != IamEventCategory.ENDPOINT_ERROR) {
            return;
        }
        try {
            Map<String, String> attributes = event.attributes();
            meterRegistry.counter("apollo.iam_web_failure.total",
                            "contract", lowCardinality(attributes.get("contract")),
                            "operation", lowCardinality(attributes.get("operation")),
                            "code", lowCardinality(event.errorCode()),
                            "status", lowCardinality(attributes.get("httpStatus")))
                    .increment();
        } catch (RuntimeException exception) {
            log.debug("IAM web failure metric increment failed", exception);
        }
    }

    private static String lowCardinality(String value) {
        return StringUtils.isNotBlank(value) ? value : "unknown";
    }
}
