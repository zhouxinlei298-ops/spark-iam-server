package org.apollo.oauth.iam.audit;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 安全审计发件箱Ddl测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
class SecurityAuditOutboxDdlTest {

    @Test
    void databaseDdlsDefineReliableAndIdempotentSecurityAuditTables() throws IOException {
        assertContract(readSql("spark-iam-migration/mysql/0006-iam-binhub-baseline-mysql.sql").toLowerCase());
        assertContract(readSql("spark-iam-migration/kingbase/0006-iam-binhub-baseline-kingbase.sql").toLowerCase());
    }

    private static void assertContract(String sql) {
        assertTrue(sql.contains("sys_iam_audit_outbox"));
        assertTrue(sql.contains("sys_iam_audit_record"));
        assertTrue(sql.contains("uk_iam_audit_outbox_event"));
        assertTrue(sql.contains("uk_iam_audit_record_event"));
        assertTrue(sql.contains("dead_letter"));
        assertTrue(sql.contains("idx_iam_audit_outbox_pending"));
        assertFalse(sql.contains("authorization_code"));
        assertFalse(sql.contains("session_id"));
    }

    private static String readSql(String relativePath) throws IOException {
        Path currentProject = Paths.get("scripts", "sql", relativePath);
        Path parentProject = Paths.get("..", "scripts", "sql", relativePath);
        Path path = Files.exists(currentProject) ? currentProject : parentProject;
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }
}
