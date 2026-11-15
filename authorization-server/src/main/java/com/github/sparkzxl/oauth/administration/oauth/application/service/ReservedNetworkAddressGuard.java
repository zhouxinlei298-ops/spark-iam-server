package com.github.sparkzxl.oauth.administration.oauth.application.service;

import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.UnknownHostException;

/**
 * ReservedNetwork地址防护。
 *
 * @author zhouxinlei
 * @since 2026-07-26
 */
final class ReservedNetworkAddressGuard {

    private static final int CGNAT_FIRST_OCTET = 100;
    private static final int CGNAT_SECOND_MIN = 64;
    private static final int CGNAT_SECOND_MAX = 127;

    private ReservedNetworkAddressGuard() {
    }

    /**
     * 解析sTo公开Only。
     *
     * @param host host参数
     * @return 是否成功
     */
    static boolean resolvesToPublicOnly(String host) {
        if (host == null || host.trim().isEmpty()) {
            return false;
        }
        InetAddress[] addresses;
        try {
            addresses = InetAddress.getAllByName(host.trim());
        } catch (UnknownHostException ex) {
            return false;
        }
        if (addresses.length == 0) {
            return false;
        }
        for (InetAddress address : addresses) {
            if (isDisallowed(address)) {
                return false;
            }
        }
        return true;
    }

    private static boolean isDisallowed(InetAddress address) {
        if (address == null) {
            return true;
        }
        if (address.isAnyLocalAddress() || address.isLoopbackAddress()
                || address.isLinkLocalAddress() || address.isSiteLocalAddress()
                || address.isMulticastAddress()) {
            return true;
        }
        if (address instanceof Inet4Address) {
            return isDisallowedIpv4((Inet4Address) address);
        }
        if (address instanceof Inet6Address) {
            return isDisallowedIpv6((Inet6Address) address);
        }
        return true;
    }

    private static boolean isDisallowedIpv4(Inet4Address address) {
        byte[] octets = address.getAddress();
        int first = octets[0] & 0xFF;
        int second = octets[1] & 0xFF;
        // 0.0.0.0/8 “本网络”
        if (first == 0) {
            return true;
        }
        // 100.64.0.0/10 CGNAT（运营商级 NAT）——JDK 不将其视为站内地址
        if (first == CGNAT_FIRST_OCTET && second >= CGNAT_SECOND_MIN && second <= CGNAT_SECOND_MAX) {
            return true;
        }
        // 192.0.2.0/24, 198.51.100.0/24, 203.0.113.0/24 文档示例网段
        if (first == 192 && second == 0 && (octets[2] & 0xFF) == 2) {
            return true;
        }
        if (first == 198 && second == 51 && (octets[2] & 0xFF) == 100) {
            return true;
        }
        if (first == 203 && second == 0 && (octets[2] & 0xFF) == 113) {
            return true;
        }
        // 240.0.0.0/4 为未来使用保留
        return first >= 240;
    }

    private static boolean isDisallowedIpv6(Inet6Address address) {
        byte[] octets = address.getAddress();
        int first = octets[0] & 0xFF;
        // IPv6 ULA fc00::/7（fc 与 fd）
        if ((first & 0xFE) == 0xFC) {
            return true;
        }
        // IPv4 映射地址 ::ffff:0:0/96——按 IPv4 规则重新判断内嵌 IPv4
        for (int i = 0; i < 10; i++) {
            if (octets[i] != 0) {
                return false;
            }
        }
        if (octets[10] == (byte) 0xFF && octets[11] == (byte) 0xFF) {
            try {
                Inet4Address mapped = (Inet4Address) InetAddress.getByAddress(
                        new byte[]{octets[12], octets[13], octets[14], octets[15]});
                return isDisallowedIpv4(mapped);
            } catch (Exception ignored) {
                return true;
            }
        }
        return false;
    }
}
