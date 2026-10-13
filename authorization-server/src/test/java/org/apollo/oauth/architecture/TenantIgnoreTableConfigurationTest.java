package org.apollo.oauth.architecture;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 平台表的租户拦截器忽略清单契约测试。
 *
 * <p>MyBatis-Plus 的租户拦截器会给未忽略的表追加 {@code tenant_id} 条件。平台级 Flow 表
 * （{@code sys_platform_flow_*}）没有 {@code tenant_id} 列，一旦漏登记就会让查询报
 * "Unknown column ... tenant_id"，并在启动期把平台默认 Flow 判成不可用。
 * 这里把清单固定下来，新增平台表时必须同步。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-13
 */
class TenantIgnoreTableConfigurationTest {

    private static final List<String> PLATFORM_FLOW_TABLES = Arrays.asList(
            "sys_platform_flow_definition",
            "sys_platform_flow_execution",
            "sys_platform_flow_edge",
            "sys_platform_flow_group",
            "sys_platform_flow_resolution_audit",
            "sys_platform_flow_event_outbox");

    private static final List<String> NO_TENANT_PROTECTION_TABLES = Arrays.asList(
            "sys_protected_field_mode_state",
            "sys_protected_field_migration_task_checkpoint",
            "sys_protected_field_migration_failure",
            "sys_protected_field_migration_lock");

    @Test
    void everyPlatformFlowTableIsExcludedFromTenantFiltering() throws Exception {
        String yaml = readConfiguration();

        for (String table : PLATFORM_FLOW_TABLES) {
            assertThat(yaml)
                    .as("mybatis 租户拦截器忽略清单缺少平台表 %s", table)
                    .contains("- " + table);
        }
    }

    @Test
    void everyNoTenantProtectionTableIsExcludedFromTenantFiltering() throws Exception {
        String yaml = readConfiguration();

        for (String table : NO_TENANT_PROTECTION_TABLES) {
            assertThat(yaml)
                    .as("mybatis 租户拦截器忽略清单缺少无租户保护表 %s", table)
                    .contains("- " + table);
        }
    }

    @Test
    void tenantScopedGroupTableStaysFiltered() throws Exception {
        String yaml = readConfiguration();

        // tenant_flow_group 有 tenant_id，必须保留租户过滤，不得进入忽略清单
        assertThat(yaml).doesNotContain("- tenant_flow_group");
    }

    @Test
    void tenantScopedProtectionTablesStayFiltered() throws Exception {
        String yaml = readConfiguration();

        // 保护字段值和迁移隔离表都有 tenant_id，继续由仓储显式携带租户或保留插件过滤。
        assertThat(yaml).doesNotContain("- sys_protected_field_value");
        assertThat(yaml).doesNotContain("- sys_protected_field_migration_isolation");
    }

    private String readConfiguration() throws Exception {
        try (InputStream stream = getClass().getClassLoader()
                .getResourceAsStream("config/bootstrap-mybatis.yaml")) {
            assertThat(stream).as("找不到 config/bootstrap-mybatis.yaml").isNotNull();
            StringBuilder builder = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    builder.append(line).append('\n');
                }
            }
            return builder.toString();
        }
    }
}
