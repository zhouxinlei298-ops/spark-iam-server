package com.github.sparkzxl.oauth.administration.platform.interfaces.http;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.core.constant.BaseContextConstants;
import com.github.sparkzxl.web.annotation.ResponseResult;
import com.github.sparkzxl.web.support.ResponseResultAdvice;
import java.util.Collections;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import com.github.sparkzxl.integration.admin.api.platform.area.query.AreaQuery;
import com.github.sparkzxl.integration.admin.api.platform.area.result.AreaResult;
import com.github.sparkzxl.integration.admin.api.platform.area.result.AreaTreeResult;
import com.github.sparkzxl.integration.admin.api.platform.dictionary.result.DictionaryEntryResult;
import com.github.sparkzxl.integration.admin.api.platform.dictionary.query.DictionaryQuery;
import com.github.sparkzxl.integration.admin.api.platform.area.AreaAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.platform.dictionary.DictionaryAdministrationOperations;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 平台管理OperationsHTTPController测试。
 *
 * @author zhouxinlei
 * @since 2026-07-21
 */
class PlatformAdministrationOperationsHttpControllerTest {

    private AreaAdministrationOperations areaOperations;
    private DictionaryAdministrationOperations dictionaryOperations;
    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        areaOperations = mock(AreaAdministrationOperations.class);
        dictionaryOperations = mock(DictionaryAdministrationOperations.class);
        PlatformAdministrationOperationsHttpController controller =
                new PlatformAdministrationOperationsHttpController(areaOperations, dictionaryOperations);
        // 生产环境中，RequestContextInnerInterceptor 从处理器读取 @ResponseResult 注解，并设置 RESPONSE_RESULT_ANN 请求属性，ResponseResultAdvice
        // 再据此决定是否包装响应体。本测试注册一个执行同样属性设置步骤的最小拦截器，使通知逻辑触发，从而贴近真实请求流程。
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(ResponseResultAdvice.class)
                .addInterceptors(new org.springframework.web.servlet.HandlerInterceptor() {
                    @Override
                    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
                        request.setAttribute(BaseContextConstants.RESPONSE_RESULT_ANN,
                                PlatformAdministrationOperationsHttpController.class
                                        .getAnnotation(ResponseResult.class));
                        return true;
                    }
                })
                .build();
    }

    @Test
    void listDictionariesRoutesAndWrapsInEnvelope() throws Exception {
        DictionaryEntryResult entry = DictionaryEntryResult.builder()
                .dataType("user_status").dataCode("1").build();
        when(dictionaryOperations.listDictionaries(any(DictionaryQuery.class)))
                .thenReturn(Collections.singletonList(entry));

        mockMvc.perform(post("/internal/api/v1/dictionaries:list")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                DictionaryQuery.builder().dataType("user_status").build())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.result[0].dataCode").value("1"));

        verify(dictionaryOperations).listDictionaries(any(DictionaryQuery.class));
    }

    @Test
    void areaTreeGetBuildsQueryFromParamsAndWrapsResult() throws Exception {
        when(areaOperations.areaTree(any(AreaQuery.class)))
                .thenReturn(Collections.singletonList(AreaTreeResult.builder().id(1L).build()));

        mockMvc.perform(get("/internal/api/v1/areas:tree").param("level", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.result[0].id").value(1));

        verify(areaOperations).areaTree(any(AreaQuery.class));
    }

    @Test
    void listAreasPostsBodyToOperation() throws Exception {
        when(areaOperations.listAreas(any(AreaQuery.class)))
                .thenReturn(Collections.singletonList(AreaResult.builder().id(2L).build()));

        mockMvc.perform(post("/internal/api/v1/areas:list")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                AreaQuery.builder().level(2).build())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result[0].id").value(2));
    }
}
