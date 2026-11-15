package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.github.sparkzxl.oauth.administration.platform.domain.repository.TemplateRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.Template;
import com.github.sparkzxl.oauth.administration.shared.application.port.CurrentTenantProvider;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 主体类型模板补齐服务测试。
 *
 * @author zhouxinlei
 * @since 2026-10-24
 */
class TemplateSubjectDefaultsServiceTest {

    private final TemplateRepository templateRepository = mock(TemplateRepository.class);
    private final CurrentTenantProvider currentTenantProvider = () -> "tenant-test";
    private final TemplateSubjectDefaultsService service =
            new TemplateSubjectDefaultsService(templateRepository, currentTenantProvider);

    @Test
    void ensureByCodeRejectsCodeOutsideSubjectTypeEnum() {
        assertThatThrownBy(() -> service.ensureTemplateByCode("custom_widget"))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("不支持的模板编码「custom_widget」");
        verify(templateRepository, never()).save(any(Template.class));
    }

    @Test
    void ensureByCodeReturnsExistingRowWithoutInsert() {
        Template existing = new Template().setTemplateId("tid-1").setTemplateCode("user");
        when(templateRepository.getByTemplateCode("user")).thenReturn(existing);
        assertThat(service.ensureTemplateByCode("user")).isSameAs(existing);
        verify(templateRepository, never()).save(any(Template.class));
    }

    @Test
    void ensureByCodeInsertsMissingSubjectRow() {
        Template created = new Template().setTemplateId("tid-2").setTemplateCode("role");
        when(templateRepository.getByTemplateCode("role")).thenReturn(null, created);
        assertThat(service.ensureTemplateByCode("role")).isSameAs(created);
        ArgumentCaptor<Template> captor = ArgumentCaptor.forClass(Template.class);
        verify(templateRepository).save(captor.capture());
        assertThat(captor.getValue().getTemplateCode()).isEqualTo("role");
        assertThat(captor.getValue().getTemplateName()).isEqualTo("角色模板");
    }

    @Test
    void ensureByCodeFallsBackToExistingRowWhenInsertConflicts() {
        Template winner = new Template().setTemplateId("tid-3").setTemplateCode("menu");
        when(templateRepository.getByTemplateCode("menu")).thenReturn(null, winner);
        when(templateRepository.save(any(Template.class)))
                .thenThrow(new IllegalStateException("duplicate key"));
        assertThat(service.ensureTemplateByCode("menu")).isSameAs(winner);
    }

    @Test
    void ensureByCodeFailsWhenRowStillMissingAfterFailedInsert() {
        when(templateRepository.getByTemplateCode("menu")).thenReturn(null, (Template) null);
        when(templateRepository.save(any(Template.class)))
                .thenThrow(new IllegalStateException("database down"));
        assertThatThrownBy(() -> service.ensureTemplateByCode("menu"))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("补齐失败");
    }
}
