package com.github.sparkzxl.oauth.protection.domain.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 保护批量任务操作类型测试。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
class ProtectionBulkOperationTypeTest {

    @Test
    void exposesStableCodeAndChineseDescription() {
        assertThat(ProtectionBulkOperationType.ENCRYPT.getCode()).isEqualTo("ENCRYPT");
        assertThat(ProtectionBulkOperationType.ENCRYPT.getDescription()).isEqualTo("加密");
        assertThat(ProtectionBulkOperationType.DECRYPT.getCode()).isEqualTo("DECRYPT");
        assertThat(ProtectionBulkOperationType.DECRYPT.getDescription()).isEqualTo("解密");
        assertThat(ProtectionBulkOperationType.fromCode("DECRYPT"))
                .isEqualTo(ProtectionBulkOperationType.DECRYPT);
        assertThatThrownBy(() -> ProtectionBulkOperationType.fromCode("UNKNOWN"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
