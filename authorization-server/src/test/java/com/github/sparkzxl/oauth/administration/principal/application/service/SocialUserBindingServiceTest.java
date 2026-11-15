package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.github.sparkzxl.iam.social.profile.SocialUserProfile;
import java.util.Collections;
import java.util.Optional;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.security.RequestLocalContextScope;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.SocialProviderConfigRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.SocialProviderRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.SocialUserRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.SocialProvider;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.SocialProviderConfig;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.SocialUser;
import com.github.sparkzxl.oauth.protection.application.port.UserCenterProtectionOperations;
import com.github.sparkzxl.oauth.protection.application.port.ProtectedProjectionLifecycle;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 社交用户绑定服务测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@ExtendWith(MockitoExtension.class)
class SocialUserBindingServiceTest {

    private static final Long CONFIG_ID = 42L;
    private static final String TENANT_ID = "tenant-a";
    private static final Long PROVIDER_ID = 7L;

    @Mock
    private SocialUserRepository socialUserRepository;
    @Mock
    private SocialProviderRepository socialProviderRepository;
    @Mock
    private SocialProviderConfigRepository socialProviderConfigRepository;
    @Mock
    private SocialSubjectHmacService socialSubjectHmacService;
    @Mock
    private SocialSubjectEncryptionService socialSubjectEncryptionService;
    @Mock
    private UserCenterProtectionOperations protectionTransactionOperations;
    @Mock
    private ProtectedProjectionLifecycle protectedProjectionLifecycle;

    private SocialUserBindingService bindingService;

    @BeforeEach
    void setUp() {
        bindingService = new SocialUserBindingService(socialUserRepository,
                socialProviderRepository, socialProviderConfigRepository,
                socialSubjectHmacService, socialSubjectEncryptionService,
                protectionTransactionOperations, protectedProjectionLifecycle,
                new SocialUserProfileSnapshotFactory(), new RequestLocalContextScope());
    }

    // ---- 查询绑定主体 ----

    @Test
    void findBoundSubjectResolvesActiveSameTenantBinding() {
        when(socialSubjectHmacService.digest("provider-user")).thenReturn("hmac-digest");
        when(socialUserRepository.getOne(any(LambdaQueryWrapper.class)))
                .thenReturn(new SocialUser().setBoundUserId(42L).setStatus(Boolean.TRUE));

        Optional<Long> subject = bindingService.findBoundSubject(CONFIG_ID, "provider-user", TENANT_ID);

        assertEquals(42L, subject.orElseThrow(AssertionError::new));
    }

    @Test
    void findBoundSubjectReturnsEmptyWhenNoBindingExists() {
        when(socialSubjectHmacService.digest("provider-user")).thenReturn("hmac-digest");
        when(socialUserRepository.getOne(any(LambdaQueryWrapper.class))).thenReturn(null);

        assertEquals(Optional.empty(), bindingService.findBoundSubject(CONFIG_ID, "provider-user", TENANT_ID));
    }

    @Test
    void findBoundSubjectReturnsEmptyForDisabledBinding() {
        when(socialSubjectHmacService.digest("provider-user")).thenReturn("hmac-digest");
        when(socialUserRepository.getOne(any(LambdaQueryWrapper.class)))
                .thenReturn(new SocialUser().setBoundUserId(42L).setStatus(Boolean.FALSE));

        assertEquals(Optional.empty(), bindingService.findBoundSubject(CONFIG_ID, "provider-user", TENANT_ID));
    }

    @Test
    void findBoundSubjectRejectsBlankArgumentsWithoutQuerying() {
        assertEquals(Optional.empty(), bindingService.findBoundSubject(null, "provider-user", TENANT_ID));
        assertEquals(Optional.empty(), bindingService.findBoundSubject(CONFIG_ID, "", TENANT_ID));
        assertEquals(Optional.empty(), bindingService.findBoundSubject(CONFIG_ID, "provider-user", ""));
    }

    // ---- 绑定 ----

    @Test
    void bindDelegatesUpstreamContactValuesToDataProtection() {
        SocialUserProfile profile = profile();
        when(socialProviderConfigRepository.getById(CONFIG_ID)).thenReturn(configuration());
        when(socialProviderRepository.getById(PROVIDER_ID)).thenReturn(provider());
        when(socialSubjectHmacService.digest("provider-user")).thenReturn("hmac-digest");
        when(socialSubjectHmacService.currentKeyVersion()).thenReturn(1);
        when(socialSubjectEncryptionService.encrypt("provider-user")).thenReturn("ciphertext");
        Long id = bindingService.bind(CONFIG_ID, TENANT_ID, profile, 42L);

        ArgumentCaptor<SocialUser> captor = ArgumentCaptor.forClass(SocialUser.class);
        verify(protectionTransactionOperations).save(captor.capture(), eq(TENANT_ID), anyLong(), any());
        SocialUser saved = captor.getValue();
        assertNotNull(id);
        assertEquals("hmac-digest", saved.getProviderSubjectHmac());
        assertEquals("ciphertext", saved.getProviderSubjectCiphertext());
        assertEquals(42L, saved.getBoundUserId());
        assertEquals("13800000000", saved.getMobile());
        assertEquals("alice@example.test", saved.getEmail());
        assertEquals("gitee", saved.getProviderCode());
    }

    @Test
    void bindNormalizesBlankMobileBeforeDelegatingToDataProtection() {
        SocialUserProfile profile = new SocialUserProfile("spc_42", "provider-user", "alice", "Alice",
                "alice@example.test", "https://avatar.example/a.png", null, "  ", Collections.emptyMap());
        when(socialProviderConfigRepository.getById(CONFIG_ID)).thenReturn(configuration());
        when(socialProviderRepository.getById(PROVIDER_ID)).thenReturn(provider());
        when(socialSubjectHmacService.digest("provider-user")).thenReturn("hmac-digest");
        when(socialSubjectHmacService.currentKeyVersion()).thenReturn(1);
        when(socialSubjectEncryptionService.encrypt("provider-user")).thenReturn("ciphertext");

        bindingService.bind(CONFIG_ID, TENANT_ID, profile, 42L);

        ArgumentCaptor<SocialUser> captor = ArgumentCaptor.forClass(SocialUser.class);
        verify(protectionTransactionOperations).save(captor.capture(), eq(TENANT_ID), anyLong(), any());
        assertNull(captor.getValue().getMobile());
    }

    @Test
    void bindPersistsSanitizedProfileSnapshotAndAdditionalAttributes() {
        java.util.Map<String, Object> attributes = new java.util.LinkedHashMap<>();
        attributes.put("gender", "female");
        attributes.put("country", "CN");
        attributes.put("city", "Shanghai");
        attributes.put("company", "Apollo");
        attributes.put("access_token", "must-not-be-stored");
        attributes.put("email", "must-not-be-stored@example.test");
        SocialUserProfile profile = new SocialUserProfile("spc_42", "provider-user", "alice", "Alice",
                "alice@example.test", "https://avatar.example/a.png", null, "13800000000", attributes);
        when(socialProviderConfigRepository.getById(CONFIG_ID)).thenReturn(configuration());
        when(socialProviderRepository.getById(PROVIDER_ID)).thenReturn(provider());
        when(socialSubjectHmacService.digest("provider-user")).thenReturn("hmac-digest");
        when(socialSubjectHmacService.currentKeyVersion()).thenReturn(1);
        when(socialSubjectEncryptionService.encrypt("provider-user")).thenReturn("ciphertext");

        bindingService.bind(CONFIG_ID, TENANT_ID, profile, 42L);

        ArgumentCaptor<SocialUser> captor = ArgumentCaptor.forClass(SocialUser.class);
        verify(protectionTransactionOperations).save(captor.capture(), eq(TENANT_ID), anyLong(), any());
        SocialUser saved = captor.getValue();
        assertEquals("female", saved.getGender());
        assertEquals("CN Shanghai", saved.getLocation());
        assertTrue(saved.getProfileSnapshot().contains("\"displayName\":\"Alice\""));
        assertTrue(saved.getAdditional().contains("\"company\":\"Apollo\""));
        assertFalse(saved.getAdditional().contains("access_token"));
        assertFalse(saved.getAdditional().contains("must-not-be-stored@example.test"));
    }

    @Test
    void bindRejectsConcurrentDuplicateIdentityAsConflict() {
        SocialUserProfile profile = profile();
        when(socialProviderConfigRepository.getById(CONFIG_ID)).thenReturn(configuration());
        when(socialProviderRepository.getById(PROVIDER_ID)).thenReturn(provider());
        when(socialSubjectHmacService.digest("provider-user")).thenReturn("hmac-digest");
        when(socialSubjectEncryptionService.encrypt("provider-user")).thenReturn("ciphertext");
        when(protectionTransactionOperations.save(any(SocialUser.class), eq(TENANT_ID), anyLong(), any()))
                .thenThrow(new DuplicateKeyException("uk_social_user_standard_identity"));

        assertThrows(IllegalStateException.class,
                () -> bindingService.bind(CONFIG_ID, TENANT_ID, profile, 42L));
    }

    @Test
    void bindRejectsDisabledProviderDirectory() {
        SocialUserProfile profile = profile();
        when(socialProviderConfigRepository.getById(CONFIG_ID)).thenReturn(configuration());
        when(socialProviderRepository.getById(PROVIDER_ID)).thenReturn(provider().setStatus(Boolean.FALSE));

        assertThrows(IllegalStateException.class,
                () -> bindingService.bind(CONFIG_ID, TENANT_ID, profile, 42L));
        verify(protectionTransactionOperations, never()).save(any(SocialUser.class), any(), anyLong(), any());
    }

    @Test
    void bindRejectsMissingProfileSubject() {
        SocialUserProfile blank = new SocialUserProfile("gitee", "", "alice", "Alice",
                "alice@example.test", null, Collections.emptyMap());

        assertThrows(IllegalArgumentException.class,
                () -> bindingService.bind(CONFIG_ID, TENANT_ID, blank, 42L));
        verify(protectionTransactionOperations, never()).save(any(SocialUser.class), any(), anyLong(), any());
    }

    // ---- 解绑 ----

    @Test
    void unbindMarksActiveBindingDisabled() {
        when(socialSubjectHmacService.digest("provider-user")).thenReturn("hmac-digest");
        when(socialUserRepository.update(any(SocialUser.class), any())).thenReturn(true);

        boolean result = bindingService.unbind(CONFIG_ID, "provider-user", TENANT_ID, 42L);

        ArgumentCaptor<SocialUser> captor = ArgumentCaptor.forClass(SocialUser.class);
        verify(socialUserRepository).update(captor.capture(), any());
        assertFalse(captor.getValue().getStatus());
        assertTrue(result);
    }

    // ---- 辅助方法 ----

    private SocialProviderConfig configuration() {
        return new SocialProviderConfig().setId(CONFIG_ID).setTenantId(TENANT_ID)
                .setProviderId(PROVIDER_ID).setStatus(Boolean.TRUE);
    }

    private SocialProvider provider() {
        return new SocialProvider().setId(PROVIDER_ID).setProviderCode("gitee").setDisplayName("Gitee")
                .setAdapterType("JUSTAUTH").setAdapterSource("gitee").setStatus(Boolean.TRUE);
    }

    private SocialUserProfile profile() {
        return new SocialUserProfile("spc_42", "provider-user", "alice", "Alice",
                "alice@example.test", "https://avatar.example/a.png", null, "13800000000",
                Collections.emptyMap());
    }
}
