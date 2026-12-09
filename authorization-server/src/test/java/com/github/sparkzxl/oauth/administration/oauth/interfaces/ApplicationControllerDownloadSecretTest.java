package com.github.sparkzxl.oauth.administration.oauth.interfaces;

import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationSecretDownloadResult;
import com.github.sparkzxl.oauth.administration.oauth.application.service.ApplicationClientSecretService;
import com.github.sparkzxl.oauth.administration.oauth.application.service.ApplicationService;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationGuardPort;
import java.nio.charset.StandardCharsets;
import javax.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.annotation.AnnotationUtils;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

/**
 * 应用当前密钥下载端点测试：附件契约、与 AUW 一致的文件名、不记录请求日志（ADR-0018）。
 *
 * @author zhouxinlei
 * @since 2026-12-09
 */
@ExtendWith(MockitoExtension.class)
class ApplicationControllerDownloadSecretTest {

    @Mock
    private ApplicationService applicationService;
    @Mock
    private ApplicationClientSecretService applicationClientSecretService;
    @Mock
    private SensitiveOperationGuardPort sensitiveOperationGuard;

    private ApplicationController controller;

    @BeforeEach
    void setUp() {
        controller = new ApplicationController(applicationService, applicationClientSecretService,
                sensitiveOperationGuard);
    }

    @Test
    void downloadSecretIsMappedUnderTheApplicationBasePathWithoutRequestLogging() throws Exception {
        java.lang.reflect.Method method = ApplicationController.class.getMethod("downloadSecret", String.class,
                HttpServletResponse.class);

        GetMapping mapping = method.getAnnotation(GetMapping.class);
        assertThat(mapping.value()).containsExactly("/downloadSecret");
        // 不得声明 produces：附件类型由方法内写入响应；声明为二进制流会让校验失败时的 JSON 错误信封
        // 也只能按二进制流协商而写不出来，前端只能看到泛化的「请求失败」，拿不到「请轮换」的提示。
        assertThat(mapping.produces()).isEmpty();
        assertThat(ApplicationController.class.getAnnotation(RequestMapping.class).value())
                .containsExactly("/admin/application");
        // 响应体是密钥明文：端点不得开启请求日志（与社交供应商 secret 写入端点的 R-03 守卫同源）。
        assertThat(AnnotationUtils.findAnnotation(method, HttpRequestLog.class)).isNull();
    }

    @Test
    void downloadSecretStreamsTheAttachmentWithTheContractFileName() throws Exception {
        byte[] content = "appId=server-app\nclientSecret=current\n".getBytes(StandardCharsets.UTF_8);
        when(applicationClientSecretService.downloadCurrentSecret("server-app"))
                .thenReturn(new ApplicationSecretDownloadResult("client-secret-server-app.txt", content));
        MockHttpServletResponse response = new MockHttpServletResponse();

        controller.downloadSecret("server-app", response);

        assertThat(response.getContentType()).isEqualTo(MediaType.APPLICATION_OCTET_STREAM_VALUE);
        assertThat(response.getHeader(HttpHeaders.CONTENT_DISPOSITION))
                .isEqualTo("attachment; filename=client-secret-server-app.txt");
        assertThat(response.getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("no-store");
        assertThat(response.getContentLength()).isEqualTo(content.length);
        assertThat(response.getContentAsByteArray()).isEqualTo(content);
    }

    @Test
    void downloadSecretFailsBeforeWritingAnyBodyWhenTheServiceRejects() {
        // 无可用明文（存量脱节、非服务端应用、越权）：异常透给统一错误信封，不得落下空文件或半个附件。
        when(applicationClientSecretService.downloadCurrentSecret("server-app"))
                .thenThrow(new IllegalStateException("当前没有可下载的有效密钥明文"));
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertThrows(IllegalStateException.class, () -> controller.downloadSecret("server-app", response));

        assertThat(response.getContentAsByteArray()).isEmpty();
        assertThat(response.getContentType()).isNull();
        assertThat(response.getHeader(HttpHeaders.CONTENT_DISPOSITION)).isNull();
    }
}
