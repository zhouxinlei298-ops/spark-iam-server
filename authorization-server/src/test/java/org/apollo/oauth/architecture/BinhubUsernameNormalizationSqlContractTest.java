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
 * BinHub username 归一化 SQL 契约测试
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-04 11:20:00
 */
class BinhubUsernameNormalizationSqlContractTest {

    /**
     * 验证同一用户多个 callback 入口只生成一个 canonical username 目标行。
     */
    @Test
    void multipleCallbacksForOneUserCollapseToCanonicalUsername() throws IOException {
        for (String database : new String[]{"mysql", "kingbase"}) {
            assertThat(sql(database))
                    .contains("MIN(old_username) AS old_username")
                    .contains("MIN(new_username) AS new_username")
                    .contains("FROM tmp_binhub_username_binding\nGROUP BY user_id")
                    .doesNotContain("GROUP BY user_id, old_username, new_username");
        }
    }

    /**
     * 验证 user_ids 汇总字段按结构化 binding 去重建。
     */
    @Test
    void userIdsAreRebuiltFromDistinctBindings() throws IOException {
        assertThat(sql("mysql"))
                .contains("GROUP_CONCAT(DISTINCT b.user_id ORDER BY b.user_id SEPARATOR ',')")
                .contains("SET SESSION group_concat_max_len = 4194304");
        assertThat(sql("kingbase"))
                .contains("SELECT DISTINCT b.third_login_user_id, b.user_id")
                .contains("string_agg(d.user_id::TEXT, ',' ORDER BY d.user_id)");
    }

    /**
     * 验证软删除同名用户不阻塞归一化，且 MFA 迁移不会拿错同名用户凭据。
     */
    @Test
    void softDeletedDuplicateUsersDoNotOwnActiveUsernameOrMfa() throws IOException {
        String mysql = sql("mysql");
        String kingbase = sql("kingbase");

        assertThat(mysql)
                .contains("AND COALESCE(other.is_delete, 0) = 0")
                .contains("AND m.tenant_id = u.tenant_id");
        assertThat(kingbase)
                .contains("AND COALESCE(other.is_delete, false) = false")
                .contains("AND m.tenant_id::TEXT = u.tenant_id::TEXT");
    }

    /**
     * 验证用户与 MFA 的 username 列都承载完整 canonical 值。
     */
    @Test
    void usernameColumnsUseContractLimitWithoutTruncation() throws IOException {
        String mysql = sql("mysql");
        String kingbase = sql("kingbase");

        assertThat(mysql)
                .contains("MODIFY COLUMN username VARCHAR(128) NOT NULL COMMENT '账号'")
                .contains("WHERE CHAR_LENGTH(new_username) > 128")
                .contains("WHERE CHAR_LENGTH(username) > 128")
                .doesNotContain("LEFT(t.new_username", "SUBSTRING(t.new_username");
        assertThat(kingbase)
                .contains("ALTER COLUMN username TYPE VARCHAR(128)")
                .contains("WHERE length(new_username) > 128")
                .contains("WHERE length(username::TEXT) > 128")
                .doesNotContain("LEFT(t.new_username", "SUBSTRING(t.new_username");
    }

    private static String sql(String database) throws IOException {
        Path path = Paths.get("..", "scripts", "sql", "spark-iam-migration", database,
                "0007-binhub-username-normalization-" + database + ".sql");
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }
}
