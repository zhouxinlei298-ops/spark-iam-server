package com.github.sparkzxl.oauth.administration.authentication.application.service;

import java.util.List;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantFlowSelectionRepository;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantFlowSelection;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/**
 * V2 TenantAuthenticationFlowProvisioner 测试。
 *
 * <p>验证新租户只创建 INHERIT_DEFAULT 选择，不复制 Flow Definition 和 Execution。</p>
 *
 * @author zhouxinlei
 * @since 2026-07-31
 */
@ExtendWith(MockitoExtension.class)
class TenantAuthenticationFlowProvisionerTest {

    @Mock
    private TenantFlowSelectionRepository tenantFlowSelectionRepository;

    @Test
    @SuppressWarnings("unchecked")
    void initializesInheritDefaultSelectionsOnly() {
        TenantAuthenticationFlowProvisioner provisioner = provisioner();

        provisioner.initializeDefaultFlows("tenant-a");

        ArgumentCaptor<List<TenantFlowSelection>> selectionsCaptor = ArgumentCaptor.forClass(List.class);
        verify(tenantFlowSelectionRepository).saveBatch(selectionsCaptor.capture());
        List<TenantFlowSelection> selections = selectionsCaptor.getValue();

        // 5 FlowType 全部 INHERIT_DEFAULT，不创建 Flow Definition / Execution
        assertEquals(5, selections.size());
        assertTrue(selections.stream().allMatch(s -> "INHERIT_DEFAULT".equals(s.getSelectionMode())));
        assertTrue(selections.stream().anyMatch(s -> "browser".equals(s.getFlowType())));
        assertTrue(selections.stream().anyMatch(s -> "direct-grant".equals(s.getFlowType())));
        assertTrue(selections.stream().anyMatch(s -> "social-login".equals(s.getFlowType())));
        assertTrue(selections.stream().anyMatch(s -> "oauth2-client-login".equals(s.getFlowType())));
        assertTrue(selections.stream().anyMatch(s -> "oidc-client-login".equals(s.getFlowType())));
    }

    private TenantAuthenticationFlowProvisioner provisioner() {
        return new TenantAuthenticationFlowProvisioner(tenantFlowSelectionRepository);
    }
}
