package com.github.sparkzxl.oauth.iam.authorization.interfaces;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Optional;
import com.github.sparkzxl.oauth.iam.authorization.application.service.InteractionCompletionStore;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.InteractionCompletion;
import com.github.sparkzxl.oauth.iam.authorization.application.service.InteractionCompletionQueryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/**
 * 交互完成回执查询端点契约：服务凭据常量时间准入、缺失 404、命中返回稳定标识字段、
 * 凭据缺失或不足 32 字节拒绝装配。
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-30
 */
class InteractionCompletionControllerTest {

    private static final String SERVICE_TOKEN = "gateway-to-iam-completion-token-0123456789abcdef";

    private static final String BEARER = "Bearer " + SERVICE_TOKEN;

    private MockMvc mockMvc;

    private InteractionCompletionStore store;

    @BeforeEach
    void setUp() {
        store = mock(InteractionCompletionStore.class);
        mockMvc = MockMvcBuilders.standaloneSetup(
                new InteractionCompletionController(queryService(SERVICE_TOKEN))).build();
    }

    /** 验证缺头与错凭据返回 401。 */
    @Test
    void rejectsMissingOrWrongCredentials() throws Exception {
        mockMvc.perform(get("/internal/interaction-completions/interaction-1"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/internal/interaction-completions/interaction-1")
                        .header("Authorization", "Bearer wrong-token-0123456789abcdef0000000"))
                .andExpect(status().isUnauthorized());
    }

    /** 验证回执缺失或已过期返回 404。 */
    @Test
    void returnsNotFoundWhenCompletionAbsent() throws Exception {
        when(store.find("interaction-1")).thenReturn(Optional.empty());

        mockMvc.perform(get("/internal/interaction-completions/interaction-1")
                        .header("Authorization", BEARER))
                .andExpect(status().isNotFound());
    }

    /** 验证命中返回主体、租户与客户端稳定标识。 */
    @Test
    void returnsCompletionStableIdentifiers() throws Exception {
        when(store.find("interaction-1")).thenReturn(Optional.of(new InteractionCompletion(
                "interaction-1", "42", "tenant-a", "third-party-client")));

        mockMvc.perform(get("/internal/interaction-completions/interaction-1")
                        .header("Authorization", BEARER)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.interactionId").value("interaction-1"))
                .andExpect(jsonPath("$.subject").value("42"))
                .andExpect(jsonPath("$.tenantId").value("tenant-a"))
                .andExpect(jsonPath("$.clientId").value("third-party-client"));
    }

    /** 验证服务凭据缺失或不足 32 字节时拒绝装配。 */
    @Test
    void constructorRejectsMissingOrShortServiceToken() {
        assertThrows(IllegalArgumentException.class, () -> queryService(null));
        assertThrows(IllegalArgumentException.class, () -> queryService("short"));
    }

    /**
     * 构造指定凭据的回执查询服务。
     *
     * @param serviceToken 服务凭据
     * @return 查询服务
     */
    private InteractionCompletionQueryService queryService(String serviceToken) {
        return new InteractionCompletionQueryService(store, serviceToken);
    }
}
