package org.apollo.oauth.administration.organization.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apollo.oauth.administration.organization.application.model.OrganizationDTO;
import org.apollo.oauth.administration.organization.application.model.OrganizationScopeDTO;
import org.apollo.oauth.administration.organization.application.model.OrganizationVO;
import org.apollo.oauth.administration.organization.domain.repository.OrganizationRepository;
import org.apollo.oauth.administration.organization.infrastructure.entity.Organization;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 组织服务实现测试。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@ExtendWith(MockitoExtension.class)
class OrganizationServiceImplTest {

    @Mock
    private OrganizationRepository organizationRepository;

    @InjectMocks
    private OrganizationServiceImpl organizationService;

    @Test
    void pageDelegatesTheNotContainedOrganizationScopeQuery() {
        OrganizationDTO organizationDto = new OrganizationDTO();
        organizationDto.setOrganizationType("proprietor_unit");
        OrganizationScopeDTO notContainScope = new OrganizationScopeDTO();
        notContainScope.setOrganizationId(340L);
        organizationDto.setNotContainScope(notContainScope);

        when(organizationRepository.page(any(Page.class), any())).thenReturn(new Page<Organization>(1, 10));

        Page<OrganizationVO> page = organizationService.page(new Page<>(1, 10), organizationDto);

        assertEquals(0, page.getRecords().size());
        verify(organizationRepository).page(any(Page.class), any());
    }
}
