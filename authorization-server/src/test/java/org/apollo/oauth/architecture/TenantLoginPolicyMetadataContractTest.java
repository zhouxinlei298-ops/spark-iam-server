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
 * 租户登录策略元数据契约测试
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-26 22:32:00
 */
class TenantLoginPolicyMetadataContractTest {

    /**
     * 验证新建与存量改造 DDL 的表和字段注释一致。
     */
    @Test
    void tableAndColumnCommentsAreConsistentInFinalAndRetrofitDdl() throws IOException {
        for (String database : new String[]{"mysql", "kingbase"}) {
            String finalDdl = sql(database,
                    "0001-spark-iam-integration-" + database + ".sql");
            String retrofitDdl = sql(database,
                    "0013-tenant-login-policy-" + database + ".sql");

            for (String ddl : new String[]{finalDdl, retrofitDdl}) {
                assertThat(ddl)
                        .contains(tableComment(database))
                        .doesNotContain("租户登录与账号生命周期策略");
                for (Map.Entry<String, String> column : columnComments().entrySet()) {
                    assertThat(ddl).contains(columnComment(database, column.getKey(), column.getValue()));
                }
            }
        }
    }

    /**
     * 验证实体文档覆盖每个数据库字段。
     */
    @Test
    void entityDocumentsEveryColumn() throws IOException {
        String entity = new String(Files.readAllBytes(Paths.get(
                "src/main/java/org/apollo/oauth/administration/platform/infrastructure/entity/TenantLoginPolicy.java")),
                StandardCharsets.UTF_8);

        assertThat(entity)
                .contains("@ApiModel(value = \"TenantLoginPolicy对象\", description = \"租户登录策略\")")
                .contains("@ApiModelProperty(\"主键ID\")")
                .contains("@ApiModelProperty(\"租户ID\")")
                .contains("@ApiModelProperty(\"注册模式：DISABLED/SELF_SERVICE/INVITE_ONLY/APPROVAL_REQUIRED\")")
                .contains("@ApiModelProperty(\"允许登录方式，逗号分隔\")")
                .contains("@ApiModelProperty(\"允许注册方式，逗号分隔\")")
                .contains("@ApiModelProperty(\"公开注册用户类型：master 或 system，非 master 租户仅允许 system\")")
                .contains("@ApiModelProperty(\"是否允许密码重置\")")
                .contains("@ApiModelProperty(\"允许密码重置验证方式，逗号分隔\")")
                .contains("@ApiModelProperty(\"是否允许记住我\")")
                .contains("@ApiModelProperty(\"记住我最长会话秒数；0 表示关闭\")")
                .contains("@ApiModelProperty(\"密码重置后是否撤销既有会话\")")
                .contains("@ApiModelProperty(\"状态：0-禁用，1-启用\")")
                .contains("@ApiModelProperty(\"乐观锁版本\")")
                .contains("@ApiModelProperty(\"创建时间\")")
                .contains("@ApiModelProperty(\"更新时间\")")
                .contains("@ApiModelProperty(\"创建人\")")
                .contains("@ApiModelProperty(\"更新人\")");
    }

    private static String sql(String database, String fileName) throws IOException {
        Path path = Paths.get("..", "scripts", "sql", "spark-iam-migration", database, fileName);
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    private static String tableComment(String database) {
        return "mysql".equals(database)
                ? "COMMENT='租户登录策略'"
                : "COMMENT ON TABLE tenant_login_policy IS '租户登录策略'";
    }

    private static Map<String, String> columnComments() {
        Map<String, String> comments = new LinkedHashMap<>();
        comments.put("id", "主键ID");
        comments.put("tenant_id", "租户ID");
        comments.put("registration_mode", "注册模式：DISABLED/SELF_SERVICE/INVITE_ONLY/APPROVAL_REQUIRED");
        comments.put("allowed_login_methods", "允许登录方式，逗号分隔");
        comments.put("registration_methods", "允许注册方式，逗号分隔");
        comments.put("registration_user_type", "公开注册用户类型：master 或 system，非 master 租户仅允许 system");
        comments.put("password_reset_enabled", "是否允许密码重置");
        comments.put("password_reset_methods", "允许密码重置验证方式，逗号分隔");
        comments.put("remember_me_enabled", "是否允许记住我");
        comments.put("remember_me_max_age_seconds", "记住我最长会话秒数；0 表示关闭");
        comments.put("revoke_sessions_after_reset", "密码重置后是否撤销既有会话");
        comments.put("status", "状态：0-禁用，1-启用");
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
                : String.format("COMMENT ON COLUMN tenant_login_policy.%s IS '%s'", column, comment);
    }
}
