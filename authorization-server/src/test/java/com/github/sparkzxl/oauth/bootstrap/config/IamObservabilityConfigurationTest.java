package com.github.sparkzxl.oauth.bootstrap.config;

import com.github.sparkzxl.iam.core.observability.IamEventCategory;
import com.github.sparkzxl.iam.core.observability.IamEventResult;
import com.github.sparkzxl.iam.core.observability.IamObservabilityEvent;
import com.github.sparkzxl.iam.core.observability.IamObservationDimension;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.Application;
import com.github.sparkzxl.oauth.iam.telemetry.domain.repository.IamObservabilityEventRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * IamObservability配置测试。
 *
 * @author zhouxinlei
 * @since 2026-08-04
 */
@ExtendWith(MockitoExtension.class)
class IamObservabilityConfigurationTest {

    private static final Instant OCCURRED_AT = Instant.parse("2026-08-03T00:00:00Z");
    @Mock
    private IamObservabilityEventRepository eventRepository;
    @Mock
    private ApplicationRepository applicationRepository;

    @Test
    void persistsProtocolAndFlowDimensionsThroughTheSameConsumer() {
        when(applicationRepository.getByAppId("client-a"))
                .thenReturn(new Application().setAppId("client-a").setTenantId("tenant-a"));
        Consumer<IamObservabilityEvent> consumer = consumer(new SimpleMeterRegistry());

        consumer.accept(event(IamObservationDimension.AUTHORIZATION_SERVER, "TOKEN_ISSUED", null,
                attributes("clientId", "client-a", "grantType", "authorization_code", "token", "secret")));
        consumer.accept(event(IamObservationDimension.FLOW, "RESUME", "flow-exec-1",
                attributes("flowKey", "browser", "taskId", "login", "flowSessionId", "resume-secret")));

        ArgumentCaptor<com.github.sparkzxl.oauth.iam.telemetry.infrastructure.entity.IamObservabilityEvent>
                captor = ArgumentCaptor.forClass(
                com.github.sparkzxl.oauth.iam.telemetry.infrastructure.entity.IamObservabilityEvent.class);
        verify(eventRepository, times(2)).save(captor.capture());

        com.github.sparkzxl.oauth.iam.telemetry.infrastructure.entity.IamObservabilityEvent protocol =
                captor.getAllValues().get(0);
        assertEquals("AUTHORIZATION_SERVER", protocol.getDimension());
        assertEquals("TOKEN_ISSUED", protocol.getEventType());
        assertEquals("tenant-a", protocol.getTenantId());
        assertEquals("client-a", protocol.getAppId());
        assertEquals("authorization_code", protocol.getGrantType());
        assertNotNull(protocol.getRecordedAt());

        com.github.sparkzxl.oauth.iam.telemetry.infrastructure.entity.IamObservabilityEvent flow =
                captor.getAllValues().get(1);
        assertEquals("FLOW", flow.getDimension());
        assertEquals("flow-exec-1", flow.getFlowExecutionId());
        assertEquals("browser", flow.getFlowKey());
        assertEquals("login", flow.getTaskId());
        assertNull(flow.getAppId());
        assertFalse(flow.getAttributesJson().contains("flowSessionId"));
        assertFalse(flow.getAttributesJson().contains("resume-secret"));
    }

    @Test
    void projectsOnlyAllowedFieldsForEndpointError() {
        Consumer<IamObservabilityEvent> consumer = consumer(new SimpleMeterRegistry());
        Map<String, String> attributes = attributes(
                "contract", "INTERACTION", "operation", "interaction",
                "method", "POST", "route", "/oauth/interactions/login",
                "httpStatus", "400", "failureCategory", "VALIDATION",
                "subject", "secret-subject", "sessionId", "secret-session-id",
                "rawUri", "/oauth/interactions/login?token=leaked");
        consumer.accept(event(IamObservationDimension.IAM_RUNTIME, "login", null,
                IamEventCategory.ENDPOINT_ERROR, IamEventResult.FAILURE,
                "invalid_credentials", attributes));

        ArgumentCaptor<com.github.sparkzxl.oauth.iam.telemetry.infrastructure.entity.IamObservabilityEvent>
                captor = ArgumentCaptor.forClass(
                com.github.sparkzxl.oauth.iam.telemetry.infrastructure.entity.IamObservabilityEvent.class);
        verify(eventRepository).save(captor.capture());

        String json = captor.getValue().getAttributesJson();
        assertTrue(json.contains("\"contract\":\"INTERACTION\""));
        assertTrue(json.contains("\"operation\":\"interaction\""));
        assertTrue(json.contains("\"httpStatus\":\"400\""));
        assertTrue(json.contains("\"failureCategory\":\"VALIDATION\""));
        assertFalse(json.contains("secret-subject"));
        assertFalse(json.contains("secret-session-id"));
        assertFalse(json.contains("leaked"));
    }

    @Test
    void incrementsWebFailureMetricForEndpointError() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        Consumer<IamObservabilityEvent> consumer = consumer(registry);
        Map<String, String> attributes = attributes(
                "contract", "INTERACTION", "operation", "interaction",
                "httpStatus", "400");
        consumer.accept(event(IamObservationDimension.IAM_RUNTIME, "login", null,
                IamEventCategory.ENDPOINT_ERROR, IamEventResult.FAILURE,
                "invalid_credentials", attributes));

        assertEquals(1.0D, registry.get("apollo.iam_web_failure.total")
                .tag("contract", "INTERACTION")
                .tag("operation", "interaction")
                .tag("code", "invalid_credentials")
                .tag("status", "400")
                .counter().count());
    }

    @Test
    void doesNotIncrementMetricForNonEndpointError() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        Consumer<IamObservabilityEvent> consumer = consumer(registry);
        consumer.accept(event(IamObservationDimension.AUTHORIZATION_SERVER, "TOKEN_ISSUED", null,
                IamEventCategory.AUTHORIZATION_PROTOCOL, IamEventResult.SUCCESS,
                null, attributes()));

        assertNull(registry.find("apollo.iam_web_failure.total").counter());
    }

    @Test
    void isolatesPersistenceFailuresAndRecordsMetric() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        Consumer<IamObservabilityEvent> consumer = consumer(registry);
        when(eventRepository.save(any(com.github.sparkzxl.oauth.iam.telemetry.infrastructure.entity.IamObservabilityEvent.class)))
                .thenThrow(new IllegalStateException("database unavailable"));

        assertDoesNotThrow(() -> consumer.accept(event(IamObservationDimension.FLOW, "EXECUTE", "flow-exec-1",
                attributes("flowKey", "browser"))));

        assertEquals(1.0D, registry.get("apollo.iam_observability.persistence_failed").counter().count());
    }

    private Consumer<IamObservabilityEvent> consumer(SimpleMeterRegistry registry) {
        return new IamObservabilityConfiguration(eventRepository, applicationRepository, registry)
                .iamObservabilityEventConsumer();
    }

    private static IamObservabilityEvent event(IamObservationDimension dimension, String type,
                                               String flowExecutionId, Map<String, String> attributes) {
        return event(dimension, type, flowExecutionId,
                IamEventCategory.AUTHORIZATION_PROTOCOL, IamEventResult.SUCCESS, null, attributes);
    }

    private static IamObservabilityEvent event(IamObservationDimension dimension, String type,
                                               String flowExecutionId, IamEventCategory category,
                                               IamEventResult result, String errorCode,
                                               Map<String, String> attributes) {
        return IamObservabilityEvent.builderWithEventId("event-" + type, dimension,
                category, type, OCCURRED_AT)
                .correlationId("request-a")
                .flowExecutionId(flowExecutionId)
                .result(result)
                .errorCode(errorCode)
                .attributes(attributes)
                .build();
    }

    private static Map<String, String> attributes(String... values) {
        Map<String, String> attributes = new HashMap<>();
        for (int index = 0; index < values.length; index += 2) {
            attributes.put(values[index], values[index + 1]);
        }
        return attributes;
    }
}
