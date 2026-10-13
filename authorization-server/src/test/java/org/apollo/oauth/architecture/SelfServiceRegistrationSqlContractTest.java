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
 * 自助注册 SQL 最终态契约测试
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-27 10:00:00
 */
class SelfServiceRegistrationSqlContractTest {

    /**
     * 验证用户清理脚本直接删除协议同意记录且不保留临时表。
     */
    @Test
    void duplicateUserCleanupDeletesUserConsentAndKeepsNoTemporaryTables() throws IOException {
        String sql = sql("mysql", "0011-duplicate-username-retention-mysql.sql");

        assertThat(sql)
                .contains("SELECT COUNT(*) AS sys_user_consent_to_delete")
                .contains("SELECT ROW_COUNT() AS deleted_sys_user_consent")
                .contains("SELECT COUNT(*) AS remaining_sys_user_consent")
                .contains("DROP TEMPORARY TABLE IF EXISTS tmp_cleanup_users_loser")
                .doesNotContain("CREATE TABLE tmp_");
    }

    /**
     * 验证 MySQL 与 Kingbase 最终态都创建用户协议同意唯一记录。
     */
    @Test
    void bothDatabasesCreateConsentTableWithFinalUniqueKey() throws IOException {
        for (String database : new String[]{"mysql", "kingbase"}) {
            String finalDdl = sql(database, "0001-spark-iam-integration-" + database + ".sql");
            String retrofitDdl = sql(database, "0013-tenant-login-policy-" + database + ".sql");
            assertThat(finalDdl)
                    .contains("mysql".equals(database)
                            ? "CREATE TABLE IF NOT EXISTS sys_user_consent"
                            : "CREATE TABLE sys_user_consent")
                    .contains("uk_sys_user_consent_version");
            assertThat(retrofitDdl)
                    .contains("CREATE TABLE IF NOT EXISTS sys_user_consent")
                    .contains("uk_sys_user_consent_version");
        }
    }

    /**
     * 验证租户登录策略补建脚本不重复执行结构后验。
     */
    @Test
    void tenantPolicyRetrofitDoesNotRepeatStructurePostchecks() throws IOException {
        for (String database : new String[]{"mysql", "kingbase"}) {
            assertThat(sql(database, "0013-tenant-login-policy-" + database + ".sql"))
                    .doesNotContain("后验 1：tenant_login_policy")
                    .doesNotContain("pk_tenant_login_policy_invalid")
                    .doesNotContain("uk_tenant_login_policy_tenant_invalid")
                    .doesNotContain("pk_sys_user_consent_invalid")
                    .doesNotContain("uk_sys_user_consent_version_invalid")
                    .doesNotContain("information_schema.columns")
                    .doesNotContain("information_schema.statistics")
                    .doesNotContain("information_schema.table_constraints");
        }
    }

    /**
     * 验证初始化脚本限制本期能力白名单且只复用可用默认角色。
     */
    @Test
    void initializationPrechecksRuntimeCapabilitiesAndActiveDefaultRole() throws IOException {
        for (String database : new String[]{"mysql", "kingbase"}) {
            String sql = sql(database, "0014-tenant-login-policy-initialize-" + database + ".sql");

            assertThat(sql)
                    .contains("allowed_login_methods NOT IN ('password', 'social', 'password,social', 'social,password')")
                    .contains("registration_methods NOT IN ('email', 'password', 'email,password', 'password,email')")
                    .contains("password_reset_methods <> 'email'")
                    .contains("'public_registration_user'")
                    .contains("r.is_delete = 0")
                    .contains("r.status = 1");
        }
    }

    /**
     * 验证公开注册用户类型收敛脚本同时覆盖补列、master 回填与遗留值清除。
     */
    @Test
    void publicRegistrationUserTypeConvergenceCoversStructureAndLegacyValues() throws IOException {
        for (String database : new String[]{"mysql", "kingbase"}) {
            String sql = sql(database, "0033-public-registration-user-type-" + database + ".sql");

            assertThat(sql)
                    .contains("SET code = 'public_registration_user'")
                    .contains("WHERE user_type = 'self_registered'")
                    .contains("WHERE code = 'self_registered_user'");
            if ("mysql".equals(database)) {
                assertThat(sql)
                        .contains("DEFAULT ''system''")
                        .contains("information_schema.columns")
                        .contains("PREPARE add_registration_user_type")
                        .contains("WHERE TRIM(tenant_id) = 'master'");
            } else {
                assertThat(sql)
                        .contains("ADD COLUMN IF NOT EXISTS registration_user_type VARCHAR(32) "
                                + "NOT NULL DEFAULT 'system'")
                        .contains("WHERE btrim(tenant_id) = 'master'");
            }
        }
    }

    /**
     * 验证初始化与最终态脚本不再引用 self_registered 用户类型或角色编码。
     */
    @Test
    void initializationScriptsNoLongerReferenceSelfRegisteredValues() throws IOException {
        for (String database : new String[]{"mysql", "kingbase"}) {
            for (String fileName : new String[]{
                    "0001-spark-iam-integration-" + database + ".sql",
                    "0013-tenant-login-policy-" + database + ".sql",
                    "0014-tenant-login-policy-initialize-" + database + ".sql",
                    "0018-master-tenant-login-baseline-" + database + ".sql"}) {
                assertThat(sql(database, fileName))
                        .as("%s 不应再引用 self_registered 用户类型或角色编码", fileName)
                        .doesNotContain("self_registered");
            }
        }
    }

    /**
     * 读取 SQL 文件内容。
     *
     * @param database 数据库类型
     * @param fileName 文件名
     * @return SQL 内容
     */
    private static String sql(String database, String fileName) throws IOException {
        Path path = Paths.get("..", "scripts", "sql", "spark-iam-migration", database, fileName);
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }
}
