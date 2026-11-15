package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.context.RequestLocalContextHolder;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import com.github.sparkzxl.oauth.administration.shared.application.port.AuthenticatedUserContext;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.security.RequestContextAuthenticatedUserContext;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.security.RequestContextCurrentTenantProvider;
import com.github.sparkzxl.oauth.administration.principal.application.model.SocialUserBindingVO;
import com.github.sparkzxl.oauth.administration.principal.application.service.SocialSubjectEncryptionService;
import com.github.sparkzxl.oauth.administration.principal.application.service.SocialUserBindingQueryService;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.SocialProviderConfigRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.SocialUserRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.SocialProviderConfig;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.SocialUser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * 社交用户绑定查询服务测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@ExtendWith(MockitoExtension.class)
class SocialUserBindingQueryServiceTest {

    @Mock
    private SocialUserRepository socialUserRepository;
    @Mock
    private SocialProviderConfigRepository socialProviderConfigRepository;
    @Mock
    private SocialSubjectEncryptionService socialSubjectEncryptionService;

    private SocialUserBindingQueryService queryService;

    @AfterEach
    void clearContext() {
        RequestLocalContextHolder.remove();
    }

    @Test
    void returnsEmptyPageWhenTenantContextIsBlank() {
        queryService = new SocialUserBindingQueryService(socialUserRepository,
                socialProviderConfigRepository, socialSubjectEncryptionService,
                new RequestContextAuthenticatedUserContext(), new RequestContextCurrentTenantProvider());
        RequestLocalContextHolder.setTenantId(null);

        Page<SocialUserBindingVO> page = queryService.page(new Page<SocialUser>(1, 10),
                null, null, null, null);

        assertTrue(page.getRecords().isEmpty());
    }

    @Test
    void stripsSensitiveFieldsAndMasksSubject() {
        queryService = new SocialUserBindingQueryService(socialUserRepository,
                socialProviderConfigRepository, socialSubjectEncryptionService,
                new RequestContextAuthenticatedUserContext(), new RequestContextCurrentTenantProvider());
        RequestLocalContextHolder.setTenantId("tenant-a");

        SocialUser socialUser = new SocialUser().setId(1L).setTenantId("tenant-a")
                .setProviderConfigId(42L).setProviderCode("gitee").setBoundUserId(77L)
                .setNickName("Alice").setAvatar("https://avatar.example/a.png")
                .setProviderSubjectCiphertext("encrypted")
                .setProviderSubjectHmac("secret-hmac")
                .setProfileSnapshot("{\"raw\":\"leak\"}")
                .setAdditional("{\"token\":\"leak\"}")
                .setStatus(Boolean.TRUE)
                .setBoundAt(LocalDateTime.now());
        Page<SocialUser> socialUserPage = new Page<>(1, 10, 1);
        socialUserPage.setRecords(Collections.singletonList(socialUser));
        when(socialUserRepository.page(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(socialUserPage);
        when(socialProviderConfigRepository.listByIds(any()))
                .thenReturn(Collections.singletonList(new SocialProviderConfig().setId(42L).setPublicId("spc_42")));
        when(socialSubjectEncryptionService.decrypt("encrypted")).thenReturn("provider-user-1234");

        Page<SocialUserBindingVO> page = queryService.page(new Page<SocialUser>(1, 10),
                null, null, null, null);

        assertEquals(1, page.getRecords().size());
        SocialUserBindingVO vo = page.getRecords().get(0);
        assertEquals("spc_42", vo.getProviderConfigPublicId());
        assertEquals("Alice", vo.getDisplayName());
        assertEquals("****1234", vo.getProviderSubjectMasked());
        // VO 完全不包含敏感字段
        assertTrue(Arrays.stream(vo.getClass().getDeclaredFields())
                .map(java.lang.reflect.Field::getName)
                .noneMatch(name -> name.contains("Ciphertext") || name.contains("Snapshot")
                        || name.equals("additional") || name.contains("Hmac")));
    }

    @Test
    void listActiveForCurrentUserReturnsOnlySelfServiceDesensitisedRows() {
        queryService = new SocialUserBindingQueryService(socialUserRepository,
                socialProviderConfigRepository, socialSubjectEncryptionService,
                new RequestContextAuthenticatedUserContext(), new RequestContextCurrentTenantProvider());
        RequestLocalContextHolder.setUserId("77");
        RequestLocalContextHolder.setTenantId("tenant-a");
        SocialUser socialUser = new SocialUser().setId(1L).setTenantId("tenant-a")
                .setProviderConfigId(42L).setProviderCode("gitee").setBoundUserId(77L)
                .setNickName("Alice").setProviderSubjectCiphertext("encrypted")
                .setStatus(Boolean.TRUE).setBoundAt(LocalDateTime.now());
        when(socialUserRepository.list(any(LambdaQueryWrapper.class)))
                .thenReturn(Collections.singletonList(socialUser));
        when(socialProviderConfigRepository.listByIds(any()))
                .thenReturn(Collections.singletonList(new SocialProviderConfig().setId(42L).setPublicId("spc_42")));
        when(socialSubjectEncryptionService.decrypt("encrypted")).thenReturn("provider-user-1234");

        List<SocialUserBindingVO> rows = queryService.listActiveForCurrentUser();

        assertEquals(1, rows.size());
        assertEquals("Alice", rows.get(0).getDisplayName());
        assertEquals("****1234", rows.get(0).getProviderSubjectMasked());
    }

    @Test
    void masksSubjectAsStarsWhenDecryptionFails() {
        queryService = new SocialUserBindingQueryService(socialUserRepository,
                socialProviderConfigRepository, socialSubjectEncryptionService,
                new RequestContextAuthenticatedUserContext(), new RequestContextCurrentTenantProvider());
        RequestLocalContextHolder.setTenantId("tenant-a");

        SocialUser socialUser = new SocialUser().setId(1L).setTenantId("tenant-a")
                .setProviderConfigId(42L).setProviderCode("gitee").setBoundUserId(77L)
                .setProviderSubjectCiphertext("garbage").setStatus(Boolean.TRUE)
                .setBoundAt(LocalDateTime.now());
        Page<SocialUser> socialUserPage = new Page<>(1, 10, 1);
        socialUserPage.setRecords(Collections.singletonList(socialUser));
        when(socialUserRepository.page(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(socialUserPage);
        when(socialProviderConfigRepository.listByIds(any()))
                .thenReturn(Collections.singletonList(new SocialProviderConfig().setId(42L).setPublicId("spc_42")));
        when(socialSubjectEncryptionService.decrypt("garbage")).thenThrow(new IllegalStateException("no key"));

        Page<SocialUserBindingVO> page = queryService.page(new Page<SocialUser>(1, 10),
                null, null, null, null);

        assertEquals("***", page.getRecords().get(0).getProviderSubjectMasked());
    }
}
