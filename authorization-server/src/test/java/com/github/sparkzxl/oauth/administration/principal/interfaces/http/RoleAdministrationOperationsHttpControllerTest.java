package com.github.sparkzxl.oauth.administration.principal.interfaces.http;

import com.github.sparkzxl.integration.admin.api.principal.access.result.RoleWriteResult;
import com.github.sparkzxl.integration.admin.api.principal.access.result.RoleActionResult;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.core.constant.BaseContextConstants;
import com.github.sparkzxl.web.annotation.ResponseResult;
import com.github.sparkzxl.web.support.ResponseResultAdvice;
import java.util.Collections;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import com.github.sparkzxl.integration.admin.api.principal.access.RoleAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.principal.access.query.RolePageQuery;
import com.github.sparkzxl.integration.admin.api.principal.access.result.RoleResult;
import com.github.sparkzxl.integration.admin.api.principal.access.command.RoleSaveCommand;
import com.github.sparkzxl.integration.admin.api.shared.paging.PageResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.servlet.HandlerInterceptor;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 角色管理OperationsHTTPController测试。
 *
 * @author zhouxinlei
 * @since 2026-07-21
 */
class RoleAdministrationOperationsHttpControllerTest {
    private RoleAdministrationOperations operations;
    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        operations = mock(RoleAdministrationOperations.class);
        RoleAdministrationOperationsHttpController controller = new RoleAdministrationOperationsHttpController(operations);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(ResponseResultAdvice.class)
                .addInterceptors(new HandlerInterceptor() {
                    @Override
                    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
                        request.setAttribute(BaseContextConstants.RESPONSE_RESULT_ANN,
                                RoleAdministrationOperationsHttpController.class.getAnnotation(ResponseResult.class));
                        return true;
                    }
                })
                .build();
    }

    @Test
    void pageRolesRoutesAndWrapsPageResult() throws Exception {
        RoleResult record = RoleResult.builder().id(1L).name("admin").build();
        when(operations.pageRoles(any(RolePageQuery.class)))
                .thenReturn(PageResult.of(Collections.singletonList(record), 1, 1, 10));
        mockMvc.perform(post("/internal/api/v1/roles:page")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(RolePageQuery.builder().current(1).size(10).build())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.records[0].name").value("admin"));
    }

    @Test
    void saveRoleRoutesBarePathAndReturnsId() throws Exception {
        when(operations.saveRole(any(RoleSaveCommand.class))).thenReturn(RoleWriteResult.of(7L));
        mockMvc.perform(post("/internal/api/v1/roles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(RoleSaveCommand.builder().name("operator").build())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result").value(7));
    }

    @Test
    void deleteRoleReturningFalseIsWrappedAsFailure() throws Exception {
        when(operations.deleteRoleById(3L)).thenReturn(RoleActionResult.of(Boolean.FALSE));
        mockMvc.perform(delete("/internal/api/v1/roles/3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(false));
    }
}
