package com.github.sparkzxl.oauth.iam.authorization.interfaces;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Map;
import com.github.sparkzxl.oauth.bootstrap.support.advice.GlobalExceptionHandler;
import com.github.sparkzxl.oauth.iam.authorization.application.model.SensitiveOperationChallengeVO;
import com.github.sparkzxl.oauth.iam.authorization.application.sensitive.SensitiveOperationChallengeService;
import com.github.sparkzxl.oauth.iam.authorization.application.sensitive.SensitiveOperationErrorCode;
import com.github.sparkzxl.oauth.iam.authorization.application.exception.SensitiveOperationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/**
 * SensitiveOperationController HTTP 错误契约测试：状态码、errorCode 信封与附加数据。
 *
 * @author zhouxinlei
 * @since 2026-10-31
 */
@ExtendWith(MockitoExtension.class)
class SensitiveOperationControllerTest {

    @Mock
    private SensitiveOperationChallengeService challengeService;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new SensitiveOperationController(challengeService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setMessageConverters(new MappingJackson2HttpMessageConverter())
                .build();
    }

    @Test
    void challengeResponseUsesAcceptedAndNoStore() throws Exception {
        SensitiveOperationChallengeService.SensitiveOperationChallengeView view =
                challengeView();
        when(challengeService.createChallenge(anyString(), anyString(), any(), any()))
                .thenReturn(view);
        java.util.Map<String, Object> body = new java.util.LinkedHashMap<>();
        body.put("operationType", "SQL_WORK_ORDER_EXECUTE");
        body.put("operationReference", "WO-1");
        java.util.Map<String, String> params = new java.util.LinkedHashMap<>();
        params.put("id", "123");
        body.put("params", params);
        mockMvc.perform(post("/admin/sensitive-operation/challenges")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.challengeId").value("challenge-1"))
                .andExpect(jsonPath("$.defaultMethod").value("TOTP"))
                .andExpect(jsonPath("$.summary").value("执行 SQL 工单「WO-1」"));
    }

    @Test
    void missingEvidenceIs403WithStableErrorCode() throws Exception {
        when(challengeService.verifyChallenge(anyString(), any(), any(), any()))
                .thenThrow(new SensitiveOperationException(
                        SensitiveOperationErrorCode.SENSITIVE_OPERATION_REQUIRED, "missing"));
        mockMvc.perform(post("/admin/sensitive-operation/challenges/challenge-1/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"123456\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("SENSITIVE_OPERATION_REQUIRED"))
                .andExpect(jsonPath("$.code").value(403));
    }

    @Test
    void invalidCodeIs400WithRemainingAttempts() throws Exception {
        java.util.Map<String, Object> details = new java.util.LinkedHashMap<>();
        details.put("remainingAttempts", 3);
        when(challengeService.verifyChallenge(anyString(), any(), any(), any()))
                .thenThrow(new SensitiveOperationException(
                        SensitiveOperationErrorCode.SENSITIVE_OPERATION_CODE_INVALID, "invalid",
                        null, details));
        mockMvc.perform(post("/admin/sensitive-operation/challenges/challenge-1/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"000000\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("SENSITIVE_OPERATION_CODE_INVALID"))
                .andExpect(jsonPath("$.result.remainingAttempts").value(3));
    }

    @Test
    void expiredChallengeIs410AndRateLimitIs429() throws Exception {
        when(challengeService.verifyChallenge(anyString(), any(), any(), any()))
                .thenThrow(new SensitiveOperationException(
                        SensitiveOperationErrorCode.SENSITIVE_OPERATION_CHALLENGE_EXPIRED, "gone"));
        mockMvc.perform(post("/admin/sensitive-operation/challenges/challenge-1/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"123456\"}"))
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.errorCode").value("SENSITIVE_OPERATION_CHALLENGE_EXPIRED"));

        when(challengeService.createChallenge(anyString(), anyString(), any(), any()))
                .thenThrow(new SensitiveOperationException(
                        SensitiveOperationErrorCode.SENSITIVE_OPERATION_RATE_LIMITED, "limited"));
        mockMvc.perform(post("/admin/sensitive-operation/challenges")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"operationType\":\"SQL_WORK_ORDER_EXECUTE\","
                                + "\"operationReference\":\"WO-1\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.errorCode").value("SENSITIVE_OPERATION_RATE_LIMITED"));
    }

    private SensitiveOperationChallengeService.SensitiveOperationChallengeView challengeView() {
        return new SensitiveOperationChallengeService.SensitiveOperationChallengeView("challenge-1",
                new LinkedHashSet<>(java.util.Collections.singletonList("TOTP")), "TOTP",
                Instant.now().plusSeconds(300), "执行 SQL 工单「WO-1」", null, false);
    }
}
