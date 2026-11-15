package com.github.sparkzxl.oauth.administration.platform.infrastructure.datasource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.config.DatasourceSecurityProperties;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 数据源目标安全策略单元测试（A-04）。
 *
 * @author zhouxinlei
 * @since 2026-11-05
 */
class ConfiguredDatasourceTargetPolicyTest {

    private ConfiguredDatasourceTargetPolicy policy(String... cidrs) {
        DatasourceSecurityProperties properties = new DatasourceSecurityProperties();
        properties.setAllowedCidrs(new ArrayList<>(Arrays.asList(cidrs)));
        return new ConfiguredDatasourceTargetPolicy(properties);
    }

    @Test
    void rejectsLoopbackAddress() {
        assertThrowsWithMessage(() -> policy().assertConnectable("127.0.0.1"), "不被允许");
        assertThrowsWithMessage(() -> policy().assertConnectable("localhost"), "不被允许");
    }

    @Test
    void rejectsPrivateAndLinkLocalAddressesByDefault() {
        assertThrowsWithMessage(() -> policy().assertConnectable("10.1.2.3"), "不被允许");
        assertThrowsWithMessage(() -> policy().assertConnectable("192.168.1.10"), "不被允许");
        assertThrowsWithMessage(() -> policy().assertConnectable("172.16.0.9"), "不被允许");
        assertThrowsWithMessage(() -> policy().assertConnectable("169.254.169.254"), "不被允许");
        assertThrowsWithMessage(() -> policy().assertConnectable("0.0.0.0"), "不被允许");
    }

    @Test
    void allowsAddressRegisteredInCidrAllowlist() {
        assertDoesNotThrow(() -> policy("10.0.0.0/8").assertConnectable("10.1.2.3"));
        assertDoesNotThrow(() -> policy("192.168.0.0/16").assertConnectable("192.168.1.10"));
    }

    @Test
    void cidrMismatchStillRejected() {
        assertThrowsWithMessage(() -> policy("10.0.0.0/8").assertConnectable("192.168.1.10"), "不被允许");
    }

    @Test
    void allowsPublicAddress() {
        assertDoesNotThrow(() -> policy().assertConnectable("8.8.8.8"));
    }

    @Test
    void rejectsUnresolvableHost() {
        assertThrowsWithMessage(() -> policy().assertConnectable("this-host-does-not-exist.invalid"), "无法解析");
        assertThrowsWithMessage(() -> policy().assertConnectable("  "), "不能为空");
    }

    @Test
    void rejectsDatabaseNameWithUrlSemanticsCharacters() {
        assertThrowsWithMessage(() -> policy().validateTarget("8.8.8.8", "db?allowLoadLocalInfile=true"), "非法字符");
        assertThrowsWithMessage(() -> policy().validateTarget("8.8.8.8", "db;statement"), "非法字符");
        assertThrowsWithMessage(() -> policy().validateTarget("8.8.8.8", "db#fragment"), "非法字符");
        assertThrowsWithMessage(() -> policy().validateTarget("8.8.8.8", "a/b"), "非法字符");
        assertThrowsWithMessage(() -> policy().validateTarget("8.8.8.8", "a\\b"), "非法字符");
        assertThrowsWithMessage(() -> policy().validateTarget("8.8.8.8", "db\u0007name"), "非法字符");
    }

    @Test
    void allowsPlainDatabaseName() {
        assertDoesNotThrow(() -> policy().validateTarget("8.8.8.8", "apollo_business_01"));
    }

    private void assertThrowsWithMessage(Runnable action, String expectedPart) {
        Exception exception = assertThrows(RuntimeException.class, action::run);
        assertTrue(String.valueOf(exception.getMessage()).contains(expectedPart),
                "异常应包含「" + expectedPart + "」: " + exception.getMessage());
    }
}
