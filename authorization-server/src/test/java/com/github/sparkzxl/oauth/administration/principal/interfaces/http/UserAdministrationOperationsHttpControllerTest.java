package com.github.sparkzxl.oauth.administration.principal.interfaces.http;

import com.github.sparkzxl.integration.admin.api.principal.user.result.UserWriteResult;
import com.github.sparkzxl.integration.admin.api.principal.user.result.UserActionResult;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.core.constant.BaseContextConstants;
import com.github.sparkzxl.web.annotation.ResponseResult;
import com.github.sparkzxl.web.support.ResponseResultAdvice;
import java.util.Collections;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import com.github.sparkzxl.integration.admin.api.principal.user.command.ChangePasswordCommand;
import com.github.sparkzxl.integration.admin.api.principal.user.UserAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.principal.user.query.UserPageQuery;
import com.github.sparkzxl.integration.admin.api.principal.user.result.UserResult;
import com.github.sparkzxl.integration.admin.api.principal.user.command.UserSaveCommand;
import com.github.sparkzxl.integration.admin.api.principal.user.command.UserUpdateCommand;
import com.github.sparkzxl.integration.admin.api.shared.paging.PageResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 用户管理OperationsHTTPController测试。
 *
 * @author zhouxinlei
 * @since 2026-07-21
 */
class UserAdministrationOperationsHttpControllerTest {

    private UserAdministrationOperations operations;
    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        operations = mock(UserAdministrationOperations.class);
        UserAdministrationOperationsHttpController controller =
                new UserAdministrationOperationsHttpController(operations);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(ResponseResultAdvice.class)
                .addInterceptors(new org.springframework.web.servlet.HandlerInterceptor() {
                    @Override
                    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
                        request.setAttribute(BaseContextConstants.RESPONSE_RESULT_ANN,
                                UserAdministrationOperationsHttpController.class
                                        .getAnnotation(ResponseResult.class));
                        return true;
                    }
                })
                .build();
    }

    @Test
    void pageUsersRoutesAndWrapsPageResult() throws Exception {
        UserResult record = UserResult.builder().id(5L).username("alice").build();
        when(operations.pageUsers(any(UserPageQuery.class)))
                .thenReturn(PageResult.of(Collections.singletonList(record), 1, 1, 10));

        mockMvc.perform(post("/internal/api/v1/users:page")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                UserPageQuery.builder().current(1).size(10).build())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.result.records[0].id").value(5))
                .andExpect(jsonPath("$.result.total").value(1));

        verify(operations).pageUsers(any(UserPageQuery.class));
    }

    @Test
    void saveUserReturnsIdWrappedAsSuccess() throws Exception {
        when(operations.saveUser(any(UserSaveCommand.class))).thenReturn(UserWriteResult.of(42L));

        mockMvc.perform(post("/internal/api/v1/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                UserSaveCommand.builder().username("bob").build())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.result").value(42));
    }

    @Test
    void getUserByIdRoutesThroughPathSegment() throws Exception {
        when(operations.getUserById(7L)).thenReturn(UserResult.builder().id(7L).build());

        mockMvc.perform(get("/internal/api/v1/users/7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.result.id").value(7));
    }

    @Test
    void deleteReturningFalseIsWrappedAsFailure() throws Exception {
        when(operations.deleteUserById(9L)).thenReturn(UserActionResult.of(Boolean.FALSE));

        mockMvc.perform(delete("/internal/api/v1/users/9"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void updateUserUsesPathIdAsCommandId() throws Exception {
        when(operations.updateUser(any(UserUpdateCommand.class))).thenReturn(UserWriteResult.of(8L));

        mockMvc.perform(post("/internal/api/v1/users/8")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(UserUpdateCommand.builder()
                                .username("alice")
                                .build())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result").value(8));

        ArgumentCaptor<UserUpdateCommand> command = ArgumentCaptor.forClass(UserUpdateCommand.class);
        verify(operations).updateUser(command.capture());
        org.junit.jupiter.api.Assertions.assertEquals(8L, command.getValue().getId());
    }

    @Test
    void changePasswordUsesPathIdAsCommandId() throws Exception {
        when(operations.changePassword(any(ChangePasswordCommand.class))).thenReturn(UserActionResult.of(Boolean.TRUE));

        mockMvc.perform(post("/internal/api/v1/users/8:change-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(ChangePasswordCommand.builder()
                                .password("secret")
                                .build())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result").value(true));

        ArgumentCaptor<ChangePasswordCommand> command = ArgumentCaptor.forClass(ChangePasswordCommand.class);
        verify(operations).changePassword(command.capture());
        org.junit.jupiter.api.Assertions.assertEquals(8L, command.getValue().getId());
    }


}
