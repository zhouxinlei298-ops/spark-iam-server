package com.github.sparkzxl.oauth.administration.oauth.application.service;

import java.math.BigInteger;
import java.net.InetAddress;
import java.util.Collection;
import org.apache.commons.lang3.StringUtils;

/**
 * CIDR匹配器。
 *
 * @author zhouxinlei
 * @since 2026-07-26
 */
final class CidrMatcher {

    private CidrMatcher() {
    }

    static boolean matchesAny(String address, Collection<String> cidrs) {
        if (StringUtils.isBlank(address) || cidrs == null || cidrs.isEmpty()) {
            return false;
        }
        try {
            InetAddress candidate = InetAddress.getByName(address);
            for (String cidr : cidrs) {
                if (matches(candidate, cidr)) {
                    return true;
                }
            }
            return false;
        } catch (Exception exception) {
            return false;
        }
    }

    private static boolean matches(InetAddress candidate, String cidr) throws Exception {
        String[] parts = cidr.split("/", 2);
        if (parts.length != 2) {
            return false;
        }
        InetAddress network = InetAddress.getByName(parts[0]);
        if (network.getAddress().length != candidate.getAddress().length) {
            return false;
        }
        int prefix = Integer.parseInt(parts[1]);
        int bitLength = network.getAddress().length * Byte.SIZE;
        if (prefix < 0 || prefix > bitLength) {
            return false;
        }
        int hostBits = bitLength - prefix;
        BigInteger networkValue = new BigInteger(1, network.getAddress());
        BigInteger candidateValue = new BigInteger(1, candidate.getAddress());
        return hostBits == 0 || networkValue.shiftRight(hostBits).equals(candidateValue.shiftRight(hostBits));
    }
}
