package com.github.sparkzxl.oauth.bff.interfaces.controller;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import com.github.sparkzxl.oauth.bff.application.service.BffSessionSecurityApplicationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * BFF 会话管理接口路由与委派测试
 *
 * <p>认证与会话属性由 BFF 认证过滤器在真实链路中强制；这里用独立 MockMvc
 * 锁定三类路由路径与入参、响应的绑定关系，防止基路径漂移。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-22
 */
@ExtendWith(MockitoExtension.class)
class BffSecurityControllerTest {

    @Mock
    private BffSessionSecurityApplicationService sessionSecurityService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new BffSecurityController(sessionSecurityService)).build();
    }

    @Test
    void getSessionsIsMappedUnderBffSecurityWithPlainJsonBody() throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("current", "handle-current");
        body.put("sessions", Collections.singletonList(Collections.singletonMap("publicHandle", "handle-current")));
        when(sessionSecurityService.listSessions(any(HttpServletRequest.class)))
                .thenReturn(ResponseEntity.ok(body));

        mockMvc.perform(get("/bff/security/sessions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.current").value("handle-current"))
                .andExpect(jsonPath("$.sessions[0].publicHandle").value("handle-current"));
    }

    @Test
    void deleteOthersIsMappedAndDelegatesWithCurrentRequest() throws Exception {
        Map<String, Object> body = Collections.singletonMap("revoked", 2);
        when(sessionSecurityService.revokeOtherSessions(any(HttpServletRequest.class)))
                .thenReturn(ResponseEntity.ok(body));

        mockMvc.perform(delete("/bff/security/sessions/others"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.revoked").value(2));
    }

    @Test
    void deleteByPublicHandleIsMappedAndForwardsHandle() throws Exception {
        when(sessionSecurityService.revokeSession(any(HttpServletRequest.class), any(HttpServletResponse.class),
                eq("handle-9"))).thenReturn(ResponseEntity.noContent().build());

        mockMvc.perform(delete("/bff/security/sessions/handle-9"))
                .andExpect(status().isNoContent());

        verify(sessionSecurityService).revokeSession(any(HttpServletRequest.class),
                any(HttpServletResponse.class), eq("handle-9"));
    }

    @Test
    void serviceLevelUnauthorizedPassesThroughAsHttpStatus() throws Exception {
        when(sessionSecurityService.listSessions(any(HttpServletRequest.class)))
                .thenReturn(ResponseEntity.status(HttpStatus.UNAUTHORIZED).build());

        mockMvc.perform(get("/bff/security/sessions"))
                .andExpect(status().isUnauthorized());
    }
}
