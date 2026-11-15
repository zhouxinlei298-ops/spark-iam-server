package com.github.sparkzxl.oauth.administration.oauth.infrastructure.adapter;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClientFlowBinding;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper.ApplicationClientFlowBindingMapper;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantFlowSelection;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantFlowSelectionRepository;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.adapter.TenantFlowSelectionQueryAdapter;
import com.github.sparkzxl.oauth.administration.shared.contract.flow.FlowSelectionSnapshot;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class FlowSelectionQueryAdaptersTest {
    private final ApplicationClientFlowBindingMapper clients = mock(ApplicationClientFlowBindingMapper.class);
    private final TenantFlowSelectionRepository tenants = mock(TenantFlowSelectionRepository.class);
    private final ClientFlowBindingQueryAdapter clientQuery = new ClientFlowBindingQueryAdapter(clients);
    private final TenantFlowSelectionQueryAdapter tenantQuery = new TenantFlowSelectionQueryAdapter(tenants);

    @Test
    @SuppressWarnings("unchecked")
    void clientQueryPreservesClientAndTypePredicatesAndReturnsDetachedSnapshot() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), ApplicationClientFlowBinding.class);
        ApplicationClientFlowBinding row = new ApplicationClientFlowBinding()
                .setSelectionMode("CUSTOM").setCustomFlowKey("custom-client");
        when(clients.selectOne(any())).thenReturn(row);
        FlowSelectionSnapshot snapshot = clientQuery.findClientBinding("app-a", "browser");
        row.setSelectionMode("INHERIT_DEFAULT");
        assertThat(snapshot).isEqualTo(new FlowSelectionSnapshot("CUSTOM", "custom-client"));
        ArgumentCaptor<LambdaQueryWrapper> capture = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(clients).selectOne(capture.capture());
        assertThat(capture.getValue().getSqlSegment()).contains("client_id", "flow_type");
        assertThat(capture.getValue().getParamNameValuePairs().values()).containsExactlyInAnyOrder("app-a", "browser");
    }

    @Test
    @SuppressWarnings("unchecked")
    void tenantQueryPreservesTenantAndTypePredicates() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), TenantFlowSelection.class);
        when(tenants.getOne(any())).thenReturn(new TenantFlowSelection()
                .setSelectionMode("CUSTOM").setCustomFlowKey("custom-tenant"));
        assertThat(tenantQuery.findTenantSelection("tenant-a", "browser"))
                .isEqualTo(new FlowSelectionSnapshot("CUSTOM", "custom-tenant"));
        ArgumentCaptor<LambdaQueryWrapper> capture = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(tenants).getOne(capture.capture());
        assertThat(capture.getValue().getSqlSegment()).contains("tenant_id", "flow_type");
        assertThat(capture.getValue().getParamNameValuePairs().values()).containsExactlyInAnyOrder("tenant-a", "browser");
    }

    @Test
    void missingSelectionDoesNotInventDefaultSnapshot() {
        assertThat(clientQuery.findClientBinding("missing", "browser")).isNull();
        assertThat(tenantQuery.findTenantSelection("missing", "browser")).isNull();
    }

    @Test
    void sourceFailureIsNotConvertedToMissingSelection() {
        IllegalStateException failure = new IllegalStateException("source unavailable");
        when(clients.selectOne(any())).thenThrow(failure);
        when(tenants.getOne(any())).thenThrow(failure);
        assertThatThrownBy(() -> clientQuery.findClientBinding("app-a", "browser")).isSameAs(failure);
        assertThatThrownBy(() -> tenantQuery.findTenantSelection("tenant-a", "browser")).isSameAs(failure);
    }
}
