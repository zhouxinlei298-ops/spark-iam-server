package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.support.ArgumentException;
import java.util.Collections;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssPurposeBindingCommand;
import com.github.sparkzxl.oauth.administration.platform.application.model.TenantOssBindingDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.TenantOssBootstrapDTO;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssManagementEnvironment;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssManagementRepository;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPlatformManagementAccess;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPublicationQueue;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPublicationReceipt;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPublicationScope;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPublicationTargetDefinition;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssStorageDefinition;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssPublicationTarget;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.OssPublicationConfigMapper;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.OssPublicationTargetMapper;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.OssPublicationTenantMapper;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.OssPurposeBindingMapper;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.bootstrap.DatabaseTenantOssBootstrapProvisioner;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.beans.factory.ObjectProvider;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 租户OSS引导Provisioner测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class TenantOssBootstrapProvisionerTest {

    private static final String TENANT_ID = "tenant-a";
    private static final String ACTOR = "operator-a";
    private static final Long CONFIG_ID = 11L;
    private static final Long TARGET_ID = 21L;

    @Mock
    private OssPlatformManagementAccess access;
    @Mock
    private OssManagementRepository repository;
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

    private DatabaseTenantOssBootstrapProvisioner provisioner;

    @BeforeEach
    void setUp() {
        provisioner = new DatabaseTenantOssBootstrapProvisioner(
                access, repository, environmentProvider, publications, targetMapper,
                targetTenantMapper, targetConfigMapper, bindingMapper);
        when(environmentProvider.getObject()).thenReturn(environment);
        when(environment.target()).thenReturn(targetDefinition());
        when(targetTenantMapper.findByTargetIds(any())).thenReturn(Collections.singletonList(
                new com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssPublicationTenant()
                        .setTargetId(TARGET_ID).setTenantId(TENANT_ID)));
        when(targetConfigMapper.findByTargetIds(any())).thenReturn(Collections.singletonList(
                new com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssPublicationConfig()
                        .setTargetId(TARGET_ID).setConfigId(CONFIG_ID)));
        when(access.requiredActor()).thenReturn(ACTOR);
        when(repository.page(any(Page.class), any())).thenReturn(configPage());
        when(targetMapper.findEnabledTargets(1)).thenReturn(Collections.singletonList(targetRow()));
        when(targetConfigMapper.findConfigIdsByTargetId(TARGET_ID)).thenReturn(java.util.Arrays.asList(CONFIG_ID, 12L));
        when(targetTenantMapper.findTenantIdsByTargetId(TARGET_ID)).thenReturn(Collections.singletonList(TENANT_ID));
        when(targetMapper.claimManagedTarget(TARGET_ID)).thenReturn(Collections.singletonList(targetRow()));
        when(repository.dictionaryEnabled("oss_purpose", "BUSINESS_ATTACHMENT")).thenReturn(true);
    }

    @Test
    void optionsUseCompletePlatformQueryAndReuseTargetRows() {
        when(repository.enabledPlatformBindings()).thenReturn(Collections.emptyList());
        assertThat(provisioner.options().getSelectableBindings()).hasSize(1);
        verify(repository).enabledPlatformBindings();
        verify(repository, never()).bindings(any(Page.class));
        verify(targetMapper, never()).findAllTargets();
        verify(targetTenantMapper).findByTargetIds(any());
        verify(targetConfigMapper).findByTargetIds(any());
    }

    @Test
    void disabledPlanDoesNothing() {
        assertThat(provisioner.provision(TENANT_ID, new TenantOssBootstrapDTO())).isZero();
        assertThat(provisioner.provision(TENANT_ID, null)).isZero();

        verifyNoInteractions(access, repository, environmentProvider, publications, targetMapper,
                targetTenantMapper, targetConfigMapper, bindingMapper);
    }

    @Test
    void selectedTargetInsertsRelationBindingAndEnqueuesOnce() {
        TenantOssBindingDTO publicAsset = binding();
        publicAsset.setPurpose("PUBLIC_ASSET");
        publicAsset.setConfigId(12L);
        TenantOssBootstrapDTO plan = plan(binding(), publicAsset);
        when(targetTenantMapper.countByTargetIdAndTenantId(TARGET_ID, TENANT_ID)).thenReturn(0L, 1L);
        when(targetTenantMapper.insertRelation(anyLong(), eq(TARGET_ID), eq(TENANT_ID), any(), eq(ACTOR)))
                .thenReturn(1);
        when(repository.claimVersion(CONFIG_ID)).thenReturn(config());
        when(repository.claimVersion(12L)).thenReturn(configBuilder().id(12L).purpose("PUBLIC_ASSET").build());
        when(repository.dictionaryEnabled("oss_purpose", "PUBLIC_ASSET")).thenReturn(true);
        when(bindingMapper.countBindingIdentity(eq("apollo-file"), eq("TENANT"), eq(TENANT_ID),
                anyString())).thenReturn(0L);
        when(bindingMapper.insertBinding(anyLong(), eq("apollo-file"), eq("TENANT"),
                eq(TENANT_ID), anyString(), anyLong(), eq(1), anyLong(), anyLong(), any(), eq(ACTOR))).thenReturn(1);
        when(publications.enqueue(any(OssPublicationTargetDefinition.class), anyString(), eq(ACTOR)))
                .thenReturn(new OssPublicationReceipt(31, 1, "PENDING"));

        assertThat(provisioner.provision(TENANT_ID, plan)).isEqualTo(1);

        verify(targetTenantMapper).insertRelation(anyLong(), eq(TARGET_ID), eq(TENANT_ID), any(), eq(ACTOR));
        verify(bindingMapper, times(2)).insertBinding(anyLong(), eq("apollo-file"), eq("TENANT"),
                eq(TENANT_ID), anyString(), anyLong(), eq(1), anyLong(), anyLong(), any(), eq(ACTOR));
        ArgumentCaptor<OssPublicationTargetDefinition> targetCaptor =
                ArgumentCaptor.forClass(OssPublicationTargetDefinition.class);
        verify(publications).enqueue(targetCaptor.capture(), anyString(), eq(ACTOR));
        assertThat(targetCaptor.getValue().getScope().getTargetId()).isEqualTo(TARGET_ID);
        assertThat(targetCaptor.getValue().getScope().getTenantIds()).containsExactly(TENANT_ID);
    }

    @Test
    void disabledConfigIsRejectedBeforeWritingBindingOrPublication() {
        when(targetTenantMapper.countByTargetIdAndTenantId(TARGET_ID, TENANT_ID)).thenReturn(0L);
        when(targetTenantMapper.insertRelation(anyLong(), eq(TARGET_ID), eq(TENANT_ID), any(), eq(ACTOR)))
                .thenReturn(1);
        when(repository.claimVersion(CONFIG_ID)).thenReturn(
                configBuilder().writeEnabled(false).build());

        assertThatThrownBy(() -> provisioner.provision(TENANT_ID, plan(binding())))
                .isInstanceOf(ArgumentException.class)
                .hasMessage("OSS存储配置不允许新增用途绑定");

        verify(bindingMapper, never()).insertBinding(anyLong(), anyString(), anyString(),
                anyString(), anyString(), anyLong(), anyInt(), anyLong(), anyLong(), any(), anyString());
        verifyNoInteractions(publications);
    }

    @Test
    void retiredConfigIsRejected() {
        when(targetTenantMapper.countByTargetIdAndTenantId(TARGET_ID, TENANT_ID)).thenReturn(0L);
        when(targetTenantMapper.insertRelation(anyLong(), eq(TARGET_ID), eq(TENANT_ID), any(), eq(ACTOR)))
                .thenReturn(1);
        when(repository.claimVersion(CONFIG_ID)).thenReturn(configBuilder().retired(true).build());

        assertThatThrownBy(() -> provisioner.provision(TENANT_ID, plan(binding())))
                .isInstanceOf(ArgumentException.class)
                .hasMessage("OSS存储配置不允许新增用途绑定");

        verify(bindingMapper, never()).insertBinding(anyLong(), anyString(), anyString(),
                anyString(), anyString(), anyLong(), anyInt(), anyLong(), anyLong(), any(), anyString());
        verifyNoInteractions(publications);
    }

    @Test
    void disabledPurposeIsRejected() {
        when(repository.dictionaryEnabled("oss_purpose", "BUSINESS_ATTACHMENT")).thenReturn(false);
        when(targetTenantMapper.countByTargetIdAndTenantId(TARGET_ID, TENANT_ID)).thenReturn(0L);
        when(targetTenantMapper.insertRelation(anyLong(), eq(TARGET_ID), eq(TENANT_ID), any(), eq(ACTOR)))
                .thenReturn(1);
        when(repository.claimVersion(CONFIG_ID)).thenReturn(config());

        assertThatThrownBy(() -> provisioner.provision(TENANT_ID, plan(binding())))
                .isInstanceOf(ArgumentException.class)
                .hasMessage("OSS存储配置不允许新增用途绑定");

        verify(bindingMapper, never()).insertBinding(anyLong(), anyString(), anyString(),
                anyString(), anyString(), anyLong(), anyInt(), anyLong(), anyLong(), any(), anyString());
        verifyNoInteractions(publications);
    }

    @Test
    void existingTenantPurposeIsRejected() {
        when(targetTenantMapper.countByTargetIdAndTenantId(TARGET_ID, TENANT_ID)).thenReturn(0L);
        when(targetTenantMapper.insertRelation(anyLong(), eq(TARGET_ID), eq(TENANT_ID), any(), eq(ACTOR)))
                .thenReturn(1);
        when(repository.claimVersion(CONFIG_ID)).thenReturn(config());
        when(bindingMapper.countBindingIdentity("apollo-file", "TENANT", TENANT_ID,
                "BUSINESS_ATTACHMENT")).thenReturn(1L);

        assertThatThrownBy(() -> provisioner.provision(TENANT_ID, plan(binding())))
                .isInstanceOf(ArgumentException.class)
                .hasMessage("OSS用途绑定已存在");

        verify(bindingMapper, never()).insertBinding(anyLong(), anyString(), anyString(),
                anyString(), anyString(), anyLong(), anyInt(), anyLong(), anyLong(), any(), anyString());
        verifyNoInteractions(publications);
    }

    @Test
    void auditPurposeRequiresCurrentPrivateBucketVerification() {
        TenantOssBindingDTO auditBinding = binding();
        auditBinding.setPurpose("AUDIT_ARCHIVE");
        when(repository.dictionaryEnabled("oss_purpose", "AUDIT_ARCHIVE")).thenReturn(true);
        when(targetTenantMapper.countByTargetIdAndTenantId(TARGET_ID, TENANT_ID)).thenReturn(0L);
        when(targetTenantMapper.insertRelation(anyLong(), eq(TARGET_ID), eq(TENANT_ID), any(), eq(ACTOR)))
                .thenReturn(1);
        when(repository.claimVersion(CONFIG_ID)).thenReturn(configBuilder().purpose("AUDIT_ARCHIVE").build());
        when(repository.privateBucketVerified(CONFIG_ID, 3)).thenReturn(false);

        assertThatThrownBy(() -> provisioner.provision(TENANT_ID, plan(auditBinding)))
                .isInstanceOf(ArgumentException.class)
                .hasMessage("OSS私有桶尚未通过验证");

        verify(bindingMapper, never()).insertBinding(anyLong(), anyString(), anyString(),
                anyString(), anyString(), anyLong(), anyInt(), anyLong(), anyLong(), any(), anyString());
        verifyNoInteractions(publications);
    }

    private TenantOssBootstrapDTO plan(TenantOssBindingDTO... bindings) {
        return new TenantOssBootstrapDTO().setEnabled(true)
                .setBindings(java.util.Arrays.asList(bindings));
    }

    private TenantOssBindingDTO binding() {
        return new TenantOssBindingDTO().setServiceCode("apollo-file")
                .setPurpose("BUSINESS_ATTACHMENT").setConfigId(CONFIG_ID).setTargetId(TARGET_ID)
                .setEnabled(true);
    }

    private Page<OssStorageDefinition> configPage() {
        Page<OssStorageDefinition> page = new Page<>(1, 100);
        page.setRecords(Collections.singletonList(config()));
        return page;
    }

    private OssStorageDefinition config() {
        return configBuilder().build();
    }

    private OssStorageDefinition.OssStorageDefinitionBuilder configBuilder() {
        return OssStorageDefinition.builder().id(CONFIG_ID).clientId("fixed-client")
                .name("业务附件").purpose("BUSINESS_ATTACHMENT").clientType("rustfs")
                .endpoint("http://oss.local").bucketName("bucket").revision(3)
                .locationRevision(1).writeEnabled(true).readEnabled(true).version(4)
                .format("png");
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
                        Collections.emptyList(), Collections.singletonList(CONFIG_ID)));
    }
}
