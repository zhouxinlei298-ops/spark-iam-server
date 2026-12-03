package com.github.sparkzxl.oauth.administration.platform.infrastructure.datasource;

import java.util.ArrayList;
import java.util.Arrays;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.config.DatasourceSecurityProperties;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 数据源目标安全策略单元测试（A-04；2026-12-03 反向移植 uc 信任集用例）。
 *
 * <p>信任地址=主数据源地址（MockEnvironment 法抄 uc 同名测试）：主库同址放行
 * （含回环形态）、异址私网拒绝、公网放行、cidrs 补充放行、空信任集 fail-closed、
 * 畸形 cidr 不放行；既有拒绝矩阵（回环/私网/链路本地/元数据/通配、CIDR 登记、
 * 无法解析、databaseName 字符集）保持锁定。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-05
 */
class ConfiguredDatasourceTargetPolicyTest {

    private final MockEnvironment environment = new MockEnvironment();

    private ConfiguredDatasourceTargetPolicy policy() {
        return new ConfiguredDatasourceTargetPolicy(new DatasourceSecurityProperties(), environment);
    }

    private ConfiguredDatasourceTargetPolicy policy(String... cidrs) {
        DatasourceSecurityProperties properties = new DatasourceSecurityProperties();
        properties.setAllowedCidrs(new ArrayList<>(Arrays.asList(cidrs)));
        return new ConfiguredDatasourceTargetPolicy(properties, environment);
    }

    private void setPrimaryUrl(String url) {
        environment.setProperty("spring.datasource.url", url);
    }

    @Test
    void allowsTargetAtPrimaryDatasourceAddress() {
        // 2026-12-03 反向移植 uc 用户裁决：动态数据源目标与主库同一数据库地址 → 自动放行，无需登记
        setPrimaryUrl("jdbc:mysql://172.16.200.248:3306/apollo_dev_iam?useSSL=false");
        assertDoesNotThrow(() -> policy().assertConnectable("172.16.200.248"));
    }

    @Test
    void allowsLoopbackWhenPrimaryIsLoopback() {
        // 本地演练形态：主库 127.0.0.1 → 回环目标放行（同 uc 模板口径；
        // 注意 localhost 在多栈机器解析出 ::1，与仅含 IPv4 的信任集不匹配，不在此断言）
        setPrimaryUrl("jdbc:mysql://127.0.0.1:3306/apollo_dev_iam");
        assertDoesNotThrow(() -> policy().assertConnectable("127.0.0.1"));
    }

    @Test
    void rejectsPrivateAddressOtherThanPrimary() {
        setPrimaryUrl("jdbc:mysql://172.16.200.248:3306/apollo_dev_iam");
        assertThrowsWithMessage(() -> policy().assertConnectable("10.1.2.3"), "主数据源同一数据库地址");
        assertThrowsWithMessage(() -> policy().assertConnectable("192.168.1.10"), "不被允许");
        assertThrowsWithMessage(() -> policy().assertConnectable("172.16.0.9"), "不被允许");
    }

    @Test
    void rejectsLoopbackWhenPrimaryIsElsewhere() {
        setPrimaryUrl("jdbc:mysql://172.16.200.248:3306/apollo_dev_iam");
        assertThrowsWithMessage(() -> policy().assertConnectable("127.0.0.1"), "不被允许");
    }

    @Test
    void rejectsLinkLocalIncludingCloudMetadata() {
        setPrimaryUrl("jdbc:mysql://172.16.200.248:3306/apollo_dev_iam");
        assertThrowsWithMessage(() -> policy().assertConnectable("169.254.169.254"), "不被允许");
        assertThrowsWithMessage(() -> policy().assertConnectable("0.0.0.0"), "不被允许");
    }

    @Test
    void rejectsLoopbackAndPrivateAddressesWhenNoPrimaryConfigured() {
        // 空信任集 fail-closed：未配置主数据源 URL 时私网/回环一律拒绝（既有矩阵语义保持）
        assertThrowsWithMessage(() -> policy().assertConnectable("127.0.0.1"), "不被允许");
        assertThrowsWithMessage(() -> policy().assertConnectable("localhost"), "不被允许");
        assertThrowsWithMessage(() -> policy().assertConnectable("10.1.2.3"), "不被允许");
        assertThrowsWithMessage(() -> policy().assertConnectable("192.168.1.10"), "不被允许");
        assertThrowsWithMessage(() -> policy().assertConnectable("172.16.0.9"), "不被允许");
        assertThrowsWithMessage(() -> policy().assertConnectable("169.254.169.254"), "不被允许");
        assertThrowsWithMessage(() -> policy().assertConnectable("0.0.0.0"), "不被允许");
    }

    @Test
    void emptyTrustSetKeepsFailClosed() {
        assertThrowsWithMessage(() -> policy().assertConnectable("10.1.2.3"), "主数据源同一数据库地址");
        // 主数据源 host 无法解析 → 空信任集，同样 fail-closed
        setPrimaryUrl("jdbc:mysql://a b c:3306/db");
        assertThrowsWithMessage(() -> policy().assertConnectable("10.1.2.3"), "不被允许");
    }

    @Test
    void allowsAddressRegisteredInCidrAllowlist() {
        assertDoesNotThrow(() -> policy("10.0.0.0/8").assertConnectable("10.1.2.3"));
        assertDoesNotThrow(() -> policy("192.168.0.0/16").assertConnectable("192.168.1.10"));
    }

    @Test
    void cidrEntriesStillExtendTheTrustSet() {
        // 反向移植后 cidrs 降级为可选补充网段，仍可扩展信任集
        setPrimaryUrl("jdbc:mysql://172.16.200.248:3306/apollo_dev_iam");
        ConfiguredDatasourceTargetPolicy withCidr = policy("10.0.0.0/8");
        assertDoesNotThrow(() -> withCidr.assertConnectable("10.1.2.3"));
        // 未登记网段仍拒绝（fail-closed）
        assertThrowsWithMessage(() -> withCidr.assertConnectable("192.168.1.100"), "不被允许");
    }

    @Test
    void malformedCidrEntryNeverAllows() {
        ConfiguredDatasourceTargetPolicy broken = policy("not-a-cidr", "10.0.0.0/33", "999.1.1.1/8");
        assertThrowsWithMessage(() -> broken.assertConnectable("10.1.2.3"), "不被允许");
    }

    @Test
    void cidrMismatchStillRejected() {
        assertThrowsWithMessage(() -> policy("10.0.0.0/8").assertConnectable("192.168.1.10"), "不被允许");
    }

    @Test
    void allowsPublicAddress() {
        // 公网是对接外部数据库的合法形态，与主数据源地址无关照常放行
        setPrimaryUrl("jdbc:mysql://172.16.200.248:3306/apollo_dev_iam");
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
