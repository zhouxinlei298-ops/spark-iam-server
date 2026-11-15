package com.github.sparkzxl.oauth.observability;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import static org.junit.jupiter.api.Assertions.*;

/**
 * <p>
 * IAM 可观测性恢复关联数据库集成测试
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-04 10:10:00
 */
@EnabledIfEnvironmentVariable(named = "APOLLO_IAM_OBSERVABILITY_TEST_JDBC_URL", matches = ".+")
class ObservabilityRecoveryLineageIntegrationTest {

    private static final String INSERT_EVENT = "INSERT INTO sys_iam_event "
            + "(id, event_id, dimension, event_type, schema_version, result, occurred_at, recorded_at, "
            + "correlation_id, causation_id, tenant_id, flow_execution_id, attributes_json) "
            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

    @Test
    void persistsCrossRequestFlowRecoveryLineageWithoutSessionReference() {
        JdbcTemplate jdbcTemplate = jdbcTemplate();
        String flowExecutionId = "flow-exec-" + UUID.randomUUID();
        String executeEventId = "event-execute-" + UUID.randomUUID();
        String resumeEventId = "event-resume-" + UUID.randomUUID();
        String clientCredentialsEventId = "event-client-credentials-" + UUID.randomUUID();
        String refreshEventId = "event-refresh-" + UUID.randomUUID();
        try {
            LocalDateTime executeAt = LocalDateTime.now().minusSeconds(1);
            LocalDateTime resumeAt = LocalDateTime.now();
            insert(jdbcTemplate, nextId(), executeEventId, "FLOW", "EXECUTE", executeAt,
                    "request-a", null, flowExecutionId, "{\"flowKey\":\"browser\"}");
            insert(jdbcTemplate, nextId(), resumeEventId, "AUTHORIZATION_SERVER", "TOKEN_ISSUED", resumeAt,
                    "request-b", executeEventId, flowExecutionId, "{\"grantType\":\"authorization_code\"}");
            insert(jdbcTemplate, nextId(), clientCredentialsEventId, "AUTHORIZATION_SERVER", "TOKEN_ISSUED",
                    resumeAt, "request-c", null, null, "{\"grantType\":\"client_credentials\"}");
            insert(jdbcTemplate, nextId(), refreshEventId, "AUTHORIZATION_SERVER", "TOKEN_REFRESHED", resumeAt,
                    "request-d", null, null, "{\"grantType\":\"refresh_token\"}");

            List<Map<String, Object>> events = jdbcTemplate.queryForList(
                    "SELECT event_id, dimension, correlation_id, causation_id, flow_execution_id, attributes_json "
                            + "FROM sys_iam_event WHERE flow_execution_id = ? "
                            + "ORDER BY occurred_at, id", flowExecutionId);

            assertEquals(2, events.size());
            assertEquals("FLOW", events.get(0).get("dimension"));
            assertEquals("AUTHORIZATION_SERVER", events.get(1).get("dimension"));
            assertEquals("request-a", events.get(0).get("correlation_id"));
            assertEquals("request-b", events.get(1).get("correlation_id"));
            assertEquals(executeEventId, events.get(1).get("causation_id"));
            assertEquals(flowExecutionId, events.get(1).get("flow_execution_id"));
            assertFalse(String.valueOf(events.get(0).get("attributes_json")).contains("sessionId"));
            assertFalse(String.valueOf(events.get(1).get("attributes_json")).contains("sessionId"));

            List<Map<String, Object>> protocolOnlyEvents = jdbcTemplate.queryForList(
                    "SELECT event_id, flow_execution_id FROM sys_iam_event "
                            + "WHERE event_id IN (?, ?) ORDER BY event_id", clientCredentialsEventId, refreshEventId);
            assertEquals(2, protocolOnlyEvents.size());
            assertNull(protocolOnlyEvents.get(0).get("flow_execution_id"));
            assertNull(protocolOnlyEvents.get(1).get("flow_execution_id"));
        } finally {
            jdbcTemplate.update("DELETE FROM sys_iam_event WHERE event_id IN (?, ?, ?, ?)",
                    executeEventId, resumeEventId, clientCredentialsEventId, refreshEventId);
        }
    }

    private static JdbcTemplate jdbcTemplate() {
        DriverManagerDataSource dataSource = new DriverManagerDataSource();
        dataSource.setUrl(System.getenv("APOLLO_IAM_OBSERVABILITY_TEST_JDBC_URL"));
        String username = System.getenv("APOLLO_IAM_OBSERVABILITY_TEST_JDBC_USERNAME");
        String password = System.getenv("APOLLO_IAM_OBSERVABILITY_TEST_JDBC_PASSWORD");
        if (username != null && !username.trim().isEmpty()) {
            dataSource.setUsername(username);
        }
        if (password != null && !password.trim().isEmpty()) {
            dataSource.setPassword(password);
        }
        return new JdbcTemplate(dataSource);
    }

    private static void insert(JdbcTemplate jdbcTemplate, long id, String eventId, String dimension,
                               String eventType, LocalDateTime occurredAt, String correlationId,
                               String causationId, String flowExecutionId, String attributesJson) {
        jdbcTemplate.update(INSERT_EVENT, id, eventId, dimension, eventType, 1, "SUCCESS",
                Timestamp.valueOf(occurredAt), Timestamp.valueOf(occurredAt), correlationId, causationId,
                "master", flowExecutionId, attributesJson);
    }

    private static long nextId() {
        return UUID.randomUUID().getMostSignificantBits() & Long.MAX_VALUE;
    }
}
