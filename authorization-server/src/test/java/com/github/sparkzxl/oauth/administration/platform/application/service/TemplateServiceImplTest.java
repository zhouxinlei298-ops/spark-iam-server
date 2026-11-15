package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.github.sparkzxl.oauth.administration.platform.application.model.TemplateSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.TemplateUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.TemplateRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.Template;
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
 * 模板配置主体类型校验测试。
 *
 * @author zhouxinlei
 * @since 2026-10-24
 */
class TemplateServiceImplTest {

    private final TemplateRepository templateRepository = mock(TemplateRepository.class);
    private final TemplateSubjectDefaultsService templateSubjectDefaultsService =
            mock(TemplateSubjectDefaultsService.class);
    private final TemplateServiceImpl templateService =
            new TemplateServiceImpl(templateRepository, templateSubjectDefaultsService);

    @Test
    void saveRejectsCodeOutsideSubjectTypeEnum() {
        TemplateSaveDTO saveDto = new TemplateSaveDTO()
                .setTemplateCode("custom_widget").setTemplateName("自定义模板");
        assertThatThrownBy(() -> templateService.save(saveDto))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("不支持的模板编码「custom_widget」");
        verify(templateRepository, never()).save(any(Template.class));
    }

    @Test
    void saveRejectsDuplicateSubjectTypeTemplate() {
        when(templateRepository.count(any())).thenReturn(1L);
        TemplateSaveDTO saveDto = new TemplateSaveDTO()
                .setTemplateCode("user").setTemplateName("用户模板");
        assertThatThrownBy(() -> templateService.save(saveDto))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("不允许重复创建");
    }

    @Test
    void saveFillsTemplateIdAndDefaults() {
        when(templateRepository.count(any())).thenReturn(0L);
        TemplateSaveDTO saveDto = new TemplateSaveDTO()
                .setTemplateCode("role").setTemplateName("角色模板");
        templateService.save(saveDto);
        ArgumentCaptor<Template> captor = ArgumentCaptor.forClass(Template.class);
        verify(templateRepository).save(captor.capture());
        Template saved = captor.getValue();
        assertThat(saved.getTemplateId()).isNotBlank();
        assertThat(saved.getSort()).isEqualTo(0);
        assertThat(saved.getStatus()).isTrue();
    }

    @Test
    void updateRejectsTemplateCodeChange() {
        Template existing = new Template().setId(1L).setTemplateCode("user");
        when(templateRepository.getById(1L)).thenReturn(existing);
        TemplateUpdateDTO updateDto = new TemplateUpdateDTO()
                .setId(1L).setTemplateCode("role");
        assertThatThrownBy(() -> templateService.updateById(updateDto))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("模板编码不允许修改");
    }

    @Test
    void updateAllowsSameCodeAndKeepsCodeUnchanged() {
        Template existing = new Template().setId(1L).setTemplateCode("user");
        when(templateRepository.getById(1L)).thenReturn(existing);
        when(templateRepository.update(any(Template.class), any())).thenReturn(true);
        TemplateUpdateDTO updateDto = new TemplateUpdateDTO()
                .setId(1L).setTemplateCode("user").setStatus(Boolean.FALSE);
        assertThat(templateService.updateById(updateDto)).isTrue();
        ArgumentCaptor<Template> captor = ArgumentCaptor.forClass(Template.class);
        verify(templateRepository).update(captor.capture(), any());
        assertThat(captor.getValue().getTemplateCode()).isNull();
    }

    @Test
    void deleteRejectsSubjectTypeTemplate() {
        Template existing = new Template().setId(1L).setTemplateCode("menu");
        when(templateRepository.getById(1L)).thenReturn(existing);
        assertThatThrownBy(() -> templateService.deleteById(1L))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("不允许删除");
        verify(templateRepository, never()).removeById(1L);
    }

    @Test
    void deleteAllowsLegacyTemplateOutsideSubjectEnum() {
        Template existing = new Template().setId(1L).setTemplateCode("custom_widget");
        when(templateRepository.getById(1L)).thenReturn(existing);
        when(templateRepository.removeById(1L)).thenReturn(true);
        assertThat(templateService.deleteById(1L)).isTrue();
    }
}
