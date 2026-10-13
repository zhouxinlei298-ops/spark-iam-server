package org.apollo.oauth.architecture;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import org.apollo.oauth.administration.shared.contract.application.TenantLoginMethod;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * <p>
 * 租户登录策略 Passkey 默认值契约测试
 * </p>
 * <p>
 * 新建租户的 Java 默认值与存量补充脚本必须使用同一个 passkey 字面量；两者不一致时，
 * 新库与存量库会得到不同的登录方式集合。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-16 17:30:00
 */
class TenantLoginPolicyPasskeyDefaultContractTest {

    /**
     * 验证存量补充脚本按契约值追加 passkey。
     */
    @Test
    void supplementScriptAppendsTheContractPasskeyValue() throws IOException {
        String passkey = TenantLoginMethod.PASSKEY.wireValue();

        assertThat(script("mysql", "0031-tenant-login-policy-passkey-mysql.sql"))
                .contains("SET allowed_login_methods = CONCAT(allowed_login_methods, '," + passkey + "')")
                .contains("FIND_IN_SET('" + passkey + "', allowed_login_methods) = 0");
        assertThat(script("kingbase", "0031-tenant-login-policy-passkey-kingbase.sql"))
                .contains("SET allowed_login_methods = allowed_login_methods || '," + passkey + "'")
                .contains("strpos(allowed_login_methods, '" + passkey + "') = 0");
    }

    /**
     * 验证新建租户初始化与缺失策略兜底共用同一契约默认值。
     */
    @Test
    void defaultLoginMethodsComeFromTheContract() throws IOException {
        String defaultMethods = TenantLoginMethod.defaultLoginMethodsCsv();

        assertThat(defaultMethods).isEqualTo("password,passkey");
        assertThat(TenantLoginMethod.parseCsv(defaultMethods))
                .allSatisfy(method -> assertThat(method.isLoginRuntimeEnabled())
                        .as("默认登录方式 %s 必须通过管理端保存校验", method.wireValue())
                        .isTrue());
        for (String fileName : new String[]{"TenantLoginPolicyProvisioner.java",
                "TenantLoginPolicyApplicationService.java"}) {
            assertThat(new String(Files.readAllBytes(Paths.get(
                    "src/main/java/org/apollo/oauth/administration/platform/application/service/" + fileName)),
                    StandardCharsets.UTF_8))
                    .as("%s 必须使用契约默认值", fileName)
                    .contains("TenantLoginMethod.defaultLoginMethodsCsv()");
        }
    }

    private static String script(String database, String fileName) throws IOException {
        Path path = Paths.get("..", "scripts", "sql", "spark-iam-migration", database, fileName);
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }
}
