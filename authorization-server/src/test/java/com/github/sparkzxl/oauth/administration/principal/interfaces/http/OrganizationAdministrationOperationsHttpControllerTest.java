package com.github.sparkzxl.oauth.administration.principal.interfaces.http;

import com.github.sparkzxl.integration.admin.api.principal.organization.result.OrganizationCountResult;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.core.constant.BaseContextConstants;
import com.github.sparkzxl.web.annotation.ResponseResult;
import com.github.sparkzxl.web.support.ResponseResultAdvice;
import java.util.Arrays;
import java.util.Collections;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import com.github.sparkzxl.integration.admin.api.principal.organization.OrganizationAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.principal.organization.query.OrganizationPageQuery;
import com.github.sparkzxl.integration.admin.api.principal.organization.query.OrganizationQuery;
import com.github.sparkzxl.integration.admin.api.principal.organization.result.OrganizationResult;
import com.github.sparkzxl.integration.admin.api.shared.paging.PageResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.servlet.HandlerInterceptor;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 组织管理OperationsHTTPController测试。
 *
 * @author zhouxinlei
 * @since 2026-07-21
 */
class OrganizationAdministrationOperationsHttpControllerTest {
    private OrganizationAdministrationOperations operations;
    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        operations = mock(OrganizationAdministrationOperations.class);
        OrganizationAdministrationOperationsHttpController controller = new OrganizationAdministrationOperationsHttpController(operations);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(ResponseResultAdvice.class)
                .addInterceptors(new HandlerInterceptor() {
                    @Override
                    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
                        request.setAttribute(BaseContextConstants.RESPONSE_RESULT_ANN,
                                OrganizationAdministrationOperationsHttpController.class.getAnnotation(ResponseResult.class));
                        return true;
                    }
                })
                .build();
    }

    @Test
    void pageOrganizationsRoutesAndWrapsPageResult() throws Exception {
        OrganizationResult record = OrganizationResult.builder().id(10L).label("root").build();
        when(operations.pageOrganizations(any(OrganizationPageQuery.class)))
                .thenReturn(PageResult.of(Collections.singletonList(record), 1, 1, 10));
        mockMvc.perform(post("/internal/api/v1/organizations:page")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(OrganizationPageQuery.builder().current(1).size(10).build())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.result.records[0].id").value(10));
    }

    @Test
    void parentIdsRoutesThroughCombinedPathVariableAndAction() throws Exception {
        when(operations.findAllParentIds(eq(5L))).thenReturn(Arrays.asList(1L, 3L, 5L));
        mockMvc.perform(get("/internal/api/v1/organizations/5:parent-ids"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.result[0]").value(1))
                .andExpect(jsonPath("$.result[2]").value(5));
    }

    @Test
    void countOrganizationsRoutesAndWrapsLongResult() throws Exception {
        when(operations.countOrganizations(any(OrganizationQuery.class))).thenReturn(OrganizationCountResult.of(42L));
        mockMvc.perform(post("/internal/api/v1/organizations:count")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(OrganizationQuery.builder().build())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result").value(42));
    }
}
