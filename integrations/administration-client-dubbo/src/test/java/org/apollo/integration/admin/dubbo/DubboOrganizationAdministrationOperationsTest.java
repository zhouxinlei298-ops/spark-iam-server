package org.apollo.integration.admin.dubbo;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.apollo.oauth.administration.api.organization.OrganizationAdministrationOperations;
import org.apollo.oauth.administration.api.organization.OrganizationQuery;
import org.apollo.oauth.administration.api.organization.OrganizationResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Dubbo组织管理Operations测试。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@ExtendWith(MockitoExtension.class)
class DubboOrganizationAdministrationOperationsTest {

    @Mock
    private OrganizationAdministrationOperations delegate;

    private DubboOrganizationAdministrationOperations operations;

    @BeforeEach
    void setUp() {
        operations = new DubboOrganizationAdministrationOperations();
        org.springframework.test.util.ReflectionTestUtils.setField(operations, "delegate", delegate);
    }

    @Test
    void listOrganizationsDelegatesToServer() {
        OrganizationQuery query = OrganizationQuery.builder().organizationType("dept").build();
        List<OrganizationResult> expected = Collections.singletonList(
                OrganizationResult.builder().id(1L).label("技术部").build());
        when(delegate.listOrganizations(query)).thenReturn(expected);

        List<OrganizationResult> result = operations.listOrganizations(query);

        assertThat(result).isSameAs(expected);
        verify(delegate).listOrganizations(query);
    }

    @Test
    void saveOrganizationDelegatesToServer() {
        org.apollo.oauth.administration.api.organization.OrganizationSaveCommand command =
                org.apollo.oauth.administration.api.organization.OrganizationSaveCommand.builder()
                        .label("新部门").organizationType("dept").build();
        when(delegate.saveOrganization(command)).thenReturn(10L);

        Long result = operations.saveOrganization(command);

        assertThat(result).isEqualTo(10L);
        verify(delegate).saveOrganization(command);
    }
}
