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
 * 租户认证页品牌配置 SQL 契约测试
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-30 01:00:00
 */
class TenantAuthPageBrandingSqlContractTest {

    /**
     * 验证 B0/B1 只创建品牌草稿与发布快照表。
     */
    @Test
    void createsOnlyBrandProfileAndImmutableRevisionTables() throws IOException {
        for (String database : new String[]{"mysql", "kingbase"}) {
            String sql = sql(database);

            assertThat(sql)
                    .contains("CREATE TABLE IF NOT EXISTS tenant_auth_page_profile")
                    .contains("CREATE TABLE IF NOT EXISTS tenant_auth_page_revision")
                    .contains("uk_tenant_auth_page_profile_tenant")
                    .contains("uk_tenant_auth_page_revision_tenant_version")
                    .doesNotContainPattern("CREATE\\s+TABLE\\s+\\w*(TEMPLATE|EXTERNAL)\\w*")
                    .doesNotContain("ALTER TABLE tenant_login_policy")
                    .doesNotContain("theme_color")
                    .doesNotContain("logo_url");
        }
    }

    private static String assetSql(String database) throws IOException {
        Path path = Paths.get("..", "scripts", "sql", "spark-iam-migration", database,
                "0017-tenant-auth-page-assets-" + database + ".sql");
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    private static String sql(String database) throws IOException {
        Path path = Paths.get("..", "scripts", "sql", "spark-iam-migration", database,
                "0016-tenant-auth-page-branding-" + database + ".sql");
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    /**
     * 验证 B2/B3 资产表只保存租户隔离、大小受限且可验完整性的位图。
     */
    @Test
    void assetMigrationDefinesControlledTenantScopedStorage() throws IOException {
        for (String database : new String[]{"mysql", "kingbase"}) {
            String sql = assetSql(database);

            assertThat(sql)
                    .contains("CREATE TABLE IF NOT EXISTS tenant_auth_page_asset")
                    .contains("tenant_id VARCHAR(64) NOT NULL")
                    .contains("asset_type VARCHAR(16) NOT NULL")
                    .contains("mime_type VARCHAR(32) NOT NULL")
                    .contains("content_length BIGINT NOT NULL")
                    .contains("sha256 CHAR(64) NOT NULL")
                    .contains("created_at")
                    .contains("created_by BIGINT NULL")
                    .contains("idx_tenant_auth_page_asset_tenant")
                    .contains("'LOGO','BACKGROUND'")
                    .contains("'image/png','image/jpeg','image/webp'")
                    .contains("content_length < 1 OR content_length > 2097152")
                    .contains("tenant_auth_page_asset_columns_invalid")
                    .contains("tenant_auth_page_template_package")
                    .contains("tenant_external_auth_page")
                    .doesNotContain("tenant_login_policy")
                    .doesNotContainPattern("CREATE\\s+TABLE\\s+\\w*(TEMPLATE|EXTERNAL)\\w*");

            if ("mysql".equals(database)) {
                assertThat(sql).contains("content MEDIUMBLOB NOT NULL").doesNotContain("BYTEA");
            } else {
                assertThat(sql).contains("content BYTEA NOT NULL").doesNotContain("MEDIUMBLOB");
            }
        }
    }
}
