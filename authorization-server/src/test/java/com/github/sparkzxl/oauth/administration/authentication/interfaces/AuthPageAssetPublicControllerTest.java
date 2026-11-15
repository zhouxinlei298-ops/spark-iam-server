package com.github.sparkzxl.oauth.administration.authentication.interfaces;

import com.github.sparkzxl.web.annotation.ResponseResult;
import java.lang.reflect.Method;
import java.security.MessageDigest;
import com.github.sparkzxl.oauth.administration.authentication.application.service.AuthPageAssetSecurityService;
import com.github.sparkzxl.oauth.administration.authentication.application.service.TenantAuthPageApplicationService;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantAuthPageAsset;
import com.github.sparkzxl.oauth.administration.shared.application.port.CurrentTenantProvider;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 认证分页资源公开Controller测试。
 *
 * @author zhouxinlei
 * @since 2026-08-30
 */
class AuthPageAssetPublicControllerTest {
    private static final byte[] PNG = new byte[]{
            (byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a, 0, 0, 0, 0x0d
    };

    private static String sha256() throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(PNG);
        StringBuilder out = new StringBuilder();
        for (byte item : digest) out.append(String.format("%02x", item));
        return out.toString();
    }

    @Test
    void uploadUsesUnifiedResponseWhileAssetStaysRaw() throws Exception {
        AuthPageAssetSecurityService securityService = mock(AuthPageAssetSecurityService.class);
        AuthPageAssetPublicController controller = new AuthPageAssetPublicController(securityService,
                org.mockito.Mockito.mock(TenantAuthPageApplicationService.class),
                org.mockito.Mockito.mock(CurrentTenantProvider.class));
        Method upload = AuthPageAssetPublicController.class.getMethod("upload", String.class, org.springframework.web.multipart.MultipartFile.class);

        assertThat(upload.getAnnotation(ResponseResult.class)).isNotNull();
        assertThat(AuthPageAssetPublicController.class.getAnnotation(ResponseResult.class)).isNull();

        TenantAuthPageAsset asset = new TenantAuthPageAsset()
                .setMimeType("image/png")
                .setSha256(sha256())
                .setContent(PNG);
        when(securityService.publicAsset(1L)).thenReturn(asset);
        ResponseEntity<byte[]> response = controller.get(1L);

        assertThat(response.getHeaders().getContentType()).hasToString("image/png");
        assertThat(response.getHeaders().getFirst("X-Content-Type-Options")).isEqualTo("nosniff");
        assertThat(response.getHeaders().getFirst(HttpHeaders.CACHE_CONTROL)).contains("immutable");
        assertThat(response.getHeaders().getETag()).isEqualTo("\"" + sha256() + "\"");
        assertThat(response.getBody()).isEqualTo(PNG);
    }
}
