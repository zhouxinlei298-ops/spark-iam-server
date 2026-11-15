package com.github.sparkzxl.security.keyring.infrastructure.cleanup;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 密钥环清理边界测试。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
class KeyringCleanupBoundaryTest {

    @Test
    void datasourceSchemesAndIdentityAreExactAndDoNotCarryCredentials() {
        assertEquals(
                "dev.example.test:3306/keyring_dev",
                ControlledKeyringCleanupRunner.Target.parse(
                        "jdbc:mysql://dev.example.test/keyring_dev")
                        .identity);
        assertEquals(
                "test.example.test:54321/keyring_test",
                ControlledKeyringCleanupRunner.Target.parse(
                        "jdbc:kingbase8://test.example.test/keyring_test")
                        .identity);
        assertEquals(
                "test.example.test:5432/keyring_test",
                ControlledKeyringCleanupRunner.Target.parse(
                        "jdbc:postgresql://test.example.test/keyring_test")
                        .identity);
        for (String url :
                new String[]{
                        "jdbc:mysql://username:password@dev.example.test/keyring_dev",
                        "jdbc:mysql://dev.example.test,prod.example.test/keyring_dev",
                        "jdbc:mysql://dev.example.test/keyring_dev?password=private",
                        "jdbc:mysql://dev.example.test/keyring%5fdev",
                        "jdbc:unknown://dev.example.test/keyring_dev"
                }) {
            CleanupException failure =
                    assertThrows(
                            CleanupException.class,
                            () -> ControlledKeyringCleanupRunner.Target.parse(url));
            assertEquals("BLOCKED_ENVIRONMENT", failure.getMessage());
            assertNull(failure.getCause());
        }
    }

    @Test
    void cleanupEntryCannotBeDiscoveredAsAStartupHook() throws Exception {
        for (String file :
                new String[]{
                        "KeyringCleanupCommand.java", "ControlledKeyringCleanupRunner.java"
                }) {
            String source =
                    new String(
                            Files.readAllBytes(
                                    Paths.get(
                                            "src/main/java/com/github/sparkzxl/security/keyring/infrastructure/cleanup/"
                                                    + file)),
                            StandardCharsets.UTF_8);
            assertFalse(source.contains("@Component"));
            assertFalse(source.contains("@Bean"));
            assertFalse(source.contains("implements ApplicationRunner"));
            assertFalse(source.contains("implements CommandLineRunner"));
            assertFalse(source.contains("SpringApplication.run"));
        }
    }
}
