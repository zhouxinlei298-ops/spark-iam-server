package org.apollo.oauth.architecture;

import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import org.apache.ibatis.annotations.Select;
import org.apollo.oauth.administration.identity.infrastructure.mapper.UserMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * <p>
 * username 数据库排序规则契约测试
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-26 22:32:00
 */
class UsernameDatabaseCollationContractTest {

    /**
     * 验证 username 查询直接使用数据库排序规则比较。
     */
    @Test
    void usernameQueriesUseTheDatabaseCollationDirectly() throws Exception {
        assertThat(selectSql("selectByTenantIdAndUsername"))
                .contains("username = #{username}")
                .doesNotContain("normalized_username", "LOWER");
        assertThat(selectSql("countByTenantIdAndUsername"))
                .contains("username = #{username}")
                .doesNotContain("normalized_username", "LOWER");
    }

    /**
     * 验证唯一性迁移不创建应用层大小写归一化列。
     */
    @Test
    void usernameUniquenessMigrationsDoNotCreateApplicationNormalizationColumns() throws IOException {
        assertThat(sql("mysql"))
                .contains("CREATE UNIQUE INDEX uk_sys_users_tenant_username")
                .contains("ON sys_users(tenant_id, username)")
                .doesNotContain("normalized_username", "LOWER");
        assertThat(sql("kingbase"))
                .contains("CREATE UNIQUE INDEX uk_sys_users_tenant_username")
                .contains("ON sys_users(tenant_id, username)")
                .doesNotContain("normalized_username", "lower");
    }

    private static String selectSql(String methodName) throws Exception {
        for (Method method : UserMapper.class.getDeclaredMethods()) {
            if (method.getName().equals(methodName)) {
                return method.getAnnotation(Select.class).value()[0];
            }
        }
        throw new AssertionError("UserMapper method not found: " + methodName);
    }

    private static String sql(String database) throws IOException {
        Path path = Paths.get("..", "scripts", "sql", "spark-iam-migration", database,
                "0012-self-service-registration-username-unique-" + database + ".sql");
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }
}
