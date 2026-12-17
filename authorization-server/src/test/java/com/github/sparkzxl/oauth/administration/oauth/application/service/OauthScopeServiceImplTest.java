package com.github.sparkzxl.oauth.administration.oauth.application.service;

import com.github.sparkzxl.core.context.RequestLocalContextHolder;
import com.github.sparkzxl.iam.core.context.OauthContext;
import com.github.sparkzxl.iam.core.context.OauthContextHolder;
import java.util.Collections;
import java.util.LinkedHashSet;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationClientScopeRepository;
import com.github.sparkzxl.oauth.administration.oauth.application.model.OauthScopeDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.OauthScopeSaveDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.OauthScopeUpdateDTO;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.OauthScopeRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.OauthScope;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.security.RequestContextCurrentTenantProvider;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.security.RequestContextAuthenticatedUserContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * OAuth作用域服务实现测试。
 *
 * @author zhouxinlei
 * @since 2026-07-26
 */
@ExtendWith(MockitoExtension.class)
class OauthScopeServiceImplTest {

    @Mock
    private OauthScopeRepository oauthScopeRepository;
    @Mock
    private ApplicationClientScopeRepository applicationClientScopeRepository;

    private OauthScopeServiceImpl service;

    @BeforeEach
    void setUp() {
        RequestLocalContextHolder.remove();
        OauthContextHolder.clear();
        service = new OauthScopeServiceImpl(oauthScopeRepository, applicationClientScopeRepository,
                new RequestContextCurrentTenantProvider(), new RequestContextAuthenticatedUserContext());
    }

    @AfterEach
    void clearContext() {
        RequestLocalContextHolder.remove();
        OauthContextHolder.clear();
    }

    private void bindPlatformAdmin(String userType, String actorTenantId, String workTenantId) {
        RequestLocalContextHolder.setTenantId(workTenantId);
        OauthContext context = OauthContext.of(OauthContext.Source.ADMIN_BEARER);
        if (userType != null) {
            context = context.withAttribute("userType", userType);
        }
        if (actorTenantId != null) {
            context = context.withAttribute("actorTenantId", actorTenantId);
        }
        OauthContextHolder.bindDirect(context);
    }

    @Test
    void lockedScopeCannotBeUpdatedOrDeleted() {
        // 平台管理员：身份租户 master + userType=master；工作租户即使已切换也不影响身份判定。
        bindPlatformAdmin("master", "master", "tenant-work");
        when(oauthScopeRepository.getById(1L)).thenReturn(new OauthScope()
                .setId(1L).setScopeCode("openid").setIsSystemLocked(Boolean.TRUE));

        assertThrows(RuntimeException.class, () -> service.updateById(new OauthScopeUpdateDTO().setId(1L)));
        assertThrows(RuntimeException.class, () -> service.deleteById(1L));

        verify(oauthScopeRepository, never()).removeById(1L);
    }

    @Test
    void tenantAdminCannotWriteScopes() {
        bindPlatformAdmin("master", "tenant-a", "tenant-a");

        assertThrows(RuntimeException.class,
                () -> service.save(new OauthScopeSaveDTO().setScopeCode("custom").setScopeName("custom")));
        assertThrows(RuntimeException.class, () -> service.updateById(new OauthScopeUpdateDTO().setId(1L)));
        assertThrows(RuntimeException.class, () -> service.deleteById(1L));

        verify(oauthScopeRepository, never()).save(any(OauthScope.class));
        verify(oauthScopeRepository, never()).removeById(1L);
    }

    @Test
    void masterActorWithSwitchedWorkTenantCanCreateScope() {
        bindPlatformAdmin("master", "master", "tenant-work");
        when(oauthScopeRepository.save(any(OauthScope.class))).thenReturn(true);

        assertTrue(service.save(new OauthScopeSaveDTO().setScopeCode("t1walk.read")
                .setScopeName("T1走查只读").setScopeType("CUSTOM")));

        verify(oauthScopeRepository).save(any(OauthScope.class));
    }

    @Test
    void nonMasterUserTypeCannotWriteScopesEvenInMasterTenant() {
        bindPlatformAdmin("system", "master", "master");

        assertThrows(RuntimeException.class,
                () -> service.save(new OauthScopeSaveDTO().setScopeCode("custom").setScopeName("custom")
                        .setScopeType("CUSTOM")));

        verify(oauthScopeRepository, never()).save(any(OauthScope.class));
    }

    @Test
    void tenantAdminListOnlySeesAssociatedScopes() {
        RequestLocalContextHolder.setTenantId("tenant-a");
        when(applicationClientScopeRepository.listDistinctScopeCodesByTenantId("tenant-a"))
                .thenReturn(new LinkedHashSet<>(Collections.singleton("openid")));

        service.list(new OauthScopeDTO());

        verify(applicationClientScopeRepository).listDistinctScopeCodesByTenantId("tenant-a");
        verify(oauthScopeRepository).list(any());
    }

    @Test
    void platformAdminSeesFullDirectoryWithoutTenantFilter() {
        // 无租户上下文 => 平台管理员，不应用过滤
        service.list(new OauthScopeDTO());

        verify(applicationClientScopeRepository, never()).listDistinctScopeCodesByTenantId(any());
        verify(oauthScopeRepository).list(any());
    }
}
