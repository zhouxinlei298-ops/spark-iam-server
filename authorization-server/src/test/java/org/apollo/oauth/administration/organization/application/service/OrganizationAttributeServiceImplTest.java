package org.apollo.oauth.administration.organization.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apollo.oauth.administration.organization.application.model.OrganizationAttributeDTO;
import org.apollo.oauth.administration.organization.application.service.OrganizationProtectedAttributeCoordinator;
import org.apollo.oauth.administration.organization.domain.repository.OrganizationAttributeRepository;
import org.apollo.oauth.administration.organization.domain.service.OrganizationProtectedAttributeReadMasker;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 组织属性服务实现测试。
 *
 * @author zhouxinlei
 * @since 2026-08-16
 */
@ExtendWith(MockitoExtension.class)
class OrganizationAttributeServiceImplTest {

    @Mock
    private OrganizationAttributeRepository attributeRepository;
    @Mock
    private OrganizationProtectedAttributeCoordinator protectedAttributeCoordinator;
    @Mock
    private OrganizationProtectedAttributeReadMasker readMasker;

    private OrganizationAttributeServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new OrganizationAttributeServiceImpl(attributeRepository, protectedAttributeCoordinator,
                readMasker);
    }

    @Test
    void pageRejectsProtectedFieldValueFilterBeforeSql() {
        when(protectedAttributeCoordinator.isProtected("contactPhone")).thenReturn(true);

        assertThatThrownBy(() -> service.page(new Page<>(), query()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Protected organization attribute value filtering is not supported");
        verifyNoInteractions(attributeRepository, readMasker);
    }

    @Test
    void listRejectsProtectedFieldValueFilterBeforeSql() {
        when(protectedAttributeCoordinator.isProtected("contactPhone")).thenReturn(true);

        assertThatThrownBy(() -> service.list(query()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Protected organization attribute value filtering is not supported");
        verifyNoInteractions(attributeRepository, readMasker);
    }

    @Test
    void deleteDelegatesToProtectedCoordinator() {
        when(protectedAttributeCoordinator.deleteAttribute(20L)).thenReturn(true);

        assertThat(service.deleteById(20L)).isTrue();

        verify(protectedAttributeCoordinator).deleteAttribute(20L);
        verifyNoInteractions(attributeRepository, readMasker);
    }

    private OrganizationAttributeDTO query() {
        return new OrganizationAttributeDTO().setFieldCode("contactPhone").setFieldValue("138****0000");
    }
}
