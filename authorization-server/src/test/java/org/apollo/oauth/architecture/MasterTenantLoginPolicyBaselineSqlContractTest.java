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
 * master 租户登录策略基线 SQL 契约测试
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-30 01:00:00
 */
class MasterTenantLoginPolicyBaselineSqlContractTest {

    /**
     * 验证 master 基线只补齐缺失策略且不覆盖管理员数据。
     */
    @Test
    void masterBaselineIsIdempotentAndDoesNotOverwriteAdministratorPolicy() throws IOException {
        for (String database : new String[]{"mysql", "kingbase"}) {
            String sql = sql(database);

            assertThat(sql)
                    .contains("WHERE tenant_id = 'master'")
                    .contains("NOT EXISTS (\n    SELECT 1 FROM tenant_login_policy p WHERE p.tenant_id = i.tenant_id\n  )")
                    .contains("'DISABLED', 'password', 'email'")
                    .contains("0, 'email', 0, 0, 1, 1, 0")
                    .contains("master_tenant_invalid")
                    .contains("master_login_policy_invalid")
                    .doesNotContain("UPDATE tenant_login_policy")
                    .doesNotContain("DELETE FROM tenant_login_policy")
                    .doesNotContainPattern("CREATE\\s+TABLE")
                    .doesNotContainPattern("ALTER\\s+TABLE")
                    .doesNotContain("tenant_auth_page_profile")
                    .doesNotContain("tenant_auth_page_revision")
                    .doesNotContain("tenant_auth_page_asset");

            if ("mysql".equals(database)) {
                assertThat(sql).contains("NOW(), 0, NOW(), 0").doesNotContain("CURRENT_TIMESTAMP");
            } else {
                assertThat(sql).contains("CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, 0")
                        .contains("nextval('master_login_policy_init_seq')")
                        .doesNotContain("NOW()");
            }
        }
    }

    private static String sql(String database) throws IOException {
        Path path = Paths.get("..", "scripts", "sql", "spark-iam-migration", database,
                "0018-master-tenant-login-baseline-" + database + ".sql");
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }
}
