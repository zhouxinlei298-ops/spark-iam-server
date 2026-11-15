package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 安全Recovery编码Generator测试。
 *
 * @author zhouxinlei
 * @since 2026-09-12
 */
class SecureRecoveryCodeGeneratorTest {

    private static final String ALLOWED_CHARACTERS = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";

    private final SecureRecoveryCodeGenerator generator = new SecureRecoveryCodeGenerator();

    @Test
    void generatesATenCodeBatchWithReadableButStrongFormat() {
        List<String> codes = generator.generate();

        assertThat(codes).hasSize(10);
        assertThat(new HashSet<>(codes)).hasSize(10);
        assertThat(codes).allSatisfy(code -> {
            assertThat(code).matches("(.{5}-){2}.{5}");
            String compact = code.replace("-", "");
            assertThat(compact).hasSize(15);
            for (char character : compact.toCharArray()) {
                assertThat(ALLOWED_CHARACTERS.indexOf(character))
                        .as("recovery code character %s must avoid ambiguous glyphs", character)
                        .isNotNegative();
            }
        });
    }

    @Test
    void doesNotReuseCodesAcrossBatches() {
        List<String> first = generator.generate();
        List<String> second = generator.generate();

        assertThat(first).doesNotContainAnyElementsOf(second);
    }
}
