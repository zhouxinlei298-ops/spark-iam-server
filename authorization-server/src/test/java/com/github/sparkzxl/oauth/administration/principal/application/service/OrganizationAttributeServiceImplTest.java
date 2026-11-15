package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.oauth.administration.principal.application.model.OrganizationAttributeDTO;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.OrganizationAttributeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 组织属性服务实现测试。
 *
 * <p>组织动态属性的受保护读写能力已移除，本测试锁定普通 EAV 读写与删除语义。</p>
 *
 * @author zhouxinlei
 * @since 2026-08-16
 */
@ExtendWith(MockitoExtension.class)
class OrganizationAttributeServiceImplTest {

    @Mock
    private OrganizationAttributeRepository attributeRepository;

    private OrganizationAttributeServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new OrganizationAttributeServiceImpl(attributeRepository);
    }

    @Test
    void pageReadsAttributesWithoutProtectionMasking() {
        when(attributeRepository.page(any(), any())).thenAnswer(invocation -> invocation.getArgument(0));

        assertThat(service.page(new Page<>(), query())).isNotNull();

        verify(attributeRepository).page(any(), any());
    }

    @Test
    void listReadsAttributesWithoutProtectionMasking() {
        when(attributeRepository.list(any(com.baomidou.mybatisplus.core.conditions.Wrapper.class)))
                .thenReturn(java.util.Collections.emptyList());

        assertThat(service.list(query())).isEmpty();

        verify(attributeRepository).list(any(com.baomidou.mybatisplus.core.conditions.Wrapper.class));
    }

    @Test
    void deleteRemovesBusinessRowOnly() {
        when(attributeRepository.removeById(20L)).thenReturn(true);

        assertThat(service.deleteById(20L)).isTrue();

        verify(attributeRepository).removeById(20L);
    }

    private OrganizationAttributeDTO query() {
        return new OrganizationAttributeDTO().setFieldCode("contactPhone").setFieldValue("138****0000");
    }
}
