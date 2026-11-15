package com.github.sparkzxl.oauth.architecture;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class ProtectionRegistrationBoundaryTest {
    @Test
    void platformRegistryAndBulkGatewayMustNotKnowBusinessPersistence() throws Exception {
        Path root = Paths.get("src/main/java/com/github/sparkzxl/oauth/administration/platform/infrastructure/adapter");
        for (String name : new String[]{"BusinessProtectedEntityRegistryImpl", "ProtectedFieldBulkBusinessGateway", "ProtectedFieldRegistrations"}) {
            String source = new String(Files.readAllBytes(root.resolve(name + ".java")), StandardCharsets.UTF_8);
            assertThat(source).as(name).doesNotContain("principal.infrastructure.", "principal.domain.repository.");
        }
    }
}
