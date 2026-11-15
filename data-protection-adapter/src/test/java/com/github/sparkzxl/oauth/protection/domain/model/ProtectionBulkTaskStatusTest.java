package com.github.sparkzxl.oauth.protection.domain.model;

import java.util.Arrays;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 保护批量任务状态描述测试。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
class ProtectionBulkTaskStatusTest {

    @Test
    void everyStatusCarriesUniqueChineseDescription() {
        assertThat(ProtectionBulkTaskStatus.values()).allSatisfy(status ->
                assertThat(status.getDescription()).isNotBlank());
        assertThat(Arrays.stream(ProtectionBulkTaskStatus.values())
                .map(ProtectionBulkTaskStatus::getDescription)
                .collect(Collectors.toSet()))
                .hasSize(ProtectionBulkTaskStatus.values().length);
        assertThat(ProtectionBulkTaskStatus.PENDING.getDescription()).isEqualTo("待执行");
        assertThat(ProtectionBulkTaskStatus.ROLLBACK_REQUIRED.getDescription()).isEqualTo("需要回滚");
        assertThat(ProtectionBulkTaskStatus.PENDING.getCode()).isEqualTo("PENDING");
        assertThat(ProtectionBulkTaskStatus.fromCode("CANCELLED")).isEqualTo(ProtectionBulkTaskStatus.CANCELLED);
        assertThatThrownBy(() -> ProtectionBulkTaskStatus.fromCode("UNKNOWN"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
