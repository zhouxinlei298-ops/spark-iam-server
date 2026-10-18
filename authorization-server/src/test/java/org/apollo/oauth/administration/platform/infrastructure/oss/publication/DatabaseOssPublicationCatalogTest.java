package org.apollo.oauth.administration.platform.infrastructure.oss.publication;

import java.util.*;
import org.apollo.oauth.administration.platform.application.port.oss.*;
import org.apollo.oauth.administration.platform.infrastructure.entity.OssPublicationTarget;
import org.apollo.oauth.administration.platform.infrastructure.mapper.OssPublicationConfigMapper;
import org.apollo.oauth.administration.platform.infrastructure.mapper.OssPublicationTargetMapper;
import org.apollo.oauth.administration.platform.infrastructure.mapper.OssPublicationTenantMapper;
import org.apollo.oauth.administration.platform.infrastructure.mapper.OssPurposeBindingMapper;
import org.apollo.oauth.administration.platform.infrastructure.mapper.OssStorageConfigMapper;
import org.apollo.oauth.administration.principal.infrastructure.mapper.TenantInfoMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 撤销快照使用空范围，读取复用队列锁定的目标。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
class DatabaseOssPublicationCatalogTest {
    private final OssPublicationTargetMapper jdbc = mock(OssPublicationTargetMapper.class);
    private final OssPublicationTenantMapper tenantJdbc = mock(OssPublicationTenantMapper.class);
    private final OssPublicationConfigMapper configJdbc = mock(OssPublicationConfigMapper.class);
    private final DatabaseOssPublicationCatalog catalog =
            new DatabaseOssPublicationCatalog(
                    jdbc,
                    tenantJdbc,
                    configJdbc,
                    mock(TenantInfoMapper.class),
                    mock(OssStorageConfigMapper.class),
                    mock(OssPurposeBindingMapper.class),
                    mock(OssManagementEnvironment.class));

    @Test
    void disabledTargetRevokesMountedConfigsAndHistoricalTenantQualification() {
        OssPublicationTarget row = target(0);
        ranges();
        OssPublicationScope scope = catalog.hydrate(row, "test").getScope();
        assertThat(scope.getServiceCode()).isEqualTo("apollo-file");
        assertThat(scope.getTenantScope()).isEqualTo("SELECTED");
        assertThat(scope.getTenantIds()).isEmpty();
        assertThat(scope.getConfigIds()).isEmpty();
        verifyRangesOnly();
    }

    @Test
    void enabledTargetRetainsExplicitTenantAndConfigScopeWithoutReloadingTarget() {
        ranges();
        OssPublicationTargetDefinition definition = catalog.hydrate(target(1), "test");
        assertThat(definition.getDataId()).isEqualTo("apollo-oss-config-file.yaml");
        assertThat(definition.getScope().getTenantIds()).containsExactly("tenant-a");
        assertThat(definition.getScope().getConfigIds()).containsExactly(12L);
        verifyRangesOnly();
    }

    @Test
    void targetCollectionUsesTwoBatchQueriesAndRetainsNames() {
        OssPublicationTarget first = target(1);
        first.setName("文件分发");
        OssPublicationTarget second = target(1);
        second.setId(8L);
        second.setName("资源分发");
        when(tenantJdbc.findByTargetIds(Arrays.asList(7L, 8L))).thenReturn(Arrays.asList(
                new org.apollo.oauth.administration.platform.infrastructure.entity.OssPublicationTenant()
                        .setTargetId(7L).setTenantId("tenant-a"),
                new org.apollo.oauth.administration.platform.infrastructure.entity.OssPublicationTenant()
                        .setTargetId(8L).setTenantId("tenant-b")));
        when(configJdbc.findByTargetIds(Arrays.asList(7L, 8L))).thenReturn(Arrays.asList(
                new org.apollo.oauth.administration.platform.infrastructure.entity.OssPublicationConfig()
                        .setTargetId(7L).setConfigId(12L),
                new org.apollo.oauth.administration.platform.infrastructure.entity.OssPublicationConfig()
                        .setTargetId(8L).setConfigId(13L)));
        List<OssPublicationTargetDefinition> rows = OssPublicationTargetHydrator.hydrate(
                Arrays.asList(first, second), jdbc, tenantJdbc, configJdbc, "test");
        assertThat(rows.get(0).getName()).isEqualTo("文件分发");
        assertThat(rows.get(1).getScope().getConfigIds()).containsExactly(13L);
        assertThat(rows.get(1).getScope().getTenantIds()).containsExactly("tenant-b");
        verify(tenantJdbc).findByTargetIds(Arrays.asList(7L, 8L));
        verify(configJdbc).findByTargetIds(Arrays.asList(7L, 8L));
        verifyNoMoreInteractions(jdbc);
        verifyNoMoreInteractions(tenantJdbc, configJdbc);
    }

    private void ranges() {
        when(tenantJdbc.findTenantIdsByTargetId(7L)).thenReturn(Collections.singletonList("tenant-a"));
        when(configJdbc.findConfigIdsByTargetId(7L)).thenReturn(Collections.singletonList(12L));
    }

    private void verifyRangesOnly() {
        verify(tenantJdbc, times(1)).findTenantIdsByTargetId(7L);
        verify(configJdbc, times(1)).findConfigIdsByTargetId(7L);
        verifyNoMoreInteractions(jdbc);
        verifyNoMoreInteractions(tenantJdbc, configJdbc);
    }

    private OssPublicationTarget target(int enabled) {
        OssPublicationTarget row = new OssPublicationTarget();
        row.setId(7L);
        row.setServiceCode("apollo-file");
        row.setTenantScope("SELECTED");
        row.setEnabled(enabled);
        row.setNamespaceId("test");
        row.setGroupName("DEFAULT_GROUP");
        row.setDataId("apollo-oss-config-file.yaml");
        return row;
    }
}
