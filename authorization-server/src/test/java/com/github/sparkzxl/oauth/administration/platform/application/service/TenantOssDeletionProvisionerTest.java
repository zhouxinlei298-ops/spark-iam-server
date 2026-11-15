package com.github.sparkzxl.oauth.administration.platform.application.service;

import java.util.Collections;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssPurposeBindingCommand;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssManagementEnvironment;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPlatformManagementAccess;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPublicationQueue;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPublicationReceipt;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPublicationScope;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPublicationTargetDefinition;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssPublicationTarget;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.OssPublicationConfigMapper;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.OssPublicationTargetMapper;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.OssPublicationTenantMapper;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.OssPurposeBindingMapper;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.bootstrap.DatabaseTenantOssDeletionProvisioner;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.TenantInfoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.beans.factory.ObjectProvider;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 租户OSSDeletionProvisioner测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class TenantOssDeletionProvisionerTest {

    private static final String TENANT_ID = "tenant-a";
    private static final String ACTOR = "operator-a";
    private static final Long CONFIG_ID = 11L;
    private static final Long TARGET_ID = 21L;

    @Mock
    private OssPlatformManagementAccess access;
    @Mock
    private ObjectProvider<OssManagementEnvironment> environmentProvider;
    @Mock
    private OssManagementEnvironment environment;
    @Mock
    private OssPublicationQueue publications;
    @Mock
    private OssPublicationTargetMapper targetMapper;
    @Mock
    private OssPublicationTenantMapper targetTenantMapper;
    @Mock
    private OssPublicationConfigMapper targetConfigMapper;
    @Mock
    private OssPurposeBindingMapper bindingMapper;
    @Mock
    private TenantInfoRepository tenantInfoRepository;

    private DatabaseTenantOssDeletionProvisioner provisioner;

    @BeforeEach
    void setUp() {
        provisioner = new DatabaseTenantOssDeletionProvisioner(
                access, environmentProvider, publications, targetMapper,
                targetTenantMapper, targetConfigMapper, bindingMapper, tenantInfoRepository);
        when(targetTenantMapper.findByTargetIds(any())).thenReturn(Collections.singletonList(
                new com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssPublicationTenant()
                        .setTargetId(TARGET_ID).setTenantId(TENANT_ID)));
        when(targetConfigMapper.findByTargetIds(any())).thenReturn(Collections.singletonList(
                new com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssPublicationConfig()
                        .setTargetId(TARGET_ID).setConfigId(CONFIG_ID)));
        when(access.requiredActor()).thenReturn(ACTOR);
        when(environmentProvider.getObject()).thenReturn(environment);
        when(environment.target()).thenReturn(targetDefinition());
    }

    @Test
    void deletesTenantOssAuthorizationAndRepublishesAffectedSelectedTarget() {
        when(tenantInfoRepository.claimUploadInitialization(TENANT_ID))
                .thenReturn(Collections.singletonList(TENANT_ID));
        when(bindingMapper.findTenantBindings("TENANT", TENANT_ID))
                .thenReturn(Collections.singletonList(binding()));
        when(targetMapper.findEnabledTargets(1))
                .thenReturn(Collections.singletonList(targetRow()));
        when(targetConfigMapper.findConfigIdsByTargetId(TARGET_ID)).thenReturn(Collections.singletonList(CONFIG_ID));
        when(targetTenantMapper.findTenantIdsByTargetId(TARGET_ID)).thenReturn(Collections.singletonList(TENANT_ID));
        when(targetMapper.claimManagedTarget(TARGET_ID))
                .thenReturn(Collections.singletonList(targetRow()));
        when(publications.enqueue(any(OssPublicationTargetDefinition.class), anyString(), eq(ACTOR)))
                .thenReturn(new OssPublicationReceipt(31, 2, "PENDING"));

        provisioner.delete(TENANT_ID);

        InOrder order = inOrder(
                tenantInfoRepository, bindingMapper, targetMapper, targetTenantMapper,
                targetConfigMapper, publications);
        order.verify(tenantInfoRepository).claimUploadInitialization(TENANT_ID);
        order.verify(bindingMapper).findTenantBindings("TENANT", TENANT_ID);
        order.verify(bindingMapper).deleteTenantBindings("TENANT", TENANT_ID);
        order.verify(targetTenantMapper).deleteByTenantId(TENANT_ID);
        order.verify(targetMapper).claimManagedTarget(TARGET_ID);
        ArgumentCaptor<OssPublicationTargetDefinition> targetCaptor =
                ArgumentCaptor.forClass(OssPublicationTargetDefinition.class);
        order.verify(publications).enqueue(targetCaptor.capture(), anyString(), eq(ACTOR));
        assertThat(targetCaptor.getValue().getScope().getTargetId()).isEqualTo(TARGET_ID);
        assertThat(targetCaptor.getValue().getScope().getTenantIds()).containsExactly(TENANT_ID);
    }

    @Test
    void deletesRelationsWhenNoTenantAuthorizationExistsAndDoesNotPublish() {
        when(tenantInfoRepository.claimUploadInitialization(TENANT_ID))
                .thenReturn(Collections.singletonList(TENANT_ID));
        when(bindingMapper.findTenantBindings("TENANT", TENANT_ID)).thenReturn(Collections.emptyList());
        when(targetMapper.findEnabledTargets(1)).thenReturn(Collections.emptyList());

        provisioner.delete(TENANT_ID);

        verify(bindingMapper).deleteTenantBindings("TENANT", TENANT_ID);
        verify(targetTenantMapper).deleteByTenantId(TENANT_ID);
        verifyNoInteractions(publications);
    }

    @Test
    void requiresManagementActorBeforeChangingOssAuthorization() {
        when(access.requiredActor()).thenThrow(new IllegalStateException("管理身份不足"));

        assertThatThrownBy(() -> provisioner.delete(TENANT_ID)).isInstanceOf(RuntimeException.class);

        verify(bindingMapper, never()).findTenantBindings(anyString(), anyString());
        verify(bindingMapper, never()).deleteTenantBindings(anyString(), anyString());
        verify(targetTenantMapper, never()).deleteByTenantId(anyString());
        verifyNoInteractions(publications);
    }

    @Test
    void requiresUploadInitializationClaimBeforeDeletingTenantOssData() {
        when(tenantInfoRepository.claimUploadInitialization(TENANT_ID)).thenReturn(Collections.emptyList());

        assertThatThrownBy(() -> provisioner.delete(TENANT_ID))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("租户不存在");

        verifyNoInteractions(bindingMapper, targetTenantMapper, publications);
    }

    private OssPurposeBindingCommand binding() {
        OssPurposeBindingCommand command = new OssPurposeBindingCommand();
        command.setServiceCode("apollo-file");
        command.setScopeType("TENANT");
        command.setScopeId(TENANT_ID);
        command.setPurpose("BUSINESS_ATTACHMENT");
        command.setConfigId(CONFIG_ID);
        command.setEnabled(true);
        return command;
    }

    private OssPublicationTarget targetRow() {
        return new OssPublicationTarget().setId(TARGET_ID)
                .setNamespaceId("local-namespace").setGroupName("DEFAULT_GROUP")
                .setDataId("apollo-oss-config.yaml").setServiceCode("apollo-file")
                .setName("文件服务").setTenantScope("SELECTED").setEnabled(1);
    }

    private OssPublicationTargetDefinition targetDefinition() {
        return new OssPublicationTargetDefinition("local-namespace", "DEFAULT_GROUP", "local")
                .withScope(new OssPublicationScope(TARGET_ID, "apollo-file", "SELECTED",
                        Collections.singletonList(TENANT_ID), Collections.singletonList(CONFIG_ID)));
    }
}
