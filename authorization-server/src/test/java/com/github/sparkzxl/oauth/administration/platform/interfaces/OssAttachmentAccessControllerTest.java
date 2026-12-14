package com.github.sparkzxl.oauth.administration.platform.interfaces;

import com.github.sparkzxl.oauth.administration.platform.application.service.FileOperateService;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.bind.annotation.RequestMapping;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

/**
 * 附件读取路由及临时地址禁止缓存契约。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
class OssAttachmentAccessControllerTest {
    @Test
    void routeUsesAdministrationBoundaryAndTemporaryResponseIsNotCached() {
        assertThat(OssAttachmentAccessController.class.getAnnotation(RequestMapping.class).value())
                .containsExactly("/admin/platform/attachments");
        FileOperateService service = mock(FileOperateService.class);
        when(service.accessUrl(55L)).thenReturn(new com.github.sparkzxl.oauth.administration.platform
                .application.model.OssAttachmentAccessVO());
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Host", "console.example.com");
        com.github.sparkzxl.oauth.sharedkernel.deployment.DeploymentContract contract =
                new com.github.sparkzxl.oauth.sharedkernel.deployment.DeploymentContract(
                        "http://localhost:3000", "http://127.0.0.1:8701", "http://localhost:3000/api");
        new OssAttachmentAccessController(service, contract).accessUrl(55L, request, response);
        assertThat(response.getHeader("Cache-Control")).isEqualTo("no-store");
        verify(service).accessUrl(55L);
    }
}
