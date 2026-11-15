package com.github.sparkzxl.integration.admin.http;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import com.github.sparkzxl.integration.admin.http.internal.HttpInvocationExecutor;
import com.github.sparkzxl.integration.admin.api.platform.dictionary.result.DictionaryEntryResult;
import com.github.sparkzxl.integration.admin.api.platform.dictionary.query.DictionaryQuery;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestOperations;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * HTTP字典管理操作测试。
 *
 * @author zhouxinlei
 * @since 2026-07-21
 */
@ExtendWith(MockitoExtension.class)
class HttpDictionaryAdministrationOperationsTest {

    @Mock
    private RestOperations restOperations;

    private HttpDictionaryAdministrationOperations operations;

    @BeforeEach
    void setUp() {
        HttpInvocationExecutor executor = new HttpInvocationExecutor(
                restOperations, new ObjectMapper(), "http://apollo.test");
        operations = new HttpDictionaryAdministrationOperations(executor);
    }

    @Test
    void listDictionariesPostsQueryToDictionariesList() {
        when(restOperations.exchange(any(URI.class), eq(HttpMethod.POST), any(HttpEntity.class), eq(String.class)))
                .thenReturn(envelope(Collections.singletonList(
                        Collections.singletonMap("dataCode", "u"))));

        List<DictionaryEntryResult> result = operations.listDictionaries(
                DictionaryQuery.builder().dataType("user_status").build());

        ArgumentCaptor<URI> uri = ArgumentCaptor.forClass(URI.class);
        verify(restOperations).exchange(uri.capture(), eq(HttpMethod.POST), any(HttpEntity.class), eq(String.class));
        assertThat(uri.getValue().toString()).endsWith("/internal/api/v1/dictionaries:list");
        assertThat(result).hasSize(1);
    }

    private ResponseEntity<String> envelope(Object payload) {
        try {
            Map<String, Object> body = new java.util.LinkedHashMap<>();
            body.put("code", 200);
            body.put("success", true);
            body.put("result", payload);
            return ResponseEntity.ok(new ObjectMapper().writeValueAsString(body));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
