package com.github.sparkzxl.oauth.architecture;

import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.UserIdentityQuery;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * <p>
 * 联邦主体映射租户边界测试
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-26 22:32:00
 */
class FederationPrincipalMapperTenantBoundaryTest {

    /**
     * 验证默认联邦映射器不会执行无租户语义的 username 查询。
     */
    @Test
    void defaultFederationMappersDoNotPerformTenantAmbiguousUsernameLookups() throws IOException {
        assertThat(source("oidc"))
                .contains("loadBySubject(externalSubject)")
                .doesNotContain("findByUsername");
        assertThat(source("oauth2"))
                .contains("loadBySubject(profile.subject())")
                .doesNotContain("findByUsername");
    }

    /**
     * 验证身份 username 查询契约始终携带可信租户。
     */
    @Test
    void identityUsernameContractAlwaysCarriesATrustedTenant() {
        List<List<String>> signatures = Arrays.stream(UserIdentityQuery.class.getDeclaredMethods())
                .filter(method -> method.getName().equals("findByUsername"))
                .map(Method::getParameterTypes)
                .map(types -> Arrays.stream(types)
                        .map(Class::getSimpleName)
                        .collect(Collectors.toList()))
                .collect(Collectors.toList());

        assertThat(signatures).containsOnly(Arrays.asList("String", "String"));
    }

    /**
     * 验证 Apollo 只向 SparkIAM 传递 opaque tenantId，不传播租户字段模型。
     */
    @Test
    void sparkIamPrincipalContractUsesOpaqueTenantIdOnly() throws IOException {
        assertThat(IdentityPrincipal.class.getDeclaredFields())
                .extracting(field -> field.getName())
                .contains("tenantId")
                .doesNotContain("securityDomain");

        List<Path> matches;
        try (Stream<Path> files = Files.walk(Paths.get("src", "main", "java"))) {
            matches = files.filter(path -> path.toString().endsWith(".java"))
                    .filter(FederationPrincipalMapperTenantBoundaryTest::usesLegacySparkIamTenantApi)
                    .collect(Collectors.toList());
        }
        assertThat(matches).isEmpty();
    }

    private static String source(String protocol) throws IOException {
        String className = "oidc".equals(protocol)
                ? "ApolloOidcPrincipalMapper.java"
                : "ApolloOAuth2PrincipalMapper.java";
        Path path = Paths.get("src", "main", "java", "com", "github", "sparkzxl", "oauth", "iam", "authorization",
                "infrastructure", "flow", protocol, "spi", className);
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    private static boolean usesLegacySparkIamTenantApi(Path path) {
        try {
            String source = new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
            return source.contains("principal().securityDomain()")
                    || source.contains("IdentityPrincipal.securityDomain");
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
