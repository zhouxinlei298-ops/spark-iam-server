package com.github.sparkzxl.oauth.architecture;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

/** Phase 5.2 已清零的直接持久化依赖不允许回流。 */
class OauthPrincipalSnapshotBoundaryTest {
    @Test
    void oauthMustNotReferencePrincipalPersistence() throws Exception {
        Path root = Paths.get("src/main/java/com/github/sparkzxl/oauth/administration/oauth");
        try (Stream<Path> files = Files.walk(root)) {
            for (Path file : (Iterable<Path>) files.filter(p -> p.toString().endsWith(".java"))::iterator) {
                String source = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
                assertThat(source).as(file.toString()).doesNotContain(
                        "principal.infrastructure.entity.", "principal.infrastructure.mapper.",
                        "principal.infrastructure.repository.", "principal.domain.repository.");
            }
        }
    }
}
