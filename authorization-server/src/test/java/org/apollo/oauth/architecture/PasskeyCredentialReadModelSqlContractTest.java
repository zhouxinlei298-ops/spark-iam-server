package org.apollo.oauth.architecture;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Passkey 管理读模型 DDL 契约测试。
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-05 20:00:00
 */
class PasskeyCredentialReadModelSqlContractTest {

    @Test
    void mysqlAndKingbaseUseTheSameBatchAndIdempotentMetadataColumns() throws IOException {
        String mysql = sql("mysql/0043-passkey-credential-read-model-mysql.sql");
        String kingbase = sql("kingbase/0043-passkey-credential-read-model-kingbase.sql");
        List<String> columns = Arrays.asList("aaguid", "attestation_type", "attestation_format",
                "transports", "clone_warning_at");

        assertThat(mysql).contains("sys_passkey_credential")
                .contains("PRECHECK_FAILED", "POSTCHECK_FAILED");
        assertThat(kingbase).contains("ADD COLUMN IF NOT EXISTS")
                .contains("PRECHECK_FAILED", "POSTCHECK_FAILED");
        for (String column : columns) {
            assertThat(mysql).contains(column);
            assertThat(kingbase).contains(column);
        }
        assertThat(mysql).contains("NOT NULL DEFAULT ''");
        assertThat(kingbase).contains("NOT NULL DEFAULT ''");
    }

    private static String sql(String relativePath) throws IOException {
        Path path = repositoryRoot().resolve("scripts/sql/spark-iam-migration")
                .resolve(relativePath).normalize();
        assertThat(path).exists();
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    private static Path repositoryRoot() {
        try {
            Path testClasses = Paths.get(PasskeyCredentialReadModelSqlContractTest.class
                    .getProtectionDomain().getCodeSource().getLocation().toURI()).toAbsolutePath().normalize();
            return testClasses.getParent().getParent().getParent();
        } catch (java.net.URISyntaxException exception) {
            throw new IllegalStateException("Cannot resolve repository root", exception);
        }
    }
}
