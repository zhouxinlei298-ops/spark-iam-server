package com.github.sparkzxl.oauth.iam.telemetry.application.service;

import com.github.sparkzxl.iam.core.audit.IamAuditAttribute;
import com.github.sparkzxl.iam.core.audit.IamAuditEvent;
import com.github.sparkzxl.iam.core.audit.IamAuditEventPublisher;
import com.github.sparkzxl.iam.core.audit.IamAuditEventResult;
import com.github.sparkzxl.iam.core.audit.IamAuditEventType;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import com.github.sparkzxl.oauth.iam.telemetry.application.model.FlowSecurityAuditContext;
import com.github.sparkzxl.oauth.iam.telemetry.infrastructure.security.SecurityAuditReferenceHasher;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 流程发布安全审计Publisher测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
class FlowPublicationSecurityAuditPublisherTest {

    @Test
    void publishesTrustedFlowMetadataWithOpaqueTenantAndActorReferences() {
        List<IamAuditEvent> events = new ArrayList<>();
        SecurityAuditReferenceHasher hasher = hasher();

        new FlowPublicationSecurityAuditPublisher(events::add, hasher).publish(FlowSecurityAuditContext.published(
                "browser-default", "browser", 7, "server-calculated-hash", 6, "tenant-under-test",
                "operator-under-test", "correlation-1"));

        assertEquals(1, events.size());
        IamAuditEvent event = events.get(0);
        assertEquals(IamAuditEventType.FLOW_PUBLISHED, event.type());
        assertEquals(IamAuditEventResult.SUCCESS, event.result());
        assertEquals("browser-default", event.attributes().get(IamAuditAttribute.FLOW_KEY));
        assertEquals("browser", event.attributes().get(IamAuditAttribute.FLOW_TYPE));
        assertEquals("7", event.attributes().get(IamAuditAttribute.FLOW_VERSION));
        assertEquals("server-calculated-hash", event.attributes().get(IamAuditAttribute.FLOW_CONTENT_HASH));
        assertEquals("6", event.attributes().get(IamAuditAttribute.FLOW_PREVIOUS_VERSION));
        assertEquals(hasher.reference("tenant-under-test"),
                event.attributes().get(IamAuditAttribute.FLOW_TENANT_REFERENCE));
        assertEquals(hasher.reference("operator-under-test"), event.actorRef());
        assertEquals("correlation-1", event.correlationId());
        assertFalse(event.toString().contains("tenant-under-test"));
        assertFalse(event.toString().contains("operator-under-test"));
    }

    @Test
    void defaultsToNoOpWhenSecurityAuditIsDisabled() {
        assertDoesNotThrow(() -> new FlowPublicationSecurityAuditPublisher().publish(publishedContext()));
    }

    @Test
    void propagatesOutboxFailureToPublishTransaction() {
        IamAuditEventPublisher failingPublisher = event -> {
            throw new IllegalStateException("security audit outbox unavailable");
        };

        assertThrows(IllegalStateException.class,
                () -> new FlowPublicationSecurityAuditPublisher(failingPublisher).publish(publishedContext()));
    }

    @Test
    void publishesASeparateReliableEventForAnActualDefaultRestore() {
        List<IamAuditEvent> events = new ArrayList<>();

        new FlowPublicationSecurityAuditPublisher(events::add, hasher()).restoreDefault(
                FlowSecurityAuditContext.defaultRestored("browser-custom", "browser", 7,
                        "stored-hash", "tenant-under-test", "operator-under-test", "correlation-2"));

        assertEquals(1, events.size());
        assertEquals(IamAuditEventType.FLOW_DEFAULT_RESTORED, events.get(0).type());
        assertEquals("7", events.get(0).attributes().get(IamAuditAttribute.FLOW_VERSION));
        assertEquals("7", events.get(0).attributes().get(IamAuditAttribute.FLOW_PREVIOUS_VERSION));
    }

    private static FlowSecurityAuditContext publishedContext() {
        return FlowSecurityAuditContext.published("browser-default", "browser", 7,
                "server-calculated-hash", null, null, null, null);
    }

    private static SecurityAuditReferenceHasher hasher() {
        return new SecurityAuditReferenceHasher(com.github.sparkzxl.oauth.keyringtest.KeyringTestSupport.audit(
                Base64.getEncoder().encodeToString(new byte[32])));
    }
}
