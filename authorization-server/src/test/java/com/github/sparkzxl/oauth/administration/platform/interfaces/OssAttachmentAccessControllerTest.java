package com.github.sparkzxl.oauth.administration.platform.interfaces;

import com.github.sparkzxl.oauth.administration.platform.application.service.FileOperateService;
import org.junit.jupiter.api.Test;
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
        MockHttpServletResponse response = new MockHttpServletResponse();
        new OssAttachmentAccessController(service).accessUrl(55L, response);
        assertThat(response.getHeader("Cache-Control")).isEqualTo("no-store");
        verify(service).accessUrl(55L);
    }
}
