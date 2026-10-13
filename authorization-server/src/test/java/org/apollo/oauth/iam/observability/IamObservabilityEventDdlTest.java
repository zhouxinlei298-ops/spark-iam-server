package org.apollo.oauth.iam.observability;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * IamObservability事件Ddl测试。
 *
 * @author zhouxinlei
 * @since 2026-08-04
 */
class IamObservabilityEventDdlTest {

    @Test
    void mysqlAndKingbaseScriptsDefineTheApprovedObservabilityContract() throws IOException {
        assertEventContract(readSql("spark-iam-migration/mysql/0006-iam-binhub-baseline-mysql.sql"));
        assertEventContract(readSql("spark-iam-migration/kingbase/0006-iam-binhub-baseline-kingbase.sql"));
    }

    private static String readSql(String relativePath) throws IOException {
        Path currentProject = Paths.get("scripts", "sql", relativePath);
        Path parentProject = Paths.get("..", "scripts", "sql", relativePath);
        Path path = Files.exists(currentProject) ? currentProject : parentProject;
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8).toLowerCase();
    }

    private static void assertEventContract(String sql) {
        assertTrue(sql.contains("sys_iam_event"));
        assertTrue(sql.contains("event_id"));
        assertTrue(sql.contains("unique") && sql.contains("event_id"));
        assertTrue(sql.contains("idx_iam_event_tenant_time"));
        assertTrue(sql.contains("idx_iam_event_app_time"));
        assertTrue(sql.contains("idx_iam_event_dimension_type_time"));
        assertTrue(sql.contains("idx_iam_event_correlation"));
        assertTrue(sql.contains("idx_iam_event_causation"));
        assertTrue(sql.contains("idx_iam_event_retention"));
        assertTrue(sql.contains("(occurred_at, id)"));
        assertTrue(sql.contains("sys_iam_event_retention_lease"));
        assertTrue(sql.contains("lock_name") && sql.contains("unique"));
        assertFalse(sql.contains("flow_session_id"));
    }
}
