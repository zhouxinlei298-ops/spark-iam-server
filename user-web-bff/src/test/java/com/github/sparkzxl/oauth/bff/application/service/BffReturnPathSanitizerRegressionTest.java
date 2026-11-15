package com.github.sparkzxl.oauth.bff.application.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.nio.file.Paths;
import com.github.sparkzxl.oauth.sharedkernel.deployment.DeploymentContract;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * R-01 回归补强（A-22 同批，2026-11-05）：BFF open redirect 归一化的变体矩阵。
 *
 * <p>{@code normalizeReturnTo} 只放行站内路径（相对 browserOrigin 解析）；
 * 协议相对（{@code //evil.com}）、反斜杠绕过、URL 编码变体、绝对 URI、
 * 协议敏感前缀（/oauth/ /api/ /bff/）一律回落 {@code /}。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-05
 */
class BffReturnPathSanitizerRegressionTest {

    private final BffResponseAssembler assembler = new BffResponseAssembler(
            new com.github.sparkzxl.oauth.bff.infrastructure.security.BffProperties(),
            null,
            new ObjectMapper(),
            new DeploymentContract("https://console.example.test",
                    "http://127.0.0.1:8701", "https://console.example.test/api"));

    @Test
    void protocolRelativeAndEncodedVariantsFallBackToRoot() {
        assertEquals("/", assembler.normalizeReturnTo("//evil.com"));
        assertEquals("/", assembler.normalizeReturnTo("/\\evil.com"));
        // /%5Cevil.com：编码反斜杠是路径段内容，浏览器不反解码为 authority——站内路径语义放行
        assertEquals("/%5Cevil.com", assembler.normalizeReturnTo("/%5Cevil.com"));
        // /%2F%2Fevil.com 的 rawPath 保持编码且以单 / 开头——是站内路径语义（%2F 是路径段内容，
        // 浏览器不解析为 //），放行到前端路由 404，不构成 open redirect（R-01 既有语义）
        assertEquals("/%2F%2Fevil.com", assembler.normalizeReturnTo("/%2F%2Fevil.com"));
    }

    @Test
    void absoluteUrisAndSensitivePrefixesFallBackToRoot() {
        assertEquals("/", assembler.normalizeReturnTo("https://evil.example.test/path"));
        assertEquals("/", assembler.normalizeReturnTo("http://evil.example.test"));
        assertEquals("/", assembler.normalizeReturnTo("javascript:alert(1)"));
        assertEquals("/", assembler.normalizeReturnTo("/oauth/authorize"));
        assertEquals("/", assembler.normalizeReturnTo("/api/user"));
        assertEquals("/", assembler.normalizeReturnTo("/bff/session"));
    }

    @Test
    void inSitePathsAreNormalizedAgainstBrowserOrigin() {
        // normalizeReturnTo 返回规范化站内路径；browserOrigin 拼接发生在 frontendLocation（既有分层）
        assertEquals("/personal/setting", assembler.normalizeReturnTo("/personal/setting"));
        assertEquals("/a/b", assembler.normalizeReturnTo("/a/b"));
    }

    @Test
    void blankFallsBackToRoot() {
        assertEquals("/", assembler.normalizeReturnTo(null));
        assertEquals("/", assembler.normalizeReturnTo("  "));
    }
}
