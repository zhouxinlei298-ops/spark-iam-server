package com.github.sparkzxl.oauth.administration.platform.domain.model.oss;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 访问地址绝对化纯函数测试。
 *
 * @author zhouxinlei
 * @since 2026-12-14
 */
class OssAccessUrlTest {

    /**
     * 相对地址按 scheme + host 拼成绝对地址。
     */
    @Test
    void prependsSchemeAndHost() {
        assertThat(OssAccessUrl.absolute(
                "https", "console.example.com", "/api/bff/admin/platform/attachments/download?id=1"))
                .isEqualTo("https://console.example.com/api/bff/admin/platform/attachments/download?id=1");
        assertThat(OssAccessUrl.absolute("http", "localhost:3000", "api/bff/x"))
                .isEqualTo("http://localhost:3000/api/bff/x");
    }

    /**
     * 已绝对地址、空值与缺失 host 时保持原样。
     */
    @Test
    void keepsAbsoluteAndDegradesWithoutHost() {
        assertThat(OssAccessUrl.absolute("https", "console.example.com", "https://oss.example/x"))
                .isEqualTo("https://oss.example/x");
        assertThat(OssAccessUrl.absolute("https", "console.example.com", null)).isNull();
        assertThat(OssAccessUrl.absolute("https", "console.example.com", "")).isEmpty();
        assertThat(OssAccessUrl.absolute("https", "", "/api/bff/x")).isEqualTo("/api/bff/x");
        assertThat(OssAccessUrl.absolute("https", "bad host", "/api/bff/x")).isEqualTo("/api/bff/x");
    }

    /**
     * scheme 缺失时按 http。
     */
    @Test
    void defaultsToHttp() {
        assertThat(OssAccessUrl.absolute(null, "127.0.0.1:8701", "/api/bff/x"))
                .isEqualTo("http://127.0.0.1:8701/api/bff/x");
    }

    /**
     * 绝对地址判定。
     */
    @Test
    void detectsAbsolute() {
        assertThat(OssAccessUrl.isAbsolute("http://a/b")).isTrue();
        assertThat(OssAccessUrl.isAbsolute("https://a/b")).isTrue();
        assertThat(OssAccessUrl.isAbsolute("/api/bff/x")).isFalse();
        assertThat(OssAccessUrl.isAbsolute(null)).isFalse();
    }
}
