package com.github.sparkzxl.oauth.administration.platform.interfaces;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Collections;
import com.github.sparkzxl.integration.admin.api.platform.protection.query.ProtectedFieldRevealAuditQuery;
import com.github.sparkzxl.integration.admin.api.platform.protection.result.ProtectedFieldRevealAuditResult;
import com.github.sparkzxl.integration.admin.api.shared.paging.PageResult;
import com.github.sparkzxl.oauth.administration.platform.application.service.ProtectedFieldRevealAuditQueryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 保护字段揭示审计Controller测试。
 *
 * @author zhouxinlei
 * @since 2026-09-27
 */
class ProtectedFieldRevealAuditControllerTest {

    private ProtectedFieldRevealAuditQueryService queryService;
    private ProtectedFieldRevealAuditController controller;

    @BeforeEach
    void setUp() {
        queryService = mock(ProtectedFieldRevealAuditQueryService.class);
        controller = new ProtectedFieldRevealAuditController(queryService);
    }

    @Test
    void delegatesPageQueryToAdministrationOperations() {
        com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedFieldRevealAuditResult record = com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedFieldRevealAuditResult.builder()
                .id(9L)
                .tenantId("tenant-a")
                .gatewayCaller("apollo-auth-server")
                .requesterCaller("support-client")
                .ownerType("USER")
                .ownerCount(1)
                .fieldCodes(Arrays.asList("PHONE"))
                .purpose("SEND_NOTIFICATION")
                .reasonHash("reason-hash")
                .correlationId("correlation-1")
                .resultCode("OK")
                .stage("RESULT")
                .build();
        com.github.sparkzxl.oauth.administration.platform.application.model.PageResult<com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedFieldRevealAuditResult> page = com.github.sparkzxl.oauth.administration.platform.application.model.PageResult.of(
                Collections.singletonList(record), 1L, 1L, 20L);
        when(queryService.page(any(com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedFieldRevealAuditQuery.class))).thenReturn(page);

        PageResult<ProtectedFieldRevealAuditResult> result = controller.page(
                ProtectedFieldRevealAuditQuery.builder().current(1).size(20).tenantId("tenant-b").build());

        assertThat(result).isEqualTo(com.github.sparkzxl.oauth.administration.platform.interfaces.support.ProtectedFieldRevealContractMapper.toContract(page));
        verify(queryService).page(any(com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedFieldRevealAuditQuery.class));
    }

    @Test
    void exposesOnlyTheReadonlyPageOperation() {
        Method[] methods = ProtectedFieldRevealAuditController.class.getDeclaredMethods();
        java.util.List<Method> postMethods = Arrays.stream(methods)
                .filter(method -> method.isAnnotationPresent(PostMapping.class))
                .collect(java.util.stream.Collectors.toList());
        assertThat(postMethods).hasSize(1);
        Method pageMethod = postMethods.get(0);
        PostMapping mapping = pageMethod.getAnnotation(PostMapping.class);
        assertThat(mapping.value()).containsExactly("/page");
        assertThat(pageMethod.getName()).isEqualTo("page");
        assertThat(Arrays.stream(methods).noneMatch(method -> method.isAnnotationPresent(DeleteMapping.class)))
                .isTrue();
        assertThat(Arrays.stream(methods).noneMatch(method -> method.isAnnotationPresent(PutMapping.class)))
                .isTrue();
        assertThat(Arrays.stream(methods).noneMatch(method -> method.isAnnotationPresent(PatchMapping.class)))
                .isTrue();
        RequestMapping classMapping = ProtectedFieldRevealAuditController.class.getAnnotation(RequestMapping.class);
        assertThat(classMapping.value()).containsExactly("/admin/protection/reveal-audit");
    }
}
