package com.github.sparkzxl.oauth.iam.telemetry.interfaces;

import com.github.sparkzxl.core.constant.BaseContextConstants;
import com.github.sparkzxl.web.annotation.ResponseResult;
import com.github.sparkzxl.web.support.ResponseResultAdvice;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import com.github.sparkzxl.oauth.iam.telemetry.application.model.SecurityAuditOutboxMetricsVO;
import com.github.sparkzxl.oauth.iam.telemetry.application.service.SecurityAuditOutboxMetricsService;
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
 * 安全审计发件箱Controller测试。
 *
 * @author zhouxinlei
 * @since 2026-08-15
 */
class SecurityAuditOutboxControllerTest {

    private MockMvc mockMvc;
    private SecurityAuditOutboxMetricsService metricsService;

    @BeforeEach
    void setUp() {
        metricsService = mock(SecurityAuditOutboxMetricsService.class);
        SecurityAuditOutboxController controller = new SecurityAuditOutboxController(metricsService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(ResponseResultAdvice.class)
                .addInterceptors(new HandlerInterceptor() {
                    @Override
                    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
                        request.setAttribute(BaseContextConstants.RESPONSE_RESULT_ANN,
                                SecurityAuditOutboxController.class.getAnnotation(ResponseResult.class));
                        return true;
                    }
                })
                .build();
    }

    @Test
    void exposesOnlyLowCardinalityStatusCounts() throws Exception {
        SecurityAuditOutboxMetricsVO snapshot = new SecurityAuditOutboxMetricsVO();
        snapshot.setPendingCount(3L);
        snapshot.setProcessingCount(1L);
        snapshot.setRetryCount(2L);
        snapshot.setSentCount(18L);
        snapshot.setDeadLetterCount(1L);
        snapshot.setGeneratedAt("2026-08-15T12:00:00");
        when(metricsService.snapshot()).thenReturn(snapshot);

        mockMvc.perform(get("/admin/platform/security-audit-outbox/metrics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.pendingCount").value(3))
                .andExpect(jsonPath("$.result.processingCount").value(1))
                .andExpect(jsonPath("$.result.retryCount").value(2))
                .andExpect(jsonPath("$.result.sentCount").value(18))
                .andExpect(jsonPath("$.result.deadLetterCount").value(1))
                .andExpect(jsonPath("$.result.generatedAt").value("2026-08-15T12:00:00"))
                .andExpect(jsonPath("$.result.eventId").doesNotExist())
                .andExpect(jsonPath("$.result.payloadJson").doesNotExist())
                .andExpect(jsonPath("$.result.payload").doesNotExist());

        verify(metricsService).snapshot();
    }
}
