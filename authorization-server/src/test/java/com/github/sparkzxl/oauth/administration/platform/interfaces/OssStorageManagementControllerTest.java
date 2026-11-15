package com.github.sparkzxl.oauth.administration.platform.interfaces;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.core.base.result.R;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssStorageConfigSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssStorageConfigVO;
import com.github.sparkzxl.oauth.administration.platform.application.service.OssBucketManagementService;
import com.github.sparkzxl.oauth.administration.platform.application.service.OssStorageManagementService;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationGuardPort;
import com.github.sparkzxl.oauth.bootstrap.support.advice.OssStorageManagementExceptionAdvice;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RequestMapping;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 管理路由、响应脱密及错误状态契约。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
class OssStorageManagementControllerTest {
    @Test
    void managementRoutesFollowPlatformAdministrationConventions() {
        assertThat(OssStorageManagementController.class.getAnnotation(RequestMapping.class).value())
                .containsExactly("/admin/platform/oss-storage-config");
        assertThat(OssPurposeBindingController.class.getAnnotation(RequestMapping.class).value())
                .containsExactly("/admin/platform/oss-purpose-binding");
        assertThat(OssPublicationTargetController.class.getAnnotation(RequestMapping.class).value())
                .containsExactly("/admin/platform/oss-publication-target");
    }

    @Test
    void requestCredentialsAreWriteOnly() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        OssStorageConfigSaveDTO request =
                mapper.readValue(
                        "{\"accessKey\":\"access-test\",\"secretKey\":\"secret-test\"}",
                        OssStorageConfigSaveDTO.class);
        assertThat(request.command().getSecretKey()).isEqualTo("secret-test");
        String json = mapper.writeValueAsString(request);
        assertThat(json).doesNotContain("accessKey", "secretKey", "secret-test");
    }

    @Test
    void pageDoesNotExposeSecretReference() throws Exception {
        OssStorageManagementService service = mock(OssStorageManagementService.class);
        when(service.page(any(), any()))
                .thenAnswer(
                        call -> {
                            Page<OssStorageConfigVO> page = call.getArgument(0);
                            page.setRecords(
                                    Collections.singletonList(
                                            new OssStorageConfigVO()
                                                    .setId("1")
                                                    .setCredentialsConfigured(true)));
                            return page;
                        });
        Page<OssStorageConfigVO> result =
                new OssStorageManagementController(service, mock(OssBucketManagementService.class), noOpGuard())
                        .ossStorageConfigPage(1, 10, null);
        String json = new ObjectMapper().writeValueAsString(result);
        assertThat(json)
                .doesNotContain("secretRef", "credentialsConfigured\":null")
                .contains("credentialsConfigured");
    }

    @Test
    void onlyRouteSpecificPermissionDenialRemainsInOssStorageAdvice() {
        OssStorageManagementExceptionAdvice advice = new OssStorageManagementExceptionAdvice();
        ResponseEntity<?> response = advice.denied(new SecurityException());
        assertThat(response.getStatusCodeValue()).isEqualTo(403);
        R<?> body = (R<?>) response.getBody();
        assertThat(body.getCode()).isEqualTo(403);
        assertThat(body.getMessage()).isEqualTo("无权管理平台OSS配置");
        List<Class<?>> handledTypes = Arrays.stream(
                        OssStorageManagementExceptionAdvice.class.getDeclaredMethods())
                .filter(method -> method.isAnnotationPresent(ExceptionHandler.class))
                .flatMap(method ->
                        Arrays.stream(method.getAnnotation(ExceptionHandler.class).value()))
                .collect(Collectors.toList());
        assertThat(handledTypes).containsExactly(SecurityException.class);
    }
    private static SensitiveOperationGuardPort noOpGuard() {
        return new SensitiveOperationGuardPort() {
            @Override
            public com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationExecutionTicket
                    requireExecutionPermission(String operationType, String operationReference,
                                               java.util.Map<String, String> params) {
                return new com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationExecutionTicket(
                        operationType, operationReference, "tenant", "subject", "client", "v1");
            }

            @Override
            public void reportExecution(
                    com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationExecutionTicket ticket,
                    boolean succeeded) {
            }
        };
    }
}
