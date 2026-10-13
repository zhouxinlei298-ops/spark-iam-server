package org.apollo.oauth.administration.sociallogin.interfaces.http;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.core.constant.BaseContextConstants;
import com.github.sparkzxl.web.annotation.ResponseResult;
import com.github.sparkzxl.web.support.ResponseResultAdvice;
import java.util.Collections;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apollo.oauth.administration.api.sociallogin.ThirdLoginUserAccountPageQuery;
import org.apollo.oauth.administration.api.sociallogin.ThirdLoginUserAccountResult;
import org.apollo.oauth.administration.api.sociallogin.ThirdLoginUserAdministrationOperations;
import org.apollo.oauth.administration.api.sociallogin.ThirdLoginUserPageQuery;
import org.apollo.oauth.administration.api.sociallogin.ThirdLoginUserQuery;
import org.apollo.oauth.administration.api.sociallogin.ThirdLoginUserResult;
import org.apollo.oauth.administration.api.sociallogin.ThirdLoginUserSaveCommand;
import org.apollo.oauth.administration.api.sociallogin.ThirdLoginUserUpdateCommand;
import org.apollo.oauth.administration.api.sociallogin.ThirdLoginUserValidQuery;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.servlet.HandlerInterceptor;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 第三方登录用户管理OperationsHTTPController测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
class ThirdLoginUserAdministrationOperationsHttpControllerTest {

    private ThirdLoginUserAdministrationOperations operations;
    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        operations = mock(ThirdLoginUserAdministrationOperations.class);
        ThirdLoginUserAdministrationOperationsHttpController controller =
                new ThirdLoginUserAdministrationOperationsHttpController(operations);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(ResponseResultAdvice.class)
                .addInterceptors(new HandlerInterceptor() {
                    @Override
                    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
                        request.setAttribute(BaseContextConstants.RESPONSE_RESULT_ANN,
                                ThirdLoginUserAdministrationOperationsHttpController.class.getAnnotation(ResponseResult.class));
                        return true;
                    }
                })
                .build();
    }

    @Test
    void listRoutesPlatformAndUuidFilters() throws Exception {
        when(operations.listThirdLoginUsers(any())).thenReturn(Collections.singletonList(
                ThirdLoginUserResult.builder().id(1L).platform("binComSz").uuid("ext-1").build()));

        mockMvc.perform(post("/admin/api/v1/third-login-users:list")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(ThirdLoginUserQuery.builder()
                                .platform("binComSz").uuid("ext-1").build())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result[0].id").value(1));

        verify(operations).listThirdLoginUsers(any(ThirdLoginUserQuery.class));
    }

    @Test
    void byParamRoutesPlatformAndMobileFilters() throws Exception {
        when(operations.getThirdLoginUserByParam(any())).thenReturn(
                ThirdLoginUserResult.builder().id(2L).platform("binGovHs").mobile("13800138000").build());

        mockMvc.perform(post("/admin/api/v1/third-login-users:by-param")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(ThirdLoginUserQuery.builder()
                                .platform("binGovHs").mobile("13800138000").build())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.id").value(2));

        verify(operations).getThirdLoginUserByParam(any(ThirdLoginUserQuery.class));
    }

    @Test
    void pageRoutesPaginationAndUserIds() throws Exception {
        when(operations.pageThirdLoginUsers(any())).thenReturn(org.apollo.oauth.administration.api.shared.PageResult.of(
                Collections.singletonList(ThirdLoginUserResult.builder().id(3L).build()), 1, 2, 1));

        mockMvc.perform(post("/admin/api/v1/third-login-users:page")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(ThirdLoginUserPageQuery.builder()
                                .current(2).size(1).userIdList(Collections.singletonList(10L)).build())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.records[0].id").value(3))
                .andExpect(jsonPath("$.result.total").value(1));

        verify(operations).pageThirdLoginUsers(any(ThirdLoginUserPageQuery.class));
    }

    @Test
    void accountPageRoutesBindingFilters() throws Exception {
        ThirdLoginUserAccountResult account = ThirdLoginUserAccountResult.builder()
                .id(1L).bindingId(2L).callbackId("regulatory-platform-com").userId(3L).build();
        when(operations.pageThirdLoginUserAccounts(any())).thenReturn(org.apollo.oauth.administration.api.shared.PageResult.of(
                Collections.singletonList(account), 1, 2, 1));

        mockMvc.perform(post("/admin/api/v1/third-login-user-accounts:page")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(ThirdLoginUserAccountPageQuery.builder()
                                .current(2).size(1).platform("binGovHs")
                                .callbackId("regulatory-platform-com")
                                .userIdList(Collections.singletonList(3L)).build())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.records[0].bindingId").value(2))
                .andExpect(jsonPath("$.result.records[0].callbackId").value("regulatory-platform-com"))
                .andExpect(jsonPath("$.result.records[0].userId").value(3))
                .andExpect(jsonPath("$.result.total").value(1));

        verify(operations).pageThirdLoginUserAccounts(any(ThirdLoginUserAccountPageQuery.class));
    }

    @Test
    void getByIdRoutesPathId() throws Exception {
        when(operations.getThirdLoginUserById(4L)).thenReturn(ThirdLoginUserResult.builder().id(4L).build());

        mockMvc.perform(get("/admin/api/v1/third-login-users/4"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.id").value(4));
    }

    @Test
    void validAppRoutesQuery() throws Exception {
        when(operations.validAppByUser(any())).thenReturn(ThirdLoginUserResult.builder().id(5L).build());

        mockMvc.perform(post("/admin/api/v1/third-login-users:valid-app")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(ThirdLoginUserValidQuery.builder()
                                .platform("binGovHs").userPhone("13800138000").build())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.id").value(5));
    }

    @Test
    void persistenceRoutesCommands() throws Exception {
        when(operations.saveThirdLoginUser(any())).thenReturn(6L);
        when(operations.updateThirdLoginUser(any())).thenReturn(7L);
        when(operations.deleteThirdLoginUserById(7L)).thenReturn(true);

        mockMvc.perform(post("/admin/api/v1/third-login-users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(ThirdLoginUserSaveCommand.builder()
                                .platform("binGovHs").uuid("ext-6").build())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result").value(6));

        mockMvc.perform(post("/admin/api/v1/third-login-users/7")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(ThirdLoginUserUpdateCommand.builder()
                                .id(7L).mobile("13800138000").build())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result").value(7));

        mockMvc.perform(delete("/admin/api/v1/third-login-users/7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result").value(true));
    }
}
