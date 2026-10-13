package org.apollo.oauth.administration.organization.interfaces.http;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.core.constant.BaseContextConstants;
import com.github.sparkzxl.web.annotation.ResponseResult;
import com.github.sparkzxl.web.support.ResponseResultAdvice;
import java.util.Collections;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apollo.oauth.administration.api.enterprise.EnterpriseAdministrationOperations;
import org.apollo.oauth.administration.api.enterprise.EnterpriseAndQualificationSaveCommand;
import org.apollo.oauth.administration.api.enterprise.EnterpriseResult;
import org.apollo.oauth.administration.api.enterprise.EnterpriseSaveCommand;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.servlet.HandlerInterceptor;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 企业管理OperationsHTTPController测试。
 *
 * @author zhouxinlei
 * @since 2026-07-21
 */
class EnterpriseAdministrationOperationsHttpControllerTest {
    private EnterpriseAdministrationOperations operations;
    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        operations = mock(EnterpriseAdministrationOperations.class);
        EnterpriseAdministrationOperationsHttpController controller = new EnterpriseAdministrationOperationsHttpController(operations);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(ResponseResultAdvice.class)
                .addInterceptors(new HandlerInterceptor() {
                    @Override
                    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
                        request.setAttribute(BaseContextConstants.RESPONSE_RESULT_ANN,
                                EnterpriseAdministrationOperationsHttpController.class.getAnnotation(ResponseResult.class));
                        return true;
                    }
                })
                .build();
    }

    @Test
    void getEnterpriseByCodeRoutesWithQueryParameter() throws Exception {
        when(operations.getEnterpriseByCode(eq("91110108MA01ABC")))
                .thenReturn(EnterpriseResult.builder().id(20L).enterpriseName("acme").build());
        mockMvc.perform(get("/admin/api/v1/enterprises:by-code").param("socialCreditCode", "91110108MA01ABC"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.id").value(20));
        verify(operations).getEnterpriseByCode(eq("91110108MA01ABC"));
    }

    @Test
    void saveEnterpriseWithQualificationsRoutesBatchBody() throws Exception {
        when(operations.saveEnterpriseAndQualificationBatch(any())).thenReturn(true);
        mockMvc.perform(post("/admin/api/v1/enterprises:save-with-qualifications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Collections.singletonList(EnterpriseAndQualificationSaveCommand.builder().build()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    void registerEnterpriseRoutesAndWrapsBoolean() throws Exception {
        when(operations.registerEnterprise(any(EnterpriseSaveCommand.class))).thenReturn(true);
        mockMvc.perform(post("/admin/api/v1/enterprises:register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(EnterpriseSaveCommand.builder().enterpriseName("startup").build())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result").value(true));
    }
}
