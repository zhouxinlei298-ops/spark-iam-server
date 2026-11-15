package com.github.sparkzxl.oauth.bff.infrastructure.config;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BffRecoveryVocabularyContractTest {

    @Test
    void recoveryValidatorMustUseFrameworkContractInsteadOfMirroringDefaults() throws IOException {
        Path source = Paths.get("src/main/java/com/github/sparkzxl/oauth/bff/infrastructure/config",
                "BffRecoveryTtlContractValidator.java");
        String text = new String(Files.readAllBytes(source), java.nio.charset.StandardCharsets.UTF_8);

        assertTrue(text.contains("AuthorizationServerWebContracts.DEFAULT_INTERACTION_TTL"));
        assertFalse(text.contains("Duration.ofMinutes(5)"));
        assertFalse(text.contains("spark-iam.authorization-server.web.interaction-ttl"));
        assertFalse(text.contains("spark-iam.authorization-server.web.interaction-recovery-ttl"));
    }
}
