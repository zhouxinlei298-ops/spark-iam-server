package com.github.sparkzxl.oauth.administration.oauth.application.service;

import java.util.Arrays;
import java.util.Collections;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * CidrMatcher测试。
 *
 * @author zhouxinlei
 * @since 2026-07-26
 */
class CidrMatcherTest {

    @Test
    void matchesIpv4AndIpv6NetworksWithoutCrossFamilyMatches() {
        assertTrue(CidrMatcher.matchesAny("192.0.2.42", Collections.singletonList("192.0.2.0/24")));
        assertFalse(CidrMatcher.matchesAny("192.0.3.42", Collections.singletonList("192.0.2.0/24")));
        assertTrue(CidrMatcher.matchesAny("2001:db8::42", Collections.singletonList("2001:db8::/32")));
        assertFalse(CidrMatcher.matchesAny("192.0.2.42", Collections.singletonList("2001:db8::/32")));
    }
}
