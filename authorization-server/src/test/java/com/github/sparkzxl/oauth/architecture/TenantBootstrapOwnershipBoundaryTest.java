package com.github.sparkzxl.oauth.architecture;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

/** 租户初始化编排及持久化所有权防回流。 */
class TenantBootstrapOwnershipBoundaryTest {
    private static final Path ROOT = Paths.get("src/main/java/com/github/sparkzxl/oauth/administration");

    @Test
    void principalBootstrapUsesDomainPortsInsteadOfForeignPersistence() throws Exception {
        try (Stream<Path> files = Files.walk(ROOT.resolve("principal"))) {
            for (Path file : (Iterable<Path>) files.filter(p -> p.getFileName().toString()
                    .startsWith("TenantBootstrap") && p.toString().endsWith(".java"))::iterator) {
                String source = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
                assertThat(source).as(file.toString()).doesNotContain(
                        "platform.infrastructure.entity.", "platform.domain.repository.",
                        "oauth.infrastructure.entity.", "oauth.domain.repository.",
                        "authentication.infrastructure.entity.", "authentication.domain.repository.");
            }
        }
    }

    @Test
    void authenticationFlowProvisionerDoesNotReceiveOauthEntities() throws Exception {
        String source = new String(Files.readAllBytes(ROOT.resolve(
                "authentication/application/service/TenantAuthenticationFlowProvisioner.java")), StandardCharsets.UTF_8);
        assertThat(source).doesNotContain("administration.oauth.");
        assertThat(Files.exists(ROOT.resolve("platform/application/service/TenantInfoServiceImpl.java"))).isFalse();
        assertThat(Files.exists(ROOT.resolve("principal/application/service/TenantInfoServiceImpl.java"))).isTrue();
    }
}
