package com.github.sparkzxl.oauth.iam.authorization.interfaces;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.github.sparkzxl.oauth.iam.authorization.application.sensitive.SensitiveOperationContextInvalidationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/**
 * 敏感操作上下文作废内部端点契约测试（051 评审补充：此前 401/400/202 契约零覆盖）。
 *
 * @author zhouxinlei
 * @since 2026-10-31
 */
class SensitiveOperationContextInvalidationControllerTest {

    private static final String TOKEN = "unit-test-service-token-0123456789abcdef";
    private static final String BEARER = "Bearer " + TOKEN;

    private SensitiveOperationContextInvalidationService invalidationService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        invalidationService = mock(SensitiveOperationContextInvalidationService.class);
        Mockito.when(invalidationService.authorize(anyString()))
                .thenAnswer(invocation -> BEARER.equals(invocation.getArgument(0)));
        Mockito.doThrow(new IllegalArgumentException("subject is required"))
                .when(invalidationService).invalidateForSubject("");
        mockMvc = MockMvcBuilders.standaloneSetup(
                        new SensitiveOperationContextInvalidationController(invalidationService))
                .build();
    }

    @Test
    void rejectsMissingBearerWith401() throws Exception {
        mockMvc.perform(post("/internal/sensitive-operation/context-invalidations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subject\":\"42\"}"))
                .andExpect(status().isUnauthorized());
        verify(invalidationService, never()).invalidateForSubject(anyString());
    }

    @Test
    void rejectsWrongTokenWith401WithoutLeakingTheOperation() throws Exception {
        mockMvc.perform(post("/internal/sensitive-operation/context-invalidations")
                        .header("Authorization", "Bearer wrong-token-wrong-token-wrong-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subject\":\"42\"}"))
                .andExpect(status().isUnauthorized());
        verify(invalidationService, never()).invalidateForSubject(anyString());
    }

    @Test
    void acceptsValidTokenAndSubjectWith202() throws Exception {
        mockMvc.perform(post("/internal/sensitive-operation/context-invalidations")
                        .header("Authorization", BEARER)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subject\":\"42\"}"))
                .andExpect(status().isAccepted());
        verify(invalidationService).invalidateForSubject("42");
    }

    @Test
    void rejectsBlankSubjectWith400() throws Exception {
        mockMvc.perform(post("/internal/sensitive-operation/context-invalidations")
                        .header("Authorization", BEARER)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subject\":\"\"}"))
                .andExpect(status().isBadRequest());
        verify(invalidationService, never()).invalidateForSubject("42");
    }
}
