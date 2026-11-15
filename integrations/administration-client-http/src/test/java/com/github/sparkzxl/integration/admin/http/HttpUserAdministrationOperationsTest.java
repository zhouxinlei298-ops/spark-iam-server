package com.github.sparkzxl.integration.admin.http;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import com.github.sparkzxl.integration.admin.http.internal.HttpInvocationExecutor;
import com.github.sparkzxl.integration.admin.api.principal.user.query.UserPageQuery;
import com.github.sparkzxl.integration.admin.api.principal.user.result.UserResult;
import com.github.sparkzxl.integration.admin.api.principal.user.command.UserSaveCommand;
import com.github.sparkzxl.integration.admin.api.shared.paging.PageResult;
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
 * HTTP用户管理Operations测试。
 *
 * @author zhouxinlei
 * @since 2026-07-21
 */
@ExtendWith(MockitoExtension.class)
class HttpUserAdministrationOperationsTest {

    @Mock
    private RestOperations restOperations;

    private HttpUserAdministrationOperations operations;

    @BeforeEach
    void setUp() {
        HttpInvocationExecutor executor = new HttpInvocationExecutor(
                restOperations, new ObjectMapper(), "http://apollo.test");
        operations = new HttpUserAdministrationOperations(executor);
    }

    @Test
    void pageUsersPostsToUsersPagePath() {
        Map<String, Object> page = new LinkedHashMap<>();
        page.put("records", Collections.singletonList(Collections.singletonMap("id", 5)));
        page.put("total", 1);
        page.put("current", 1);
        page.put("size", 10);
        when(restOperations.exchange(any(URI.class), eq(HttpMethod.POST), any(HttpEntity.class), eq(String.class)))
                .thenReturn(envelope(page));

        PageResult<UserResult> result = operations.pageUsers(UserPageQuery.builder().current(1).size(10).build());

        ArgumentCaptor<URI> uri = ArgumentCaptor.forClass(URI.class);
        verify(restOperations).exchange(uri.capture(), eq(HttpMethod.POST), any(HttpEntity.class), eq(String.class));
        assertThat(uri.getValue().toString()).endsWith("/internal/api/v1/users:page");
        assertThat(result.getRecords()).hasSize(1);
        assertThat(result.getTotal()).isEqualTo(1);
    }

    @Test
    void saveUserReturnsServerGeneratedId() {
        when(restOperations.exchange(any(URI.class), eq(HttpMethod.POST), any(HttpEntity.class), eq(String.class)))
                .thenReturn(envelope(42));

        Long id = operations.saveUser(UserSaveCommand.builder().username("alice").build()).getId();

        ArgumentCaptor<URI> uri = ArgumentCaptor.forClass(URI.class);
        verify(restOperations).exchange(uri.capture(), eq(HttpMethod.POST), any(HttpEntity.class), eq(String.class));
        assertThat(uri.getValue().toString()).endsWith("/internal/api/v1/users");
        assertThat(id).isEqualTo(42L);
    }

    @Test
    void getUserByIdIssuesGetToByIdPath() {
        when(restOperations.exchange(any(URI.class), eq(HttpMethod.GET), any(HttpEntity.class), eq(String.class)))
                .thenReturn(envelope(Collections.singletonMap("id", 7)));

        UserResult result = operations.getUserById(7L);

        ArgumentCaptor<URI> uri = ArgumentCaptor.forClass(URI.class);
        verify(restOperations).exchange(uri.capture(), eq(HttpMethod.GET), any(HttpEntity.class), eq(String.class));
        assertThat(uri.getValue().toString()).endsWith("/internal/api/v1/users/7");
        assertThat(result.getId()).isEqualTo(7L);
    }

    private ResponseEntity<String> envelope(Object payload) {
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("code", 200);
            body.put("success", true);
            body.put("result", payload);
            return ResponseEntity.ok(new ObjectMapper().writeValueAsString(body));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
