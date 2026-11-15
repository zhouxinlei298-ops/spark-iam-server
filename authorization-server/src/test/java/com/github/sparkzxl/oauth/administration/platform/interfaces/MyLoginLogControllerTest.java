package com.github.sparkzxl.oauth.administration.platform.interfaces;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.constant.BaseContextConstants;
import com.github.sparkzxl.core.context.RequestLocalContextHolder;
import com.github.sparkzxl.web.support.ResponseResultAdvice;
import java.time.LocalDateTime;
import java.util.Collections;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import com.github.sparkzxl.oauth.administration.platform.application.model.MyLoginLogVO;
import com.github.sparkzxl.oauth.administration.platform.application.service.LoginLogService;
import com.github.sparkzxl.oauth.administration.shared.application.port.AuthenticatedUserContext;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.security.RequestContextAuthenticatedUserContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.servlet.HandlerInterceptor;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * My登录日志Controller测试。
 *
 * @author zhouxinlei
 * @since 2026-09-22
 */
class MyLoginLogControllerTest {

    private LoginLogService loginLogService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        loginLogService = mock(LoginLogService.class);
        MyLoginLogController controller = new MyLoginLogController(loginLogService, new RequestContextAuthenticatedUserContext());
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(ResponseResultAdvice.class)
                .addInterceptors(new HandlerInterceptor() {
                    @Override
                    public boolean preHandle(HttpServletRequest request, HttpServletResponse response,
                                             Object handler) {
                        request.setAttribute(BaseContextConstants.RESPONSE_RESULT_ANN,
                                MyLoginLogController.class.getAnnotation(com.github.sparkzxl.web.annotation.ResponseResult.class));
                        return true;
                    }
                })
                .build();
        RequestLocalContextHolder.setUserId("42");
        RequestLocalContextHolder.setTenantId("tenant-a");
    }

    @AfterEach
    void clearContext() {
        RequestLocalContextHolder.remove();
    }

    @Test
    void pageUsesCurrentTenantAndUserAndReturnsOnlySafeFields() throws Exception {
        MyLoginLogVO view = new MyLoginLogVO();
        view.setLoginDate(LocalDateTime.of(2026, 9, 22, 10, 20, 30));
        view.setSuccess(Boolean.TRUE);
        view.setRequestIp("192.168.10.*");
        view.setBrowser("Chrome");
        view.setBrowserVersion("120");
        view.setOperatingSystem("Mac OS X");
        view.setLocation("Hangzhou");
        view.setDescription("login success");
        Page<MyLoginLogVO> page = new Page<>(2, 10, 21);
        page.setRecords(Collections.singletonList(view));
        when(loginLogService.pageByTenantAndUser("tenant-a", 42L, 2, 10)).thenReturn(page);

        mockMvc.perform(get("/me/login-logs")
                        .param("current", "2")
                        .param("size", "10")
                        .param("tenantId", "tenant-b")
                        .param("userId", "999"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.current").value(2))
                .andExpect(jsonPath("$.result.size").value(10))
                .andExpect(jsonPath("$.result.total").value(21))
                .andExpect(jsonPath("$.result.records[0].loginDate").value("2026-09-22 10:20:30"))
                .andExpect(jsonPath("$.result.records[0].success").value(true))
                .andExpect(jsonPath("$.result.records[0].requestIp").value("192.168.10.*"))
                .andExpect(jsonPath("$.result.records[0].browser").value("Chrome"))
                .andExpect(jsonPath("$.result.records[0].operatingSystem").value("Mac OS X"))
                .andExpect(jsonPath("$.result.records[0].description").value("login success"))
                .andExpect(jsonPath("$.result.records[0].id").doesNotExist())
                .andExpect(jsonPath("$.result.records[0].tenantId").doesNotExist())
                .andExpect(jsonPath("$.result.records[0].userId").doesNotExist())
                .andExpect(jsonPath("$.result.records[0].account").doesNotExist())
                .andExpect(jsonPath("$.result.records[0].ua").doesNotExist());

        verify(loginLogService).pageByTenantAndUser("tenant-a", 42L, 2, 10);
    }
}
