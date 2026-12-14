package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.relay;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 接片 URL 构造与前缀规范化测试：后端只拼接部署前缀，不硬编码 {@code /api}。
 *
 * @author zhouxinlei
 * @since 2026-12-14
 */
class OssUploadRelayUrlBuilderTest {

    /**
     * 无前缀（直连后端形态）：输出后端契约路径。
     */
    @Test
    void buildsBackendRelativeUrlWithoutPrefix() {
        String url = OssUploadRelayUrlBuilder.buildPartUrl(null, "0123456789abcdef0123456789abcdef", 2);
        assertThat(url).startsWith(
                "/bff/admin/file_chunk/multipart/part?session=0123456789abcdef0123456789abcdef&part=2");
        assertThat(url).contains("&expires=").contains("&sig=");
    }

    /**
     * 部署前缀参与拼接：/api + 后端路径。
     */
    @Test
    void prependsDeploymentPrefix() {
        String url = OssUploadRelayUrlBuilder.buildPartUrl("/api", "0123456789abcdef0123456789abcdef", 1);
        assertThat(url).startsWith(
                "/api/bff/admin/file_chunk/multipart/part?session=0123456789abcdef0123456789abcdef&part=1");
    }

    /**
     * 空白前缀归一为空；首尾空白被裁剪。
     */
    @Test
    void normalizesBlankAndWhitespace() {
        assertThat(OssUploadRelayUrlBuilder.normalizePrefix(null)).isEmpty();
        assertThat(OssUploadRelayUrlBuilder.normalizePrefix("")).isEmpty();
        assertThat(OssUploadRelayUrlBuilder.normalizePrefix("   ")).isEmpty();
        assertThat(OssUploadRelayUrlBuilder.normalizePrefix(" /api ")).isEqualTo("/api");
    }

    /**
     * 非法前缀在启动期拒绝：不以 / 开头、以 / 结尾、含查询或重复斜杠。
     */
    @Test
    void rejectsIllegalPrefixes() {
        assertThatThrownBy(() -> OssUploadRelayUrlBuilder.normalizePrefix("api"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> OssUploadRelayUrlBuilder.normalizePrefix("/api/"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> OssUploadRelayUrlBuilder.normalizePrefix("/api?x=1"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> OssUploadRelayUrlBuilder.normalizePrefix("//api"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> OssUploadRelayUrlBuilder.normalizePrefix("/"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
