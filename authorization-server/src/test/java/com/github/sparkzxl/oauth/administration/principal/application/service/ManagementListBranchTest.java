package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import java.util.Arrays;
import java.util.Collections;
import com.github.sparkzxl.oauth.administration.principal.application.service.ExtendedAttributeService;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.executor.RBACExecutorFactory;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.UserRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.UserRoleRelationRepository;
import com.github.sparkzxl.oauth.administration.principal.application.model.EnterpriseDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.OrganizationDTO;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.EnterpriseRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.OrganizationRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.OrganizationGroupRepository;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.AreaRepository;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.DictRepository;
import com.github.sparkzxl.oauth.administration.shared.application.port.CurrentTenantProvider;
import com.github.sparkzxl.oauth.protection.application.port.UserCenterProtectionOperations;
import com.github.sparkzxl.protection.sdk.spring.ProtectedQueryCriteriaApplier;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 管理查询的ID集合与缓存旁路也必须有数据库边界，完整查询保留原行为。 */
class ManagementListBranchTest {

    @Test
    void managementOrganizationIdListAvoidsUnboundedListByIds() {
        OrganizationRepository repository = mock(OrganizationRepository.class);
        OrganizationServiceImpl service = new OrganizationServiceImpl(repository, mock(OrganizationGroupRepository.class),
                mock(ExtendedAttributeService.class), mock(PrincipalDefaultsService.class));
        OrganizationDTO query = new OrganizationDTO();
        query.setIdList(Arrays.asList(1L, 2L));
        when(repository.list(any(QueryWrapper.class))).thenAnswer(invocation -> {
            QueryWrapper<?> wrapper = invocation.getArgument(0);
            assertThat(wrapper.getSqlSegment()).contains("id IN").endsWith("LIMIT 500");
            assertThat(wrapper.getParamNameValuePairs()).containsValues(1L, 2L);
            return Collections.emptyList();
        });

        assertThat(service.listForManagement(query)).isEmpty();
        verify(repository, never()).listByIds(any());

        when(repository.listByIds(query.getIdList())).thenReturn(Collections.emptyList());
        assertThat(service.list(query)).isEmpty();
        verify(repository).listByIds(query.getIdList());
    }

    @Test
    @SuppressWarnings("unchecked")
    void managementEnterpriseQueryDoesNotLoadTheCompleteCache() {
        EnterpriseRepository repository = mock(EnterpriseRepository.class);
        EnterpriseServiceImpl service = new EnterpriseServiceImpl(repository,
                mock(UserRepository.class),
                mock(AreaRepository.class),
                mock(UserRoleRelationRepository.class), mock(com.github.sparkzxl.oauth.administration.principal.domain.query.EnterpriseMemberQuery.class), mock(UserCenterProtectionOperations.class),
                mock(ProtectedQueryCriteriaApplier.class), mock(CurrentTenantProvider.class),
                mock(com.github.sparkzxl.oauth.protection.application.port.ProtectedProjectionLifecycle.class));
        when(repository.list(any(QueryWrapper.class))).thenAnswer(invocation -> {
            QueryWrapper<?> wrapper = invocation.getArgument(0);
            assertThat(wrapper.getSqlSegment()).endsWith("LIMIT 500");
            return Collections.emptyList();
        });

        assertThat(service.listForManagement(new EnterpriseDTO())).isEmpty();
        verify(repository, never()).cacheList();

        when(repository.cacheList()).thenReturn(Collections.emptyList());
        assertThat(service.list(new EnterpriseDTO())).isEmpty();
        verify(repository).cacheList();
    }
}
