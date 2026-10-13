package org.apollo.oauth.architecture;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * <p>
 * 租户登录策略直接初始化契约测试
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-26 22:32:00
 */
class TenantLoginPolicyDirectInitializationContractTest {

    /**
     * 验证租户策略直接初始化且不读取旧应用策略。
     */
    @Test
    void tenantLoginPolicyIsInitializedDirectlyWithoutReadingLegacyApplicationPolicy() throws IOException {
        for (String database : new String[]{"mysql", "kingbase"}) {
            String initialization = sql(database,
                    "0014-tenant-login-policy-initialize-" + database + ".sql");

            assertThat(initialization)
                    .contains("FROM tenant_info i")
                    .contains("LEFT JOIN tenant_login_policy t ON t.tenant_id = i.tenant_id")
                    .contains("'DISABLED', 'password', 'email'")
                    .doesNotContain("sys_application_login_policy")
                    .doesNotContain("FROM sys_application_login_policy")
                    .doesNotContain("JOIN sys_application_login_policy")
                    .doesNotContain("enabled_login_methods");

            String cleanup = sql(database,
                    "0015-application-capability-" + database + ".sql");
            String structure = sql(database,
                    "0013-tenant-login-policy-" + database + ".sql");
            assertThat(structure).doesNotContain("sys_application_login_policy");
            assertThat(cleanup)
                    .doesNotContain("sys_application_login_policy")
                    .doesNotContain("FROM sys_application_login_policy p")
                    .doesNotContain("enabled_login_methods");
        }
    }

    private static String sql(String database, String fileName) throws IOException {
        Path path = Paths.get("..", "scripts", "sql", "spark-iam-migration", database, fileName);
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }
}
