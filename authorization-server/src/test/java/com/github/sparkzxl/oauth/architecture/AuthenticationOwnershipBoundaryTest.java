package com.github.sparkzxl.oauth.architecture;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Guards Phase 4B ownership and prevents persistence dependencies from returning. */
class AuthenticationOwnershipBoundaryTest {
    @Test
    void oauthMustNotReadAuthenticationAttemptOrDevicePersistence() throws Exception {
        Path root = Paths.get("src/main/java/com/github/sparkzxl/oauth/administration/oauth");
        try (Stream<Path> files = Files.walk(root)) {
            for (Path file : (Iterable<Path>) files.filter(p -> p.toString().endsWith(".java"))::iterator) {
                String source = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
                assertThat(source).as(file.toString()).doesNotContain(
                        "authentication.infrastructure.entity.ClientAuthAttempt",
                        "authentication.domain.repository.ClientAuthAttempt",
                        "authentication.infrastructure.entity.MfaTrustedDevice",
                        "authentication.domain.repository.MfaTrustedDevice");
            }
        }
    }

    @Test
    void runtimeMustNotOwnVerificationPolicyManagement() throws Exception {
        Path root = Paths.get("src/main/java/com/github/sparkzxl/oauth/iam");
        try (Stream<Path> files = Files.walk(root)) {
            assertThat(files.filter(p -> p.getFileName().toString().startsWith("ApplicationVerificationPolicy")))
                    .isEmpty();
        }
    }
}
