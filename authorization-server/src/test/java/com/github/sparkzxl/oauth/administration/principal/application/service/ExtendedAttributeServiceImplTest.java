package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.google.common.collect.Lists;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.TemplateFieldRepository;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.TemplateRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.Template;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.TemplateField;
import com.github.sparkzxl.oauth.administration.principal.application.service.attribute.ExtendedAttributeHandler;
import com.github.sparkzxl.oauth.administration.principal.application.service.attribute.ExtendedAttributeHandlerFactory;
import com.github.sparkzxl.oauth.administration.shared.domain.model.attribute.ExtendedAttribute;
import com.github.sparkzxl.oauth.administration.shared.domain.model.dto.CustomDTO;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 扩展属性取值校验与更新契约测试。
 *
 * @author zhouxinlei
 * @since 2026-10-24
 */
class ExtendedAttributeServiceImplTest {

    private final TemplateRepository templateRepository = mock(TemplateRepository.class);
    private final TemplateFieldRepository templateFieldRepository = mock(TemplateFieldRepository.class);
    private final ExtendedAttributeHandlerFactory handlerFactory = mock(ExtendedAttributeHandlerFactory.class);
    private final ExtendedAttributeHandler handler = mock(ExtendedAttributeHandler.class);
    private final ExtendedAttributeServiceImpl service =
            new ExtendedAttributeServiceImpl(templateRepository, templateFieldRepository, handlerFactory);

    private TemplateField field(String code, String name, String fieldType,
                                Boolean allowNull, String patternRegexp, String defaultValue) {
        return new TemplateField()
                .setFieldCode(code)
                .setFieldName(name)
                .setDisplayName(name)
                .setFieldType(fieldType)
                .setAllowNull(allowNull)
                .setPatternRegexp(patternRegexp)
                .setDefaultValue(defaultValue);
    }

    private CustomDTO<Object> customData(Map<String, Object> json) {
        CustomDTO<Object> dto = new CustomDTO<>();
        dto.setCustomData(json);
        return dto;
    }

    private void stubTemplate(String code, List<TemplateField> fields) {
        when(templateRepository.getByTemplateCode(code)).thenReturn(new Template().setTemplateId("tid-1"));
        when(templateFieldRepository.listByTemplateId("tid-1")).thenReturn(fields);
        when(handlerFactory.getHandler(code)).thenReturn(handler);
    }

    @Test
    void saveRejectsBlankValueWhenFieldDoesNotAllowNull() {
        stubTemplate("user", Lists.newArrayList(field("dept", "部门", "TXT", false, null, null)));
        assertThatThrownBy(() -> service.saveExtendedAttribute("user", 1L, customData(new LinkedHashMap<>())))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("扩展属性「部门」不允许为空");
        verify(handler, never()).saveAttribute(any());
    }

    @Test
    void saveAppliesDefaultValueForBlankValue() {
        stubTemplate("user", Lists.newArrayList(field("floor", "楼层", "NUM", true, null, "101")));
        service.saveExtendedAttribute("user", 1L, customData(new LinkedHashMap<>()));
        ArgumentCaptor<ExtendedAttribute> captor = ArgumentCaptor.forClass(ExtendedAttribute.class);
        verify(handler).saveAttribute(captor.capture());
        assertThat(captor.getValue().getFieldList()).singleElement().satisfies(item -> {
            assertThat(item.getFieldCode()).isEqualTo("floor");
            assertThat(item.getFieldValue()).isEqualTo("101");
        });
    }

    @Test
    void saveRejectsNonNumericValueOnNumericField() {
        stubTemplate("user", Lists.newArrayList(field("floor", "楼层", "NUM", true, null, null)));
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("floor", "abc");
        assertThatThrownBy(() -> service.saveExtendedAttribute("user", 1L, customData(json)))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("必须为数字");
    }

    @Test
    void saveRejectsValueMismatchingPatternRegexp() {
        stubTemplate("user", Lists.newArrayList(field("code", "编码", "TXT", true, "^[a-z]{3}$", null)));
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("code", "ABC1");
        assertThatThrownBy(() -> service.saveExtendedAttribute("user", 1L, customData(json)))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("不符合填写规则");
    }

    @Test
    void saveAcceptsValueMatchingPatternRegexp() {
        stubTemplate("user", Lists.newArrayList(field("code", "编码", "TXT", true, "^[a-z]{3}$", null)));
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("code", "abc");
        service.saveExtendedAttribute("user", 1L, customData(json));
        verify(handler).saveAttribute(any());
    }

    @Test
    void updateSkipsEntirelyWhenCustomDataNotPassed() {
        service.updateExtendedAttribute("user", 1L, new CustomDTO<>());
        service.updateExtendedAttribute("user", 1L, customData(new LinkedHashMap<>()));
        service.updateExtendedAttribute("user", 1L, null);
        verifyNoInteractions(templateRepository, handler);
    }

    @Test
    void updateWritesOnlyPassedFields() {
        stubTemplate("user", Lists.newArrayList(
                field("dept", "部门", "TXT", true, null, null),
                field("floor", "楼层", "NUM", true, null, null)));
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("floor", "3");
        service.updateExtendedAttribute("user", 1L, customData(json));
        ArgumentCaptor<ExtendedAttribute> captor = ArgumentCaptor.forClass(ExtendedAttribute.class);
        verify(handler, times(1)).saveAttribute(captor.capture());
        assertThat(captor.getValue().getFieldList()).singleElement().satisfies(item -> {
            assertThat(item.getFieldCode()).isEqualTo("floor");
            assertThat(item.getFieldValue()).isEqualTo("3");
        });
    }

    @Test
    void updateKeepsFieldWhenValueExplicitNull() {
        stubTemplate("user", Lists.newArrayList(field("floor", "楼层", "NUM", true, null, "101")));
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("floor", null);
        service.updateExtendedAttribute("user", 1L, customData(json));
        verify(handler, never()).saveAttribute(any());
    }

    @Test
    void updateAppliesDefaultForPassedBlankValue() {
        stubTemplate("user", Lists.newArrayList(field("floor", "楼层", "NUM", true, null, "101")));
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("floor", "");
        service.updateExtendedAttribute("user", 1L, customData(json));
        ArgumentCaptor<ExtendedAttribute> captor = ArgumentCaptor.forClass(ExtendedAttribute.class);
        verify(handler, times(1)).saveAttribute(captor.capture());
        assertThat(captor.getValue().getFieldList()).singleElement().satisfies(item -> {
            assertThat(item.getFieldCode()).isEqualTo("floor");
            assertThat(item.getFieldValue()).isEqualTo("101");
        });
    }

    @Test
    void updateStillValidatesPassedValue() {
        stubTemplate("user", Lists.newArrayList(field("floor", "楼层", "NUM", true, null, null)));
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("floor", "abc");
        assertThatThrownBy(() -> service.updateExtendedAttribute("user", 1L, customData(json)))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("必须为数字");
        verify(handler, never()).saveAttribute(any());
    }

    @Test
    void updateIgnoresValuesOutsideTemplate() {
        stubTemplate("user", Lists.newArrayList(field("dept", "部门", "TXT", true, null, null)));
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("unknownField", "1");
        service.updateExtendedAttribute("user", 1L, customData(json));
        verify(handler, never()).saveAttribute(any());
    }

    @Test
    void saveRejectsDuplicateValueForUniqueField() {
        TemplateField uniqueField = field("badge", "徽章号", "TXT", true, null, null).setIsUnique(true);
        stubTemplate("user", Lists.newArrayList(uniqueField));
        when(handler.existsDuplicateValue(1L, "badge", "B001")).thenReturn(true);
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("badge", "B001");
        assertThatThrownBy(() -> service.saveExtendedAttribute("user", 1L, customData(json)))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("扩展属性「徽章号」取值已被其他记录占用");
        verify(handler, never()).saveAttribute(any());
    }

    @Test
    void saveAllowsUniqueValueWhenOnlySelfHoldsIt() {
        TemplateField uniqueField = field("badge", "徽章号", "TXT", true, null, null).setIsUnique(true);
        stubTemplate("user", Lists.newArrayList(uniqueField));
        when(handler.existsDuplicateValue(1L, "badge", "B001")).thenReturn(false);
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("badge", "B001");
        service.saveExtendedAttribute("user", 1L, customData(json));
        ArgumentCaptor<ExtendedAttribute> captor = ArgumentCaptor.forClass(ExtendedAttribute.class);
        verify(handler, times(1)).saveAttribute(captor.capture());
        assertThat(captor.getValue().getFieldList()).hasSize(1);
    }
}
