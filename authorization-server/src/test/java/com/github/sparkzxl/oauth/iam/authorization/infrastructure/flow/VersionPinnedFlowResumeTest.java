package com.github.sparkzxl.oauth.iam.authorization.infrastructure.flow;

import com.github.sparkzxl.iam.authentication.OtpVerificationProof;
import com.github.sparkzxl.iam.authentication.VerificationCommand;
import com.github.sparkzxl.iam.authentication.VerificationMethod;
import com.github.sparkzxl.iam.core.context.OauthContext;
import com.github.sparkzxl.iam.core.context.OauthContextHolder;
import com.github.sparkzxl.iam.core.context.TenantId;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import com.github.sparkzxl.iam.flow.ExecutionRequirement;
import com.github.sparkzxl.iam.flow.FlowContext;
import com.github.sparkzxl.iam.flow.FlowDefinition;
import com.github.sparkzxl.iam.flow.FlowExecution;
import com.github.sparkzxl.iam.flow.FlowReference;
import com.github.sparkzxl.iam.flow.FlowResult;
import com.github.sparkzxl.iam.flow.FlowSession;
import com.github.sparkzxl.iam.flow.FlowSource;
import com.github.sparkzxl.iam.flow.FlowTaskEnum;
import com.github.sparkzxl.iam.flow.FlowType;
import com.github.sparkzxl.iam.flow.binding.FlowResolutionResult;
import com.github.sparkzxl.iam.flow.binding.FlowResolver;
import com.github.sparkzxl.iam.flow.binding.VersionedFlowLoader;
import com.github.sparkzxl.iam.flow.engine.DefaultFlowEngine;
import com.github.sparkzxl.iam.flow.engine.FlowSessionLease;
import com.github.sparkzxl.iam.flow.engine.FlowSessionLeaseStore;
import com.github.sparkzxl.iam.flow.graph.FlowEdge;
import com.github.sparkzxl.iam.flow.graph.FlowOutcome;
import com.github.sparkzxl.iam.flow.source.FlowDefaultsProviderFactory;
import com.github.sparkzxl.iam.flow.task.FlowTask;
import com.github.sparkzxl.iam.flow.task.FlowTaskRegistry;
import com.github.sparkzxl.iam.flow.task.FlowTaskResult;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;
import com.github.sparkzxl.oauth.administration.shared.contract.flow.ClientFlowBindingQuery;
import com.github.sparkzxl.oauth.administration.shared.contract.flow.TenantFlowSelectionQuery;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 版本Pinned流程恢复测试。
 *
 * @author zhouxinlei
 * @since 2026-08-22
 */
class VersionPinnedFlowResumeTest {

    private CountingInteractionTask verificationTask;
    private CountingInteractionTask consentTask;
    private OneShotSessionStore sessions;
    private FlowResolver resolver;

    @BeforeEach
    void bindTenant() {
        OauthContextHolder.bindDirect(OauthContext.of("client-a", OauthContext.Source.TRUSTED_OPERATION)
                .withTenantId(TenantId.of("tenant-a")));
    }

    @AfterEach
    void clearTenant() {
        OauthContextHolder.clear();
    }

    static Stream<Arguments> resolverFailures() {
        return Stream.of(
                Arguments.of(FlowResolutionResult.disabled(
                        FlowSource.PLATFORM_DEFAULT, "browser-v3", 3), FlowTaskEnum.VERIFICATION.value()),
                Arguments.of(FlowResolutionResult.ambiguous(
                        FlowSource.PLATFORM_DEFAULT, "browser-v3",
                        Arrays.asList("browser-v3", "browser-v3-duplicate")), FlowTaskEnum.VERIFICATION.value()),
                Arguments.of(FlowResolutionResult.unavailable(
                                FlowSource.PLATFORM_DEFAULT, "browser-v3", "database unavailable"),
                        FlowTaskEnum.VERIFICATION.value()),
                Arguments.of(FlowResolutionResult.invalid(
                        FlowSource.PLATFORM_DEFAULT, "browser-v3", 3,
                        Collections.singletonList("invalid graph")), FlowTaskEnum.VERIFICATION.value()),
                Arguments.of(FlowResolutionResult.definitionHashMismatch(
                        FlowSource.PLATFORM_DEFAULT, "browser-v3", 3), FlowTaskEnum.VERIFICATION.value()),
                Arguments.of(FlowResolutionResult.disabled(
                        FlowSource.PLATFORM_DEFAULT, "browser-v3", 3), FlowTaskEnum.CONSENT.value()),
                Arguments.of(FlowResolutionResult.ambiguous(
                        FlowSource.PLATFORM_DEFAULT, "browser-v3",
                        Arrays.asList("browser-v3", "browser-v3-duplicate")), FlowTaskEnum.CONSENT.value()),
                Arguments.of(FlowResolutionResult.unavailable(
                                FlowSource.PLATFORM_DEFAULT, "browser-v3", "database unavailable"),
                        FlowTaskEnum.CONSENT.value()),
                Arguments.of(FlowResolutionResult.invalid(
                        FlowSource.PLATFORM_DEFAULT, "browser-v3", 3,
                        Collections.singletonList("invalid graph")), FlowTaskEnum.CONSENT.value()),
                Arguments.of(FlowResolutionResult.definitionHashMismatch(
                        FlowSource.PLATFORM_DEFAULT, "browser-v3", 3), FlowTaskEnum.CONSENT.value())
        );
    }

    @ParameterizedTest
    @MethodSource("resolverFailures")
    void resumeFailsClosedWithoutRunningVerificationOrConsent(FlowResolutionResult failure, String resumeNode) {
        initializeEngine(resolverReturning(failure), resumeNode);
        DefaultFlowEngine engine = engine();

        FlowResult result = engine.resume("session-1", Collections.emptyMap());

        FlowResult.Failed failed = assertInstanceOf(FlowResult.Failed.class, result);
        assertEquals(failure.errorCode(), failed.errorCode());
        assertEquals(0, verificationTask.calls);
        assertEquals(0, consentTask.calls);
    }

    @Test
    void oldPublishedVersionResumeCannotReplayAfterSuccess() {
        FlowDefinition oldDefinition = definition();
        VersionedFlowLoader catalog = mock(VersionedFlowLoader.class);
        when(catalog.loadByVersion(FlowSource.PLATFORM_DEFAULT, "browser-v3", 3)).thenReturn(
                FlowResolutionResult.resolved(FlowSource.PLATFORM_DEFAULT, "browser-v3", 3,
                        "session-hash", oldDefinition));
        when(catalog.loadPlatformDefault(FlowType.BROWSER)).thenReturn(
                FlowResolutionResult.resolved(FlowSource.PLATFORM_DEFAULT, "browser-current", 4,
                        "current-hash", definition("browser-current", "current-hash")));
        initializeEngine(resolver(catalog), FlowTaskEnum.VERIFICATION.value());
        DefaultFlowEngine engine = engine();

        FlowResult first = engine.resume("session-1", resumeInput());
        FlowResult replay = engine.resume("session-1", resumeInput());

        assertInstanceOf(FlowResult.Completed.class, first);
        FlowResult.Failed failed = assertInstanceOf(FlowResult.Failed.class, replay);
        assertEquals("invalid_session", failed.errorCode());
        assertEquals(1, verificationTask.calls);
        assertEquals(1, consentTask.calls);
    }

    private void initializeEngine(FlowResolver resolver, String resumeNode) {
        verificationTask = new CountingInteractionTask(FlowTaskEnum.VERIFICATION.value());
        consentTask = new CountingInteractionTask(FlowTaskEnum.CONSENT.value());
        sessions = new OneShotSessionStore();
        sessions.save(session(resumeNode));
        this.resolver = resolver;
    }

    private DefaultFlowEngine engine() {
        FlowTaskRegistry registry = new FlowTaskRegistry(
                Arrays.asList(verificationTask, consentTask), Collections.emptyList());
        return new DefaultFlowEngine(registry, resolver, null,
                Duration.ofMinutes(5), sessions);
    }

    private FlowResolver resolverReturning(FlowResolutionResult result) {
        VersionedFlowLoader catalog = mock(VersionedFlowLoader.class);
        when(catalog.loadByVersion(FlowSource.PLATFORM_DEFAULT, "browser-v3", 3)).thenReturn(result);
        return resolver(catalog);
    }

    private FlowResolver resolver(VersionedFlowLoader catalog) {
        return new V2FlowSelectionResolver(catalog,
                mock(TenantFlowSelectionQuery.class),
                mock(ClientFlowBindingQuery.class),
                (FlowDefaultsProviderFactory) null, null, null);
    }

    private static Map<String, Object> resumeInput() {
        Map<String, Object> input = new LinkedHashMap<>();
        input.put(FlowContext.KEY_VERIFICATION_COMMAND, VerificationCommand.complete(
                VerificationMethod.TOTP, new OtpVerificationProof("123456")));
        input.put(FlowContext.KEY_CONSENT_GRANTED, Boolean.TRUE);
        return input;
    }

    private static FlowSession session(String resumeNode) {
        return new FlowSession(
                "session-1", "browser-v3", "client-a", identity(), Collections.emptyMap(), "csrf-1",
                Instant.now().plusSeconds(60), FlowSource.PLATFORM_DEFAULT, 3, "session-hash",
                resumeNode, "interaction-1", "interaction", 1);
    }

    private static AuthenticatedIdentity identity() {
        return new AuthenticatedIdentity(
                new IdentityPrincipal("user-1", "alice", "Alice", null, "tenant-a", Collections.emptyMap()),
                Collections.emptySet(), Instant.now(), Collections.emptyMap());
    }

    private static FlowDefinition definition() {
        return definition("browser-v3", "session-hash");
    }

    private static FlowDefinition definition(String flowKey, String ignoredHash) {
        String verification = FlowTaskEnum.VERIFICATION.value();
        String consent = FlowTaskEnum.CONSENT.value();
        return new FlowDefinition(flowKey, FlowType.BROWSER, null, "Verification then Consent", true,
                Arrays.asList(
                        new FlowExecution(verification, verification, ExecutionRequirement.REQUIRED, 10, null, null),
                        new FlowExecution(consent, consent, ExecutionRequirement.REQUIRED, 20, null, null)),
                Arrays.asList(
                        new FlowEdge("verification-success", verification, FlowOutcome.SUCCESS, consent, false),
                        new FlowEdge("consent-success", consent, FlowOutcome.SUCCESS, null, false)));
    }

    /**
     * Counting交互任务。
     *
     * @author zhouxinlei
     * @since 2026-08-22
     */
    private static final class CountingInteractionTask implements FlowTask {
        private final String id;
        private int calls;

        private CountingInteractionTask(String id) {
            this.id = id;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public String id() {
            return id;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public FlowTaskResult execute(FlowContext context) {
            calls++;
            return new FlowTaskResult.IdentityEstablished(context.identity());
        }
    }

    /**
     * OneShot会话Store。
     *
     * @author zhouxinlei
     * @since 2026-08-22
     */
    private static final class OneShotSessionStore implements FlowSessionLeaseStore {
        private final Map<String, FlowSession> values = new ConcurrentHashMap<>();
        private final Map<String, FlowSessionLease> leases = new ConcurrentHashMap<>();
        private long fencingToken;

        /**
         * {@inheritDoc}
         */
        @Override
        public FlowSession save(FlowSession session) {
            values.put(session.sessionId(), session);
            return session;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public FlowSession load(String sessionId) {
            return values.get(sessionId);
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public FlowSessionLease claimLease(String reference, String owner, Instant leaseExpiresAt) {
            FlowSession session = values.get(reference);
            if (session == null || leases.containsKey(reference)) {
                return null;
            }
            FlowSessionLease lease = FlowSessionLease.of(session, owner, ++fencingToken);
            leases.put(reference, lease);
            return lease;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public boolean commitTerminal(String reference, String owner, long token) {
            if (!holdsLease(reference, owner, token)) {
                return false;
            }
            values.remove(reference);
            leases.remove(reference);
            return true;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public boolean commitChallenge(String reference, String owner, long token,
                                       FlowSession updatedSession) {
            if (!holdsLease(reference, owner, token)) {
                return false;
            }
            values.put(reference, updatedSession);
            leases.remove(reference);
            return true;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public boolean recoverableFailure(String reference, String owner, long token,
                                          FlowSession previousSession, String reason) {
            return commitChallenge(reference, owner, token, previousSession);
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public boolean invalidate(String reference, String owner, long token, String reason) {
            return commitTerminal(reference, owner, token);
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public void remove(String sessionId) {
            values.remove(sessionId);
            leases.remove(sessionId);
        }

        private boolean holdsLease(String reference, String owner, long token) {
            FlowSessionLease lease = leases.get(reference);
            return lease != null && owner.equals(lease.owner()) && token == lease.fencingToken();
        }
    }
}
