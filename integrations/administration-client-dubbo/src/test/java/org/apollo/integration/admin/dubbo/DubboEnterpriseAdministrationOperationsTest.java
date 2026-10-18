package org.apollo.integration.admin.dubbo;

import org.apollo.integration.admin.api.principal.enterprise.EnterpriseAdministrationOperations;
import org.apollo.integration.admin.api.principal.enterprise.result.EnterpriseResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Dubbo企业管理Operations测试。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@ExtendWith(MockitoExtension.class)
class DubboEnterpriseAdministrationOperationsTest {

    @Mock
    private EnterpriseAdministrationOperations delegate;

    private DubboEnterpriseAdministrationOperations operations;

    @BeforeEach
    void setUp() {
        operations = new DubboEnterpriseAdministrationOperations();
        org.springframework.test.util.ReflectionTestUtils.setField(operations, "delegate", delegate);
    }

    @Test
    void getEnterpriseByCodeDelegatesToServer() {
        EnterpriseResult expected = EnterpriseResult.builder()
                .id(1L).socialCreditCode("91110000MA00XXXX").enterpriseName("测试企业").build();
        when(delegate.getEnterpriseByCode("91110000MA00XXXX")).thenReturn(expected);

        EnterpriseResult result = operations.getEnterpriseByCode("91110000MA00XXXX");

        assertThat(result).isSameAs(expected);
        verify(delegate).getEnterpriseByCode("91110000MA00XXXX");
    }
}
