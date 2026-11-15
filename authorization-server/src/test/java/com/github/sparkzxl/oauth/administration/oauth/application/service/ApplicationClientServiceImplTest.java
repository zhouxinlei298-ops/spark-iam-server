package com.github.sparkzxl.oauth.administration.oauth.application.service;

import java.util.Arrays;
import java.util.Collections;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientSaveDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientUpdateDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.service.ApplicationClientServiceImpl;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationClientRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationClientScopeRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.Application;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClient;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.OauthScopeRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.OauthScope;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.security.RequestContextCurrentTenantProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 应用客户端服务实现测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@ExtendWith(MockitoExtension.class)
class ApplicationClientServiceImplTest {

    @Mock
    private ApplicationClientRepository applicationClientRepository;

    @Mock
    private ApplicationRepository applicationRepository;

    @Mock
    private ApplicationClientScopeRepository applicationClientScopeRepository;

    @Mock
    private OauthScopeRepository oauthScopeRepository;

    @Mock
    private ApplicationClientAdmissionValidator applicationClientAdmissionValidator;

    private ApplicationClientServiceImpl service;

    @BeforeEach
    void setUp() {
        com.github.sparkzxl.core.context.RequestLocalContextHolder.remove();
        service = new ApplicationClientServiceImpl(applicationClientRepository, applicationRepository,
                applicationClientScopeRepository, oauthScopeRepository, applicationClientAdmissionValidator,
                new RequestContextCurrentTenantProvider());
    }

    @Test
    void saveNormalizesSparkIamResponseTypeAndPkceMethod() {
        when(applicationClientRepository.save(any())).thenReturn(true);
        when(applicationRepository.getByAppId("client-a"))
                .thenReturn(new Application().setAppId("client-a").setTenantId("tenant-a"));
        when(oauthScopeRepository.listByScopeCodes(any()))
                .thenReturn(Arrays.asList(activeScope("openid"), activeScope("profile")));
        ApplicationClientSaveDTO request = new ApplicationClientSaveDTO()
                .setGrantTypes("authorization_code")
                .setAppId("client-a")
                .setResponseTypeCode("CODE")
                .setResponseTypes("token")
                .setEnablePkce(Boolean.TRUE)
                .setScopeCodeList(Arrays.asList("openid", "profile"));

        service.save(request);

        ArgumentCaptor<ApplicationClient> captor = ArgumentCaptor.forClass(ApplicationClient.class);
        verify(applicationClientRepository).save(captor.capture());
        assertEquals("code", captor.getValue().getResponseTypeCode());
        assertEquals("code", captor.getValue().getResponseTypes());
        assertEquals("S256", captor.getValue().getCodeChallengeMethod());
        assertEquals("tenant-a", captor.getValue().getTenantId());
        assertEquals("openid profile", captor.getValue().getScopes());
    }

    @Test
    void saveDerivesAuthorizationCodeResponseWhenLegacyValueIsBlank() {
        when(applicationClientRepository.save(any())).thenReturn(true);
        when(applicationRepository.getByAppId("client-a"))
                .thenReturn(new Application().setAppId("client-a").setTenantId("tenant-a"));
        ApplicationClientSaveDTO request = new ApplicationClientSaveDTO()
                .setAppId("client-a")
                .setGrantTypes("authorization_code")
                .setResponseTypeCode(" ")
                .setEnablePkce(Boolean.TRUE);

        service.save(request);

        ArgumentCaptor<ApplicationClient> captor = ArgumentCaptor.forClass(ApplicationClient.class);
        verify(applicationClientRepository).save(captor.capture());
        assertEquals("code", captor.getValue().getResponseTypeCode());
        assertEquals("code", captor.getValue().getResponseTypes());
    }

    @Test
    void updateRejectsUnsupportedResponseType() {
        when(applicationClientRepository.getById(1L)).thenReturn(new ApplicationClient());
        ApplicationClientUpdateDTO request = updateRequest()
                .setResponseTypeCode("token");

        assertThrows(RuntimeException.class, () -> service.updateById(request));
    }

    @Test
    void updateRejectsPlainPkceMethod() {
        when(applicationClientRepository.getById(1L)).thenReturn(new ApplicationClient());
        ApplicationClientUpdateDTO request = updateRequest()
                .setResponseTypeCode("code")
                .setEnablePkce(Boolean.TRUE)
                .setCodeChallengeMethod("plain");

        assertThrows(RuntimeException.class, () -> service.updateById(request));
    }

    @Test
    void machineClientClearsResponseTypesWithoutRequiringCode() {
        when(applicationClientRepository.save(any())).thenReturn(true);
        when(applicationRepository.getByAppId("machine"))
                .thenReturn(new Application().setAppId("machine").setTenantId("tenant-a"));
        service.save(new ApplicationClientSaveDTO().setAppId("machine")
                .setGrantTypes("client_credentials"));
        ArgumentCaptor<ApplicationClient> captor = ArgumentCaptor.forClass(ApplicationClient.class);
        verify(applicationClientRepository).save(captor.capture());
        assertEquals("", captor.getValue().getResponseTypes());
        assertEquals("", captor.getValue().getResponseTypeCode());
    }

    @Test
    void partialUpdateRetainsAuthorizationCodeResponse() {
        when(applicationClientRepository.getById(1L)).thenReturn(new ApplicationClient()
                .setId(1L).setAppId("client-a").setGrantTypes("authorization_code")
                .setResponseTypeCode("code"));
        when(applicationRepository.getByAppId("client-a"))
                .thenReturn(new Application().setAppId("client-a").setTenantId("tenant-a"));
        ApplicationClientUpdateDTO request = new ApplicationClientUpdateDTO().setId(1L);
        service.updateById(request);
        assertEquals("code", request.getResponseTypes());
    }

    @Test
    void switchingToMachineGrantClearsPreviouslyStoredCode() {
        when(applicationClientRepository.getById(1L)).thenReturn(new ApplicationClient()
                .setId(1L).setAppId("client-a").setGrantTypes("authorization_code")
                .setResponseTypeCode("code"));
        when(applicationRepository.getByAppId("client-a"))
                .thenReturn(new Application().setAppId("client-a").setTenantId("tenant-a"));
        ApplicationClientUpdateDTO request = new ApplicationClientUpdateDTO().setId(1L)
                .setGrantTypeList(Collections.singletonList("client_credentials"));
        service.updateById(request);
        ArgumentCaptor<ApplicationClient> captor = ArgumentCaptor.forClass(ApplicationClient.class);
        verify(applicationClientRepository).update(captor.capture(), any());
        assertEquals("", captor.getValue().getResponseTypes());
        assertEquals("", captor.getValue().getResponseTypeCode());
    }

    @Test
    void switchingLegacyBlankResponseToAuthorizationCodeDerivesCode() {
        when(applicationClientRepository.getById(1L)).thenReturn(new ApplicationClient()
                .setId(1L).setAppId("client-a").setGrantTypes("client_credentials")
                .setResponseTypeCode(""));
        when(applicationRepository.getByAppId("client-a"))
                .thenReturn(new Application().setAppId("client-a").setTenantId("tenant-a"));
        when(applicationClientRepository.update(any(), any())).thenReturn(true);
        ApplicationClientUpdateDTO request = new ApplicationClientUpdateDTO().setId(1L)
                .setGrantTypeList(Collections.singletonList("authorization_code"));

        service.updateById(request);

        ArgumentCaptor<ApplicationClient> captor = ArgumentCaptor.forClass(ApplicationClient.class);
        verify(applicationClientRepository).update(captor.capture(), any());
        assertEquals("code", captor.getValue().getResponseTypeCode());
        assertEquals("code", captor.getValue().getResponseTypes());
    }

    private ApplicationClientUpdateDTO updateRequest() {
        return new ApplicationClientUpdateDTO()
                .setId(1L)
                .setGrantTypeList(Collections.singletonList("authorization_code"));
    }

    private OauthScope activeScope(String scopeCode) {
        return new OauthScope().setScopeCode(scopeCode).setStatus(Boolean.TRUE);
    }
}
