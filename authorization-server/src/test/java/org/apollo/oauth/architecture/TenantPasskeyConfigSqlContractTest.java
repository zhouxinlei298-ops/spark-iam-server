package org.apollo.oauth.architecture;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * <p>
 * 租户PasskeyRP配置 SQL 契约测试
 * </p>
 * <p>
 * 0034 新表与实体字段注释必须一致，且默认关闭；0035 的删列门禁必须显式写明
 * 「新版本已全量发布且回滚窗口已过」。两者都由本测试固定，避免双库结构与文档漂移。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-18 00:00:00
 */
class TenantPasskeyConfigSqlContractTest {

    @Test
    void tenantPasskeyConfigDdlMatchesEntityCommentsAndDefaults() throws IOException {
        for (String database : new String[]{"mysql", "kingbase"}) {
            String ddl = script(database, "0034-tenant-passkey-config-" + database + ".sql");
            for (Map.Entry<String, String> column : columnComments().entrySet()) {
                assertThat(ddl)
                        .as("%s 0034 缺少 %s 的契约注释", database, column.getKey())
                        .contains(columnComment(database, column.getKey(), column.getValue()));
            }
            assertThat(ddl)
                    .as("%s 0034 的 enabled 必须以默认关闭建表", database)
                    .contains("enabled", "DEFAULT 0")
                    .contains("tenant_passkey_config")
                    .contains("spark-iam.passkey.max-credentials");
        }
    }

    @Test
    void entityDocumentsEveryColumn() throws IOException {
        String entity = new String(Files.readAllBytes(Paths.get(
                "src/main/java/org/apollo/oauth/administration/platform/infrastructure/entity/TenantPasskeyConfig.java")),
                StandardCharsets.UTF_8);

        assertThat(entity)
                .contains("@TableName(\"tenant_passkey_config\")")
                .contains("@ApiModel(value = \"TenantPasskeyConfig对象\", description = \"租户PasskeyRP配置\")");
        for (String comment : columnComments().values()) {
            assertThat(entity)
                    .as("实体缺少注释 %s", comment)
                    .contains("@ApiModelProperty(\"" + comment + "\")");
        }
    }

    @Test
    void siteDomainDropIsGatedOnFullReleaseAndElapsedRollbackWindow() throws IOException {
        for (String database : new String[]{"mysql", "kingbase"}) {
            String ddl = script(database, "0035-drop-application-client-site-domain-" + database + ".sql");
            assertThat(ddl)
                    .contains("DROP COLUMN")
                    .contains("site_domain")
                    .contains("全量发布")
                    .contains("回滚窗口");
        }
    }

    @Test
    void tenantInventoryQueryRunsAfterTheTableIsCreated() throws IOException {
        for (String database : new String[]{"mysql", "kingbase"}) {
            String ddl = script(database, "0034-tenant-passkey-config-" + database + ".sql");

            int createTable = ddl.indexOf("CREATE TABLE IF NOT EXISTS tenant_passkey_config");
            int joinTable = ddl.indexOf("LEFT JOIN tenant_passkey_config");
            assertThat(createTable)
                    .as("%s 0034 必须建表", database)
                    .isGreaterThanOrEqualTo(0);
            assertThat(joinTable)
                    .as("%s 0034 的租户缺行清单必须位于建表之后，否则首次执行会直接报错", database)
                    .isGreaterThan(createTable);
        }
    }

    private static String script(String database, String fileName) throws IOException {
        Path path = Paths.get("..", "scripts", "sql", "spark-iam-migration", database, fileName);
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    private static Map<String, String> columnComments() {
        Map<String, String> comments = new LinkedHashMap<>();
        comments.put("id", "主键ID");
        comments.put("tenant_id", "租户ID");
        comments.put("enabled", "是否启用（0-禁用，1-启用）");
        comments.put("rp_id", "WebAuthn RP ID；由部署可信域派生");
        comments.put("origins", "逗号分隔的精确 origin；由部署可信域派生");
        comments.put("version", "乐观锁版本");
        comments.put("created_at", "创建时间");
        comments.put("updated_at", "更新时间");
        comments.put("created_by", "创建人");
        comments.put("updated_by", "更新人");
        return comments;
    }

    private static String columnComment(String database, String column, String comment) {
        return "mysql".equals(database)
                ? String.format("COMMENT '%s'", comment)
                : String.format("COMMENT ON COLUMN tenant_passkey_config.%s IS '%s'", column, comment);
    }
}
