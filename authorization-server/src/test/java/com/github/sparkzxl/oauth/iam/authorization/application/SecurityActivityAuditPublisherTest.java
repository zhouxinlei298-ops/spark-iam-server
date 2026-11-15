package com.github.sparkzxl.oauth.iam.authorization.application;

import com.github.sparkzxl.iam.core.audit.IamAuditAttribute;
import com.github.sparkzxl.iam.core.audit.IamAuditEvent;
import com.github.sparkzxl.iam.core.audit.IamAuditEventResult;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import com.github.sparkzxl.oauth.iam.telemetry.infrastructure.security.SecurityAuditReferenceHasher;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.AuthenticatedSubject;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 安全Activity审计Publisher测试。
 *
 * @author zhouxinlei
 * @since 2026-09-23
 */
class SecurityActivityAuditPublisherTest {

    @Test
    void publishesOpaqueSubjectAndTenantReferencesOnly() {
        List<IamAuditEvent> events = new CopyOnWriteArrayList<>();
        SecurityAuditReferenceHasher hasher =
                new SecurityAuditReferenceHasher(com.github.sparkzxl.oauth.keyringtest.KeyringTestSupport.audit(com.github.sparkzxl.oauth.keyringtest.KeyringTestSupport.material("audit-test")));
        SecurityActivityAuditPublisher publisher = new SecurityActivityAuditPublisher(
                providerOf(events::add), providerOf(hasher));

        publisher.publishSuccess(SecurityActivityAuditPublisher.RECOVERY_CODES_GENERATED,
                new AuthenticatedSubject(42L, "tenant-a", "web-client", "alice", "Alice"));

        assertThat(events).hasSize(1);
        IamAuditEvent event = events.get(0);
        assertThat(event.type()).isEqualTo(SecurityActivityAuditPublisher.RECOVERY_CODES_GENERATED);
        assertThat(event.result()).isEqualTo(IamAuditEventResult.SUCCESS);
        assertThat(event.clientId()).isEqualTo("web-client");
        assertThat(event.actorRef()).startsWith("k1.test-purpose.1.").doesNotContain("42").doesNotContain("alice");
        assertThat(event.attributes()).containsEntry(
                IamAuditAttribute.TARGET_TENANT_REFERENCE, hasher.reference("tenant-a"));
        assertThat(event.attributes().values()).noneMatch(value -> value.contains("tenant-a"));
    }

    @Test
    void springResolvesSingleObjectProviderConstructor() {
        assertThatCode(() -> {
            try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
                context.register(SecurityActivityAuditPublisher.class);
                context.refresh();
                assertThat(context.getBean(SecurityActivityAuditPublisher.class)).isNotNull();
            }
        }).doesNotThrowAnyException();
    }

    private <T> ObjectProvider<T> providerOf(T dependency) {
        @SuppressWarnings("unchecked")
        ObjectProvider<T> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(dependency);
        return provider;
    }
}
