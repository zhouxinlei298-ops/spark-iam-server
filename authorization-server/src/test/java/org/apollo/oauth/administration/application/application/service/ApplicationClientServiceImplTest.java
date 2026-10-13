package org.apollo.oauth.administration.application.application.service;

import java.util.Arrays;
import java.util.Collections;
import org.apollo.oauth.administration.application.application.model.ApplicationClientSaveDTO;
import org.apollo.oauth.administration.application.application.model.ApplicationClientUpdateDTO;
import org.apollo.oauth.administration.application.application.service.ApplicationClientServiceImpl;
import org.apollo.oauth.administration.application.domain.repository.ApplicationClientRepository;
import org.apollo.oauth.administration.application.domain.repository.ApplicationClientScopeRepository;
import org.apollo.oauth.administration.application.domain.repository.ApplicationRepository;
import org.apollo.oauth.administration.application.infrastructure.entity.Application;
import org.apollo.oauth.administration.application.infrastructure.entity.ApplicationClient;
import org.apollo.oauth.administration.platform.domain.repository.OauthScopeRepository;
import org.apollo.oauth.administration.platform.infrastructure.entity.OauthScope;
import org.apollo.oauth.administration.shared.infrastructure.security.RequestContextCurrentTenantProvider;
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
    void updateRejectsUnsupportedResponseType() {
        ApplicationClientUpdateDTO request = updateRequest()
                .setResponseTypeCode("token");

        assertThrows(RuntimeException.class, () -> service.updateById(request));
    }

    @Test
    void updateRejectsPlainPkceMethod() {
        ApplicationClientUpdateDTO request = updateRequest()
                .setResponseTypeCode("code")
                .setEnablePkce(Boolean.TRUE)
                .setCodeChallengeMethod("plain");

        assertThrows(RuntimeException.class, () -> service.updateById(request));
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
