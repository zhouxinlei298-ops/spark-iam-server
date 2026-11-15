package com.github.sparkzxl.oauth.iam.authorization.infrastructure.event;

import com.github.sparkzxl.iam.core.audit.IamAuditAttribute;
import com.github.sparkzxl.iam.core.audit.IamAuditEvent;
import com.github.sparkzxl.iam.core.audit.IamAuditEventPublisher;
import com.github.sparkzxl.iam.core.audit.IamAuditEventResult;
import com.github.sparkzxl.iam.core.audit.IamAuditEventType;
import com.github.sparkzxl.iam.core.oauth2.OAuth2Grant;
import com.github.sparkzxl.iam.server.event.AuthorizationServerEvent;
import com.github.sparkzxl.iam.server.event.AuthorizationServerEventPublisher;
import com.github.sparkzxl.iam.server.event.AuthorizationServerEventResult;
import com.github.sparkzxl.iam.server.event.AuthorizationServerEventType;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Apollo刷新令牌Replay审计事件Publisher测试。
 *
 * @author zhouxinlei
 * @since 2026-08-15
 */
class ApolloRefreshTokenReplayAuditEventPublisherTest {

    @Test
    void writesReplayAsReliableDeniedAuditAndPreservesExistingPublisher() {
        List<IamAuditEvent> auditEvents = new ArrayList<>();
        List<AuthorizationServerEvent> operationalEvents = new ArrayList<>();
        ApolloRefreshTokenReplayAuditEventPublisher publisher = new ApolloRefreshTokenReplayAuditEventPublisher(
                operationalEvents::add, auditEvents::add);

        publisher.publish(replayEvent());

        assertEquals(1, auditEvents.size());
        IamAuditEvent auditEvent = auditEvents.get(0);
        assertEquals(IamAuditEventType.REFRESH_TOKEN_REPLAY_DETECTED, auditEvent.type());
        assertEquals(IamAuditEventResult.DENIED, auditEvent.result());
        assertEquals("client-a", auditEvent.clientId());
        assertEquals("request-7f3e", auditEvent.correlationId());
        assertEquals("refresh_token", auditEvent.attributes().get(IamAuditAttribute.GRANT_TYPE));
        assertEquals("invalid_grant", auditEvent.attributes().get(IamAuditAttribute.REASON_CODE));
        assertEquals(1, operationalEvents.size());
    }

    @Test
    void leavesNonReplayEventsOutOfReliableAudit() {
        List<IamAuditEvent> auditEvents = new ArrayList<>();
        List<AuthorizationServerEvent> operationalEvents = new ArrayList<>();
        ApolloRefreshTokenReplayAuditEventPublisher publisher = new ApolloRefreshTokenReplayAuditEventPublisher(
                operationalEvents::add, auditEvents::add);

        publisher.publish(new AuthorizationServerEvent(AuthorizationServerEventType.TOKEN_REFRESHED,
                Instant.parse("2026-08-15T00:00:00Z"), "client-a", "refresh_token",
                AuthorizationServerEventResult.SUCCESS, null, "request-7f3e"));

        assertEquals(0, auditEvents.size());
        assertEquals(1, operationalEvents.size());
    }

    @Test
    void exposesOutboxFailureToSparkIamBestEffortBoundary() {
        AuthorizationServerEventPublisher delegate = event -> {
        };
        IamAuditEventPublisher failingAudit = event -> {
            throw new IllegalStateException("audit outbox unavailable");
        };
        ApolloRefreshTokenReplayAuditEventPublisher publisher = new ApolloRefreshTokenReplayAuditEventPublisher(
                delegate, failingAudit);

        assertThrows(IllegalStateException.class, () -> publisher.publish(replayEvent()));
    }

    @Test
    void coreBestEffortBoundaryStillCompletesReplayEventPublicationAfterAuditFailure() {
        IamAuditEventPublisher failingAudit = event -> {
            throw new IllegalStateException("audit outbox unavailable");
        };
        ApolloRefreshTokenReplayAuditEventPublisher publisher = new ApolloRefreshTokenReplayAuditEventPublisher(
                AuthorizationServerEventPublisher.NO_OP, failingAudit);

        assertDoesNotThrow(() -> com.github.sparkzxl.iam.server.event.AuthorizationServerEvents
                .publishVerifiedClient(publisher, AuthorizationServerEventType.REFRESH_TOKEN_REPLAY,
                        "client-a", OAuth2Grant.REFRESH_TOKEN, AuthorizationServerEventResult.FAILURE,
                        "invalid_grant"));
    }

    private AuthorizationServerEvent replayEvent() {
        return new AuthorizationServerEvent(AuthorizationServerEventType.REFRESH_TOKEN_REPLAY,
                Instant.parse("2026-08-15T00:00:00Z"), "client-a", "refresh_token",
                AuthorizationServerEventResult.FAILURE, "invalid_grant", "request-7f3e");
    }
}
