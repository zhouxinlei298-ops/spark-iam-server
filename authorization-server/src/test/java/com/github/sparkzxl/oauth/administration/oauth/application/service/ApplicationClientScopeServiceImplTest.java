package com.github.sparkzxl.oauth.administration.oauth.application.service;

import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientScopeSaveDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientScopeUpdateDTO;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationClientScopeRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.OauthScopeRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.Application;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClientScope;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.OauthScope;
import com.github.sparkzxl.oauth.administration.shared.application.port.CurrentTenantProvider;
import java.util.Collections;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 单条客户端 Scope 策略写入后的协议缓存失效测试。
 *
 * @author zhouxinlei
 * @since 2026-12-04
 */
@ExtendWith(MockitoExtension.class)
class ApplicationClientScopeServiceImplTest {

    private static final String APP_ID = "client-a";
    private static final String SCOPE_CODE = "openid";

    @Mock
    private ApplicationClientScopeRepository applicationClientScopeRepository;

    @Mock
    private ApplicationRepository applicationRepository;

    @Mock
    private OauthScopeRepository oauthScopeRepository;

    @Mock
    private CurrentTenantProvider currentTenantProvider;

    private ApplicationClientScopeServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new ApplicationClientScopeServiceImpl(applicationClientScopeRepository,
                applicationRepository, oauthScopeRepository, currentTenantProvider);
    }

    @Test
    void saveEvictsProtocolCache() {
        ApplicationClientScopeSaveDTO request = new ApplicationClientScopeSaveDTO()
                .setAppId(APP_ID)
                .setScopeCode(SCOPE_CODE)
                .setAutoApprove(Boolean.TRUE);
        when(applicationRepository.getByAppId(APP_ID))
                .thenReturn(new Application().setTenantId("tenant-a"));
        when(oauthScopeRepository.listByScopeCodes(anyCollection()))
                .thenReturn(Collections.singletonList(new OauthScope()
                        .setScopeCode(SCOPE_CODE)
                        .setStatus(Boolean.TRUE)));
        when(applicationClientScopeRepository.save(any(ApplicationClientScope.class))).thenReturn(Boolean.TRUE);

        assertThat(service.save(request)).isTrue();

        verify(applicationClientScopeRepository).evictProtocolCacheByAppId(APP_ID);
    }

    @Test
    void updateEvictsProtocolCache() {
        ApplicationClientScope existing = new ApplicationClientScope()
                .setId(1L)
                .setTenantId("tenant-a")
                .setAppId(APP_ID)
                .setScopeCode(SCOPE_CODE);
        ApplicationClientScopeUpdateDTO request = new ApplicationClientScopeUpdateDTO()
                .setId(1L)
                .setAppId(APP_ID)
                .setScopeCode(SCOPE_CODE)
                .setAutoApprove(Boolean.FALSE);
        when(applicationClientScopeRepository.getById(1L)).thenReturn(existing);
        when(oauthScopeRepository.listByScopeCodes(anyCollection()))
                .thenReturn(Collections.singletonList(new OauthScope()
                        .setScopeCode(SCOPE_CODE)
                        .setStatus(Boolean.TRUE)));
        when(applicationClientScopeRepository.update(any(ApplicationClientScope.class),
                any(com.baomidou.mybatisplus.core.conditions.Wrapper.class))).thenReturn(Boolean.TRUE);

        assertThat(service.updateById(request)).isTrue();

        verify(applicationClientScopeRepository).evictProtocolCacheByAppId(APP_ID);
    }

    @Test
    void deleteEvictsProtocolCache() {
        ApplicationClientScope existing = new ApplicationClientScope()
                .setId(1L)
                .setTenantId("tenant-a")
                .setAppId(APP_ID)
                .setScopeCode(SCOPE_CODE);
        when(applicationClientScopeRepository.getById(1L)).thenReturn(existing);
        when(applicationClientScopeRepository.removeById(1L)).thenReturn(Boolean.TRUE);

        assertThat(service.deleteById(1L)).isTrue();

        verify(applicationClientScopeRepository).getById(1L);
        verify(applicationClientScopeRepository).removeById(1L);
        verify(applicationClientScopeRepository).evictProtocolCacheByAppId(APP_ID);
    }
}
