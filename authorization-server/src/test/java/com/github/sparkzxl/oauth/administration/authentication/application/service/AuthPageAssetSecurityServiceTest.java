package com.github.sparkzxl.oauth.administration.authentication.application.service;

import com.github.sparkzxl.core.context.RequestLocalContextHolder;
import java.security.MessageDigest;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantAuthPageAssetRepository;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantAuthPageAsset;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.security.RequestContextCurrentTenantProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * 认证分页资源安全服务测试。
 *
 * @author zhouxinlei
 * @since 2026-08-30
 */
@ExtendWith(MockitoExtension.class)
class AuthPageAssetSecurityServiceTest {
    private static final byte[] PNG = new byte[]{
            (byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a, 0, 0, 0, 0x0d
    };

    @Mock
    private TenantAuthPageAssetRepository repository;

    static String sha256(byte[] value) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(value);
        StringBuilder out = new StringBuilder();
        for (byte item : digest) out.append(String.format("%02x", item));
        return out.toString();
    }

    @BeforeEach
    void setUp() {
        RequestLocalContextHolder.setTenantId("tenant-a");
    }

    @AfterEach
    void tearDown() {
        RequestLocalContextHolder.remove();
    }

    @Test
    void uploadStoresMimeTypeSizeHashAndTenantOwnership() {
        when(repository.save(any(TenantAuthPageAsset.class))).thenAnswer(invocation -> {
            TenantAuthPageAsset asset = invocation.getArgument(0);
            asset.setId(1L);
            return true;
        });

        TenantAuthPageAsset result = new AuthPageAssetSecurityService(repository, new RequestContextCurrentTenantProvider())
                .upload("LOGO", new MockMultipartFile("file", "logo.png", "image/png", PNG));

        assertThat(result.getTenantId()).isEqualTo("tenant-a");
        assertThat(result.getMimeType()).isEqualTo("image/png");
        assertThat(result.getContentLength()).isEqualTo(PNG.length);
        assertThat(result.getSha256()).hasSize(64);
    }

    @Test
    void uploadRejectsSvgEvenWhenMimeIsForged() {
        AuthPageAssetSecurityService service =
                new AuthPageAssetSecurityService(repository, new RequestContextCurrentTenantProvider());
        assertThatThrownBy(() -> service.upload("LOGO",
                new MockMultipartFile("file", "logo.svg", "image/svg+xml", "<svg/>".getBytes())))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.upload("LOGO",
                new MockMultipartFile("file", "logo.png", "image/png", "<script/>".getBytes())))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void publicAssetChecksStoredHash() {
        TenantAuthPageAsset asset = new TenantAuthPageAsset()
                .setTenantId("tenant-a").setAssetType("LOGO").setMimeType("image/png")
                .setContentLength((long) PNG.length).setSha256("0").setContent(PNG);
        when(repository.getById(1L)).thenReturn(asset);

        assertThatThrownBy(() -> new AuthPageAssetSecurityService(repository,
                new RequestContextCurrentTenantProvider()).publicAsset(1L))
                .isInstanceOf(IllegalStateException.class);
    }
}
