package com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter;

import com.github.sparkzxl.oauth.administration.principal.infrastructure.config.PublicAccountClientAddressProperties;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * <p>
 * 公共账号流程客户端地址解析器测试
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-27 09:40:00
 */
class PublicAccountClientAddressResolverTest {

    /**
     * 验证默认不信任代理 Header，只使用容器远端地址。
     */
    @Test
    void defaultConfigurationUsesRemoteAddressOnly() {
        MockHttpServletRequest request = request("10.0.0.8");
        request.addHeader("X-Forwarded-For", "203.0.113.9");

        assertThat(resolver(false, "X-Forwarded-For").resolve(request)).isEqualTo("10.0.0.8");
    }

    /**
     * 验证显式配置后只读取指定 Header 的第一个合法地址。
     */
    @Test
    void trustedConfigurationUsesFirstValidIpFromConfiguredHeader() {
        MockHttpServletRequest request = request("10.0.0.8");
        request.addHeader("X-Real-Ip", "203.0.113.9, 198.51.100.7");

        assertThat(resolver(true, "X-Real-Ip").resolve(request)).isEqualTo("198.51.100.7");
    }

    /**
     * 验证 Forwarded 协议值会去除 for 与端口并读取首个地址。
     */
    @Test
    void trustedConfigurationParsesForwardedProtocolValue() {
        MockHttpServletRequest request = request("10.0.0.8");
        request.addHeader("Forwarded", "for=203.0.113.9:443, for=198.51.100.7");

        assertThat(resolver(true, "Forwarded").resolve(request)).isEqualTo("198.51.100.7");
    }

    /**
     * 验证非法 IPv4、非法 IPv6 和缺失 Header 都回退到远端地址。
     */
    @Test
    void invalidOrMissingHeaderValuesFallBackToRemoteAddress() {
        PublicAccountClientAddressResolver resolver = resolver(true, "X-Real-Ip");

        MockHttpServletRequest invalidIpv4 = request("10.0.0.8");
        invalidIpv4.addHeader("X-Real-Ip", "999.0.113.9");
        assertThat(resolver.resolve(invalidIpv4)).isEqualTo("10.0.0.8");

        MockHttpServletRequest invalidIpv6 = request("10.0.0.9");
        invalidIpv6.addHeader("X-Real-Ip", "2001:db8::::1");
        assertThat(resolver.resolve(invalidIpv6)).isEqualTo("10.0.0.9");

        assertThat(resolver.resolve(request("10.0.0.10"))).isEqualTo("10.0.0.10");
    }

    /**
     * 验证合法 IPv6 地址可被可信 Header 使用。
     */
    @Test
    void trustedConfigurationAcceptsValidIpv6Address() {
        MockHttpServletRequest request = request("10.0.0.8");
        request.addHeader("X-Real-Ip", "2001:db8::1");

        assertThat(resolver(true, "X-Real-Ip").resolve(request)).isEqualTo("2001:db8::1");
    }

    /** 非代理直连不能通过伪造转发头切换限流身份。 */
    @Test
    void untrustedPeerCannotSupplyForwardedIdentity() {
        MockHttpServletRequest request = request("198.51.100.8");
        request.addHeader("X-Real-Ip", "203.0.113.9");
        assertThat(resolver(true, "X-Real-Ip").resolve(request)).isEqualTo("198.51.100.8");
    }

    /** 重复头与未登记代理均回退到 peer，不合并多个 caller 声明。 */
    @Test
    void duplicateHeaderAndMissingProxyAllowlistUsePeer() {
        MockHttpServletRequest request = request("10.0.0.8");
        request.addHeader("X-Real-Ip", "203.0.113.9");
        request.addHeader("X-Real-Ip", "198.51.100.7");
        assertThat(resolver(true, "X-Real-Ip").resolve(request)).isEqualTo("10.0.0.8");
        PublicAccountClientAddressProperties properties = new PublicAccountClientAddressProperties();
        properties.setEnabled(true);
        properties.setHeaderName("X-Real-Ip");
        assertThat(new PublicAccountClientAddressResolver(properties).resolve(request)).isEqualTo("10.0.0.8");
    }

    /**
     * 构建客户端地址解析器。
     *
     * @param enabled    是否信任 Header
     * @param headerName Header 名称
     * @return 客户端地址解析器
     */
    private static PublicAccountClientAddressResolver resolver(boolean enabled, String headerName) {
        PublicAccountClientAddressProperties properties = new PublicAccountClientAddressProperties();
        properties.setEnabled(enabled);
        properties.setHeaderName(headerName);
        properties.setTrustedProxyCidrs(java.util.Collections.singletonList("10.0.0.0/8"));
        return new PublicAccountClientAddressResolver(properties);
    }

    /**
     * 构建指定远端地址的请求。
     *
     * @param remoteAddr 容器远端地址
     * @return HTTP 请求
     */
    private static MockHttpServletRequest request(String remoteAddr) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr(remoteAddr);
        return request;
    }
}
