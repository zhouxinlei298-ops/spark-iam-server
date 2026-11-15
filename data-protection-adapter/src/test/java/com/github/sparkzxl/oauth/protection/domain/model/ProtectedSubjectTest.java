package com.github.sparkzxl.oauth.protection.domain.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 保护主体值对象测试。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
class ProtectedSubjectTest {

    @Test
    void normalizesAndRejectsInvalidIdentity() {
        ProtectedSubject subject = ProtectedSubject.of(" tenant-a ", " USER ", 42L);

        assertThat(subject.getTenantId()).isEqualTo("tenant-a");
        assertThat(subject.getOwnerType()).isEqualTo("USER");
        assertThat(subject.getOwnerId()).isEqualTo(42L);
        assertThatThrownBy(() -> ProtectedSubject.of("", "USER", 42L))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ProtectedSubject.of("tenant-a", "USER", 0L))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
