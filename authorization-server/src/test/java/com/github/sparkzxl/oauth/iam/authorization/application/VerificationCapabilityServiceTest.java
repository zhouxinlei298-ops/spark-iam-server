package com.github.sparkzxl.oauth.iam.authorization.application;

import com.github.sparkzxl.iam.authentication.VerificationMethod;
import com.github.sparkzxl.iam.authentication.VerificationMethodDescriptor;
import com.github.sparkzxl.iam.authentication.VerificationMethodHandler;
import com.github.sparkzxl.iam.authentication.VerificationMethodRegistry;
import com.github.sparkzxl.iam.authentication.VerificationRequest;
import com.github.sparkzxl.iam.authentication.VerificationResult;
import com.github.sparkzxl.iam.core.context.TenantId;
import com.github.sparkzxl.iam.webauthn.WebAuthnRpConfiguration;
import com.github.sparkzxl.sms.autoconfigure.SmsProperties;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import com.github.sparkzxl.oauth.administration.shared.contract.application.ApplicationVerificationPolicySnapshot;
import com.github.sparkzxl.oauth.administration.shared.contract.application.EnabledVerificationPolicyQuery;
import com.github.sparkzxl.oauth.iam.authorization.application.port.CurrentSubjectProvider;
import com.github.sparkzxl.oauth.iam.authorization.application.port.WebAuthnRelyingPartyPort;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.AuthenticatedSubject;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.VerificationCredential;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.UserVerificationCredentialRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 可用附加验证方式判定的回归测试：推荐项必须与"这个租户/主体真正能做的事"一致。
 *
 * @author zhouxinlei
 * @since 2026-09-16
 */
class VerificationCapabilityServiceTest {

    private final CurrentSubjectProvider subjectProvider = mock(CurrentSubjectProvider.class);
    private final UserVerificationCredentialRepository credentialRepository =
            mock(UserVerificationCredentialRepository.class);
    private final EnabledVerificationPolicyQuery policyQuery =
            mock(EnabledVerificationPolicyQuery.class);

    @Test
    void smsIsHiddenWhenNoEnabledPolicyAllowsItAndNothingIsBound() {
        VerificationCapabilityService service = service(totpPolicy(), null, Collections.emptyList());

        assertThat(codes(service)).containsExactly("TOTP", "RECOVERY_CODE");
    }

    @Test
    void smsIsOfferedOnceAnEnabledPolicyAllowsIt() {
        VerificationCapabilityService service = service(smsPolicy(), null, Collections.emptyList());

        assertThat(codes(service)).containsExactly("TOTP", "RECOVERY_CODE", "SMS_OTP");
    }

    @Test
    void smsIsNotOfferedWhenTheDeploymentHasNotEnabledIt() {
        VerificationCapabilityService service = service(smsPolicy(), null, Collections.emptyList(), sms(false));

        assertThat(codes(service)).containsExactly("TOTP", "RECOVERY_CODE");
    }

    @Test
    void smsStaysManageableWhenTheSubjectAlreadyBoundIt() {
        VerificationCapabilityService service = service(totpPolicy(), null, Collections.singletonList(
                credential(VerificationMethod.SMS_OTP, VerificationCredential.STATUS_ACTIVE)));

        assertThat(codes(service)).containsExactly("TOTP", "RECOVERY_CODE", "SMS_OTP");
    }

    @Test
    void smsIsHiddenWhenOnlyPendingBindingsExist() {
        VerificationCapabilityService service = service(totpPolicy(), null, Collections.singletonList(
                credential(VerificationMethod.SMS_OTP, VerificationCredential.STATUS_DISABLED)));

        assertThat(codes(service)).containsExactly("TOTP", "RECOVERY_CODE");
    }

    @Test
    void passkeyFollowsTheRelyingPartyConfiguration() {
        WebAuthnRelyingPartyPort disabled = (tenantId, clientId) -> Optional.empty();
        assertThat(codes(service(totpPolicy(), disabled, Collections.emptyList())))
                .containsExactly("TOTP", "RECOVERY_CODE");

        WebAuthnRelyingPartyPort enabled = (tenantId, clientId) -> Optional.of(new WebAuthnRpConfiguration(
                tenantId.value(), clientId, "localhost",
                new LinkedHashSet<>(Collections.singletonList("https://localhost:3000"))));
        assertThat(codes(service(totpPolicy(), enabled, Collections.emptyList())))
                .containsExactly("TOTP", "RECOVERY_CODE", "WEBAUTHN");
    }

    @Test
    void boundPasskeysStayManageableWithoutRelyingPartyConfiguration() {
        WebAuthnRelyingPartyPort disabled = (tenantId, clientId) -> Optional.empty();
        VerificationCapabilityService service = service(totpPolicy(), disabled, Collections.singletonList(
                credential(VerificationMethod.WEBAUTHN, VerificationCredential.STATUS_ACTIVE)));

        assertThat(codes(service)).containsExactly("TOTP", "RECOVERY_CODE", "WEBAUTHN");
    }

    @Test
    void unregisteredMethodsAreNeverAdvertised() {
        VerificationCapabilityService service = service(smsPolicy(), null, Collections.emptyList(),
                new VerificationMethodRegistry(Collections.singletonList(handler(VerificationMethod.TOTP))));

        assertThat(codes(service)).containsExactly("TOTP");
    }

    private VerificationCapabilityService service(ApplicationVerificationPolicySnapshot policy,
                                                  WebAuthnRelyingPartyPort relyingPartyPort,
                                                  List<VerificationCredential> credentials) {
        return service(policy, relyingPartyPort, credentials, new VerificationMethodRegistry(Arrays.asList(
                handler(VerificationMethod.TOTP),
                handler(VerificationMethod.SMS_OTP),
                handler(VerificationMethod.RECOVERY_CODE),
                handler(VerificationMethod.WEBAUTHN))));
    }

    private VerificationCapabilityService service(ApplicationVerificationPolicySnapshot policy,
                                                  WebAuthnRelyingPartyPort relyingPartyPort,
                                                  List<VerificationCredential> credentials,
                                                  SmsProperties smsProperties) {
        return service(policy, relyingPartyPort, credentials, new VerificationMethodRegistry(Arrays.asList(
                handler(VerificationMethod.TOTP),
                handler(VerificationMethod.SMS_OTP),
                handler(VerificationMethod.RECOVERY_CODE),
                handler(VerificationMethod.WEBAUTHN))), smsProperties);
    }

    private VerificationCapabilityService service(ApplicationVerificationPolicySnapshot policy,
                                                  WebAuthnRelyingPartyPort relyingPartyPort,
                                                  List<VerificationCredential> credentials,
                                                  VerificationMethodRegistry registry) {
        return service(policy, relyingPartyPort, credentials, registry, sms(true));
    }

    private VerificationCapabilityService service(ApplicationVerificationPolicySnapshot policy,
                                                  WebAuthnRelyingPartyPort relyingPartyPort,
                                                  List<VerificationCredential> credentials,
                                                  VerificationMethodRegistry registry,
                                                  SmsProperties smsProperties) {
        when(subjectProvider.currentSubject()).thenReturn(new AuthenticatedSubject(42L, "master", "master",
                "alice", "Alice"));
        when(policyQuery.findEnabled("master")).thenReturn(policy == null
                ? Collections.emptyList() : Collections.singletonList(policy));
        when(credentialRepository.findByUser(eq("master"), eq(42L))).thenReturn(credentials);
        return new VerificationCapabilityService(registry, subjectProvider, credentialRepository, policyQuery,
                provider(relyingPartyPort), provider(smsProperties));
    }

    private static List<String> codes(VerificationCapabilityService service) {
        return service.applicableMethods().stream().map(VerificationMethod::value).collect(Collectors.toList());
    }

    private static ApplicationVerificationPolicySnapshot totpPolicy() {
        return new ApplicationVerificationPolicySnapshot("ALWAYS", Collections.emptySet(),
                new LinkedHashSet<>(Collections.singletonList("TOTP")), "TOTP");
    }

    private static ApplicationVerificationPolicySnapshot smsPolicy() {
        return new ApplicationVerificationPolicySnapshot("ALWAYS", Collections.emptySet(),
                new LinkedHashSet<>(Arrays.asList("TOTP", "SMS_OTP")), "TOTP");
    }

    private static VerificationCredential credential(VerificationMethod method, String status) {
        return new VerificationCredential(7L, "master", 42L, method.value(), "DEFAULT", status,
                "凭据", null, null, null, null, null, 0, null);
    }

    private static VerificationMethodHandler handler(VerificationMethod method) {
        return new VerificationMethodHandler() {
            @Override
            public VerificationMethodDescriptor descriptor() {
                return new VerificationMethodDescriptor(method, false, false);
            }

            @Override
            public VerificationResult verify(VerificationRequest request) {
                throw new UnsupportedOperationException();
            }
        };
    }

    private static SmsProperties sms(boolean enabled) {
        SmsProperties properties = new SmsProperties();
        properties.setEnabled(enabled);
        return properties;
    }

    private static <T> ObjectProvider<T> provider(T value) {
        return new ObjectProvider<T>() {
            @Override
            public T getObject() {
                return value;
            }

            @Override
            public T getObject(Object... args) {
                return value;
            }

            @Override
            public T getIfAvailable() {
                return value;
            }

            @Override
            public T getIfUnique() {
                return value;
            }

            @Override
            public java.util.Iterator<T> iterator() {
                return value == null ? Collections.emptyIterator() : Collections.singletonList(value).iterator();
            }

            @Override
            public java.util.stream.Stream<T> stream() {
                return value == null ? java.util.stream.Stream.empty() : java.util.stream.Stream.of(value);
            }
        };
    }
}
