package org.apollo.oauth.administration.principal.interfaces.operations;

import java.util.Arrays;
import java.util.List;
import org.apollo.integration.admin.api.principal.enterprise.query.EnterpriseQuery;
import org.apollo.integration.admin.api.principal.enterprise.result.EnterpriseResult;
import org.apollo.oauth.administration.principal.application.model.EnterpriseDTO;
import org.apollo.oauth.administration.principal.application.model.EnterpriseVO;
import org.apollo.oauth.administration.principal.application.service.EnterpriseService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 企业批量安全读取 Administration 适配器测试。
 *
 * @author zhouxinlei
 * @since 2026-08-20
 */
@ExtendWith(MockitoExtension.class)
class EnterpriseAdministrationOperationsDubboImplTest {

    @Mock
    private EnterpriseService enterpriseService;

    private EnterpriseAdministrationOperationsDubboImpl operations;

    /**
     * 初始化企业 Administration 适配器。
     */
    @BeforeEach
    void setUp() {
        operations = new EnterpriseAdministrationOperationsDubboImpl(enterpriseService);
    }

    /**
     * 验证企业代码批量读取只调用一次领域服务，且所有受保护字段只返回掩码投影。
     */
    @Test
    void listEnterprisesUsesOneBatchCallAndDuplicatesOnlySafeMaskedValues() {
        EnterpriseVO first = new EnterpriseVO();
        first.setSocialCreditCode("913300000000000001");
        first.setLegalPersonIdNumber("3301**********0011");
        first.setLegalPersonPhone("138****0001");
        first.setContactPhone("139****0002");
        first.setContactEmail("c***@example.com");
        first.setStatus(Boolean.TRUE);
        EnterpriseVO second = new EnterpriseVO();
        second.setSocialCreditCode("913300000000000002");
        second.setLegalPersonIdNumber("3301**********0022");
        second.setLegalPersonPhone("138****0003");
        second.setContactPhone("139****0004");
        second.setContactEmail("d***@example.com");
        second.setStatus(Boolean.TRUE);
        when(enterpriseService.list(any(EnterpriseDTO.class))).thenReturn(Arrays.asList(first, second));

        EnterpriseQuery query = new EnterpriseQuery();
        query.setSocialCreditCodeList(Arrays.asList("913300000000000001", "913300000000000002"));
        List<EnterpriseResult> results = operations.listEnterprises(query);

        assertEquals(2, results.size());
        assertEquals("3301**********0011", results.get(0).getLegalPersonIdNumber());
        assertEquals("3301**********0011", results.get(0).getLegalPersonIdNumberMasked());
        assertEquals("138****0001", results.get(0).getLegalPersonPhoneMasked());
        assertEquals("139****0002", results.get(0).getContactPhoneMasked());
        assertEquals("c***@example.com", results.get(0).getContactEmailMasked());
        ArgumentCaptor<EnterpriseDTO> captor = ArgumentCaptor.forClass(EnterpriseDTO.class);
        verify(enterpriseService, times(1)).list(captor.capture());
        assertEquals(Arrays.asList("913300000000000001", "913300000000000002"),
                captor.getValue().getSocialCreditCodeList());
    }
}
