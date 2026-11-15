package com.github.sparkzxl.oauth.iam.authorization.infrastructure.flow.social.spi;

import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import com.github.sparkzxl.iam.server.user.UserIdentityNotFoundException;
import com.github.sparkzxl.iam.social.flow.account.SocialPrincipalResult;
import com.github.sparkzxl.iam.social.profile.SocialIdentity;
import com.github.sparkzxl.iam.social.profile.SocialUserProfile;
import java.util.Collections;
import java.util.Optional;
import com.github.sparkzxl.oauth.administration.shared.contract.sociallogin.SocialProviderSnapshot;
import com.github.sparkzxl.oauth.administration.principal.application.service.SocialUserBindingService;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.ApolloUserDetailsService;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.properties.SocialAutoRegistrationProperties;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository.ApolloSocialLoginProviderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Apollo社交主体解析器测试。
 *
 * @author zhouxinlei
 * @since 2026-08-21
 */
@ExtendWith(MockitoExtension.class)
class ApolloSocialPrincipalResolverTest {

    private static final String TENANT_ID = "tenant-a";

    @Mock
    private ApolloSocialLoginProviderRepository providerRepository;
    @Mock
    private SocialUserBindingService bindingService;
    @Mock
    private ApolloUserDetailsService userDetailsService;
    @Mock
    private com.github.sparkzxl.oauth.administration.shared.contract.sociallogin.SocialUserRegistrationPort registrationPort;

    private ApolloSocialPrincipalResolver resolver;

    @BeforeEach
    void setUp() {
        SocialAutoRegistrationProperties properties = new SocialAutoRegistrationProperties();
        properties.setEnabled(true);
        properties.setDefaultUserType("third_party");
        properties.setDefaultRbacModel("RBAC1");
        resolver = new ApolloSocialPrincipalResolver(providerRepository, bindingService, userDetailsService,
                registrationPort, properties);
        when(providerRepository.findEnabledConfiguration("spc_42")).thenReturn(Optional.of(configuration()));
        when(bindingService.findBoundSubject(42L, "provider-user", TENANT_ID)).thenReturn(Optional.empty());
        lenient().when(registrationPort.register(any())).thenReturn(
                com.github.sparkzxl.oauth.administration.shared.contract.sociallogin.SocialRegisteredUserSnapshot.builder()
                        .id(9L).username("social_provider-user").nickname("Alice").tenantId(TENANT_ID)
                        .email("alice@example.test").build());
    }

    @Test
    void autoRegistrationUsesTrustedTenantAndReturnsOnlySavedPrincipal() {
        IdentityPrincipal principal = resolver.resolve(identity(), profile("13800000000")).principal();
        ArgumentCaptor<com.github.sparkzxl.oauth.administration.shared.contract.sociallogin.SocialUserRegistrationCommand> capture =
                ArgumentCaptor.forClass(com.github.sparkzxl.oauth.administration.shared.contract.sociallogin.SocialUserRegistrationCommand.class);
        verify(registrationPort).register(capture.capture());
        assertEquals(TENANT_ID, capture.getValue().getTenantId());
        assertEquals("13800000000", capture.getValue().getPhoneNumber());
        assertEquals("alice@example.test", capture.getValue().getEmail());
        assertEquals("RBAC1", capture.getValue().getRbacModel());
        assertEquals("third_party", capture.getValue().getUserType());
        assertEquals("9", principal.subject());
    }

    @Test
    void registrationFailureDoesNotReturnMappedPrincipal() {
        IllegalStateException failure = new IllegalStateException("write failed");
        when(registrationPort.register(any())).thenThrow(failure);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> resolver.resolve(identity(), profile("13800000000")))
                .isSameAs(failure);
    }

    @Test
    void missingProviderConfigurationCannotRegister() {
        org.mockito.Mockito.reset(bindingService);
        when(providerRepository.findEnabledConfiguration("spc_42")).thenReturn(Optional.empty());
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> resolver.resolve(identity(), profile("13800000000")))
                .isInstanceOf(IllegalStateException.class);
        org.mockito.Mockito.verifyNoInteractions(registrationPort);
    }

    @Test
    void boundPrincipalMissingLocallyFailsClosedWithoutAutoRegistration() {
        when(bindingService.findBoundSubject(42L, "provider-user", TENANT_ID)).thenReturn(Optional.of(42L));
        when(userDetailsService.loadBySubject("42")).thenThrow(
                new UserIdentityNotFoundException(UserIdentityNotFoundException.Reason.USER_NOT_FOUND));

        SocialPrincipalResult result = resolver.resolve(identity(), profile("13800000000"));

        assertSame(SocialPrincipalResult.Status.LOCAL_PRINCIPAL_MISSING, result.status());
        assertNull(result.principal());
        org.mockito.Mockito.verifyNoInteractions(registrationPort);
    }

    @Test
    void disabledAutoRegistrationRequiresBindingWithoutWritingUser() {
        SocialAutoRegistrationProperties properties = new SocialAutoRegistrationProperties();
        properties.setEnabled(false);
        resolver = new ApolloSocialPrincipalResolver(providerRepository, bindingService, userDetailsService,
                registrationPort, properties);
        assertSame(SocialPrincipalResult.Status.BINDING_REQUIRED,
                resolver.resolve(identity(), profile("13800000000")).status());
        org.mockito.Mockito.verifyNoInteractions(registrationPort);
    }

    @Test
    void missingProfileCannotAutoRegister() {
        assertSame(SocialPrincipalResult.Status.INVALID_IDENTITY, resolver.resolve(identity(), null).status());
        org.mockito.Mockito.verifyNoInteractions(registrationPort);
    }

    private SocialIdentity identity() {
        return new SocialIdentity("spc_42", "provider-user", null, "alice@example.test", "13800000000",
                Collections.emptyMap());
    }

    private SocialUserProfile profile(String phoneNumber) {
        return new SocialUserProfile("spc_42", "provider-user", "alice", "Alice", "alice@example.test",
                "https://avatar.example/a.png", null, phoneNumber, Collections.emptyMap());
    }

    private SocialProviderSnapshot configuration() {
        return new SocialProviderSnapshot(42L, TENANT_ID, "spc_42", null, "Tenant Gitee", null,
                null, "JUSTAUTH", "gitee", "client-id", "secret-ref", null, null, "AUTO_REGISTER");
    }
}
