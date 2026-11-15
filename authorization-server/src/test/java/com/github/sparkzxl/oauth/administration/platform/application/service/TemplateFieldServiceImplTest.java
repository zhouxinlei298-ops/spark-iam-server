package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.github.sparkzxl.oauth.administration.platform.application.model.TemplateFieldSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.TemplateFieldUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.TemplateFieldRepository;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.TemplateRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.Template;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.TemplateField;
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
 * 模板字段保存挂接模板行测试。
 *
 * @author zhouxinlei
 * @since 2026-10-24
 */
class TemplateFieldServiceImplTest {

    private final TemplateFieldRepository templateFieldRepository = mock(TemplateFieldRepository.class);
    private final TemplateRepository templateRepository = mock(TemplateRepository.class);
    private final TemplateSubjectDefaultsService templateSubjectDefaultsService =
            mock(TemplateSubjectDefaultsService.class);
    private final TemplateFieldServiceImpl templateFieldService =
            new TemplateFieldServiceImpl(templateFieldRepository, templateRepository,
                    templateSubjectDefaultsService);

    @Test
    void saveLinksFieldToEnsuredTemplateRow() {
        Template template = new Template().setTemplateId("tid-1").setTemplateCode("user");
        when(templateSubjectDefaultsService.ensureTemplateByCode("user")).thenReturn(template);
        TemplateFieldSaveDTO saveDto = validSaveDto();
        templateFieldService.save(saveDto);
        ArgumentCaptor<TemplateField> captor = ArgumentCaptor.forClass(TemplateField.class);
        verify(templateFieldRepository).save(captor.capture());
        assertThat(captor.getValue().getTemplateId()).isEqualTo("tid-1");
    }

    @Test
    void saveRejectsUnknownSubjectCodeViaEnsure() {
        when(templateSubjectDefaultsService.ensureTemplateByCode("custom_widget"))
                .thenThrow(new IllegalArgumentException("不支持的模板编码「custom_widget」"));
        TemplateFieldSaveDTO saveDto = validSaveDto();
        saveDto.setTemplateCode("custom_widget");
        assertThatThrownBy(() -> templateFieldService.save(saveDto))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("不支持的模板编码");
        verify(templateFieldRepository, never()).save(any(TemplateField.class));
    }

    @Test
    void saveDefaultsDisplayNameToFieldName() {
        Template template = new Template().setTemplateId("tid-1").setTemplateCode("user");
        when(templateSubjectDefaultsService.ensureTemplateByCode("user")).thenReturn(template);
        TemplateFieldSaveDTO saveDto = validSaveDto();
        saveDto.setDisplayName(null);
        templateFieldService.save(saveDto);
        ArgumentCaptor<TemplateField> captor = ArgumentCaptor.forClass(TemplateField.class);
        verify(templateFieldRepository).save(captor.capture());
        assertThat(captor.getValue().getDisplayName()).isEqualTo("deptName");
    }

    @Test
    void saveRejectsInvalidFieldCodeFormat() {
        TemplateFieldSaveDTO saveDto = validSaveDto();
        saveDto.setFieldCode("1bad-code");
        assertThatThrownBy(() -> templateFieldService.save(saveDto))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("字段Code仅允许字母开头");
    }

    @Test
    void saveRejectsUnknownFieldType() {
        TemplateFieldSaveDTO saveDto = validSaveDto();
        saveDto.setFieldType("BOOLEAN");
        assertThatThrownBy(() -> templateFieldService.save(saveDto))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("不支持的数据类型「BOOLEAN」");
    }

    @Test
    void saveRejectsInvalidPatternRegexp() {
        TemplateFieldSaveDTO saveDto = validSaveDto();
        saveDto.setPatternRegexp("[unclosed");
        assertThatThrownBy(() -> templateFieldService.save(saveDto))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("正则表达式不合法");
    }

    @Test
    void saveRejectsNonNumericDefaultOnNumericType() {
        TemplateFieldSaveDTO saveDto = validSaveDto();
        saveDto.setFieldType("NUM");
        saveDto.setDefaultValue("abc");
        assertThatThrownBy(() -> templateFieldService.save(saveDto))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("默认值必须是数字");
    }

    @Test
    void saveRejectsDuplicateFieldCodeInSameTemplate() {
        when(templateSubjectDefaultsService.ensureTemplateByCode("user"))
                .thenReturn(new Template().setTemplateId("tid-1").setTemplateCode("user"));
        when(templateFieldRepository.count(any())).thenReturn(1L);
        TemplateFieldSaveDTO saveDto = validSaveDto();
        assertThatThrownBy(() -> templateFieldService.save(saveDto))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("已存在");
        verify(templateFieldRepository, never()).save(any(TemplateField.class));
    }

    @Test
    void updateRejectsFieldCodeChange() {
        TemplateField existing = new TemplateField()
                .setId(1L).setTemplateId("tid-1").setTemplateCode("user").setFieldCode("dept");
        when(templateFieldRepository.getById(1L)).thenReturn(existing);
        TemplateFieldUpdateDTO updateDto = new TemplateFieldUpdateDTO()
                .setId(1L).setFieldCode("other").setDisplayName("部门")
                .setFieldName("deptName").setFieldType("TXT");
        assertThatThrownBy(() -> templateFieldService.updateById(updateDto))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("字段Code不允许修改");
    }

    @Test
    void updateRejectsTemplateCodeChange() {
        TemplateField existing = new TemplateField()
                .setId(1L).setTemplateId("tid-1").setTemplateCode("user").setFieldCode("dept");
        when(templateFieldRepository.getById(1L)).thenReturn(existing);
        TemplateFieldUpdateDTO updateDto = new TemplateFieldUpdateDTO()
                .setId(1L).setTemplateCode("role").setDisplayName("部门")
                .setFieldName("deptName").setFieldType("TXT");
        assertThatThrownBy(() -> templateFieldService.updateById(updateDto))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("主体模板不允许修改");
    }

    @Test
    void saveRejectsMissingBooleanFlags() {
        TemplateFieldSaveDTO saveDto = validSaveDto();
        saveDto.setIsVisible(null);
        saveDto.setAllowNull(null);
        assertThatThrownBy(() -> templateFieldService.save(saveDto))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("取值不能为空");
    }

    @Test
    void updateKeepsOwnershipAndStorageKeyUnchanged() {
        TemplateField existing = new TemplateField()
                .setId(1L).setTemplateId("tid-1").setTemplateCode("user").setFieldCode("dept");
        when(templateFieldRepository.getById(1L)).thenReturn(existing);
        when(templateFieldRepository.update(any(TemplateField.class), any())).thenReturn(true);
        TemplateFieldUpdateDTO updateDto = new TemplateFieldUpdateDTO()
                .setId(1L).setTemplateCode("user").setFieldCode("dept")
                .setDisplayName("所属部门").setFieldName("deptName").setFieldType("TXT")
                .setIsVisible(true).setIsUnique(false).setAllowEdit(true).setAllowNull(true);
        assertThat(templateFieldService.updateById(updateDto)).isTrue();
        ArgumentCaptor<TemplateField> captor = ArgumentCaptor.forClass(TemplateField.class);
        verify(templateFieldRepository).update(captor.capture(), any());
        assertThat(captor.getValue().getTemplateId()).isEqualTo("tid-1");
        assertThat(captor.getValue().getTemplateCode()).isEqualTo("user");
        assertThat(captor.getValue().getFieldCode()).isEqualTo("dept");
    }

    private TemplateFieldSaveDTO validSaveDto() {
        return new TemplateFieldSaveDTO()
                .setTemplateCode("user")
                .setFieldCode("dept")
                .setFieldName("deptName")
                .setDisplayName("部门")
                .setFieldType("TXT")
                .setIsVisible(true)
                .setIsUnique(false)
                .setAllowEdit(true)
                .setAllowNull(true);
    }
}
