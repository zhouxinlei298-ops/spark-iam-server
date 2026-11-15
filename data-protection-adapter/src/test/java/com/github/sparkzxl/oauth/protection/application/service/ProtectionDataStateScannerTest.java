package com.github.sparkzxl.oauth.protection.application.service;

import com.github.sparkzxl.oauth.protection.application.port.ProtectionBulkBusinessGateway;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectionDataState;
import com.github.sparkzxl.oauth.protection.domain.repository.ProtectedFieldValueRepository;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 保护字段数据状态扫描器测试。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-14
 */
class ProtectionDataStateScannerTest {

    @Test
    void emptyFieldIsCompatibleWithBothPlainAndProtectedTargets() {
        ProtectionBulkBusinessGateway gateway = mock(ProtectionBulkBusinessGateway.class);
        ProtectedFieldValueRepository repository = mock(ProtectedFieldValueRepository.class);
        when(gateway.supports("USER")).thenReturn(true);
        when(gateway.countOwners("USER")).thenReturn(1L);
        when(gateway.countProtectedFieldOwners("USER", "EMAIL", "adp:v1:")).thenReturn(0L);
        when(gateway.countPlainFieldOwners("USER", "EMAIL", "adp:v1:")).thenReturn(0L);
        when(repository.countByScope("tenant-a", "USER", "EMAIL")).thenReturn(0L);
        when(repository.countCompleteByScope("tenant-a", "USER", "EMAIL")).thenReturn(0L);
        ProtectionDataStateScanner scanner = new ProtectionDataStateScanner(repository, gateway);

        assertThat(scanner.deriveFieldState("tenant-a", "USER", "EMAIL")).isEqualTo(ProtectionDataState.PLAIN);
        assertThat(scanner.isTargetState("tenant-a", "USER", "EMAIL", ProtectionDataState.PLAIN)).isTrue();
        assertThat(scanner.isTargetState("tenant-a", "USER", "EMAIL", ProtectionDataState.PROTECTED)).isTrue();
    }

    @Test
    void plainFieldDoesNotSatisfyProtectedTarget() {
        ProtectionBulkBusinessGateway gateway = mock(ProtectionBulkBusinessGateway.class);
        ProtectedFieldValueRepository repository = mock(ProtectedFieldValueRepository.class);
        when(gateway.supports("USER")).thenReturn(true);
        when(gateway.countOwners("USER")).thenReturn(1L);
        when(gateway.countProtectedFieldOwners("USER", "EMAIL", "adp:v1:")).thenReturn(0L);
        when(gateway.countPlainFieldOwners("USER", "EMAIL", "adp:v1:")).thenReturn(1L);
        when(repository.countByScope("tenant-a", "USER", "EMAIL")).thenReturn(0L);
        when(repository.countCompleteByScope("tenant-a", "USER", "EMAIL")).thenReturn(0L);
        ProtectionDataStateScanner scanner = new ProtectionDataStateScanner(repository, gateway);

        assertThat(scanner.isTargetState("tenant-a", "USER", "EMAIL", ProtectionDataState.PLAIN)).isTrue();
        assertThat(scanner.isTargetState("tenant-a", "USER", "EMAIL", ProtectionDataState.PROTECTED)).isFalse();
    }
}
