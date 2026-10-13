package org.apollo.oauth.iam.federation.social.login.infrastructure.flow.spi;

import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import com.github.sparkzxl.iam.server.user.UserIdentityNotFoundException;
import com.github.sparkzxl.iam.social.flow.account.SocialPrincipalResult;
import com.github.sparkzxl.iam.social.profile.SocialIdentity;
import com.github.sparkzxl.iam.social.profile.SocialUserProfile;
import java.util.Collections;
import java.util.Optional;
import org.apollo.oauth.administration.identity.domain.repository.UserRepository;
import org.apollo.oauth.administration.identity.infrastructure.entity.User;
import org.apollo.oauth.administration.shared.contract.sociallogin.SocialProviderSnapshot;
import org.apollo.oauth.administration.sociallogin.application.service.SocialUserBindingService;
import org.apollo.oauth.iam.authentication.infrastructure.security.ApolloUserDetailsService;
import org.apollo.oauth.iam.federation.social.login.infrastructure.properties.SocialAutoRegistrationProperties;
import org.apollo.oauth.iam.federation.social.login.infrastructure.repository.ApolloSocialLoginProviderRepository;
import org.apollo.oauth.protection.operation.ProtectionBusinessMutation;
import org.apollo.oauth.protection.operation.UserCenterProtectionOperations;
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
    private UserRepository userRepository;
    @Mock
    private UserCenterProtectionOperations protectionTransactionOperations;

    private ApolloSocialPrincipalResolver resolver;

    @BeforeEach
    void setUp() {
        SocialAutoRegistrationProperties properties = new SocialAutoRegistrationProperties();
        properties.setEnabled(true);
        properties.setDefaultUserType("third_party");
        properties.setDefaultRbacModel("RBAC1");
        resolver = new ApolloSocialPrincipalResolver(providerRepository, bindingService, userDetailsService,
                userRepository, properties, protectionTransactionOperations);
        when(providerRepository.findEnabledConfiguration("spc_42")).thenReturn(Optional.of(configuration()));
        when(bindingService.findBoundSubject(42L, "provider-user", TENANT_ID)).thenReturn(Optional.empty());
        lenient().when(userRepository.save(any(User.class))).thenReturn(true);
        lenient().doAnswer(invocation -> {
            ProtectionBusinessMutation mutation = invocation.getArgument(3);
            mutation.execute(null);
            return null;
        }).when(protectionTransactionOperations).save(any(User.class), eq(TENANT_ID), anyLong(), any());
    }

    @Test
    void autoRegistrationProtectsNonBlankMobileBeforeSavingUser() {
        IdentityPrincipal principal = resolver.resolve(
                identity(), profile("13800000000")).principal();

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(protectionTransactionOperations).save(captor.capture(), eq(TENANT_ID), anyLong(), any());
        verify(userRepository).save(captor.getValue());
        assertNotNull(captor.getValue().getId());
        assertEquals("13800000000", captor.getValue().getPhoneNumber());
        assertEquals("alice@example.test", captor.getValue().getEmail());
        assertEquals(String.valueOf(captor.getValue().getId()), principal.subject());
    }

    @Test
    void autoRegistrationExcludesBlankMobileFromProtectionInput() {
        resolver.resolve(identity(), profile("  "));

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(protectionTransactionOperations).save(captor.capture(), eq(TENANT_ID), anyLong(), any());
        assertNull(captor.getValue().getPhoneNumber());
    }

    @Test
    void boundPrincipalMissingLocallyFailsClosedWithoutAutoRegistration() {
        when(bindingService.findBoundSubject(42L, "provider-user", TENANT_ID)).thenReturn(Optional.of(42L));
        when(userDetailsService.loadBySubject("42")).thenThrow(
                new UserIdentityNotFoundException(UserIdentityNotFoundException.Reason.USER_NOT_FOUND));

        SocialPrincipalResult result = resolver.resolve(identity(), profile("13800000000"));

        assertSame(SocialPrincipalResult.Status.LOCAL_PRINCIPAL_MISSING, result.status());
        assertNull(result.principal());
        verify(userRepository, never()).save(any(User.class));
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
