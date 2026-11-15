package com.github.sparkzxl.oauth.administration.principal.interfaces;

import com.github.sparkzxl.core.constant.BaseContextConstants;
import com.github.sparkzxl.core.context.RequestLocalContextHolder;
import com.github.sparkzxl.web.support.ResponseResultAdvice;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashSet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import com.github.sparkzxl.oauth.administration.principal.application.model.MyProfileUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.service.SelfSsoSessionRevocationApplicationService;
import com.github.sparkzxl.oauth.administration.principal.application.service.UserConsentQueryService;
import com.github.sparkzxl.oauth.administration.principal.application.service.UserService;
import com.github.sparkzxl.oauth.administration.shared.application.port.AuthenticatedUserContext;
import com.github.sparkzxl.oauth.administration.shared.contract.token.UserAuthorizationConsentQuery;
import com.github.sparkzxl.oauth.administration.shared.contract.token.UserAuthorizationConsentSnapshot;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.security.RequestContextAuthenticatedUserContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.servlet.HandlerInterceptor;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 用户设置Controller测试。
 *
 * @author zhouxinlei
 * @since 2026-08-21
 */
class UserSettingControllerTest {

    private UserService userService;
    private UserAuthorizationConsentQuery authorizationQuery;
    private SelfSsoSessionRevocationApplicationService ssoSessionRevocationServiceRef;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        userService = mock(UserService.class);
        UserConsentQueryService userConsentQueryService = mock(UserConsentQueryService.class);
        authorizationQuery = mock(UserAuthorizationConsentQuery.class);
        SelfSsoSessionRevocationApplicationService ssoSessionRevocationService =
                mock(SelfSsoSessionRevocationApplicationService.class);
        ssoSessionRevocationServiceRef = ssoSessionRevocationService;
        UserSettingController controller = new UserSettingController(userService, userConsentQueryService,
                provider(authorizationQuery), new RequestContextAuthenticatedUserContext(), ssoSessionRevocationService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(ResponseResultAdvice.class)
                .addInterceptors(new HandlerInterceptor() {
                    @Override
                    public boolean preHandle(HttpServletRequest request, HttpServletResponse response,
                                             Object handler) {
                        request.setAttribute(BaseContextConstants.RESPONSE_RESULT_ANN,
                                UserSettingController.class.getAnnotation(com.github.sparkzxl.web.annotation.ResponseResult.class));
                        return true;
                    }
                })
                .build();
        RequestLocalContextHolder.setUserId("42");
        RequestLocalContextHolder.setAccount("admin");
        RequestLocalContextHolder.setTenantId("tenant-a");
    }

    @AfterEach
    void clearContext() {
        RequestLocalContextHolder.remove();
    }

    @Test
    void listAuthorizationsUsesCurrentSubjectAndTenant() throws Exception {
        when(authorizationQuery.findByPrincipalAndTenant("42", "admin", "tenant-a"))
                .thenReturn(Collections.singletonList(new UserAuthorizationConsentSnapshot(
                        "master", "User Center", "tenant-a",
                        new LinkedHashSet<>(Collections.singletonList("openid")),
                        Instant.now(), Instant.now())));

        mockMvc.perform(get("/me/authorizations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result[0].registeredClientId").value("master"));

        verify(authorizationQuery).findByPrincipalAndTenant("42", "admin", "tenant-a");
    }

    @Test
    void updateMyProfileUsesCurrentUserIdAndDoesNotAcceptContactFields() throws Exception {
        when(userService.updateMyProfile(eq(42L), any(MyProfileUpdateDTO.class))).thenReturn(42L);

        mockMvc.perform(post("/me/basic-info/update")
                        .contentType("application/json")
                        .content("{\"id\":\"999\",\"name\":\"Alice\",\"nickname\":\"Alice\","
                                + "\"gender\":\"未知\",\"birthdate\":\"2001-05-17\","
                                + "\"address\":\"{}\",\"avatar\":[{\"fileId\":1889110381161164802,"
                                + "\"attachmentReference\":\"attachment:1889110381161164802\"}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result").value(42));

        verify(userService).updateMyProfile(eq(42L), any(MyProfileUpdateDTO.class));
    }

    @Test
    void revokeUsesCurrentSubjectAndTenantWithOnlyAppIdFromRequest() throws Exception {
        when(authorizationQuery.revoke("42", "admin", "tenant-a", "master")).thenReturn(true);

        mockMvc.perform(delete("/me/authorizations/revoke")
                        .param("appId", "master")
                        .param("subjectId", "another-user")
                        .param("principalName", "another-user")
                        .param("tenantId", "tenant-b"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result").value(true));

        verify(authorizationQuery).revoke("42", "admin", "tenant-a", "master");
    }

    @Test
    void revokeBatchUsesCurrentSubjectAndTenantForEveryAppId() throws Exception {
        when(authorizationQuery.revoke("42", "admin", "tenant-a", "client-a")).thenReturn(true);
        when(authorizationQuery.revoke("42", "admin", "tenant-a", "client-b")).thenReturn(false);

        mockMvc.perform(delete("/me/authorizations/revoke-batch")
                        .contentType("application/json")
                        .content("[\"client-a\",\"client-b\",\"client-a\"]"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result").value(1));

        verify(authorizationQuery).revoke("42", "admin", "tenant-a", "client-a");
        verify(authorizationQuery).revoke("42", "admin", "tenant-a", "client-b");
    }

    @Test
    void revokeAllUsesCurrentConsentsAndCountsActualRevocationsOnly() throws Exception {
        when(authorizationQuery.revokeAll("42", "admin", "tenant-a")).thenReturn(2);

        mockMvc.perform(delete("/me/authorizations/revoke-all")
                        .param("subjectId", "another-user")
                        .param("principalName", "another-user")
                        .param("tenantId", "tenant-b"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result").value(2));

        verify(authorizationQuery).revokeAll("42", "admin", "tenant-a");
    }

    @Test
    void revokeAllSsoSessionsDelegatesToCurrentTenantRevocationOnly() throws Exception {
        when(ssoSessionRevocationServiceRef.revokeAllCurrentTenantSessions()).thenReturn(3);

        mockMvc.perform(post("/me/sso-sessions/revoke-all")
                        .param("subjectId", "another-user")
                        .param("tenantId", "tenant-b"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result").value(3));

        verify(ssoSessionRevocationServiceRef).revokeAllCurrentTenantSessions();
    }

    private static ObjectProvider<UserAuthorizationConsentQuery> provider(
            final UserAuthorizationConsentQuery query) {
        return new ObjectProvider<UserAuthorizationConsentQuery>() {
            @Override
            public UserAuthorizationConsentQuery getObject() {
                return query;
            }

            @Override
            public UserAuthorizationConsentQuery getObject(Object... args) {
                return query;
            }

            @Override
            public UserAuthorizationConsentQuery getIfAvailable() {
                return query;
            }

            @Override
            public UserAuthorizationConsentQuery getIfUnique() {
                return query;
            }
        };
    }
}
