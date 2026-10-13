package org.apollo.oauth.iam.protocol.infrastructure.security;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * IamSign键Ddl测试。
 *
 * @author zhouxinlei
 * @since 2026-08-15
 */
class IamSignKeyDdlTest {

    @Test
    void metadataDdlUsesRequiredTableAndNeverStoresPrivateJwkParameters() throws Exception {
        assertDdl("../scripts/sql/spark-iam-migration/mysql/0006-iam-binhub-baseline-mysql.sql");
        assertDdl("../scripts/sql/spark-iam-migration/kingbase/0006-iam-binhub-baseline-kingbase.sql");
    }

    private void assertDdl(String location) throws Exception {
        String sql = new String(Files.readAllBytes(Paths.get(location)), StandardCharsets.UTF_8).toLowerCase();
        assertTrue(sql.contains("create table if not exists sys_iam_sign_key"));
        assertTrue(sql.contains("iam签名密钥"));
        assertTrue(sql.contains("unique") && sql.contains("issuer, algorithm, active_key_marker"));
        assertFalse(sql.contains(" private_key_jwk"));
        assertFalse(sql.contains(" private_jwk"));
    }
}
