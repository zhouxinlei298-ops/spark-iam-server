package org.apollo.integration.admin.http;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.apollo.integration.admin.http.internal.HttpInvocationExecutor;
import org.apollo.oauth.administration.api.platform.AreaQuery;
import org.apollo.oauth.administration.api.platform.AreaResult;
import org.apollo.oauth.administration.api.platform.AreaTreeResult;
import org.apollo.oauth.administration.api.platform.DictionaryEntryResult;
import org.apollo.oauth.administration.api.platform.DictionaryQuery;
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
 * HTTP平台管理Operations测试。
 *
 * @author zhouxinlei
 * @since 2026-07-21
 */
@ExtendWith(MockitoExtension.class)
class HttpPlatformAdministrationOperationsTest {

    @Mock
    private RestOperations restOperations;

    private HttpPlatformAdministrationOperations operations;

    @BeforeEach
    void setUp() {
        HttpInvocationExecutor executor = new HttpInvocationExecutor(
                restOperations, new ObjectMapper(), "http://apollo.test");
        operations = new HttpPlatformAdministrationOperations(executor);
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
        assertThat(uri.getValue().toString()).endsWith("/admin/api/v1/dictionaries:list");
        assertThat(result).hasSize(1);
    }

    @Test
    void listAreasPostsToAreasList() {
        when(restOperations.exchange(any(URI.class), eq(HttpMethod.POST), any(HttpEntity.class), eq(String.class)))
                .thenReturn(envelope(Collections.singletonList(
                        Collections.singletonMap("id", 1))));

        List<AreaResult> result = operations.listAreas(AreaQuery.builder().level(2).build());

        ArgumentCaptor<URI> uri = ArgumentCaptor.forClass(URI.class);
        verify(restOperations).exchange(uri.capture(), eq(HttpMethod.POST), any(HttpEntity.class), eq(String.class));
        assertThat(uri.getValue().toString()).endsWith("/admin/api/v1/areas:list");
        assertThat(result).hasSize(1);
    }

    @Test
    void areaTreeIssuesGetToTreePath() {
        when(restOperations.exchange(any(URI.class), eq(HttpMethod.GET), any(HttpEntity.class), eq(String.class)))
                .thenReturn(envelope(Collections.singletonList(
                        Collections.singletonMap("id", 1))));

        List<AreaTreeResult> result = operations.areaTree(AreaQuery.builder().level(1).build());

        ArgumentCaptor<URI> uri = ArgumentCaptor.forClass(URI.class);
        verify(restOperations).exchange(uri.capture(), eq(HttpMethod.GET), any(HttpEntity.class), eq(String.class));
        assertThat(uri.getValue().toString()).contains("/admin/api/v1/areas:tree");
        assertThat(uri.getValue().toString()).contains("level=1");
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
