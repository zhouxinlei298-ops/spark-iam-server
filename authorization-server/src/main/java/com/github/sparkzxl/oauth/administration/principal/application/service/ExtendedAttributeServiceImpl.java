package com.github.sparkzxl.oauth.administration.principal.application.service;


import com.github.sparkzxl.core.json.JsonUtils;
import com.github.sparkzxl.core.util.ArgumentAssert;
import com.google.common.collect.Lists;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.principal.application.service.attribute.ExtendedAttributeHandler;
import com.github.sparkzxl.oauth.administration.principal.application.service.attribute.ExtendedAttributeHandlerFactory;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.TemplateFieldRepository;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.TemplateRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.*;
import com.github.sparkzxl.oauth.administration.shared.domain.model.attribute.ExtendedAttribute;
import com.github.sparkzxl.oauth.administration.shared.domain.model.attribute.ExtendedAttributeField;
import com.github.sparkzxl.oauth.sharedkernel.common.AttributeCondition;
import com.github.sparkzxl.oauth.administration.shared.domain.model.dto.CustomDTO;
import org.springframework.stereotype.Service;

/**
 * 扩展属性 服务实现类
 *
 * @author zhouxinlei
 * @since 2023-05-03 11:51:19
 */
@Service
public class ExtendedAttributeServiceImpl implements ExtendedAttributeService {

    private final TemplateRepository templateRepository;
    private final TemplateFieldRepository templateFieldRepository;
    private final ExtendedAttributeHandlerFactory handlerFactory;

    /**
     * ExtendedAttributeServiceImpl构造器。
     *
     * @param templateRepository               模板Repository参数
     * @param templateFieldRepository          模板字段Repository参数
     * @param handlerFactory                   处理器工厂参数
     */
    public ExtendedAttributeServiceImpl(TemplateRepository templateRepository,
                                        TemplateFieldRepository templateFieldRepository,
                                        ExtendedAttributeHandlerFactory handlerFactory) {
        this.templateRepository = templateRepository;
        this.templateFieldRepository = templateFieldRepository;
        this.handlerFactory = handlerFactory;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void saveExtendedAttribute(String templateCode, Long ownerId, CustomDTO<?> t) {
        Template template = templateRepository.getByTemplateCode(templateCode);
        if (template == null) {
            return;
        }
        ArgumentAssert.notNull(ownerId, "所属对象ID不能为空");
        Map<String, Object> customData = t == null ? null : t.getCustomData();
        List<TemplateField> templateFields = templateFieldRepository.listByTemplateId(template.getTemplateId());
        List<ExtendedAttributeField> extendedAttributeFieldList = Lists.newArrayList();
        for (TemplateField templateField : templateFields) {
            extendedAttributeFieldList.add(buildAttributeField(customData, templateField));
        }
        saveAttributes(templateCode, ownerId, extendedAttributeFieldList, templateFields);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void updateExtendedAttribute(String templateCode, Long ownerId, CustomDTO<?> t) {
        if (t == null || ObjectUtils.isEmpty(t.getCustomData())) {
            return;
        }
        Template template = templateRepository.getByTemplateCode(templateCode);
        if (template == null) {
            return;
        }
        ArgumentAssert.notNull(ownerId, "所属对象ID不能为空");
        Map<String, Object> customData = t.getCustomData();
        List<TemplateField> templateFields = templateFieldRepository.listByTemplateId(template.getTemplateId());
        List<ExtendedAttributeField> extendedAttributeFieldList = Lists.newArrayList();
        for (TemplateField templateField : templateFields) {
            if (isValueNotPassed(customData, templateField.getFieldCode())) {
                continue;
            }
            extendedAttributeFieldList.add(buildAttributeField(customData, templateField));
        }
        if (extendedAttributeFieldList.isEmpty()) {
            return;
        }
        saveAttributes(templateCode, ownerId, extendedAttributeFieldList, templateFields);
    }

    /**
     * 按模板构建单个扩展属性字段：取值空白时回退字段默认值，并强制字段校验规则。
     *
     * @param customData    本次提交的扩展数据参数
     * @param templateField 模板字段参数
     * @return 已填充元数据与取值的扩展属性字段
     * @author zhouxinlei
     * @since 2026-10-26
     */
    private ExtendedAttributeField buildAttributeField(Map<String, Object> customData, TemplateField templateField) {
        ExtendedAttributeField extendedAttributeField = new ExtendedAttributeField();
        extendedAttributeField.setFieldType(templateField.getFieldType());
        extendedAttributeField.setFieldCode(templateField.getFieldCode());
        extendedAttributeField.setFieldName(templateField.getFieldName());
        String convertValue = extractFieldValue(customData, templateField);
        if (StringUtils.isEmpty(convertValue)) {
            convertValue = templateField.getDefaultValue();
        }
        extendedAttributeField.setFieldValue(convertValue);
        checkAttributeValue(templateField, extendedAttributeField.getFieldValue());
        return extendedAttributeField;
    }

    /**
     * 读取模板字段在本次提交中的取值：JSON/JSON_LIST 类型序列化取值，其余按字符串读取。
     *
     * @param customData    本次提交的扩展数据参数
     * @param templateField 模板字段参数
     * @return 提交取值，未提交时为 null
     * @author zhouxinlei
     * @since 2026-10-26
     */
    private String extractFieldValue(Map<String, Object> customData, TemplateField templateField) {
        if (ObjectUtils.isEmpty(customData)) {
            return null;
        }
        String fieldCode = templateField.getFieldCode();
        if (Objects.equals(templateField.getFieldType(), "JSON")
                || Objects.equals(templateField.getFieldType(), "JSON_LIST")) {
            Object o = customData.get(fieldCode);
            if (o instanceof String) {
                return (String) o;
            }
            return JsonUtils.getJson().toJson(o);
        }
        Object value = customData.get(fieldCode);
        return value == null ? null : String.valueOf(value);
    }

    /**
     * 判断字段在本次提交中是否传值：键不存在或取值为 null 均视为未传，更新时保持原值。
     *
     * @param customData 本次提交的扩展数据参数
     * @param fieldCode  模板字段编码参数
     * @return true 表示未传值
     * @author zhouxinlei
     * @since 2026-10-26
     */
    private boolean isValueNotPassed(Map<String, Object> customData, String fieldCode) {
        return !customData.containsKey(fieldCode) || customData.get(fieldCode) == null;
    }

    /**
     * 委托模板对应的处理器写入扩展属性字段，并在写入前强制唯一字段约束。
     *
     * @param templateCode   模版code参数
     * @param ownerId        所属对象ID参数
     * @param fieldList      待写入的扩展属性字段列表参数
     * @param templateFields 模板字段定义列表参数，承载唯一标记
     * @author zhouxinlei
     * @since 2026-10-26
     */
    private void saveAttributes(String templateCode, Long ownerId, List<ExtendedAttributeField> fieldList,
                                List<TemplateField> templateFields) {
        ExtendedAttributeHandler handler = handlerFactory.getHandler(templateCode);
        checkUniqueConstraints(handler, ownerId, templateFields, fieldList);
        ExtendedAttribute extendedAttribute = new ExtendedAttribute();
        extendedAttribute.setOwnerId(ownerId);
        extendedAttribute.setFieldList(fieldList);
        handler.saveAttribute(extendedAttribute);
    }

    /**
     * 强制唯一字段约束：取值唯一的字段在同一租户内被其他主体占用时拒绝保存。
     * 租户范围由属性表查询的租户拦截条件保证；空取值不做唯一约束。
     *
     * @param handler        主体属性处理器参数
     * @param ownerId        所属对象ID参数，排除自身占用
     * @param templateFields 模板字段定义列表参数
     * @param fieldList      本次待写入的取值列表参数
     * @author zhouxinlei
     * @since 2026-11-22
     */
    private void checkUniqueConstraints(ExtendedAttributeHandler handler, Long ownerId,
                                        List<TemplateField> templateFields, List<ExtendedAttributeField> fieldList) {
        Map<String, String> valueByFieldCode = new LinkedHashMap<>();
        for (ExtendedAttributeField field : fieldList) {
            valueByFieldCode.put(field.getFieldCode(), field.getFieldValue());
        }
        for (TemplateField templateField : templateFields) {
            if (!Boolean.TRUE.equals(templateField.getIsUnique())) {
                continue;
            }
            String value = valueByFieldCode.get(templateField.getFieldCode());
            if (StringUtils.isBlank(value)) {
                continue;
            }
            String fieldLabel = StringUtils.defaultIfBlank(templateField.getDisplayName(), templateField.getFieldName());
            if (handler.existsDuplicateValue(ownerId, templateField.getFieldCode(), value)) {
                throw new IllegalArgumentException(
                        "扩展属性「" + fieldLabel + "」取值已被其他记录占用，请更换后再保存");
            }
        }
    }

    /** 数值型字段类型，取值必须可解析为数字；与模板字段服务的定义保持一致 */
    private static final List<String> NUMERIC_FIELD_TYPES = Lists.newArrayList("NUM", "MONEY", "FLOAT");

    /** 数值取值规则 */
    private static final String NUMERIC_VALUE_PATTERN = "-?\\d+(\\.\\d+)?";

    /**
     * 校验单个扩展属性取值，字段 schema 的必填/正则/数值约束在此强制生效。
     *
     * <p>正则使用部分匹配（find），与前端 antd pattern 规则的 test 语义保持一致。</p>
     *
     * @param templateField 模板字段参数
     * @param value         属性取值参数，已应用默认值
     * @author zhouxinlei
     * @since 2026-10-24
     */
    private void checkAttributeValue(TemplateField templateField, String value) {
        String fieldLabel = StringUtils.defaultIfBlank(templateField.getDisplayName(), templateField.getFieldName());
        if (StringUtils.isBlank(value)) {
            if (!Boolean.TRUE.equals(templateField.getAllowNull())) {
                throw new IllegalArgumentException("扩展属性「" + fieldLabel + "」不允许为空，请填写后再保存");
            }
            return;
        }
        if (NUMERIC_FIELD_TYPES.contains(templateField.getFieldType()) && !value.matches(NUMERIC_VALUE_PATTERN)) {
            throw new IllegalArgumentException("扩展属性「" + fieldLabel + "」必须为数字");
        }
        if (StringUtils.isNotBlank(templateField.getPatternRegexp())
                && !Pattern.compile(templateField.getPatternRegexp()).matcher(value).find()) {
            throw new IllegalArgumentException("扩展属性「" + fieldLabel + "」不符合填写规则");
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<Long> findOwnerIds(String templateCode, List<AttributeCondition> conditionList) {
        ExtendedAttributeHandler handler = handlerFactory.getHandler(templateCode);
        return handler.findOwnerIds(conditionList);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<Long, Map<String, Object>> loadAttributeValues(String templateCode, List<Long> ownerIds) {
        ExtendedAttributeHandler handler = handlerFactory.getHandler(templateCode);
        return handler.loadAttributeValues(ownerIds);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void deleteByOwnerId(String templateCode, Long ownerId) {
        ExtendedAttributeHandler handler = handlerFactory.getHandler(templateCode);
        handler.deleteByOwnerId(ownerId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void deletePhysicalByOwnerId(String templateCode, Long ownerId) {
        ExtendedAttributeHandler handler = handlerFactory.getHandler(templateCode);
        handler.deletePhysicalByOwnerId(ownerId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void deleteByOwnerIds(String templateCode, List<Long> ownerIds) {
        ExtendedAttributeHandler handler = handlerFactory.getHandler(templateCode);
        handler.deleteByOwnerIds(ownerIds);
    }
}
